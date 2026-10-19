# Layouts responsive

El target se configura para landscape left/right en iPhone y iPad. La orientación está fijada en el Info.plist compilado y verificada por `AppConfigurationTests/testBuiltAppSupportsLandscapeAndKeepsIOS15Minimum`. Las vistas responden al tamaño medido de la ventana, no sólo al modelo de dispositivo.

## Umbrales observados

- Shell compacto si el ancho es menor a 760 pt o la altura menor a 460 pt; de lo contrario es regular.
- Popup INFO usa compacto si ancho o altura es menor a 760 pt; sus fracciones son 86% × 94% compacto y 82% × 90% regular. El interior conserva header de 68/114 pt, rutas en una grilla 2×2 con tarjetas de 84/156 pt e iconos de 64/116 pt; el botón inferior ocupa 42%/36% del ancho interno.
- El modal de login conserva la proporción Android de 48% × 72%, header fijo de 94 pt y cuerpo desplazable con campos, acción de guardar y recuperación.
- Configuración multijugador calcula tarjeta, gaps, banda de acción y posición desde las dimensiones disponibles; el perfil compacto limita la altura de tarjetas a 256 pt.
- Las tarjetas de setup conservan cabecera de 43%/46% en compacto/regular y controles de 52/70 pt. El modal de nombres toma la altura de su contenido, con un máximo de 220–520 pt; si el contenido excede ese límite, el cuerpo desplaza mientras la cabecera permanece fija. El cuerpo blanco, los campos con etiqueta flotante y el espaciado de acciones siguen el diálogo Android.
- El selector usa un contenedor transparente sin fondo ni borde, dentro de una página de 98%/90% del viewport; el footer de settings/azar/jugar se proporciona a la pantalla. La grilla sigue la organización Android vigente: hasta dos juegos forman una sola fila; con tres o más se distribuyen en columnas de dos filas, hasta cuatro columnas visibles. En compacto, los catálogos de más de cinco juegos pasan a una fila sólo si caben más de cinco tarjetas mínimas. Si desborda, conserva scroll horizontal, fades y barra de avance.
- En el juego Godot, iOS no superpone un botón «Volver»: la salida se gestiona con la casita del propio juego. La capa nativa queda reservada para mensajes de estado y no intercepta los gestos del juego.
- El mapa reserva ancho para back, título y badge general `X/total`; el badge mide 76×38 pt en compacto y 100×46 pt en regular.
- El popup de lugar elige perfil por geometría de ventana y conserva accesibles los cinco niveles en el perfil regular probado.
- El mapa centra/escala el mundo según viewport, preserva el centro al cambiar tamaño, limita pan/zoom y conserva el punto del mundo bajo el foco del pinch.

## Comprobación

Las políticas geométricas son XCTest y los recorridos que dependen de accesibilidad/gestos son XCUITest. Las pruebas de ventana compacta/regular son fixtures de tamaño; no sustituyen la inspección física en ambos tipos de dispositivo.

Referencias: [políticas de layout](<../Aprendizaje Vial/Aprendizaje Vial/AppComposition.swift>), [transformación de viewport](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapViewportTransform.swift>), [puente de gestos nativo](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapGestureSurface.swift>) y [configuración de app](<../Aprendizaje Vial Tests/AppConfigurationTests.swift>). Ver también [aceptación manual](manual-acceptance.md).

La comparación visual Android/iOS de los cambios recientes usa Android de `origin/main` (`cf1a1dee8cc3764f76c756071ecf920c346790ee`) y capturas de iPhone 17 Pro/iPad Pro de 13 pulgadas: [informe comparativo](../../../Aprendizaje-Vial-Comparativa-2026-10-19/Comparativa.md).
