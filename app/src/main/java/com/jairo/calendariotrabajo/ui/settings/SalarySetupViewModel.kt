package com.jairo.calendariotrabajo.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jairo.calendariotrabajo.data.repository.PayRatesRepository
import com.jairo.calendariotrabajo.domain.payroll.PayRates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class SalaryDialog { SAVE, DELETE }

data class SalarySetupUiState(
    val loading: Boolean = true,
    val form: SalaryForm = SalaryForm(),
    // La última tarifa guardada, que es la que se edita. Null si aún no hay ninguna.
    val latest: PayRates? = null,
    // Los errores no se enseñan hasta el primer intento de guardar.
    val showErrors: Boolean = false,
    val dialog: SalaryDialog? = null,
    // Null hasta que se elige: así nadie cambia los meses anteriores sin querer.
    val isCorrection: Boolean? = null,
    val changeMonth: YearMonth = YearMonth.now(),
    val saving: Boolean = false,
    val savedAndDone: Boolean = false
) {
    val errors: Map<SalaryField, String> get() = if (showErrors) form.errors() else emptyMap()

    // Mes desde el que vale la tarifa que se edita. Null si vale desde siempre.
    val latestMonth: YearMonth?
        get() = latest?.validFrom?.takeIf { it != FIRST_RATES_DATE }?.let(YearMonth::from)

    val changeRange: ClosedRange<YearMonth>?
        get() = latest?.let { changeMonths(it, YearMonth.now()) }
}

class SalarySetupViewModel(
    private val payRatesRepository: PayRatesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalarySetupUiState())
    val uiState: StateFlow<SalarySetupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val latest = payRatesRepository.getAll().maxByOrNull { it.validFrom }
            _uiState.update {
                it.copy(
                    loading = false,
                    latest = latest,
                    form = latest?.let(SalaryForm::from) ?: SalaryForm()
                )
            }
        }
    }

    // "transform" recibe el formulario actual y devuelve el nuevo: una sola función vale
    // para cualquier campo.
    fun updateForm(transform: (SalaryForm) -> SalaryForm) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    fun onSaveClick() {
        val state = _uiState.value
        val latest = state.latest
        val rates = state.form.toRates(latest?.validFrom ?: FIRST_RATES_DATE)
        when {
            rates == null -> _uiState.update { it.copy(showErrors = true) }
            latest == null -> save(rates)
            // Sin cambios no hay nada que preguntar ni que guardar.
            rates == latest -> _uiState.update { it.copy(savedAndDone = true) }
            else -> _uiState.update {
                it.copy(
                    dialog = SalaryDialog.SAVE,
                    isCorrection = null,
                    changeMonth = YearMonth.now().coerceIn(changeMonths(latest, YearMonth.now()))
                )
            }
        }
    }

    fun setCorrection(value: Boolean) = _uiState.update { it.copy(isCorrection = value) }

    fun moveChangeMonth(delta: Long) = _uiState.update { state ->
        val month = state.changeMonth.plusMonths(delta)
        if (state.changeRange?.contains(month) == true) state.copy(changeMonth = month) else state
    }

    fun onDeleteClick() = _uiState.update { it.copy(dialog = SalaryDialog.DELETE) }

    fun dismissDialog() = _uiState.update { it.copy(dialog = null) }

    fun confirmSave() {
        val state = _uiState.value
        val latest = state.latest ?: return
        val isCorrection = state.isCorrection ?: return
        // Corregir reutiliza la misma fecha y sustituye la fila; un cambio crea otra nueva.
        val validFrom = if (isCorrection) latest.validFrom else state.changeMonth.atDay(1)
        state.form.toRates(validFrom)?.let(::save)
    }

    fun confirmDelete() {
        val latest = _uiState.value.latest ?: return
        finish { payRatesRepository.delete(latest) }
    }

    private fun save(rates: PayRates) = finish { payRatesRepository.save(rates) }

    private fun finish(action: suspend () -> Unit) {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true, dialog = null) }
        viewModelScope.launch {
            action()
            _uiState.update { it.copy(saving = false, savedAndDone = true) }
        }
    }

    companion object {
        fun factory(payRatesRepository: PayRatesRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { SalarySetupViewModel(payRatesRepository) }
            }
    }
}
