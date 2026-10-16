# Controlador del marco

Proyecto Godot para probar visualmente el marco compartido en orientación
horizontal. La pantalla central se llama **Controlador**; las esquinas, el botón
de casa y el HUD siguen siendo elementos del marco superpuestos al minijuego,
sin reducir ni desplazar su escena. Hay un control
de esquina para cada jugador activo en cualquier modalidad multijugador,
independientemente de si juega en equipos.

En **Configurar**, selecciona primero la modalidad. En multijugador, elige y
ordena los minijuegos de la copa. La lista refleja los juegos de copa actuales
de Android: **Memorama** y **Carrera de Reacciones**. Sus escenas son
temporales; Memorama usa turnos y Carrera de Reacciones no. Después aparecen
los ajustes propios del modo elegido y, al final, los ajustes compartidos: posición
de casa y HUD, vidas, temporizador, principio informativo y su posición arriba
o abajo. El aviso aparece al iniciar cada ronda. Pulsa **Aplicar** para abrir
esa configuración. Mientras una actividad está activa, el botón cambia a
**Reiniciar copa** o **Reiniciar nivel** y se distingue en rojo; al pulsarlo,
descarta el avance y vuelve al comienzo.

En **Jugadores y personajes**, cada jugador puede elegir una textura para su
botón de esquina; si no se define, se usa la textura común. Las imágenes del
juego se recortan a la forma del botón.

En **Partida**, asigna puntos y prueba el festejo del personaje, cambia el turno,
mueve la casa a cualquiera de los cuatro bordes y el HUD arriba o abajo, cierra
cada ronda y avanza automáticamente desde la recapitulación hasta el podio; en
individual, envía aprobado o no aprobado. Cada minijuego traduce su evaluación
a 4, 3, 2 o 1 puntos por puesto; los empates comparten los puntos y saltan los
puestos ocupados. El Host valida y acumula el resultado. La recapitulación
muestra el cambio entre rondas y el podio ordena el total. Las tarjetas no
muestran puntaje durante la partida. **Vidas y tiempo** permite modificar esos
recursos. Al llegar a cero vidas o tiempo, la escena envía el resultado final
de la ronda al marco. **Avisos y eventos** permite enviar un mensaje durante
una ronda que tenga los avisos habilitados y registra los clics de las esquinas.
La recapitulación y el podio ajustan su contenido a la vista móvil y reservan
abajo el espacio táctil de la casa. Sus fondos bloquean acciones hacia el
minijuego, mientras la casa conserva prioridad. Mantén presionada la casa
durante dos segundos para cancelar y descartar el avance.

Los botones **Tablet · 1280 × 800** y **Móvil · 844 × 390** del controlador
redimensionan la ventana para revisar la interfaz en horizontal. Si el preset
no cabe en el monitor, se ajusta al espacio disponible.
La shell del marco aparece por encima del controlador, como lo haría sobre un
minijuego, y conserva prioridad táctil para la casa y los botones de esquina.

El argumento `--individual` abre el controlador en modalidad individual. Los
argumentos `--individual-pass-showcase` y `--individual-fail-showcase` abren
directamente cada variante de resultado.

Validación automatizada desde la raíz del marco:

```powershell
.\Verify-ConsumerExample.ps1
```

La validación vuelve a copiar el add-on fuente al proyecto y recorre los flujos
multiplayer e individual con Godot en modo headless.
