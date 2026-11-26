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
import com.marce.recordatorios.data.remoto.ModoServidor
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
        onModoServidorChange = viewModel::onModoServidorChange,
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
    onModoServidorChange: (ModoServidor) -> Unit,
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
                        modoActual = uiState.modoServidor,
                        onAjustes = onAjustes,
                        onModoServidorChange = onModoServidorChange,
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
}

/** Avisos de red y sincronización. Se muestran SOBRE la lista, nunca en su lugar. */
@Composable
private fun BarraSincronizacion(uiState: ListaUiState) {
    val mensajes = buildList {
        if (!uiState.enLinea) add("Sin conexión · los cambios se guardan en el dispositivo")
        if (uiState.sincronizando) {
            add("Sincronizando con el servidor…")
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

/** Menú ⋮ con Ajustes y la simulación del servidor (para las pruebas). */
@Composable
private fun MenuOpciones(
    modoActual: ModoServidor,
    onAjustes: () -> Unit,
    onModoServidorChange: (ModoServidor) -> Unit,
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
            DropdownMenuItem(
                text = { Text("Ajustes") },
                onClick = {
                    expandido = false
                    onAjustes()
                },
            )
            HorizontalDivider()
            Text(
                text = "Simular servidor",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            ModoServidor.entries.forEach { modo ->
                DropdownMenuItem(
                    text = { Text((if (modo == modoActual) "✓ " else "") + modo.descripcion) },
                    onClick = {
                        expandido = false
                        onModoServidorChange(modo)
                    },
                )
            }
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
                mensajeSync = "✓ Datos sincronizados con el servidor",
            ),
            onCrearRecordatorio = {},
            onRecordatorioClick = {},
            onAjustes = {},
            onSincronizar = {},
            onReintentar = {},
            onModoServidorChange = {},
        )
    }
}