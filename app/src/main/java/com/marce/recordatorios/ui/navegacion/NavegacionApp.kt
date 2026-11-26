package com.marce.recordatorios.ui.navegacion

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.marce.recordatorios.ui.ajustes.AjustesScreen
import com.marce.recordatorios.ui.detalle.DetalleScreen
import com.marce.recordatorios.ui.formulario.FormularioScreen
import com.marce.recordatorios.ui.lista.ListaScreen

object Rutas {
    const val LISTA = "lista"
    const val CREAR = "crear"
    const val AJUSTES = "ajustes"
    const val ARG_ID = "id"
    const val DETALLE = "detalle/{$ARG_ID}"

    fun detalle(id: String) = "detalle/$id"
}

@Composable
fun NavegacionApp(
    navController: NavHostController = rememberNavController(),
) {
    val volverAlListado: () -> Unit = {
        navController.popBackStack(Rutas.LISTA, inclusive = false)
    }

    NavHost(
        navController = navController,
        startDestination = Rutas.LISTA,
    ) {
        composable(Rutas.LISTA) {
            ListaScreen(
                onCrearRecordatorio = {
                    navController.navigate(Rutas.CREAR) { launchSingleTop = true }
                },
                onRecordatorioClick = { id ->
                    navController.navigate(Rutas.detalle(id)) { launchSingleTop = true }
                },
                onAjustes = {
                    navController.navigate(Rutas.AJUSTES) { launchSingleTop = true }
                },
            )
        }

        composable(Rutas.CREAR) {
            FormularioScreen(
                onGuardar = volverAlListado,
                onCancelar = volverAlListado,
            )
        }

        composable(
            route = Rutas.DETALLE,
            arguments = listOf(navArgument(Rutas.ARG_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString(Rutas.ARG_ID) ?: return@composable
            DetalleScreen(id = id, onVolver = volverAlListado)
        }

        composable(Rutas.AJUSTES) {
            AjustesScreen(onVolver = volverAlListado)
        }
    }
}