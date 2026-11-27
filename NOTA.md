# Nota de entrega · Andén

**Decisión:** el ViewModel guardaba en `detail` una *copia* del `Robot` y el Repository escribía en SQLite lo que llegaba de la API sin validarlo. Lo refactoricé así: el estado guarda la fuente (`all`, `lowOnly`, `selectedId`, `inspected`) y *deriva* la lista visible y la ficha (que se busca por id en todas las unidades). El Repository valida la ronda con `validateRound` (una función pura, a partir de un DTO nullable) antes de llamar a `replace()`, y además se ocupa del hilo IO.
**Síntoma:** al pasar de A a B, la ficha de G1-02 seguía mostrando Recepción 76 % aunque la lista decía Ascensor 22 %. Además, una ronda con batería 145 se guardaba igual.
**Prueba 1:** con la ronda A, abro G1-02, reinicio el simulador con `b` y toco Actualizar. Resultado: la ficha muestra Ascensor · 22 %. Activo el filtro: la ficha sigue abierta y la lista muestra solo G1-02.
**Prueba 2:** con el escenario `invalida`, toco Actualizar. Resultado: "Ronda rechazada: AMR-03 informa batería 145 %, fuera de 0..100", y la lista queda en la ronda anterior. Cierro la app, detengo el servidor y la vuelvo a abrir: sigue la última copia válida.
