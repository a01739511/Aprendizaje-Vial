# Documentación canónica de Android

Esta carpeta es la entrada canónica para entender, operar y verificar el
cliente Android de Aprendizaje Vial. Está organizada con Diátaxis y separa lo
que el producto decide, lo que el código hace, las decisiones técnicas y lo
que todavía requiere resolución.

## Empieza aquí

- [Arquitectura y contexto](architecture.md): límites, componentes, lifecycle y
  flujos de alto nivel.
- [Pantallas, recorridos y estado](screens-flows.md): destinos, overlays,
  navegación, progreso individual y copa.
- [Glosario](glossary.md): términos que deben conservar el mismo significado
  durante la clonación.

## Referencia

- [Catálogo de sistemas y contratos](systems-contracts.md): dueños,
  entradas, salidas, estado, errores y pruebas.
- [Audio, animación y controles](audio-animation-controls.md): intro, recursos,
  sesión de audio, perfiles de movimiento y acciones compartidas.
- [Mapa y renderer](map-renderer.md): fuente de datos, capas, modos y la
  discrepancia entre el modo declarado y la evidencia histórica.
- [Límite Android–Godot](godot-boundary.md): host, protocolo, lifecycle y PCK
  observable desde Android.
- [Contrato responsive](responsive.md): orientación, breakpoint y métricas de
  composición.
- [Assets, build y release](build-assets-release.md): versiones, variantes,
  recursos, comandos y artefactos.
- [Inventario de archivos y limpieza](file-inventory.md): clasificación del
  árbol Android, consumidores de assets y evidencia de limpieza PS-15 y del
  checkpoint de clonación.
- [Pruebas, accesibilidad, privacidad y desviaciones](quality-deviations.md):
  niveles de evidencia, límites de calidad y pendientes.
- [Matriz de trazabilidad](traceability.md): requisito o comportamiento,
  código, pruebas y documento dueño.
- [Preparación Android para clonación iOS](clone-readiness.md): evidencia del
  checkpoint, gates abiertos y criterio para declarar paridad.

## Fuentes locales que conservan contratos

Estos documentos siguen junto al código cuando ayudan a cambiar el sistema:

- [Contratos de core](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/CONTRACTS.md)
- [Guía del macrobenchmark](../macrobenchmark/README.md)
- [Herramientas de assets](../tools/README.md)

La entrada canónica enlaza esas fuentes y no copia su contenido. Si una
afirmación de esta carpeta entra en conflicto con código, manifest, Gradle o
una prueba ejecutable, se registra la discrepancia y se actualiza el documento
dueño después de resolverla.

La tarea `androidDocs` valida destinos Markdown locales y genera la referencia
Dokka. El validador no renderiza Mermaid; los diagramas de arquitectura y
flujos se mantienen junto a los contratos y se revisan manualmente.
