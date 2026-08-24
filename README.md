# Aprendizaje Vial

Producto educativo de Fundación ADO para promover una movilidad más segura y responsable.

Este repositorio contiene dos aplicaciones nativas independientes que evolucionan juntas como un solo producto:

- Android: Android Studio, Kotlin, Jetpack Compose y, posteriormente, el motor gráfico.
- iOS: Xcode, Swift, SwiftUI y, posteriormente, el motor gráfico.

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
│   └── README.md            # Guía hasta que exista el proyecto Xcode
├── .github/                 # Automatización del repositorio
├── .gitignore
├── .gitattributes
└── README.md
```

Android e iOS no comparten UI ni archivos de build. Cualquier motor, regla de juego, contrato o asset que realmente sea multiplataforma podrá vivir en una futura carpeta `shared/`; no se crea esa capa hasta que exista una implementación real que deba compartirse.

## Regla de trabajo por plataforma

`git pull` y `git push` operan sobre el repositorio completo, no sobre una subcarpeta. La plataforma se identifica por la ruta que modifica y por el prefijo de la rama o del commit:

- Android: rutas bajo `android/`; ramas `android/<tema>`; commits `android: ...`.
- iOS: rutas bajo `ios/`; ramas `ios/<tema>`; commits `ios: ...`.
- Raíz: solo documentación, reglas del repositorio o CI compartida.

Un agente de Android debe hacer pull desde la raíz del repositorio, trabajar únicamente en `android/` y añadir únicamente ese árbol:

```powershell
git pull --ff-only origin main
git add android
git commit -m "android: describe el cambio"
git push origin HEAD
```

Un agente de iOS usa exactamente el mismo flujo, cambiando `android` por `ios` y el prefijo del commit:

```powershell
git pull --ff-only origin main
git add ios
git commit -m "ios: describe el cambio"
git push origin HEAD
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

Estado actual: interfaz inicial, navegación principal, pantalla de ruta individual, configuración multijugador, tienda e intro animada. El motor gráfico y la lógica completa de juego todavía están por implementar.

## iOS

La implementación iOS aún no comenzó. Su proyecto Xcode deberá crearse dentro de `ios/`; no debe introducir archivos Gradle ni modificar `android/` salvo que exista una decisión multiplataforma documentada.

## Higiene

No se versionan configuraciones locales, caches, builds, datos de Android Studio/Xcode, dependencias descargadas ni credenciales. El repositorio es privado y su código/assets están destinados al desarrollo del producto de Fundación ADO.
