# Versionado del marco

El paquete usa **Semantic Versioning 2.0.0**: `MAJOR.MINOR.PATCH` y, mientras
sea preliminar, una etiqueta de pre-lanzamiento. La versión fuente está en el
archivo `VERSION`.

## Versión vigente

El paquete de referencia para esta entrega es **`1.4.0-alpha.35`**:
`MAJOR=1`, `MINOR=4`, `PATCH=0` y la entrega preliminar número 35 de esta
línea. La etiqueta `alpha` indica que el marco aún está en validación. Si se
cierra esta línea sin otro cambio de compatibilidad, su versión estable será
`1.4.0`.

| Parte | Se incrementa cuando… |
| --- | --- |
| `MAJOR` | Cambia o se elimina una API pública y se rompe compatibilidad. |
| `MINOR` | Se agrega una capacidad pública compatible con proyectos existentes. |
| `PATCH` | Se corrige un error o se mejora internamente sin romper compatibilidad. |
| `alpha.N`, `beta.N`, `rc.N` | Avanza una entrega preliminar; incrementa `N` en cada nueva entrega de esa etapa. |

Incrementa `MAJOR`, `MINOR` o `PATCH` según el cambio descrito en la tabla.
Mientras siga en alfa, incrementa también `alpha.N` para cada entrega de la
misma línea. Una versión ya distribuida no se modifica: los consumidores
reciben la siguiente versión completa del add-on.

Referencia: [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html).
