# Android asset tools

Estos scripts preparan SVGs de marca para los recursos Android. No forman parte del build automático y no deben recibir rutas absolutas específicas de una máquina.

Ejecutar desde `android/` con un directorio de entrada explícito:

```powershell
node tools/clean_brand_svgs.mjs path/to/source
node tools/rebuild_logo_clean.mjs path/to/source logo.svg logo_limpio.svg
```

Si no se proporciona la carpeta, los scripts buscan `android/assets/source`. Esa carpeta no se crea ni se versiona hasta que existan assets fuente autorizados.
