# Android

Esta carpeta es la raíz exclusiva de la aplicación Android de Aprendizaje Vial.

Abrir esta carpeta en Android Studio. Todo lo relacionado con Android y Gradle debe permanecer aquí:

- `app/`: módulo Android `:app`, código Kotlin, recursos y tests.
- `gradle/`: wrapper, catálogo de versiones y configuración de Gradle.
- `tools/`: scripts de preparación de assets Android.
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` y `gradlew[.bat]`.

Ejecutar desde esta carpeta:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

La documentación canónica está en [`docs/`](docs/README.md). Las pruebas
instrumentadas y el macrobenchmark requieren un dispositivo o emulador y se
describen en esa entrada.

El gameplay Godot fuente vive fuera de esta carpeta, en `../games/`. Los
paquetes se importan al proyecto Godot individual y el PCK generado se consume
desde `app/src/main/assets/godot/`. Los minijuegos individuales G2 (ESCUELA,
`cruza-calle`) y G9 (Escuela de manejo, `puntos-calma`) usan ese catálogo. La
guía de integración describe el protocolo y el ciclo de vida Android–Godot.

Los cambios de esta plataforma se trabajan y publican en `main`; no se crean ramas `android/<tema>` ni otras ramas salvo que el usuario nombre una explícitamente en la solicitud actual. Identifica Android por los archivos bajo `android/` y usa commits `android: ...`. Sigue las reglas raíz del archivo `AGENTS.md`. No añadir aquí archivos de Xcode, Swift o SwiftUI.
