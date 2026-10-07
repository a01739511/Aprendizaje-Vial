# Desviaciones y límites conocidos

- El gameplay iOS es placeholder: no incluye minijuegos reales, Godot, escenas ni PCK. Los protocolos y hosts sólo definen la frontera.
- No hay cuenta, login, backend, tienda accesible, sincronización ni persistencia. Los datos de progreso/configuración viven en memoria.
- Una recreación normal de vistas con la composición viva conserva la sesión. Una composición nueva parte de defaults. El force-quit del sistema puede omitir callbacks de terminación/cleanup; no se depende de ellos para persistencia porque no existe persistencia de producto.
- El código fuente conserva algunas vistas privadas antiguas de podio/tienda/login en `ContentView.swift`; las rutas productivas de `AppComposition` y el test de destinos impiden presentarlas en este checkpoint. No las describas como funciones disponibles.
- El pipeline de mapa sí tiene copier reproducible. No existe un script iOS dedicado para copiar los cuatro PNG de selector; su inventory y test de bytes/hash son los guardianes existentes. El manifiesto registra que la licencia de esas ilustraciones no está documentada en el repo.
- El deployment target es iOS 15, pero el runtime de prueba WebP disponible en este entorno es iOS 26.5; iOS 15 no quedó ejecutado en simulador.
- Las mediciones del mapa se tomaron en simulador; render/GPU, memoria en hardware y aceptación visual física siguen pendientes.
- La secuencia aleatoria iOS es reproducible localmente para igual seed; las pruebas existentes no fijan una salida golden común a Kotlin y Swift.
- La orientación sólo horizontal está configurada y probada en el Info.plist compilado. No equivale a aceptación visual del director en tamaños físicos.

Consulta [aceptación manual](manual-acceptance.md), [audio/motion](audio-motion.md), [assets](asset-pipeline.md) y [ADR de estado/orientación](adr/0004-in-memory-landscape.md).
