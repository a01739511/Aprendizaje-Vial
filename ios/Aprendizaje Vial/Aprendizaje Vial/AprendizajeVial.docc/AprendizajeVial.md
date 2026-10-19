# Aprendizaje Vial

@Metadata {
    @TechnologyRoot
}

Documentación para el cliente nativo iOS. El catálogo cubre los contratos
públicos documentados; las rutas completas, pruebas y decisiones están en las
guías del directorio `ios/docs`.

## Alcance

La app usa SwiftUI y una composición en memoria. Las funciones actuales cubren
intro, HOME, INFO, mapa individual v5, nombres de jugadores, configuración y
selección multijugador y gameplay sobre un runtime Godot persistente. El bridge
nativo y el autoload intercambian mensajes versión 1; la validación de
progresión y navegación sigue en Swift. Tienda e inicio de sesión están fuera
del alcance; no se añade estado persistido.

## Temas

### Geometría del mapa

- ``IndividualMapWorldTransform``
