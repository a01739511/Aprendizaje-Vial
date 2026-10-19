# ADR 0003: integrar Godot mediante un runtime iOS persistente

- Estado: aceptado.
- Fecha: 2026-10-14.

## Contexto

Android ejecuta los minijuegos desde un PCK Godot y conecta el motor mediante un plugin de protocolo. iOS conserva contratos nativos probados para navegación, progresión individual y copa; la app necesita ejecutar el mismo contenido sin trasladar Android a Swift.

## Decisión

Mantener `GameplayHosting` y `CupGameplayHosting` como límites de dominio e implementar sus hosts productivos con un runtime Godot 4.7.2 integrado. Una instancia persistente carga el PCK Android y recibe los mensajes versión 1 por mailbox JSON. Un autoload GDScript proporciona la interfaz singleton del plugin Android en iOS.

El build parchea una copia del PCK y no altera archivos Android. iOS conserva sus reglas de navegación y progresión. Las implementaciones placeholder permanecen sólo como dependencias de prueba.

## Consecuencias

- El motor se inicializa una vez por proceso; cada sesión valida versión, sesión, juego, roster y resultado antes de cambiar estado nativo.
- El build requiere las plantillas Godot 4.7.2. Su biblioteca oficial de simulador carece de código arm64, así que el build local compila esa slice desde el tag de fuente exacto.
- El contenido, las reglas visuales internas y los resultados siguen siendo responsabilidad del proyecto Godot; la composición Swift conserva la navegación y el progreso.
- Tienda e inicio de sesión siguen fuera del alcance.

## Evidencia

[Integración Godot](../godot-boundary.md), [hosts nativos](<../../Aprendizaje Vial/Aprendizaje Vial/GodotGameplayHost.swift>) y [contrato de bundle](<../../Aprendizaje Vial Tests/ExecutionCompositionTests.swift>).
