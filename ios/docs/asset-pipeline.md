# Pipeline de assets

## Mapa ilustrado

`ios/tools/copy_illustrated_map_assets.py` usa Python estándar y copia byte por byte desde el bundle Android ilustrado, el frame y los dos artes que usa el popup (`escuela_frontal.png`, `individual_place_front_pin.png`). Comprueba rutas exactas, manifest, geometría, dimensiones, tamaños y hashes antes de escribir el inventario iOS. El directorio generado se empaqueta como recurso de carpeta para preservar la estructura `lod-<n>/`.

Desde la raíz de la copia de trabajo:

```sh
python3 ios/tools/copy_illustrated_map_assets.py
python3 ios/tools/copy_illustrated_map_assets.py --check
```

El primer comando reemplaza `IndividualMapAssets`; ejecútalo sólo al regenerar el paquete deliberadamente. `--check` genera en temporal y compara todos los paths y bytes sin modificar la copia iOS. Si cambian recursos, regenera y actualiza en la misma revisión el SHA del manifest fijado en `IllustratedMapRenderer.swift`.

Inventario actual: 311 tiles en LOD −4…0, un overview, el manifest Android, un frame y dos artes del popup: 316 artefactos, además del inventario iOS. Los tiles suman 23 989 158 bytes; el overview 1 341 412 bytes; los pixels WebP ilustrados 25 330 570 bytes. Los PNG del frame/popup se contabilizan aparte. El inventario registra SHA-256, bytes, dimensiones y coordenadas cuando aplican.

La prueba XCTest decodifica cada WebP y PNG, comprueba dimensiones, hashes y que no haya archivos sin listar. El arranque valida el package fuera del hilo principal; para las medidas de memoria/carga y límites, consulta la [guía del runtime de mapa](../tools/illustrated-map-runtime.md).

## Otros recursos

- Los cuatro PNG de selector están descritos por `MiniGameAssets/minigame-artwork-integrity.json`; XCTest compara byte count, SHA-256 y 1254×1254. No existe en `ios/tools` un generador/copiador para ellos, así que no afirmamos que puedan regenerarse con el script del mapa. El manifest de ese recurso registra que la licencia no está documentada.
- Audio usa `stroll_through_the_grand_plaza.mp3` y `button_press.wav`; XCTest valida resolución de bundle, tamaños y hashes contra Android.
- Assets vectoriales convertidos están en `ios/tools/convert_android_vectors.py`; el conversor es separado del paquete raster del mapa.

Referencias: [inventario y copier](<../Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets/ios-illustrated-map-integrity.json>), [renderer](<../Aprendizaje Vial/Aprendizaje Vial/IllustratedMapRenderer.swift>), [script de copia](../tools/copy_illustrated_map_assets.py) y [detalle original de recursos](../tools/illustrated-map-assets.md).
