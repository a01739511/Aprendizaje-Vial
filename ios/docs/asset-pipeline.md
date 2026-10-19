# Pipeline de assets

## Mapa ilustrado

`ios/tools/copy_illustrated_map_assets.py` usa Python estándar y copia byte por byte los recursos versionados en `origin/main`: el bundle `android/app/src/main/assets/individual-map/tiles/illustrated/illustrated`, el frame y los artes de popup bajo `android/app/src/main/res/drawable-nodpi`. Incluye `escuela_frontal.png`, `individual_place_front_pin.png` y `escuela_manejo_pista.webp` para G9. Comprueba rutas exactas, manifest, geometría, dimensiones, tamaños y hashes antes de escribir el inventario iOS. El directorio generado se empaqueta como recurso de carpeta para preservar la estructura `lod-<n>/`.

Desde la raíz de la copia de trabajo:

```sh
python3 ios/tools/copy_illustrated_map_assets.py --check
```

Sin `--check`, el script reemplaza `IndividualMapAssets` leyendo sólo los assets del checkout actual. `--check` genera en temporal y compara todos los paths y bytes sin modificar la copia iOS. Si cambian recursos en `main`, regenera y actualiza en la misma revisión el SHA del manifest fijado en `IllustratedMapRenderer.swift`.

Inventario actual: mapa `individual-terra-illustrated-v5`, con 311 tiles en LOD −4…0, un overview, el manifest Android, un frame y tres artes del popup: 317 artefactos, además del inventario iOS. Los tiles suman 37 860 056 bytes; el overview 2 176 960 bytes; los pixels WebP ilustrados 40 037 016 bytes. El inventario registra SHA-256, bytes, dimensiones y coordenadas cuando aplican.

El arranque valida el package fuera del hilo principal; el inventario fija dimensiones, hashes y el conjunto exacto de archivos. Para las medidas de memoria/carga y límites, consulta la [guía del runtime de mapa](../tools/illustrated-map-runtime.md).

## Otros recursos

- Los cuatro PNG de selector están descritos por `MiniGameAssets/minigame-artwork-integrity.json`; XCTest compara byte count, SHA-256 y 1254×1254. No existe en `ios/tools` un generador/copiador para ellos, así que no afirmamos que puedan regenerarse con el script del mapa. El manifest de ese recurso registra que la licencia no está documentada.
- Audio usa `stroll_through_the_grand_plaza.mp3` y `button_press.wav`; XCTest valida resolución de bundle, tamaños y hashes contra Android.
- Assets vectoriales convertidos están en `ios/tools/convert_android_vectors.py`; el conversor es separado del paquete raster del mapa.

Referencias: [inventario y copier](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets/ios-illustrated-map-integrity.json>), [renderer](<../Aprendizaje Vial/Aprendizaje Vial/IllustratedMapRenderer.swift>), [script de copia](../tools/copy_illustrated_map_assets.py) y [detalle original de recursos](../tools/illustrated-map-assets.md).
