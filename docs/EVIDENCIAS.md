# Actividad 4 — Evidencias

**Materia:** Programación Mobile · **Actividad:** 4
**Estudiante:** Marcelo Javier Rodríguez Acosta
**Repositorio:** https://github.com/rodriguezacostamj-lab/Recordatorios-ProgramacionMobile

## 1. Versión entregada

| Dato | Valor |
|---|---|
| Paquete (release) | `com.marce.recordatorios` |
| Paquete (desarrollo) | `com.marce.recordatorios.debug` — se instala junto a la release, con el nombre "Recordatorios (debug)" |
| versionCode | `4` |
| versionName | `1.0.0-rc1` (versión candidata para testers) |
| SDK | compileSdk 37 · targetSdk 37 · minSdk 26 |
| Variante de los artefactos | `release` (build type release, firmado con la clave `recordatorios`) |
| Fecha de generación | 27/11/2026 |
| Artefactos | `app-release.apk` (firmado) y `app-release.aab` |
| Commit de los artefactos | `5fb046b` en `master`. Los commits posteriores solo agregan esta documentación y las capturas, no modifican código |
| Dispositivo de prueba | Emulador *Medium Phone API 37.0* (Android 17, arm64-v8a) |

## 2. Arquitectura y flujo

```
            ┌─────────────────────────── Dispositivo ───────────────────────────┐
            │                                                                    │
  Usuario ─►│  Pantallas Compose ──eventos──► ViewModel ──► RecordatorioRepository│
            │        ▲                          │                 │ (puerto)      │
            │        └──── StateFlow ◄──────────┘                 ▼               │
            │                                     RecordatorioRepositoryLocalFirst│
            │                                        │ 1) escribe PENDIENTE       │
            │                                        ▼                            │
            │                                     Room (fuente local de verdad)   │
            │                                        ▲ 3) marca SINCRONIZADO      │
            │                                        │                            │
            │  GestorSesion ◄── AutenticacionRepository   Sincronizador           │
            │  (borra Room si cambia la cuenta)    │        │ 2) sube pendientes  │
            └──────────────────────────────────────┼────────┼─────────────────────┘
                                                   ▼        ▼
                                     Firebase Authentication   Cloud Firestore
                                     (cuentas, contraseñas,    users/{uid}/reminders/{id}
                                      tokens)                  + reglas de seguridad
```

**Autenticación**
1. Sin sesión, la raíz de la app muestra la pantalla de inicio de sesión o registro.
2. Firebase Authentication valida las credenciales. La app no almacena contraseñas: Firebase las guarda con hash y administra los tokens.
3. Al detectar una sesión activa, `GestorSesion` compara el uid con el dueño de los datos locales. Si es otra cuenta, borra Room antes de mostrar el listado.
4. Al reabrir la app, la sesión se mantiene. Además se verifica con el servidor (`reload`). Si la cuenta fue eliminada o deshabilitada, la sesión se cierra.
5. Al cerrar sesión, se borran los datos locales. Si hay cambios sin sincronizar, la app pide confirmación porque se perderían.

**Sincronización (local-first)**
- Toda operación (crear, completar, eliminar) se escribe primero en Room con estado `PENDIENTE` y se ve al instante, con o sin red.
- El `Sincronizador` sincroniza al iniciar sesión, al recuperar la red, cuando aparecen pendientes o al tocar "Sincronizar". Si llegan varios pedidos a la vez, se agrupan en uno.
- La subida usa `set()` sobre el mismo UUID que en Room, por lo que es idempotente: reenviar no duplica.
- La descarga no pisa cambios locales que todavía no se enviaron.
- Antes de cada escritura se verifica que la sesión siga siendo la misma.

## 3. Estructura en Firestore y reglas

```
users/{uid}/reminders/{reminderId}
  titulo, descripcion, categoria, prioridad, completado,
  fechaCompletado, fechaLimite, actualizadoEn
```

El `reminderId` es el mismo UUID que la clave primaria en Room. Las reglas están versionadas en `firestore.rules`:

```
match /users/{uid}/reminders/{reminderId} {
  allow read, write: if request.auth != null && request.auth.uid == uid;
}
match /{document=**} { allow read, write: if false; }
```

La autorización la aplica el servidor: aunque alguien modifique la app, no puede leer ni escribir datos de otro uid.

## 4. Escenarios de sincronización

| # | Escenario | Room (dispositivo) | Firestore (nube) | Lo que ve la persona usuaria | Evidencia |
|---|---|---|---|---|---|
| B1 | Creación con conexión | Se inserta con un UUID nuevo y estado `PENDIENTE`; al confirmarse pasa a `SINCRONIZADO` | Se crea `users/{uid}/reminders/{id}` con el mismo UUID | La tarjeta aparece al instante con "⏳ Pendiente" y en segundos pasa a "✓ Sincronizado" | [app](evidencias/B1_creacion_app.png) · [Firestore](evidencias/B1_creacion_firestore.png) |
| B2 | Modificación de un registro existente (marcar como completado) | Se actualiza `completado` y queda `PENDIENTE`, luego `SINCRONIZADO` | El mismo documento pasa a `completado: true` (no se crea otro) | El título se tacha y la etiqueta cambia a "Completado" | [captura](evidencias/B3_sin_conexion_pendiente.png) ("Comprar Pan") |
| B3 | Operación sin conexión (modo avión) | Se guarda con estado `PENDIENTE`; el contador de pendientes sube a 1 | No recibe nada | Ve el recordatorio al instante, el aviso "Sin conexión" y "1 cambio pendiente" | [captura](evidencias/B3_sin_conexion_pendiente.png) |
| B4 | Recuperación de la red | El `Sincronizador` detecta la red, envía el pendiente y lo marca `SINCRONIZADO` | Aparece el documento nuevo | Sin tocar nada, la tarjeta pasa a "✓ Sincronizado" y el aviso a "Datos sincronizados" | [app](evidencias/B4_reconexion_sincronizado.png) |
| B5 | Reintento sin duplicación (creado sin red y "Sincronizar" varias veces) | Un solo registro; los pedidos simultáneos se agrupan y el `Mutex` impide dos sincronizaciones a la vez | Un único documento por recordatorio, porque `set()` sobre el mismo id reemplaza | Ve el recordatorio una sola vez | [Firestore](evidencias/B4_B5_firestore_sin_duplicados.png) |
| B6 | Recuperación de información en otro dispositivo (al cerrar sesión se borra Room, igual que un dispositivo nuevo) | Vacío al iniciar sesión; se completa con la descarga | Sin cambios: es la fuente de la recuperación | Los 4 recordatorios reaparecen tras unos segundos | [captura](evidencias/B6_recuperacion_desde_la_nube.png) |

## 5. Autenticación y seguridad

| # | Prueba | Resultado | Evidencia |
|---|---|---|---|
| A1 | Registro de cuenta nueva | Se crea la cuenta e ingresa al listado vacío | — |
| A2 | Reabrir la app con sesión activa | Ingresa directo al listado, sin pedir credenciales | — |
| A3 | Cerrar sesión | Vuelve a la pantalla de inicio y se borran los datos locales | — |
| A4 | Contraseña incorrecta | Mensaje "Email o contraseña incorrectos." La contraseña se borra del campo | [captura](evidencias/A4_error_autenticacion.png) |
| A5 | Inicio de sesión | Ingresa y descarga sus datos | — |
| C2 | Segunda cuenta en el mismo dispositivo | `usuariob` ve el listado vacío: no accede a los datos locales de `usuarioa` | [captura](evidencias/C2_usuariob_sin_datos_de_usuarioa.png) |
| C3 | `usuariob` intenta leer en Firestore los recordatorios del uid de `usuarioa`, sin pasar por la interfaz | El servicio responde **PERMISSION_DENIED** y la app lo informa | [captura](evidencias/C3_acceso_denegado_entre_cuentas.png) |

## 6. Validación de la release

| Paso | Resultado |
|---|---|
| Generación con `./gradlew assembleRelease bundleRelease` | APK y AAB generados |
| Firma | APK firmado con la clave `recordatorios` (keystore fuera del repositorio) |
| Instalación del APK en el emulador | Instalado como `com.marce.recordatorios`, junto a la variante debug |
| Prueba funcional del APK | Inicio de sesión, descarga desde Firestore y sincronización correctas ([captura](evidencias/R1_release_firmada_funcionando.png)) |
| Pruebas finales sobre el artefacto instalado | Inicio de sesión con `usuarioa`, recuperación de sus 4 recordatorios desde la nube, sincronización ("Datos sincronizados con la nube") y estados correctos en cada tarjeta |

**Problemas detectados durante la validación y su corrección:**

1. **APK sin firmar** (`app-release-unsigned.apk`). La copia local del código no tenía la configuración de firma. Se actualizó el repositorio y se regeneró: `app-release.apk` firmado.
2. **`INSTALL_FAILED_UPDATE_INCOMPATIBLE`.** En el emulador había una versión anterior con el mismo paquete, firmada con la clave de debug. Android no permite reemplazar una app firmada con otra clave: es la protección que da la firma. Se desinstaló la versión anterior y se instaló la release.
3. **La release se cerraba al iniciar** (`IllegalAccessError: Class kotlin.sequences.d extended by class qp1 is inaccessible`). La optimización parcial de R8 de la plantilla (`packageScope`) renombraba clases de `kotlin.*` que otras clases sin optimizar necesitaban. Solo ocurría en release, no en debug. Se desactivó la optimización para esta versión candidata (commit `5fb046b`), se regeneraron los artefactos y se volvió a probar el APK con resultado correcto.

## 7. Configuración y protección de credenciales

- **Firma:** las credenciales se leen de `keystore.properties`, que está en `.gitignore` igual que los archivos `.jks`. El repositorio incluye `keystore.properties.example` como modelo, sin valores reales.
- **Firebase:** `app/google-services.json` contiene la configuración pública del proyecto (no es una credencial secreta). La protección de los datos la dan las reglas de Firestore y la autenticación.
- **Datos locales:** `android:allowBackup="false"`, para que la base local y las preferencias no se copien en respaldos del dispositivo.
- **Ambientes:** el build type `debug` usa el sufijo `.debug` y otro nombre visible, así la versión de desarrollo no se confunde con la release.

### Generar la release

1. Copiar `keystore.properties.example` como `keystore.properties` y completar la ruta del `.jks` y las contraseñas.
2. Ejecutar `./gradlew assembleRelease bundleRelease`.
3. Los artefactos quedan en:
   - `app/build/outputs/apk/release/app-release.apk`
   - `app/build/outputs/bundle/release/app-release.aab`

## 8. Limitaciones y mejoras pendientes

- Reactivar la optimización de R8 sobre toda la app, con reglas de conservación verificadas, para reducir el tamaño del APK.
- Sincronización en segundo plano con WorkManager, para enviar pendientes aunque la app esté cerrada.
- Resolución de conflictos entre dispositivos por fecha de actualización o por campo.
- Inicio de sesión con Google como alternativa a email y contraseña.
