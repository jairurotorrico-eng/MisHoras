package com.jairo.calendariotrabajo.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jairo.calendariotrabajo.data.db.entity.NightPlusMode
import com.jairo.calendariotrabajo.data.db.entity.PayMode
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SalarySetupScreen(
    viewModel: SalarySetupViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedAndDone) {
        if (state.savedAndDone) onBack()
    }

    SalarySetupContent(
        state = state,
        onBack = onBack,
        onFormChange = viewModel::updateForm,
        onSave = viewModel::onSaveClick,
        onDelete = viewModel::onDeleteClick,
        modifier = modifier
    )

    when (state.dialog) {
        SalaryDialog.SAVE -> SaveDialog(
            state = state,
            onCorrectionChange = { viewModel.setCorrection(it) },
            onMoveMonth = { viewModel.moveChangeMonth(it) },
            onConfirm = viewModel::confirmSave,
            onDismiss = { viewModel.dismissDialog() }
        )
        SalaryDialog.DELETE -> DeleteDialog(
            month = state.latestMonth,
            onConfirm = viewModel::confirmDelete,
            onDismiss = { viewModel.dismissDialog() }
        )
        null -> Unit
    }
}

@Composable
private fun SalarySetupContent(
    state: SalarySetupUiState,
    onBack: () -> Unit,
    onFormChange: ((SalaryForm) -> SalaryForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = state.form

    // Función local: evita repetir valor, error y actualización en cada campo.
    @Composable
    fun Field(field: SalaryField, label: String, value: String, suffix: String, help: String? = null) {
        val error = state.errors[field]
        OutlinedTextField(
            value = value,
            onValueChange = { text -> onFormChange { it.with(field, text) } },
            label = { Text(label) },
            suffix = { Text(suffix) },
            isError = error != null,
            supportingText = (error ?: help)?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            // El teclado no tapa el campo que se está escribiendo.
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Header(latestMonth = state.latestMonth, onBack = onBack)

        // Hasta leer la base de datos no se pinta el formulario, para que no parpadee vacío.
        if (state.loading) return@Column

        SectionTitle("¿Cómo cobras?")
        Selector(
            options = listOf(PayMode.POR_HORAS to "Por horas", PayMode.SUELDO_FIJO to "Sueldo fijo"),
            selected = form.payMode,
            onSelect = { mode -> onFormChange { it.copy(payMode = mode) } }
        )
        when (form.payMode) {
            PayMode.POR_HORAS -> Field(
                SalaryField.HOUR_PRICE, "Precio por hora", form.hourPrice, "€/h",
                help = "En bruto, como sale en tu nómina"
            )
            PayMode.SUELDO_FIJO -> Field(
                SalaryField.MONTHLY_SALARY, "Sueldo al mes", form.monthlySalary, "€",
                help = "En bruto, sin horas extra ni plus de noche"
            )
        }

        SectionTitle("Horas extra")
        Field(
            SalaryField.EXTRA_PRICE, "Precio de la hora extra", form.extraPrice, "€/h",
            help = "El precio completo de esa hora"
        )
        if (form.extraCheaperThanNormal) {
            Text(
                text = "Es más barata que tu hora normal. Comprueba que sea el precio completo.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        HolidaySwitch(
            checked = form.holidaysPaidAsExtra,
            onChange = { value -> onFormChange { it.copy(holidaysPaidAsExtra = value) } }
        )

        SectionTitle("Plus de noche")
        Selector(
            options = listOf(
                NightPlusMode.NINGUNO to "No tengo",
                NightPlusMode.POR_NOCHE to "Por noche",
                NightPlusMode.POR_HORA to "Por hora"
            ),
            selected = form.nightMode,
            onSelect = { mode -> onFormChange { it.copy(nightMode = mode) } }
        )
        when (form.nightMode) {
            NightPlusMode.NINGUNO -> Unit
            NightPlusMode.POR_NOCHE ->
                Field(SalaryField.NIGHT_AMOUNT, "Plus por noche trabajada", form.nightAmount, "€")
            NightPlusMode.POR_HORA ->
                Field(SalaryField.NIGHT_AMOUNT, "Plus por hora de noche", form.nightAmount, "€/h")
        }

        SectionTitle("Tu jornada")
        Field(
            SalaryField.WEEKLY_HOURS, "Horas a la semana", form.weeklyHours, "h",
            help = "Las que pasen de aquí cuentan como extra"
        )
        Field(SalaryField.DAILY_HOURS, "Horas de un día normal", form.dailyHours, "h")

        if (state.errors.isNotEmpty()) {
            Text(
                text = "Revisa los campos marcados en rojo.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        Button(
            onClick = onSave,
            enabled = !state.saving,
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(text = "Guardar", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        if (state.latestMonth != null) {
            TextButton(
                onClick = onDelete,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Eliminar este cambio de sueldo", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun Header(latestMonth: YearMonth?, onBack: () -> Unit) {
    Column {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Volver"
            )
        }
        Text(
            text = "Tu sueldo",
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = latestMonth?.let { "Se aplica desde ${monthText(it)}." }
                ?: "Con estos datos la app estima lo que cobras cada mes, en bruto.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp)
    )
}

// <T>: sirve para cualquier tipo de opción (forma de cobro, plus de noche...).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Selector(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (option, label) ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {},
                label = { Text(label, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun HolidaySwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Toda la fila responde al toque, no solo el interruptor.
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Los festivos trabajados se pagan como extra",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SaveDialog(
    state: SalarySetupUiState,
    onCorrectionChange: (Boolean) -> Unit,
    onMoveMonth: (Long) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Por qué lo cambias?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DialogOption(
                    title = "Es una corrección",
                    description = state.latestMonth
                        ?.let { "Se recalcula todo desde ${monthText(it)}." }
                        ?: "Se recalculan también los meses anteriores.",
                    selected = state.isCorrection == true,
                    onClick = { onCorrectionChange(true) }
                )
                DialogOption(
                    title = "Ha cambiado mi sueldo",
                    description = "Los meses anteriores se quedan como están.",
                    selected = state.isCorrection == false,
                    onClick = { onCorrectionChange(false) }
                )
                if (state.isCorrection == false) {
                    MonthStepper(state.changeMonth, state.changeRange, onMoveMonth)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = state.isCorrection != null) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(description, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MonthStepper(
    month: YearMonth,
    range: ClosedRange<YearMonth>?,
    onMove: (Long) -> Unit
) {
    Text("Desde el 1 de:", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMove(-1) }, enabled = range != null && month > range.start) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Mes anterior")
        }
        Text(
            text = monthText(month),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { onMove(1) }, enabled = range != null && month < range.endInclusive) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Mes siguiente")
        }
    }
}

@Composable
private fun DeleteDialog(month: YearMonth?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Eliminar este cambio?") },
        text = {
            Text(
                "Desde ${month?.let(::monthText).orEmpty()} se volverá a usar tu sueldo anterior. " +
                    "Los días apuntados no se borran."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Eliminar", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private val monthFormatter =
    DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("es-ES"))

private fun monthText(month: YearMonth): String = month.format(monthFormatter)
