package ar.edu.anden

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val LOW_BATTERY = 30

/**
 * Estado de la pantalla. Guarda la fuente (todas las unidades, filtro, id seleccionado)
 * y DERIVA lo que se muestra. Así la ficha nunca queda con una copia vieja del robot
 * y filtrar no afecta a la ficha.
 */
data class PanelState(
    val all: List<Robot> = emptyList(),
    val lowOnly: Boolean = false,
    val selectedId: String? = null,
    val inspected: Set<String> = emptySet(),
    val busy: Boolean = false,
    val status: String = ""
) {
    /** Lista visible: el filtro es local, funciona sin red. */
    val rows: List<Robot> get() = if (lowOnly) all.filter { it.battery < LOW_BATTERY } else all

    /** La ficha se busca en TODAS las unidades (no en las filtradas), por id. */
    val detail: Robot? get() = selectedId?.let { id -> all.find { it.id == id } }

    val detailInspected: Boolean get() = selectedId != null && selectedId in inspected
}

class PanelModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = FleetRepository(app)
    private val current = MutableStateFlow(
        PanelState(
            lowOnly = saved[KEY_LOW_ONLY] ?: false,
            selectedId = saved[KEY_SELECTED]
        )
    )
    val state = current.asStateFlow()

    init { load(false) }

    fun inspect(robot: Robot) = select(robot.id)

    fun closeDetail() = select(null)

    fun setLowOnly(enabled: Boolean) {
        saved[KEY_LOW_ONLY] = enabled
        current.update { it.copy(lowOnly = enabled) }
    }

    fun markInspected() {
        val id = current.value.selectedId ?: return
        viewModelScope.launch {
            try {
                repo.markInspected(id)
                current.update { it.copy(inspected = it.inspected + id) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                current.update { it.copy(status = "No se pudo guardar la inspección. Reintentá.") }
            }
        }
    }

    fun load(remote: Boolean) {
        if (current.value.busy) return
        current.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val rows = if (remote) repo.refresh() else repo.local()
                val inspected = repo.inspected()
                // Si la unidad seleccionada ya no está en la ronda, se cierra su ficha.
                val keep = current.value.selectedId?.takeIf { id -> rows.any { it.id == id } }
                saved[KEY_SELECTED] = keep
                current.update {
                    it.copy(
                        all = rows,
                        inspected = inspected,
                        selectedId = keep,
                        status = if (remote) "Actualización recibida" else "Copia local"
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (invalid: InvalidRoundException) {
                current.update {
                    it.copy(status = "Ronda rechazada: ${invalid.message}. Se conserva la última copia válida.")
                }
            } catch (error: Exception) {
                current.update {
                    it.copy(status = "Sin conexión o lectura fallida. Se muestra la última copia válida.")
                }
            } finally {
                current.update { it.copy(busy = false) }
            }
        }
    }

    private fun select(id: String?) {
        saved[KEY_SELECTED] = id
        current.update { it.copy(selectedId = id) }
    }

    override fun onCleared() { repo.close() }

    private companion object {
        const val KEY_LOW_ONLY = "lowOnly"
        const val KEY_SELECTED = "selectedId"
    }
}
