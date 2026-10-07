# Layouts responsive

El target se configura para landscape left/right en iPhone y iPad. La orientación está fijada en el Info.plist compilado y verificada por `AppConfigurationTests/testBuiltAppSupportsLandscapeAndKeepsIOS15Minimum`. Las vistas responden al tamaño medido de la ventana, no sólo al modelo de dispositivo.

## Umbrales observados

- Shell compacto si el ancho es menor a 760 pt o la altura menor a 460 pt; de lo contrario es regular.
- Popup INFO usa compacto si ancho o altura es menor a 760 pt; sus fracciones son 90% × 94% compacto y 82% × 90% regular.
- Configuración multijugador calcula tarjeta, gaps, banda de acción y posición desde las dimensiones disponibles; el perfil compacto limita la altura de tarjetas a 256 pt.
- El popup de lugar elige perfil por geometría de ventana y conserva accesibles los cinco niveles en el perfil regular probado.
- El mapa centra/escala el mundo según viewport, preserva el centro al cambiar tamaño, limita pan/zoom y conserva el punto del mundo bajo el foco del pinch.

## Comprobación

Las políticas geométricas son XCTest y los recorridos que dependen de accesibilidad/gestos son XCUITest. Las pruebas de ventana compacta/regular son fixtures de tamaño; no sustituyen la inspección física en ambos tipos de dispositivo.

Referencias: [políticas de layout](<../Aprendizaje Vial/Aprendizaje Vial/AppComposition.swift>), [transformación de viewport](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapViewportTransform.swift>), [puente de gestos nativo](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapGestureSurface.swift>) y [configuración de app](<../Aprendizaje Vial Tests/AppConfigurationTests.swift>). Ver también [aceptación manual](manual-acceptance.md).
