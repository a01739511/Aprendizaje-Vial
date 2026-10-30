# Aprendizaje Vial

Producto educativo de Fundación ADO para promover una movilidad más segura y responsable.

Este repositorio contiene dos aplicaciones nativas independientes que evolucionan juntas como un solo producto:

- Android: Android Studio, Kotlin, Jetpack Compose y Godot 4.
- iOS: Xcode, Swift, SwiftUI y Godot 4.

## Estructura del repositorio

```text
Aprendizaje-Vial/
├── android/                 # Única raíz del proyecto Android/Gradle
│   ├── app/                 # Módulo Android :app
│   ├── gradle/              # Wrapper, catálogo y configuración de Gradle
│   ├── tools/               # Herramientas de assets de Android
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   └── gradlew[.bat]
├── ios/                     # Raíz exclusiva del proyecto Xcode/SwiftUI
│   ├── Aprendizaje Vial/    # App SwiftUI, runtime Godot y pruebas
│   └── docs/                # Contratos, integración, pruebas y trazabilidad
├── games/                   # Fuente y paquetes de gameplay Godot
│   ├── shared/minigames/    # Paquetes fuente canónicos
│   └── individual/          # Proyecto Godot que consume los paquetes
├── Godot/                   # Framework y proyectos de referencia
├── .github/                 # Automatización del repositorio
├── .gitignore
├── .gitattributes
└── README.md
```

Android e iOS no comparten UI ni archivos de build. El gameplay multiplataforma vive en `games/` y se empaqueta en el PCK Godot. Android consume ese PCK directamente; el build iOS prepara una copia con su puente de protocolo, sin modificar el asset Android.

## Regla de Git

`main` es la única rama de trabajo y publicación por defecto para todo el repositorio. No se crean ramas por plataforma (`android/<tema>`, `ios/<tema>`) ni ramas nuevas. Solo se usa otra rama si el usuario la nombra explícitamente en la solicitud actual. La plataforma se identifica por las rutas modificadas y el prefijo del commit, nunca por la rama:

- Android: rutas bajo `android/`; commits `android: ...`.
- iOS: rutas bajo `ios/`; commits `ios: ...`.
- Raíz: documentación, reglas del repositorio o CI compartida.

Antes de trabajar, verifica el repositorio y actualiza la referencia de `origin/main`. Si el checkout activo no está limpio y actualizado con `origin/main`, conserva sus cambios y sigue [`AGENTS.md`](AGENTS.md) para trabajar en un checkout limpio basado en `main`.

Un agente de Android trabaja únicamente en `android/`, añade solo ese árbol y publica explícitamente a `main`:

```powershell
git fetch origin
git add android
git commit -m "android: describe el cambio"
git push origin HEAD:main
```

Un agente de iOS usa el mismo flujo, cambiando `android` por `ios` y el prefijo del commit:

```powershell
git fetch origin
git add ios
git commit -m "ios: describe el cambio"
git push origin HEAD:main
```

Si se necesita descargar solo una plataforma, Git permite sparse checkout; sigue siendo un checkout del repositorio, no un pull de una carpeta:

```powershell
git sparse-checkout init --cone
git sparse-checkout set android .github README.md
```

## Android

Abrir `android/` en Android Studio, no la raíz del repositorio. Ejecutar desde `android/`:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

Estado actual: app nativa Compose con navegación individual y multijugador, y runtime Godot 4.7.2. Los lugares individuales G2 (ESCUELA) y G9 (Escuela de manejo) ejecutan `cruza-calle` y `puntos-calma`, respectivamente. La guía de catálogo y ciclo de vida está en `android/docs/godot-boundary.md`.

## iOS

El cliente iOS nativo SwiftUI está en `ios/Aprendizaje Vial/` y usa el mismo gameplay Godot, preparado durante el build de Xcode. Requiere macOS, Xcode y Godot 4.7.2 con sus export templates. Su navegación y presentación nativas permanecen independientes de Android.

## Higiene

No se versionan configuraciones locales, caches, builds, datos de Android Studio/Xcode, dependencias descargadas ni credenciales. El repositorio es privado y su código/assets están destinados al desarrollo del producto de Fundación ADO.
