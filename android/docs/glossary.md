# Glosario

| Término | Significado en Android |
| --- | --- |
| **Destino** | Valor de `AppDestination` que identifica el subtree visible: HOME, mapa, setup, minijuegos, gameplay o tienda. |
| **Ruta** | `AppRoute` con destino y, cuando corresponde, payload tipado de gameplay. |
| **Sesión** | Identificador que enlaza un lanzamiento, sus resultados y su progreso o copa. |
| **Lugar** | Entrada interactiva del `IndividualPlaceManifest`, identificada por `G2`, `G9` o `G11`. |
| **Nivel** | Dificultad 1–5 de un lugar individual. |
| **Progreso** | Máximo nivel completado por `placeId`; no es un contador de resultados. |
| **Mapa** | Superficie individual con geometría vial, frame, objetos estáticos, tiles y marcadores. |
| **Región** | Partición lógica de la geometría vial usada por carga, caché y prefetch. |
| **Renderer** | Modo elegido por `MAP_RENDERER_MODE`: `illustrated`, `regional`, `raster` o `vector`. |
| **Illustrated** | Modo que dibuja overview y tiles ilustrados empaquetados más el frame; es el modo declarado actualmente en el manifest. |
| **Regional** | Modo que carga regiones de la geometría vial y publica estado de contenido de forma incremental. |
| **Raster** | Modo diagnóstico que compone tiles raster visibles con caché acotada. |
| **Vector** | Modo diagnóstico/fallback que conserva la geometría vial completa. |
| **Copa** | Sesión multijugador en memoria que secuencia los juegos seleccionados y acepta un resultado por ronda. |
| **Gameplay** | Destino que entrega el contexto de juego al host Godot. |
| **Resultado terminal** | `COMPLETED`, `CANCELLED` o `ERROR`; Android acepta como máximo uno por sesión y juego. |
| **Host Godot** | `GodotGameHost` y su bridge Android; controla la sesión activa y el límite del motor. |
| **PCK** | Paquete de recursos Godot ubicado en `app/src/main/assets/godot/`. |
| **Shell** | Marco visible de una pantalla antes de que su contenido asíncrono esté listo. |
| **Warmup** | Preparación asíncrona de catálogos y regiones antes o durante la entrada a un destino. |
| **Perfil responsive** | Conjunto compacto o regular de métricas derivado del tamaño de la ventana. |
| **Ejecución** | Estado en memoria de una instancia `AppExecutionState`: conserva progreso individual, secuencia de copa y audio mientras la Activity se recrea dentro del mismo proceso. No usa `SavedStateHandle` ni almacenamiento externo. Un proceso nuevo crea otro namespace y reinicia los valores guardables de Compose. |
