package ar.edu.anden

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Vista sin lógica: dibuja el estado y avisa eventos al ViewModel. */
@Composable
fun Board(
    state: PanelState,
    refresh: () -> Unit,
    inspect: (Robot) -> Unit,
    setLowOnly: (Boolean) -> Unit,
    markInspected: () -> Unit,
    closeDetail: () -> Unit
) {
    MaterialTheme {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Button(onClick = refresh, enabled = !state.busy) { Text("Actualizar flota") }
                Text(if (state.busy) "Leyendo…" else state.status)
            }
            state.detail?.let { robot ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Ficha · ${robot.id}", style = MaterialTheme.typography.titleLarge)
                            Text("${robot.sector} · Batería ${robot.battery}%")
                            if (state.detailInspected) {
                                Text("✓ Revisada", style = MaterialTheme.typography.titleMedium)
                            } else {
                                Button(onClick = markInspected) { Text("Marcar como revisada") }
                            }
                            TextButton(onClick = closeDetail) { Text("Cerrar ficha") }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Solo batería baja (< $LOW_BATTERY %)", Modifier.weight(1f))
                    Switch(checked = state.lowOnly, onCheckedChange = setLowOnly)
                }
            }
            item { Text("Unidades (${state.rows.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.rows, key = { it.id }) { robot ->
                OutlinedButton(onClick = { inspect(robot) }, modifier = Modifier.fillMaxWidth()) {
                    val mark = if (robot.id in state.inspected) " · ✓" else ""
                    Text("${robot.id} · ${robot.sector} · ${robot.battery}%$mark")
                }
            }
        }
    }
}
