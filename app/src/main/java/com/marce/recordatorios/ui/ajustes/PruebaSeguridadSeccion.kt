package com.marce.recordatorios.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.marce.recordatorios.data.ContenedorApp
import com.marce.recordatorios.data.PruebaSeguridad
import com.marce.recordatorios.data.auth.EstadoSesion
import com.marce.recordatorios.data.auth.GestorSesion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PruebaSeguridadUiState(
    val uidObjetivo: String = "",
    val probando: Boolean = false,
    val resultado: String? = null,
)

class PruebaSeguridadViewModel(
    private val prueba: PruebaSeguridad,
    gestorSesion: GestorSesion,
) : ViewModel() {

    val uidPropio: StateFlow<String?> = gestorSesion.estado
        .map { (it as? EstadoSesion.Activa)?.uid }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _uiState = MutableStateFlow(PruebaSeguridadUiState())
    val uiState: StateFlow<PruebaSeguridadUiState> = _uiState.asStateFlow()

    fun onUidObjetivoChange(valor: String) = _uiState.update { it.copy(uidObjetivo = valor, resultado = null) }

    fun onProbar() {
        val objetivo = _uiState.value.uidObjetivo
        _uiState.update { it.copy(probando = true, resultado = null) }
        viewModelScope.launch {
            val resultado = prueba.intentarLeerDatosDe(objetivo)
            _uiState.update { it.copy(probando = false, resultado = resultado) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { PruebaSeguridadViewModel(ContenedorApp.pruebaSeguridad, ContenedorApp.gestorSesion) }
        }
    }
}

/** Sección de Ajustes para la prueba de acceso entre cuentas. */
@Composable
fun PruebaSeguridadSeccion(
    modifier: Modifier = Modifier,
    viewModel: PruebaSeguridadViewModel = viewModel(factory = PruebaSeguridadViewModel.Factory),
) {
    val uidPropio by viewModel.uidPropio.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Prueba de seguridad entre cuentas", style = MaterialTheme.typography.titleSmall)
        Text(
            text = "Intenta leer en la nube los recordatorios de otro uid, sin pasar por la interfaz. " +
                "Las reglas de Firestore deben rechazarlo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(
                text = "Tu uid: ${uidPropio ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedTextField(
            value = uiState.uidObjetivo,
            onValueChange = viewModel::onUidObjetivoChange,
            label = { Text("uid de otra cuenta") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = viewModel::onProbar,
            enabled = !uiState.probando && uiState.uidObjetivo.isNotBlank(),
        ) {
            Text(if (uiState.probando) "Probando…" else "Intentar leer sus recordatorios")
        }
        uiState.resultado?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
