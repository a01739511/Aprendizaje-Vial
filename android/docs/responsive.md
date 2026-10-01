# Contrato responsive horizontal

## Orientación y ventana

**Producto:** las presentaciones objetivo son horizontales. **Actual:** el
manifest fija `sensorLandscape`, marca la Activity como redimensionable y usa
`adjustResize`. No hay una rama de producto vertical documentada en Android.

Las métricas se calculan con `maxWidth` y `maxHeight` de la ventana en dp. No
se identifica el dispositivo por marca o por la etiqueta teléfono/tableta.

## Perfiles compartidos

El corte actual es compacto cuando `maxHeight < 460.dp` o `maxWidth < 760.dp`.
En el punto de corte exacto el perfil es regular.

| Token | Compacto | Regular |
| --- | ---: | ---: |
| `horizontalGutter` | 16 dp | 42 dp |
| `topGutter` | 8 dp | 18 dp |
| `bottomGutter` | 8 dp | 22 dp |
| `sectionGap` | 8 dp | 18 dp |
| `cardGap` | 12 dp | 36 dp |
| `controlHeight` | 52 dp | 82 dp |
| `utilityButtonSize` | 58 dp | 84 dp |
| `titleSize` | 20 sp | 28 sp |
| `bodySize` | 13 sp | 17 sp |

HOME y setup consumen el perfil compartido. Mapa, popups, Fundación Info y el
lienzo de intro también tienen políticas locales porque ajustan geometrías
distintas; sus reglas siguen siendo decisiones de pantalla, no nuevos tokens
globales.

### Políticas locales del mapa y el popup

| Superficie | Regla observada | Evidencia |
| --- | --- | --- |
| Chrome del mapa | Hereda los perfiles globales. El título mide 220 × 40 dp en compacto y 300 × 52 dp en regular; con una relación ancho/alto de 2 o más se coloca después del botón Back para liberar el marcador G2. | `IndividualMapChromeLayoutPolicyTest`, incluida la comprobación de no solapar el hit target de G2 |
| Popup de lugar | Usa una regla local sólo por altura: compacto debajo de 500 dp y regular desde 500 dp. La composición compacta reduce header, paddings y espacios para mantener las cinco filas dentro del panel. | `IndividualPlacePopupLayoutPolicyTest`, `IndividualPlacePopupContractTest` |
| Viewport del mapa | Adapta fit, escala mínima, límites de pan/zoom y regiones visibles a tamaño en píxeles y densidad; las regiones siguen la parte del mundo que queda dentro del viewport. | `IndividualMapViewportPolicyTest`, `IndividualMapViewportIntegrationTest`, `AdjacentMapRegionSelectorTest` |
| Popup de Fundación ADO | Compacto si el ancho **o** alto es menor de 760 dp; regular desde 760 × 760 dp. El corte conserva las cuatro rutas y `CONOCE MÁS` dentro del panel. | `FundacionAdoInfoContractTest`, `FundacionAdoInfoResponsiveTest` |
| Intro de Fundación ADO | Encaja su viewbox 1920 × 1080 conservando la relación 16:9 y centra el excedente horizontal o vertical. | `FundacionAdoIntroLayoutPolicyTest` |

El perfil local de Fundación Info es deliberadamente más conservador que el
global: la prueba instrumentada encontró que el diseño expandido a 600 dp de
alto ocultaba `CONOCE MÁS`. El contenido completo se mantiene compacto hasta
760 dp; el corte y ambas composiciones pasan pruebas semánticas. Ninguna regla
identifica el dispositivo y el popup de lugar conserva su corte independiente
de 500 dp.

## Superficies caracterizadas

HOME conserva las opciones Individual y Multijugador; setup mantiene las tres
tarjetas de configuración y su acción siguiente. Ambas superficies cambian
entre perfil compacto (807 × 393 dp) y regular (800 × 500 dp) dentro de la misma
composición.

Fundación Info mantiene sus cuatro títulos y el botón externo en los dos lados
del límite local: 800 × 759 dp y 800 × 760 dp. El intro comparte la misma
política de encaje entre `FundacionAdoIntro` y `FundacionAdoIntroCanvas`; las
pruebas puras comprueban 640 × 360 px y letterboxing vertical a 1280 × 800 px.

## Invariantes

- Cambia la distribución y escala necesarias por ventana; no cambian IDs,
  reglas, orden de niveles ni transición de destino.
- El mapa conserva un viewport con pan y zoom dentro de sus límites; el frame,
  roads, objetos y marcadores comparten la transformación del mundo.
- El mapa y el gameplay usan sus propios contratos de superficie; el tamaño de
  la ventana no debe crear una segunda sesión de juego.

## Validación pendiente

`ResponsiveTest` cubre cada corte compartido justo debajo, en y encima del valor
límite, la prioridad del perfil compacto y todos los tokens públicos. Las
pruebas de Fundación Info cubren los límites locales de ancho y alto justo
debajo, en y encima del corte de 760 dp. Los perfiles se calculan desde el
tamaño actual de la ventana; no dependen de una categoría de dispositivo.

El mapa tiene una composición instrumentada en superficies horizontales de
640 × 360 dp y 800 × 500 dp. El popup se comprueba a 499 y 500 dp de altura; las
pruebas semánticas mantienen visibles sus cinco niveles. Las pruebas de HOME,
setup y Fundación Info también son Compose instrumentadas. El AVD
disponible es una tableta emulada; esto no equivale a validación en teléfonos o
tabletas físicos.

Este snapshot no constituye una matriz completa de screenshots y dispositivos
físicos. Los viewports probados son contratos representativos; faltan capturas
revisadas en hardware real y cobertura de escala de texto. Registrar esas
limitaciones antes de aprobar una matriz final de dispositivos.

## Fuentes y pruebas

- [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)
- [Responsive.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/theme/Responsive.kt)
- [ResponsiveTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/theme/ResponsiveTest.kt)
- [IndividualMapViewportPolicy.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapViewportPolicy.kt)
- [IndividualMapChromeLayoutPolicy.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapChromeLayoutPolicy.kt)
- [IndividualMapChromeLayoutPolicyTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapChromeLayoutPolicyTest.kt)
- [IndividualMapViewportPolicyTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapViewportPolicyTest.kt)
- [MultiplayerSetupLayoutPolicyTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/MultiplayerSetupLayoutPolicyTest.kt)
- [MultiplayerSetupGeometryTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/MultiplayerSetupGeometryTest.kt)
- [ResponsiveSharedScreensTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/ResponsiveSharedScreensTest.kt)
- [FundacionAdoInfoResponsiveTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/FundacionAdoInfoResponsiveTest.kt)
- [FundacionAdoInfoContractTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/core/info/FundacionAdoInfoContractTest.kt)
- [FundacionAdoIntroLayoutPolicyTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/intro/FundacionAdoIntroLayoutPolicyTest.kt)
- [FundacionAdoPopupGeometry.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/info/FundacionAdoPopupGeometry.kt)
- [FundacionAdoIntroLayoutPolicy](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/intro/FundacionAdoIntroCanvas.kt)
