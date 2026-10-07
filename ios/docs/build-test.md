# Build y pruebas

## Herramientas

Proyecto Xcode: `ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj`; scheme: `Aprendizaje Vial`. Deployment target: iOS 15.0. Los XCTest cubren dominios, políticas, inventarios y decode; XCUITest cubre recorridos visibles, accesibilidad y gestos. Dependencias de app UI test no conectan red y usan audio silencioso y semilla fija.

## Comandos reproducibles

Ejecutar desde la raíz de la copia de trabajo. Mantén un solo `xcodebuild` activo; las pruebas del scheme se configuran sin paralelismo:

```sh
xcodebuild test \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro,OS=26.5' \
  -parallel-testing-enabled NO

xcodebuild docbuild \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath /tmp/av-ios-docs

python3 -m unittest discover -s ios/tools/tests -v
python3 ios/tools/validate_documentation.py
python3 ios/tools/copy_illustrated_map_assets.py --check
```

`docbuild` genera la documentación de símbolo desde el catálogo de [DocC](<../Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc/AprendizajeVial.md>). `validate_documentation.py` comprueba guías requeridas, símbolos públicos, links/anchors, paths de tests de la matriz y hashes/recursos locales. El copier `--check` compara contra las fuentes Android presentes en el checkout.

## Evidencia

No copies a esta guía un resultado de ejecución distinto. Guarda salida/xcresult y registra selector, destino, conteo y exit code en el handoff de la ronda que ejecutó el test. Los tests físicos no quedan implicados por una ejecución de simulador.
