package com.marce.recordatorios.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.marce.recordatorios.ui.theme.RecordatoriosTheme

@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AuthContenido(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onContrasenaChange = viewModel::onContrasenaChange,
        onConfirmacionChange = viewModel::onConfirmacionChange,
        onEnviar = viewModel::onEnviar,
        onCambiarModo = viewModel::onCambiarModo,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthContenido(
    uiState: AuthUiState,
    onEmailChange: (String) -> Unit,
    onContrasenaChange: (String) -> Unit,
    onConfirmacionChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onCambiarModo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val registrando = uiState.modo == ModoAuth.REGISTRARSE

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text(if (registrando) "Crear cuenta" else "Iniciar sesión") })
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Tus recordatorios se guardan en el dispositivo y se sincronizan con tu cuenta.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            CampoAuth(
                valor = uiState.email,
                onValorChange = onEmailChange,
                etiqueta = "Email",
                error = uiState.errorEmail,
                tipoTeclado = KeyboardType.Email,
                habilitado = !uiState.enviando,
            )
            CampoAuth(
                valor = uiState.contrasena,
                onValorChange = onContrasenaChange,
                etiqueta = "Contraseña",
                error = uiState.errorContrasena,
                tipoTeclado = KeyboardType.Password,
                esContrasena = true,
                habilitado = !uiState.enviando,
            )
            if (registrando) {
                CampoAuth(
                    valor = uiState.confirmacion,
                    onValorChange = onConfirmacionChange,
                    etiqueta = "Repetir contraseña",
                    error = uiState.errorConfirmacion,
                    tipoTeclado = KeyboardType.Password,
                    esContrasena = true,
                    habilitado = !uiState.enviando,
                )
            }

            // Error de autenticación
            uiState.errorGeneral?.let { mensaje ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Text(
                        text = "⚠ $mensaje",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(16.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            Button(
                onClick = onEnviar,
                enabled = uiState.puedeEnviar,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (uiState.enviando) {
                    // Autenticación en curso
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(if (registrando) "Creando cuenta…" else "Ingresando…")
                } else {
                    Text(if (registrando) "Crear cuenta" else "Ingresar")
                }
            }

            TextButton(
                onClick = onCambiarModo,
                enabled = !uiState.enviando,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(if (registrando) "¿Ya tenés cuenta? Iniciá sesión" else "¿No tenés cuenta? Registrate")
            }
        }
    }
}

@Composable
private fun CampoAuth(
    valor: String,
    onValorChange: (String) -> Unit,
    etiqueta: String,
    error: String?,
    tipoTeclado: KeyboardType,
    modifier: Modifier = Modifier,
    esContrasena: Boolean = false,
    habilitado: Boolean = true,
) {
    // El error solo se muestra cuando ya se escribió algo
    val mensajeError = error.takeIf { valor.isNotEmpty() }
    OutlinedTextField(
        value = valor,
        onValueChange = onValorChange,
        label = { Text(etiqueta) },
        singleLine = true,
        enabled = habilitado,
        isError = mensajeError != null,
        supportingText = if (mensajeError != null) {
            { Text("⚠ $mensajeError") }
        } else {
            null
        },
        visualTransformation = if (esContrasena) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = tipoTeclado),
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (mensajeError != null) error(mensajeError) },
    )
}

@Preview(showBackground = true)
@Composable
fun AuthContenidoPreview() {
    RecordatoriosTheme {
        AuthContenido(
            uiState = AuthUiState(email = "marce@ejemplo.com", errorGeneral = "Email o contraseña incorrectos."),
            onEmailChange = {},
            onContrasenaChange = {},
            onConfirmacionChange = {},
            onEnviar = {},
            onCambiarModo = {},
        )
    }
}
