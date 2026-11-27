# Guion de pruebas y capturas

Antes de empezar: `python simulador.py a`, `adb reverse tcp:8765 tcp:8765`. Si la app ya estaba instalada con la versión vieja, no hace falta desinstalarla porque `onUpgrade` crea la tabla `inspected`.

| # | Pedido | Pasos | Resultado esperado (captura) |
|---|---|---|---|
| 1 | Filtro | Ronda A → Actualizar → activar «Solo batería baja» | Unidades (1): solo GO2-07 29 %. AMR-03 tiene 30 % y no aparece porque el filtro es < 30 |
| 2 | Filtro sin red | Ctrl+C en el simulador → desactivar el filtro | Vuelven las 3 unidades sin pedir nada a la red |
| 3 | Filtro + rotación | Activar el filtro → rotar el AVD | El switch sigue activado y el contador sigue en 1 |
| 4 | Seguimiento | Ronda A, abrir G1-02 → reiniciar con `b` → Actualizar | La ficha muestra G1-02 · Ascensor · Batería 22 % |
| 5 | Ficha que desaparece | Abrir AMR-03 o G1-02 → reiniciar con `vacia` → Actualizar | Se cierra la ficha y aparece Unidades (0) (la ronda vacía se acepta) |
| 6 | Filtrar no toca la ficha | Abrir G1-02 (76 %) → activar el filtro | La ficha sigue abierta aunque G1-02 no esté en la lista |
| 7 | Revisada | Abrir G1-02 → «Marcar como revisada» | Aparece "✓ Revisada" y un ✓ en la fila |
| 8 | Revisada persiste | Actualizar, cerrar la app (desde recientes) sin servidor y reabrir G1-02 | Sigue "✓ Revisada" |
| 9 | Inválida | Reiniciar con `invalida` → Actualizar | Aparece el mensaje "Ronda rechazada: AMR-03 … 145 %" y la lista anterior queda intacta |
| 10 | Inválida + reinicio | Después del paso 9, cerrar la app y reabrirla | Se ve la última ronda válida, no la inválida |
