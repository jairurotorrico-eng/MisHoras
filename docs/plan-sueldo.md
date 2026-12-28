# Plan: cálculo del sueldo (versión simple)

Rama de trabajo: `feature/sueldo-simple`, creada desde `main`.

## Cómo trabajamos cada paso

1. Claude escribe el código y sus tests.
2. Se compila y se pasan todos los tests.
3. Claude explica qué hace el código y por qué.
4. Jairo lo prueba en el móvil, si el paso cambia algo visible.
5. Con su visto bueno: un commit y push a la rama.

Cada commit debe compilar por sí solo. `main` no cambia hasta el paso 10.

## Decisiones cerradas

### Qué configura el usuario

| Dato | Por defecto |
|---|---|
| Nombre | - |
| Cómo cobra: por horas / sueldo fijo | Por horas |
| Precio por hora, bruto (solo por horas) | Vacío |
| Sueldo fijo al mes, bruto (solo sueldo fijo) | Vacío |
| Precio completo de la hora extra | Vacío |
| Plus de noche: no / por noche / por hora, e importe | No |
| Horas ordinarias a la semana | 40 h |
| Horas de un día normal | 8 h |
| Festivos trabajados se pagan como extra | Sí |

### Reglas de cálculo

- La semana va de lunes a domingo. Las horas se acumulan día a día: hasta el tope semanal son normales y el resto, extra.
- Cada hora se paga en el mes del día en que se trabaja, aunque la semana cruce de mes.
- Un día marcado "Se paga como extra" paga todas sus horas como extra, y esas horas no cuentan para el tope.
- "Se paga como extra" sustituye a "Día festivo" y "Día completo extra". Se activa solo en festivos si el ajuste está en sí. Se guarda en cada día: cambiar el ajuste no altera los días ya apuntados.
- El plus de noche se suma al turno de noche entero, aunque sea festivo o tenga horas extra. La noche cuenta en el día en que empieza.
- Libre, vacaciones y baja son 0 horas. Por horas no suman; con sueldo fijo se cobra igual.
- Con sueldo fijo se suma solo lo variable: extras y plus de noche.
- Solo se calcula el bruto.

### Tarifas con fecha

- Cada tarifa tiene un "vigente desde", siempre el día 1 de un mes. La primera vale también para todo lo anterior.
- Al editar, la app pregunta: ¿corrección o cambio desde un mes concreto?
- Cada día usa los precios vigentes en su fecha.
- En una semana que cruza un cambio, el tope semanal es el vigente el lunes.

### Precisión

- Horas en minutos (`Int`).
- Precios en diezmilésimas de euro (`Long`), para admitir 9,4375 €/h.
- Importes finales en céntimos (`Long`), redondeando una vez por concepto y mes.

### Fuera de esta versión

Neto, IRPF, Seguridad Social, otros importes fijos, plus de domingo, formación, elegir comunidad autónoma y leer nóminas.

## Pasos

### Paso 1 - Rama y plan
- Crear la rama y guardar este documento.
- Commit: `Add simple salary plan`

### Paso 2 - Modelo de datos del cálculo
- Paquete nuevo `domain/payroll`, en Kotlin puro: tarifa, día, tipo de día, forma de cobro, tipo de plus de noche y resultado.
- Conversión de texto a precio ("9,4375") y de céntimos a texto.
- La app sigue igual: aún no lo usa nadie.
- Tests: conversión de precios con coma, punto y 4 decimales.
- Commit: `Add payroll domain model`

### Paso 3 - `calcularNomina` por horas
- Reparto de horas normales y extra por semanas completas, incluidos los días del mes vecino.
- Días pagados como extra y plus de noche por noche o por hora.
- Tests:
  - Ejemplo acordado (10 €/h, extra 15 €/h): 4 días de 9 h del 28 al 31 de diciembre = 360 €; 9 h el sábado 2 de enero = 40 + 75 = 115 €.
  - 48 h en una semana = 8 h extra.
  - Un festivo no gasta horas del tope.
  - Festivo de noche: extra más plus.
  - Jornada de 37,5 h.
- Commit: `Add hourly payroll calculation with full weeks`

### Paso 4 - Sueldo fijo, tarifas con fecha y vista previa
- Modo sueldo fijo.
- Elegir la tarifa vigente de cada día.
- "Este día suma": la semana con el día menos la semana sin él.
- Tests:
  - Mes con vacaciones: igual con sueldo fijo, menos por horas.
  - Subida en enero: diciembre no cambia.
  - Vista previa de un día que convierte otro posterior en extra.
- Commit: `Add fixed salary, dated rates and day preview`

### Paso 5 - Guardar las tarifas
- Tabla `pay_rates`, su DAO y su repositorio. Base de datos v2 -> v3 con migración.
- Activar `exportSchema` para tener registro de cada versión.
- La tabla antigua se queda hasta el paso 9.
- Prueba: actualizar la app sin desinstalar y ver que los días siguen ahí.
- Commit: `Store dated pay rates in Room`

### Paso 6 - Pantalla "Tu sueldo"
- Sustituye a "Tarifas y sueldo" en Ajustes. Muestra solo los campos de la forma de cobro elegida.
- Validación y pregunta de corrección o cambio desde un mes.
- Aviso si la hora extra es más barata que la normal.
- Commit: `Add salary setup screen`

### Paso 7 - Home, Calendario e Historial con el cálculo nuevo
- Los tres usan `calcularNomina` y cargan las semanas completas.
- Home: "Bruto estimado", sin líquido. Si falta configurar, "Configura tu sueldo".
- Las horas esperadas salen del ajuste semanal, también con 37,5 h.
- El Historial sigue mostrando 6 meses, pero cada uno con su tarifa.
- Los meses sin ningún día apuntado no muestran sueldo: con sueldo fijo saldría entero aunque aún no se usara la app.
- Commit: `Use new payroll calculation in summary screens`

### Antes del paso 8 - Protección de datos
- Icono de otro color para "MisHoras Beta", para no confundirla con "MisHoras".
- Test automático de migraciones: una base antigua con datos se actualiza y se comprueba que no se pierde nada. Necesita emulador o móvil.
- Commits:
  - `Give the beta its own icon color`
  - `Add database migration tests`

### Paso 8 - Detalle del día
- Migración v3 -> v4 de `work_days`: tipo de día, minutos y "se paga como extra". Los días existentes se convierten.
- Selector: trabajado, libre, vacaciones, baja.
- Un solo interruptor "Se paga como extra".
- Vista previa nueva. Con sueldo fijo y sin extras: "Incluido en tu sueldo".
- Fuera la detección del 6º día (`ExtraDayRules` y sus tests).
- Calendario: distinguir vacaciones y baja sin recargarlo.
- Se puede dividir en dos commits:
  - `Migrate work days to day types and minutes`
  - `Redesign day detail around day types`

### Paso 9 - Limpieza
- Borrar el cálculo antiguo, `SalaryRatesEntity` y su tabla (v4 -> v5), con los importes personales que contienen.
- Dejar solo festivos nacionales y quitar los regionales ya guardados.
- Dejar de borrar los días de más de 6 meses.
- Commits:
  - `Remove legacy salary calculator and rates`
  - `Keep only national holidays and full history`

### Paso 10 - Bienvenida mínima y cierre
- Pedir nombre, forma de cobro, precios y turno. Saludo del Home con ese nombre.
- El diseño definitivo y la guía llegan con el punto 4 general.
- Aviso de que es una estimación, con sus límites: bajas y vacaciones por horas.
- Repaso completo en el móvil: instalación limpia y actualización.
- Commit: `Ask for name and salary on first launch`
- Unir a `main` con `git merge --no-ff feature/sueldo-simple` y etiqueta `v0.1-beta`.

## Estado

- [x] 1. Rama y plan
- [x] 2. Modelo
- [x] 3. Cálculo por horas
- [x] 4. Sueldo fijo, tarifas con fecha y vista previa
- [x] 5. Guardar tarifas
- [ ] 6. Pantalla "Tu sueldo"
- [ ] 7. Home, Calendario e Historial
- [ ] Antes del 8. Icono de la Beta y test de migraciones
- [ ] 8. Detalle del día
- [ ] 9. Limpieza
- [ ] 10. Bienvenida y cierre
