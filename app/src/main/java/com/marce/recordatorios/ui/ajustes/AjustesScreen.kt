package com.marce.recordatorios.ui.ajustes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.marce.recordatorios.data.preferencias.OrdenListado
import com.marce.recordatorios.data.preferencias.Preferencias
import com.marce.recordatorios.data.preferencias.Tema
import com.marce.recordatorios.ui.componentes.SelectorOpciones

@Composable
fun AjustesScreen(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AjustesViewModel = viewModel(factory = AjustesViewModel.Factory),
) {
    val preferencias by viewModel.preferencias.collectAsStateWithLifecycle()

    AjustesContenido(
        preferencias = preferencias,
        onTemaChange = viewModel::onTemaChange,
        onMostrarCompletadosChange = viewModel::onMostrarCompletadosChange,
        onOrdenChange = viewModel::onOrdenChange,
        onProbarValorInvalido = viewModel::onProbarValorInvalido,
        onVolver = onVolver,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesContenido(
    preferencias: Preferencias,
    onTemaChange: (Tema) -> Unit,
    onMostrarCompletadosChange: (Boolean) -> Unit,
    onOrdenChange: (OrdenListado) -> Unit,
    onProbarValorInvalido: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { TextButton(onClick = onVolver) { Text("←") } },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Preferencia 1: tema
            SelectorOpciones(
                titulo = "Tema",
                opciones = Tema.entries,
                seleccionada = preferencias.tema,
                textoOpcion = { it.etiqueta },
                onSeleccion = onTemaChange,
            )

            // Preferencia 2: mostrar completados
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Mostrar recordatorios completados",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = preferencias.mostrarCompletados,
                    onCheckedChange = onMostrarCompletadosChange,
                )
            }

            // Preferencia 3: orden del listado
            SelectorOpciones(
                titulo = "Ordenar listado por",
                opciones = OrdenListado.entries,
                seleccionada = preferencias.orden,
                textoOpcion = { it.etiqueta },
                onSeleccion = onOrdenChange,
            )

            HorizontalDivider()

            // Prueba pedida por la consigna: dato inválido
            Text("Prueba de dato inválido", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Guarda en DataStore un orden que no existe. La app debe ignorarlo y volver a \"Prioridad\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onProbarValorInvalido) {
                Text("Guardar un orden inválido")
            }

            HorizontalDivider()

            // Prueba pedida por la consigna 3: acceso a datos de otra cuenta
            PruebaSeguridadSeccion()

            Text(
                text = "Las preferencias se guardan con DataStore y se conservan al cerrar la app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}