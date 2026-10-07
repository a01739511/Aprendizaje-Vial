# Aprendizaje Vial

@Metadata {
    @TechnologyRoot
}

Documentación generada para el cliente nativo iOS del checkpoint de clonación.
El catálogo cubre los contratos públicos documentados; las rutas completas,
pruebas y decisiones están en las guías del directorio `ios/docs`.

## Alcance

La app usa SwiftUI y una composición en memoria. Las funciones actuales cubren
intro, HOME, INFO, mapa individual, configuración/selección multijugador y un
placeholder de gameplay. Las reglas de dominio se verifican con XCTest y los
recorridos visibles con XCUITest. No se incluye runtime Godot ni estado de
producto persistido.

## Temas

### Geometría del mapa

- ``IndividualMapWorldTransform``
