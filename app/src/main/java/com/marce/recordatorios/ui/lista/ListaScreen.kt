package com.marce.recordatorios.ui.lista

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.marce.recordatorios.data.DatosSimulados
import com.marce.recordatorios.ui.componentes.MensajeEstado
import com.marce.recordatorios.ui.componentes.TarjetaRecordatorio
import com.marce.recordatorios.ui.theme.RecordatoriosTheme

@Composable
fun ListaScreen(
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (String) -> Unit,
    onAjustes: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListaViewModel = viewModel(factory = ListaViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ListaContenido(
        uiState = uiState,
        onCrearRecordatorio = onCrearRecordatorio,
        onRecordatorioClick = onRecordatorioClick,
        onAjustes = onAjustes,
        onSincronizar = viewModel::onSincronizar,
        onReintentar = viewModel::onReintentar,
        onCerrarSesion = viewModel::onCerrarSesion,
        onConfirmarCierreSesion = viewModel::onConfirmarCierreSesion,
        onCancelarCierreSesion = viewModel::onCancelarCierreSesion,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaContenido(
    uiState: ListaUiState,
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (String) -> Unit,
    onAjustes: () -> Unit,
    onSincronizar: () -> Unit,
    onReintentar: () -> Unit,
    onCerrarSesion: () -> Unit,
    onConfirmarCierreSesion: () -> Unit,
    onCancelarCierreSesion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Recordatorios") },
                actions = {
                    TextButton(onClick = onSincronizar, enabled = !uiState.sincronizando) {
                        Text("Sincronizar")
                    }
                    MenuOpciones(
                        emailUsuario = uiState.emailUsuario,
                        onAjustes = onAjustes,
                        onCerrarSesion = onCerrarSesion,
                    )
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCrearRecordatorio) {
                Text("+ Nuevo")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            BarraSincronizacion(uiState)

            Box(modifier = Modifier.weight(1f)) {
                when (val contenido = uiState.contenido) {
                    ContenidoLista.Cargando -> MensajeEstado(
                        mensaje = "Cargando recordatorios…",
                        cargando = true,
                    )

                    ContenidoLista.Vacio -> MensajeEstado(
                        mensaje = "Todavía no tenés recordatorios.",
                        textoAccion = "Crear recordatorio",
                        onAccion = onCrearRecordatorio,
                    )

                    is ContenidoLista.Error -> MensajeEstado(
                        mensaje = contenido.mensaje,
                        textoAccion = "Reintentar",
                        onAccion = onReintentar,
                    )

                    is ContenidoLista.ConDatos -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(contenido.recordatorios, key = { it.id }) { recordatorio ->
                            TarjetaRecordatorio(
                                recordatorio = recordatorio,
                                onClick = { onRecordatorioClick(recordatorio.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.confirmarCierreSesion) {
        AlertDialog(
            onDismissRequest = onCancelarCierreSesion,
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    "Hay ${uiState.cambiosPendientes} cambio(s) que todavía no se sincronizaron con la nube. " +
                        "Si cerrás sesión ahora, se van a perder."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmarCierreSesion) { Text("Cerrar sesión igual") }
            },
            dismissButton = {
                TextButton(onClick = onCancelarCierreSesion) { Text("Cancelar") }
            },
        )
    }
}

/** Avisos de red y sincronización. Se muestran SOBRE la lista, nunca en su lugar. */
@Composable
private fun BarraSincronizacion(uiState: ListaUiState) {
    val mensajes = buildList {
        if (!uiState.enLinea) add("Sin conexión · los cambios se guardan en el dispositivo")
        if (uiState.sincronizando) {
            add("Sincronizando con la nube…")
        } else if (uiState.enLinea) {
            uiState.mensajeSync?.let { add(it) }   // sin red, el último resultado ya no es actual
        }
        if (uiState.cambiosPendientes > 0) {
            add("${uiState.cambiosPendientes} cambio(s) pendiente(s) de sincronizar")
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (uiState.sincronizando) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (mensajes.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    mensajes.forEach { mensaje ->
                        Text(
                            text = mensaje,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

/** Menú ⋮ con la cuenta, Ajustes y Cerrar sesión. */
@Composable
private fun MenuOpciones(
    emailUsuario: String?,
    onAjustes: () -> Unit,
    onCerrarSesion: () -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { expandido = true }) {
            Text("⋮")
        }
        DropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false },
        ) {
            if (emailUsuario != null) {
                Text(
                    text = emailUsuario,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text("Ajustes") },
                onClick = {
                    expandido = false
                    onAjustes()
                },
            )
            DropdownMenuItem(
                text = { Text("Cerrar sesión") },
                onClick = {
                    expandido = false
                    onCerrarSesion()
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ListaContenidoPreview() {
    RecordatoriosTheme {
        ListaContenido(
            uiState = ListaUiState(
                contenido = ContenidoLista.ConDatos(DatosSimulados.recordatorios),
                cambiosPendientes = 1,
                mensajeSync = "✓ Datos sincronizados con la nube",
                emailUsuario = "marce@ejemplo.com",
            ),
            onCrearRecordatorio = {},
            onRecordatorioClick = {},
            onAjustes = {},
            onSincronizar = {},
            onReintentar = {},
            onCerrarSesion = {},
            onConfirmarCierreSesion = {},
            onCancelarCierreSesion = {},
        )
    }
}
