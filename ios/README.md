# Aprendizaje Vial para iOS

Cliente nativo en Swift y SwiftUI para iPhone y iPad. El target requiere iOS 15.0 o posterior y admite únicamente orientación horizontal.

## Alcance del checkpoint

La app incluye intro ADO, HOME con Individual, Multijugador, INFO y música, mapa individual con progreso por niveles, configuración y selección multijugador, y un placeholder temporal de gameplay. El estado de progreso y la sesión existen sólo en memoria. Los minijuegos reales y el runtime Godot no forman parte de este checkpoint.

Las superficies de compra, guardado, autenticación, recapitulación, podio y minijuegos reales no están disponibles en producción. El código y la prueba de rutas actuales están descritos en [desviaciones conocidas](docs/known-deviations.md).

## Documentación

- [Vista general](docs/overview.md)
- [Arquitectura](docs/architecture.md)
- [Mapa de pantallas y estado](docs/screen-state-map.md)
- [Contratos de dominio](docs/domain-contracts.md)
- [Layouts responsive](docs/responsive-layouts.md)
- [Pipeline de assets](docs/asset-pipeline.md)
- [Audio y movimiento](docs/audio-motion.md)
- [Límite de Godot](docs/godot-boundary.md)
- [Build y pruebas](docs/build-test.md)
- [Aceptación manual](docs/manual-acceptance.md)
- [Desviaciones conocidas](docs/known-deviations.md)
- [Trazabilidad Android–iOS](docs/traceability.md)
- [Matriz de aceptación PS‑16](docs/acceptance-matrix.md)
- [Referencia generada con DocC](<Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc/AprendizajeVial.md>)

## Desarrollo y validación

Abre `Aprendizaje Vial/Aprendizaje Vial.xcodeproj` con Xcode y usa el scheme `Aprendizaje Vial`. Desde la raíz de la copia de trabajo:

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

python3 ios/tools/validate_documentation.py
python3 -m unittest discover -s ios/tools/tests -v
python3 ios/tools/copy_illustrated_map_assets.py --check
```

La guía [asset pipeline](docs/asset-pipeline.md) explica cuándo regenerar el mapa; la opción `--check` compara el paquete generado con el que está en iOS y no reemplaza archivos.
