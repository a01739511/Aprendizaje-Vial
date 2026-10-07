# Versionado del marco

El paquete usa **Semantic Versioning 2.0.0**: `MAJOR.MINOR.PATCH` y, mientras
sea preliminar, una etiqueta de pre-lanzamiento. La versión fuente está en el
archivo `VERSION`.

| Parte | Se incrementa cuando… |
| --- | --- |
| `MAJOR` | Cambia o se elimina una API pública y se rompe compatibilidad. |
| `MINOR` | Se agrega una capacidad pública compatible con proyectos existentes. |
| `PATCH` | Se corrige un error o se mejora internamente sin romper compatibilidad. |
| `alpha.N`, `beta.N`, `rc.N` | Avanza una entrega preliminar; incrementa `N` en cada nueva entrega de esa etapa. |

La versión inicial para compartir es **`1.0.0-alpha.1`**: apunta a la primera
versión mayor del marco, pero la API todavía puede cambiar. Al cerrar la alfa,
se publica `1.0.0`; desde ahí se aplican los incrementos de compatibilidad de
la tabla. Una versión ya distribuida no se modifica: los consumidores reciben
la siguiente versión completa del add-on.

Referencia: [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html).
