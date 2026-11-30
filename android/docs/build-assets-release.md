# Assets, build y release

## Baseline técnico observado

| Elemento | Valor |
| --- | --- |
| AGP | 9.3.1 |
| Kotlin | 2.2.10 |
| Gradle wrapper | 9.7.0 |
| Compile SDK | 37 |
| Target SDK | 36 |
| Min SDK app | 24 |
| Min SDK macrobenchmark | 28 |
| Java source/target | 11 |
| Godot Android dependency | 4.7.2.stable |
| Application ID | `mx.tec.a01739511.aprendizajevial` |
| Version | `versionCode=4`, `1.0.1` |

La variante `release` activa optimización R8. `benchmark` hereda la
configuración de release, usa firma debug y queda no depurable en `:app`; el
módulo macrobenchmark tiene su propia variante benchmark instrumentada.

## Comandos desde `android/`

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:assembleRelease --no-daemon
.\gradlew.bat :app:assembleBenchmark --no-daemon
.\gradlew.bat :app:lintRelease --no-daemon
.\gradlew.bat androidDocs --no-daemon
.\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest
```

Los tres primeros comandos son la verificación rápida documentada en el README
de Android. Ejecuta las pruebas instrumentadas de la app con
`:app:connectedDebugAndroidTest`; la tarea raíz `connectedDebugAndroidTest`
también selecciona el módulo `macrobenchmark` con una variante `debug` no
válida para benchmark. El macrobenchmark necesita un dispositivo o emulador
conectado y se ejecuta por su tarea `:macrobenchmark:connectedBenchmarkAndroidTest`.
Sus resultados se escriben bajo
`macrobenchmark/build/outputs/connected_android_test_additional_output/`.

## Documentación local

El validador recorre los Markdown bajo `android/` (excepto `.git`, `.gradle`,
`build` y `node_modules`), exige que existan los destinos de enlaces e imágenes
Markdown locales y comprueba los anchors derivados de encabezados, incluidos
duplicados y anchors explícitos `<a id="...">`. También rechaza rutas
normalizadas fuera de `android/`. Las URLs externas y los ejemplos dentro de
fences no forman parte de ese contrato.

La validación local requiere Node.js 18.1 o posterior para `node --test`; no
usa paquetes npm. Para desarrollo normal, usa una versión de Node que siga
recibiendo soporte.

```powershell
node tools/validate_markdown.mjs .
.\gradlew.bat testAndroidMarkdownValidator --no-daemon
.\gradlew.bat validateAndroidMarkdown --no-daemon
.\gradlew.bat :app:dokkaGeneratePublicationHtml --no-daemon
.\gradlew.bat androidDocs --no-daemon
```

La salida HTML se genera en `app/build/dokka/html/`; es un artefacto
regenerable y no debe versionarse. La configuración usa Dokka Gradle Plugin
`2.2.0`. La [guía oficial de DGP v2](https://kotlinlang.org/docs/dokka-gradle.html)
declara mínimos de Gradle 7.6, Android Gradle Plugin 7.0 y Kotlin Gradle
Plugin 1.9; las [notas oficiales de Dokka 2.2.0](https://github.com/Kotlin/dokka/releases/tag/v2.2.0)
mencionan compatibilidad con AGP 9.0 y Built-in Kotlin. La combinación
de este proyecto (Gradle 9.7, AGP 9.3.1 y Kotlin 2.2.10) fue comprobada
localmente ejecutando `:app:dokkaGeneratePublicationHtml`; esa ejecución no
constituye una matriz de soporte publicada por Dokka.

## Assets Android observables

- `app/src/main/assets/godot/` contiene el PCK consumido por el bridge.
  `:app:assembleDebug` lo incluye en el APK como
  `assets/godot/la-ciudad-paciente.pck`; `GodotPckAssetContractTest` abre esa
  entrada desde los assets empaquetados y verifica la firma del formato.
- `app/src/main/assets/individual-map/tiles/illustrated/illustrated/` contiene
  un manifest JSON, 311 tiles WebP y `map-overview.webp`; el manifest declara
  311 tiles y la versión `individual-terra-illustrated-v5`. El renderer activo
  solicita la extensión WebP. `IllustratedMapBundleAssetContractTest` valida
  las constantes de runtime, la presencia de los 311 paths, las dimensiones
  del overview y que el bundle no empaquete archivos extra. PS-15 retiró las
  311 copias PNG sin consumidor identificado (42,848,423 bytes); véase
  [inventario y evidencia](file-inventory.md).
- `app/src/main/res/drawable*` contiene UI, logos, iconos, frames y arte
  nativo.
- `app/src/main/res/raw/` contiene el SFX de botón, la intro SVG y una pista
  MP3.
- `tools/` contiene scripts de preparación de SVG que se ejecutan
  explícitamente y no forman parte del build automático.
- No se encontró un inventario local Android de licencias ni de procedencia de
  los assets. La procedencia fuera de `android/` no se inspeccionó y queda
  pendiente; el plan no puede declarar esos recursos verificados.

El bundle ilustrado v5 ocupa 40,039,278 bytes: 37,860,056 en tiles WebP,
2,176,960 en el overview y 2,262 en el manifest. Estas cifras ayudan a detectar
cambios de empaquetado; no son un presupuesto de RAM ni el tamaño comprimido
del APK.

## Release y contenido

`assembleRelease` activa R8 y empaqueta el baseline profile de
`app/src/main/baseline-prof.txt`. En la validación de PS-16,
`:app:assembleRelease :app:lintRelease --no-daemon` finalizó correctamente y
ejecutó `minifyReleaseWithR8`. `assembleRelease` produce el intermedio
`app-release-unsigned.apk`; el APK universal se firma después con `apksigner` y
la credencial local de distribución, que no se versiona. El release publicado
en GitHub bajo la etiqueta `v1.0.0` conserva el nombre
`AprendizajeVial-v1.0.0-universal.apk`, aunque sus notas identifican el payload
como Android `1.0.1` (`versionCode=4`). El asset publicado tiene SHA-256
`463bb3a9bf61fd3ceac84b202ce9c11a54da45c8faa677efdae4299740dc8ebe` y el
release incluye `AprendizajeVial-v1.0.0-universal.apk.sha256`. El APK universal
incluye `arm64-v8a`, `armeabi-v7a`, `x86` y `x86_64`. La variante `benchmark`
hereda R8, usa la clave debug local y no es distribuible.

El manifest compilado declara `targetSdk=36`, `allowBackup=false`, las reglas
de backup/extracción, y `MainActivity` exportada para `MAIN`/`LAUNCHER` con
orientación `sensorLandscape`. El release no es depurable. La política
`ActivityLaunchIntentPolicy` elimina extras de app cuando la configuración de
la variante no los autoriza y conserva acción y datos.
`BuildConfig.ALLOW_DIAGNOSTIC_INTENT_EXTRAS` está en
`true` para `debug` y `benchmark` y en `false` para `release`; el APK benchmark
es no depurable, pero conserva los extras de diagnóstico que usan sus medidas.
La integración también incluye componentes de
dependencias: `ProcessPhoenix` Activity, `FileProvider` y providers AndroidX
no exportados; `ProfileInstallReceiver` está exportado con permiso
`android.permission.DUMP`. El `FileProvider` recibido de Godot declara rutas
amplias, pero no se encontró un uso desde código de la app. Cotejarlo con la
versión de la dependencia antes de distribuir o cambiar su configuración.

El manifest release no declara `INTERNET` ni `ACCESS_NETWORK_STATE`; tampoco se
identificó cliente Android de red. El PCK y los tiles se empaquetan como assets.
Android prueba la ruta y la presencia del PCK, no su contenido interno,
procedencia ni frescura. La integración del CI descrito en el plan requeriría
editar `.github/`, fuera del alcance de escritura de esta ejecución; aquí se
documentan los comandos Android locales. No guardar secretos ni firmar
artefactos de distribución desde esta guía.

La verificación de Auto Backup sigue la
[documentación oficial de Android](https://developer.android.com/identity/data/autobackup?hl=en).

## Fuentes

- [app/build.gradle.kts](../app/build.gradle.kts)
- [libs.versions.toml](../gradle/libs.versions.toml)
- [settings.gradle.kts](../settings.gradle.kts)
- [macrobenchmark/build.gradle.kts](../macrobenchmark/build.gradle.kts)
- [macrobenchmark/README.md](../macrobenchmark/README.md)
- [tools/README.md](../tools/README.md)
- [Android README](../README.md)
