# ADR 0002: paquete byte-exacto del mapa ilustrado

- Estado: aceptado para el checkpoint.
- Fecha: 2026-10-06.

## Contexto

El mapa Android depende de tiles, overview, manifest, frame y artes de popup.
Cambiar formato o inventario sin una comparación exacta puede romper decode,
LOD, hit testing o ventanas de popup.

## Decisión

El iOS copia los recursos fuente byte por byte a un paquete de carpeta. Un
inventario enumera rutas, roles, bytes, hashes y dimensiones; el runtime exige
que el paquete sea exacto y XCTest decodifica imágenes y compara hashes. El
generador de Python usa sólo la biblioteca estándar y ofrece `--check`.

## Consecuencias

- Toda adición/eliminación requiere actualizar inventario, hash fijado y pruebas.
- Los tiles conservan sus carpetas LOD aunque se repitan nombres de archivo.
- Los tamaños fuente de mapa/popup se pueden auditar sin conversión.
- Los cuatro artes del selector tienen inventario y pruebas propios; no se
  atribuye esa copia al generador del mapa.

## Evidencia

[Pipeline de assets](../asset-pipeline.md), [guía de recursos](../../tools/illustrated-map-assets.md),
[renderer](<../../Aprendizaje Vial/Aprendizaje Vial/IllustratedMapRenderer.swift>).
