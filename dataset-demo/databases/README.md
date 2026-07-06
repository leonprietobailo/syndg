# Demo Databases

Este catalogo define las bases H2 disponibles para la demo readonly. La columna `archivo`
apunta a la ruta base H2 sin el sufijo `.mv.db`.

| id | nombre           | archivo | descripcion | predeterminada |
|---|------------------|---|---|---|
| sample-previous | Demo [previous]  | dataset.sample.previous | Escenario predefinido antes del proceso de reparacion. | true |
| sample-post | Demo [sanitized] | dataset.sample.post | Escenario predefinido despues del proceso de reparacion. | false |
| pseudo-previous | Pseudo [previous] | dataset.pseudo.previous | Dataset generado desde el modelo pseudoaleatorio completamente randomizado, antes del proceso de reparacion. | false |
| pseudo-post | Pseudo [sanitized] | dataset.pseudo.post | Dataset generado desde el modelo pseudoaleatorio completamente randomizado, despues del proceso de reparacion. | false |
