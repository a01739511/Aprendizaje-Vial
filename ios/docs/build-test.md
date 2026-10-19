# Build y pruebas

## Requisitos

Proyecto Xcode: `ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj`; scheme: `Aprendizaje Vial`; deployment target: iOS 15.0. Godot 4.7.2 y sus export templates son obligatorios. El editor de esa versión compila el bridge GDScript a bytecode para integrarlo con el PCK. El build device extrae arm64 y MoltenVK de `ios.zip`.

La plantilla oficial 4.7.2 tiene la biblioteca del simulador mal empaquetada para Apple Silicon. Para ejecutar en simulador arm64, instala SCons 4.4 o más reciente y genera una vez la slice complementaria desde el source tag verificado:

```sh
python3 -m pip install scons
ios/tools/build_godot_ios_simulator_arm64.sh
```

El helper guarda el código fuente, la biblioteca generada y la plantilla en `ios/.build/Godot/`, ignorado por Git. También acepta `GODOT_SCONS_BIN`, `GODOT_SOURCE_DIR` y `GODOT_BUILD_JOBS`.

## Compilar y ejecutar en tablet

Con un iPad simulator disponible, compila y arranca con Xcode/`simctl`:

```sh
xcodebuild build \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -configuration Debug \
  -destination 'platform=iOS Simulator,id=<IPAD_SIMULATOR_UDID>' \
  -derivedDataPath /tmp/AprendizajeVial-iOSDerivedData

xcrun simctl install <IPAD_SIMULATOR_UDID> \
  '/tmp/AprendizajeVial-iOSDerivedData/Build/Products/Debug-iphonesimulator/Aprendizaje Vial.app'
xcrun simctl launch <IPAD_SIMULATOR_UDID> mx.tec.a01739511.Aprendizaje-Vial
```

El artefacto de simulador resultante es arm64+x86_64. En dispositivo, usa `-destination 'generic/platform=iOS'`; el target toma la biblioteca arm64 oficial y no requiere la compilación SCons de simulador.

El build phase prepara el runtime y reconstruye una copia intermedia `data.pck` en DerivedData; el bundle la guarda con el nombre del ejecutable (`Aprendizaje Vial.pck`) que espera Godot. Comprueba la versión/hash de la plantilla y del PCK fuente antes de enlazar. No edites ni reemplaces manualmente el PCK Android.

## Suite disponible

Los XCTest cubren dominios, políticas, inventarios y decode; XCUITest cubre rutas visibles, accesibilidad y gestos. Los UI tests usan audio silencioso, semilla fija y hosts falsos sin iniciar Godot. Para ejecutarlos en iPad:

```sh
xcodebuild test \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -destination 'platform=iOS Simulator,id=<IPAD_SIMULATOR_UDID>' \
  -parallel-testing-enabled NO
```

`docbuild` y los validadores de assets/documentación siguen disponibles en este directorio. Una compilación o un simulador no equivalen a aceptación física; consulta [aceptación manual](manual-acceptance.md).
