# Desviaciones y límites conocidos

- El runtime Godot está integrado. El build requiere Godot 4.7.2 y los export templates de esa misma versión; el PCK Android se reconstruye en DerivedData sin cambiar los archivos Android.
- La plantilla oficial 4.7.2 declara arm64 en la slice de simulador, pero contiene sólo código x86_64. El build combina esa biblioteca con una slice arm64 de simulador compilada desde la fuente del tag 4.7.2. Para dispositivo se usa la biblioteca arm64 oficial.
- La tienda nativa conserva el catálogo de cuatro artículos de Android y simula compras con 1 250 monedas, saldo y artículos adquiridos en memoria. Un toque siempre emite el efecto sonoro; los artículos adquiridos o fuera de saldo no cambian el inventario. No hay pagos, recibos ni backend. Android guarda temporalmente categoría, saldo y artículos con `rememberSaveable`; iOS los conserva mientras vive `AppComposition`.
- El inicio de sesión sólo tiene campos locales de usuario/contraseña y los mensajes de marcador de posición de Android para guardar o recuperar progreso. No valida credenciales ni se conecta a un servicio; Android usa `rememberSaveable` para los campos y el mensaje, e iOS conserva esos valores mientras vive el overlay. Ninguna de las dos plataformas ofrece sesión, sincronización ni persistencia duradera.
- Las rutas locales de Tienda e Inicio de sesión permanecen en el código iOS, pero HOME no las muestra, igual que la composición normal de Android.
- Progreso, configuración y nombres del juego viven en memoria.
- Una recreación normal de vistas con la composición viva conserva la sesión. Una composición nueva parte de defaults. El force-quit puede omitir callbacks de cleanup; la app no depende de ellos para persistencia.
- Los placeholders de gameplay y sus hosts falsos quedan disponibles sólo con `--use-test-dependencies`; las configuraciones normales Debug/Release usan los hosts Godot.
- El pipeline del mapa ilustrado tiene copier reproducible. No existe un script iOS dedicado para copiar los cuatro PNG del selector; el inventario y la validación de bytes/hashes son los guardianes existentes. La licencia de esas ilustraciones no está documentada en el repo.
- El deployment target es iOS 15; el runtime integrado se compiló y arrancó en los simuladores disponibles, pero iOS 15 no quedó ejecutado.
- Las mediciones del mapa se tomaron en simulador; rendimiento GPU, memoria en hardware y aceptación visual física siguen pendientes.
- La selección aleatoria iOS conserva unicidad y es reproducible con igual seed; la biblioteca aleatoria de Swift no promete el mismo orden de selección que Kotlin para una seed dada.
- La orientación sólo horizontal está configurada. No equivale a aceptación visual en tamaños físicos.
- El target se declara compatible con Game Mode de Apple y conserva `UIRequiresFullScreen` para iPadOS anterior a 27. En iPadOS 27 y posteriores, el sistema permite al usuario redimensionar ventanas; Game Mode no bloquea el redimensionamiento. El sistema abre la app a pantalla completa por defecto y el bloqueo horizontal se mantiene mientras la escena está a pantalla completa.

Consulta [aceptación manual](manual-acceptance.md), [audio/motion](audio-motion.md), [assets](asset-pipeline.md), la [integración Godot](godot-boundary.md) y [ADR 0004](adr/0004-in-memory-landscape.md).
