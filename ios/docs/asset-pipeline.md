# Pipeline de assets

## Mapa ilustrado

`ios/tools/copy_illustrated_map_assets.py` usa Python estándar y copia byte por byte el mapa ilustrado, el frame y los artes del popup desde Android. La referencia actual es `android/mapa-unido-finales` en `9f924a2`; además de `escuela_frontal.png` y `individual_place_front_pin.png`, incorpora `escuela_manejo_pista.webp` para G9. Comprueba rutas exactas, manifest, geometría, dimensiones, tamaños y hashes antes de escribir el inventario iOS. El directorio generado se empaqueta como recurso de carpeta para preservar la estructura `lod-<n>/`.

Desde la raíz de la copia de trabajo:

```sh
python3 ios/tools/copy_illustrated_map_assets.py --android-root /ruta/a/android/mapa-unido-finales
python3 ios/tools/copy_illustrated_map_assets.py --check --android-root /ruta/a/android/mapa-unido-finales
```

El primer comando reemplaza `IndividualMapAssets`; ejecútalo sólo al regenerar el paquete deliberadamente. `--check` genera en temporal y compara todos los paths y bytes sin modificar la copia iOS. Si cambian recursos, regenera y actualiza en la misma revisión el SHA del manifest fijado en `IllustratedMapRenderer.swift`.

Inventario actual: mapa `individual-terra-illustrated-v4`, con 311 tiles en LOD −4…0, un overview, el manifest Android, un frame y tres artes del popup: 317 artefactos, además del inventario iOS. Los tiles suman 36 925 320 bytes; el overview 2 120 620 bytes; los pixels WebP ilustrados 39 045 940 bytes. El inventario registra SHA-256, bytes, dimensiones y coordenadas cuando aplican.

El arranque valida el package fuera del hilo principal; el inventario fija dimensiones, hashes y el conjunto exacto de archivos. Para las medidas de memoria/carga y límites, consulta la [guía del runtime de mapa](../tools/illustrated-map-runtime.md).

## Otros recursos

- Los cuatro PNG de selector están descritos por `MiniGameAssets/minigame-artwork-integrity.json`; XCTest compara byte count, SHA-256 y 1254×1254. No existe en `ios/tools` un generador/copiador para ellos, así que no afirmamos que puedan regenerarse con el script del mapa. El manifest de ese recurso registra que la licencia no está documentada.
- Audio usa `stroll_through_the_grand_plaza.mp3` y `button_press.wav`; XCTest valida resolución de bundle, tamaños y hashes contra Android.
- Assets vectoriales convertidos están en `ios/tools/convert_android_vectors.py`; el conversor es separado del paquete raster del mapa.

Referencias: [inventario y copier](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets/ios-illustrated-map-integrity.json>), [renderer](<../Aprendizaje Vial/Aprendizaje Vial/IllustratedMapRenderer.swift>), [script de copia](../tools/copy_illustrated_map_assets.py) y [detalle original de recursos](../tools/illustrated-map-assets.md).
