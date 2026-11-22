# Mis Pagos 1.8.2

App Android nativa de uso personal y familiar, construida a partir de `../cuentas-claras-requerimientos.md`:

- **1.0:** suscripciones, compras a meses, avisos antes de cada cobro, calendario, resumen, modo oscuro y respaldo.
- **1.1:** gastos del día, detección de gastos leyendo los avisos de las apps de banco que elijas (siempre con tu confirmación), efectivo y retiros, tickets con la cámara (sin internet) y asociación automática de cargos con suscripciones y compras a meses.
- **1.4:** fecha límite de pago de cada tarjeta de crédito: aviso antes del día límite y otra vez ese día si no la has pagado, ventana "cortó / paga a más tardar" en Ajustes › Tarjetas, y el pago aparece en Inicio y en el Calendario con "Ya la pagué" (que también cubre los meses de esa fecha).
- **1.5:** al agregar una tarjeta eliges los días para pagar después del corte (20, 25 u otra cantidad, de 1 a 28) y la app calcula la fecha límite de cada mes. 
- **1.5.1:** las tarjetas de antes pasan solas a días para pagar al actualizar (corte 15 y límite 5 → 20 días). Si la diferencia pasa de 28 días se quedan con su día fijo.
- **1.5.2:** las notificaciones del banco sin ningún número (avisos, promociones) ya no se registran como "movimiento sin leer".
- **1.6:** al tocar "No es un gasto" en un movimiento sin leer, la app aprende ese tipo de aviso (sin importar los números) y deja de guardarlo. Se deshace al momento o con "Olvidar" en Detección de gastos. Descartar una compra que sí entendió no enseña nada.
- **1.6.1:** un aviso de compra que dice "retiro" (por ejemplo "Retiro/Compra con tarjeta") ya no se toma como retiro de cajero; solo cuenta como retiro si habla de cajero o efectivo. Las compras a meses muestran lo pagado: "0 de 12 pagados".
- **1.6.2:** devoluciones, reembolsos, compras canceladas y pagos a tu tarjeta ya no se cuentan como gasto; "Pago de servicio" y "Pago en…" sí se reconocen como compra. Compras a meses tiene botón para volver y para agregar.
- **1.7:** la app avisa cuando hay versión nueva. Una vez al día pregunta a GitHub por la última release (no envía datos; se apaga en Ajustes › Actualizaciones). Es lo único que usa internet; la telemetría de ML Kit está desactivada.
- **1.8:** "Actualizar" desde Inicio (baja el APK de la release, verifica que tenga la misma firma y abre el instalador; permiso `REQUEST_INSTALL_PACKAGES`). Widget de pantalla de inicio (sin montos si el bloqueo está activo). Ingresos y "lo que te queda" en Inicio y Resumen. Límite mensual por categoría con barras en Gastos y aviso al 80 % y al pasarlo.
- **1.8.1:** más fácil de descubrir (atajos en Inicio, menú ⋮ en cada cobro, consejos de primera vez, grupo "Tu dinero" en Ajustes). Estilo **Cristal** tipo Liquid Glass en Ajustes › Apariencia: fondo de colores que se mueve despacio, vidrio con desenfoque real (librería Haze 1.6.10) y barra flotante. `ContrasteCristalTest` asegura 4.5:1 del texto sobre el vidrio y sobre el fondo.
- **1.8.2:** la tarjeta "Actualizar" aparece aunque la app esté vacía, y si Android (Play Protect) no deja instalar desde la app, llega un aviso para bajarla desde el navegador.

## Abrir en Android Studio y sacar el APK firmado

1. Android Studio › **File › Open** › elige la carpeta `app-android` (la que tiene `settings.gradle.kts`). Espera a que termine **Gradle Sync**. Si te ofrece actualizar el plugin de Android (AGP), puedes decir que no.
2. Para probar en tu teléfono: conéctalo por USB con la depuración USB activada y presiona **Run ▶** (instala la versión debug).
3. Para el APK que se instala en la familia: **Build › Generate App Bundles or APKs › Generate APKs** con la variante **release**, o desde la terminal:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   El APK ya sale **firmado** en `app/build/outputs/apk/release/app-release.apk`.
4. Pásalo a cada teléfono (por USB con `adb install -r app-release.apk`, o copiándolo y abriéndolo; Android pedirá permitir "instalar apps desconocidas"). Para actualizar, instala el APK nuevo encima: los datos se conservan.

### La llave de firma (importante)

- Está en `firma/cuentas-claras.jks` y su contraseña en `keystore.properties`. Gradle las lee solas; Android Studio también.
- Ninguno de los dos entra a git (`.gitignore`) ni al APK.
- **Respalda esos dos archivos fuera de la computadora** (USB, gestor de contraseñas). Si se pierden, no podrás instalar actualizaciones encima: habría que desinstalar y se perderían los datos de cada teléfono (salvo que antes exporten un respaldo).
- Si borras `keystore.properties`, el release sale sin firmar.

## Compilar y probar desde la terminal

```bash
./gradlew :app:testDebugUnitTest        # 193 pruebas (dominio, gastos, repositorio, migración, lector de notificaciones, worker, respaldo, seguridad)
./gradlew :app:koverVerifyDebug         # cobertura ≥ 80 % en dominio, seguridad y respaldo
./gradlew :app:assembleDebug            # APK debug (incluye x86_64 para el emulador)
./gradlew :app:assembleRelease          # APK release firmado (arm64-v8a y armeabi-v7a)
./gradlew :app:assembleDebug -PpermitirCapturas   # debug SIN FLAG_SECURE, solo para capturas de pantalla
```

Requiere JDK 17 (`gradle.properties` apunta a `/usr/lib/jvm/java-17-openjdk`; Android Studio también lo usa) y el Android SDK en `local.properties`.

## Detección de gastos: cómo se activa

Gastos › **Activar** (o Ajustes › Detección de gastos):
1. "Abrir ajustes del teléfono" y permitir el acceso a notificaciones a Mis Pagos.
2. Marcar las apps de banco de las que quieres leer. Las demás se ignoran sin leerse.
3. Cada compra llega como "¿Registrar $345 en OXXO?" con Registrar y Editar. Si un aviso no se entiende, aparece como "Movimiento sin leer" y con "Enseñarle a la app" le dices cuál es el monto y el comercio; la app aprende el formato de ese banco.

Cada teléfono tiene sus propios datos. Para pasar datos de un teléfono a otro se usa Ajustes › Exportar/Importar respaldo.

Si cambias el texto de privacidad o de condiciones, sube `VERSION_LEGAL` en `ui/legal/Legal.kt` para que la app lo vuelva a mostrar.

## Seguridad implementada

| Control | Dónde |
|---|---|
| Sin permiso `INTERNET` (se quita también si una librería lo agrega) | `AndroidManifest.xml` |
| Base de datos cifrada con SQLCipher, llave aleatoria protegida con Android Keystore | `seguridad/LlaveBaseDatos.kt`, `datos/local/BaseDatos.kt` |
| Si la llave se vuelve ilegible: se apartan los archivos (no se borran) y se avisa | `di/ModuloApp.kt` |
| Sin respaldo automático del sistema ni transferencia entre equipos | `allowBackup=false`, `res/xml/reglas_extraccion.xml` |
| Sin capturas de pantalla y contenido oculto en recientes (`FLAG_SECURE`) | `MainActivity.kt` |
| Bloqueo con huella, rostro o PIN y nuevo bloqueo al salir de la app | `MainActivity.kt` |
| Respaldo siempre cifrado: PBKDF2-SHA256 (600 000 iteraciones) + AES-256-GCM | `seguridad/CifradoRespaldo.kt` |
| La importación se valida completa (tamaño, fechas, montos, ids, textos) antes de escribir | `datos/respaldo/Respaldo.kt` |
| Rechazo de números de tarjeta (Luhn, con cualquier separador) y CVV en todos los textos | `seguridad/ValidadorTarjeta.kt` |
| Notificaciones privadas en pantalla bloqueada y sin reenvío a reloj o auto | `avisos/Notificador.kt` |
| Sin autocorrector en los campos, para que el teclado no aprenda datos | `ui/componentes/Componentes.kt` |
| "Borrar todos mis datos" (derecho de cancelación) también quita las notificaciones | `ui/ajustes/AjustesViewModel.kt` |
| Lector de notificaciones: solo apps elegidas; las demás se descartan sin leer el texto | `gastos/DetectorNotificaciones.kt` |
| Del aviso del banco se guarda el texto sin saldos, códigos ni números largos, y se borra a los 30 días | `dominio/gastos/AnalizadorNotificacion.kt`, `Repositorio.revisar()` |
| Nada detectado se registra sin confirmación (salvo que actives "Registrar sin preguntar" por banco) | `Repositorio.registrarDeteccion()` |
| Un respaldo importado no puede traer expresiones regulares arbitrarias (ReDoS) | `datos/respaldo/Respaldo.kt` |
| Tickets: ML Kit con modelo incluido, sin red; la foto no se guarda | `ui/gastos/TicketScreen.kt` |
| Las actualizaciones (1.0 → 1.1 → 1.4 → 1.5 → 1.5.1) solo agregan tablas y columnas, y la 1.5.1 convierte el día fijo en días sin borrar nada (migraciones probadas) | `datos/local/BaseDatos.kt`, `MigracionTest` |

**Límite conocido:** el bloqueo biométrico es de interfaz; no está ligado a la llave de la base, porque el aviso diario necesita leerla con el teléfono bloqueado. Con root se podría saltar. Por eso el aviso de privacidad no promete más que eso.

## Decisiones respecto a la spec

- 1.3: sistema de diseño generado con la skill UI-UX Pro Max (perfil "Personal Finance Tracker"): Material 3 Expressive + minimalismo, azul de confianza/verde/rojo, IBM Plex Sans con cifras tabulares, radios 12–24 y botones tipo píldora. Sustituye la paleta tinta/amarillo y las fuentes Bricolage/Atkinson de la spec.
- Aviso de privacidad y condiciones escritos para uso personal y familiar (sin datos de un "responsable"): la ley de datos personales no aplica a datos guardados para uso propio o doméstico.
- Compras a meses se abre desde la pestaña Gastos (como en el mapa de navegación 9.11).
- RN-13: además del nombre completo, un cargo coincide con un servicio si contiene la primera palabra del nombre (4 letras o más): "SPOTIFY P3A1" coincide con "Spotify Familiar".
- Un aviso de banco que no se entiende se guarda como "Movimiento sin leer" (estado `SIN_LEER`) para poder enseñarle a la app.
- El APK release pesa ~32 MB (RNF-13 pide 25 MB pensando en un App Bundle de Play Store): el modelo de ML Kit va incluido para leer tickets sin internet.
- Una compra a meses con fecha pasada guarda como hechos los pagos anteriores a hoy.
- Pendiente de la spec: Macrobenchmark de arranque (RNF-04), prueba cronometrada con 5 usuarios (RNF-07), Accessibility Scanner en un dispositivo real (RNF-08) y la lista de servicios populares de la bienvenida (RF-20, prioridad C).

## Cómo publicar una versión

1. Subir `versionCode` y `versionName` en `app/build.gradle.kts` (por ejemplo 1.7.1).
2. `./gradlew :app:testDebugUnitTest :app:assembleRelease` (firma con `keystore.properties`, que no está en git).
3. `gh release create v1.7.1 app/build/outputs/apk/release/app-release.apk#mis-pagos-1.7.1.apk --title "Mis Pagos 1.7.1" --notes "Qué cambió"`.

Los teléfonos con la app avisan solos en menos de un día. La etiqueta debe ser `vX.Y.Z` y no marcarse como pre-release.
