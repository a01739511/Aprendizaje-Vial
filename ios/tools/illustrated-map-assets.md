# iOS illustrated map resources

`copy_illustrated_map_assets.py` copies the Android illustrated map without
converting the source artwork. It reads
`android/app/src/main/assets/individual-map/tiles/illustrated/illustrated/`
and `android/app/src/main/res/drawable-nodpi/individual_map_outer_frame.png`,
then writes the exact file set under
`ios/Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets/`.

The script uses Python 3 and only the standard library; it was run with Python
3.9.6. It validates the Android manifest, every expected LOD path, the source
byte counts, WebP/PNG pixel dimensions, and the audited frame SHA-256 before
producing an inventory. It downloads no inputs and adds no package dependencies.
`ios-illustrated-map-integrity.json` records SHA-256, byte length, pixel size,
tile coordinates, and each Android LOD index hash. Tile pixel dimensions
include the source halo: 516×516 at LOD -4, 520×520 at -3, 528×528 at -2,
544×544 at -1, and 576×576 at 0. Their central tile area remains 512×512.

Run from the repository root:

```sh
python3 ios/tools/copy_illustrated_map_assets.py
python3 ios/tools/copy_illustrated_map_assets.py --check
```

The first command replaces only the generated `IndividualMapAssets` directory.
The second command regenerates into a temporary directory and compares every
relative path and byte with the checked-in package. If the source artwork
changes, regenerate the package and update the inventory SHA-256 pinned in
`IllustratedMapRenderer.swift` in the same change.

The inventory has 311 tile paths (LOD counts 2, 6, 15, 60, 228), one overview,
the Android manifest, the frame, and the two popup artworks
`escuela_frontal.png` and `individual_place_front_pin.png`: 316 artifacts in
total. The tile bytes total 23,989,158; the overview is 1,341,412 bytes; all
illustrated WebP pixels total 25,330,570 bytes. The source frame is
3,024×2,080 with SHA-256
`a788357855ecb868ed9d13eb30323c4903c9dd9c13272eebb2f9a3e6904daf29`.

The Android manifest's `totalBytes` is the sum of tile files; its overview has
a separate `totalBytes` value. An Android document reports 25,332,852 bytes,
98 more than the 25,332,754-byte source illustrated directory. The per-LOD
tile totals and overview total each match their actual files. This iOS copy
preserves the source and records actual per-file sizes rather than adopting
the discrepant documentation total.

The app copies the folder as a directory resource so duplicate tile filenames
remain in their `lod-<n>/` directories. Runtime startup reads and hashes the
package off the main thread, decodes the overview, the two LOD -4 tiles, and
the frame, then draws them. The focal XCTest also decodes every packaged WebP
and the PNG frame with Image I/O, verifies all dimensions and SHA-256 values,
and checks that there are no unlisted files.

Image I/O declares WebP metadata support from iOS 14 in the current iOS SDK
header (`CGImageProperties.h`); iOS 15 is therefore within the declared
availability range. The focal decode test was run on the available iPhone 17
Pro simulator running iOS 26.5. No iOS 15 simulator runtime was available, so
the oldest deployment runtime was not exercised here.
