# Historial de cambios

## 1.4.0-alpha.35 — 2026-10-15

- Cada escena integra el marco mediante un único conector y envía su resultado
  final tipado; se retiraron el contrato antiguo y las rutas de conversión
  duplicadas.
- El minijuego asigna puntos multiplayer por puesto: 4, 3, 2 o 1. El Host
  valida cada entrega antes de acumularla; los empates comparten puntos y
  saltan puestos.
- Individual entrega aprobado/no aprobado. Las tarjetas no muestran puntos
  durante la ronda; la recapitulación y el podio conservan el puntaje oficial.
- Memorama se migró al contrato común; se reorganizó el controlador y se
  actualizaron la guía, el versionado y la sincronización de paquetes.

## 1.4.0-alpha.34 — 2026-10-14

- La casa recibe el gesto sostenido durante la recapitulación sin que la vista lo intercepte.
- La recapitulación cuenta los puntos mientras ordena las filas sin cruzarlas ni superponerlas.
- Mantiene en 2 segundos el anillo de cancelación de la casa.
- Recupera los tonos del patrón y la cortina de equipos Android en el podio, manteniendo el fondo oscuro de la recapitulación.
- El acento rojo de principios ocupa la guía izquierda completa y conserva el recorte redondeado.

## 1.4.0-alpha.33 — 2026-10-14

- La recapitulación suma los puntos y reordena a jugadores o equipos por total;
  después avanza automáticamente a la ronda siguiente.
- La casa recibe entrada táctil también sobre la recapitulación y cancela tras
  una pulsación sostenida de exactamente 2 segundos.
- El acento rojo de la notificación llena el alto y el borde izquierdo del
  contenedor, que recorta su contenido durante la animación.
- El podio conserva los colores y la transparencia de los vectores Android; se
  quitaron capas de exportación y filtros de saturación ajenos al original.

## 1.4.0-alpha.32 — 2026-10-14

- Emite `active_connector_changed` en cada ronda para que el consumidor
  reconecte sus controles después de la recapitulación.
- Reserva la franja inferior de la recapitulación móvil para la casa y compacta
  encabezados y puntajes.
- Mantiene la casa por encima de recapitulación y podio en dibujo y prioridad
  táctil; las pantallas finales también bloquean clics hacia el minijuego.
  Restaura la capa de la casa al volver al juego.

## 1.4.0-alpha.31 — 2026-10-14

- Gira el ícono de cada botón de esquina con la orientación de la tarjeta del
  jugador correspondiente.
- Añade personajes al recap y replica el podio Android como tablero de
  resultados, clasificación, iconos de movilidad y nombres con elipsis.
- El podio y el recap ya no usan texturas de tarjetas saturadas ni fondos
  coloreados por participante.
- `round_recap_presented` se emite cuando termina la entrada visual del recap.
- Coordina la salida de los elementos del marco, el fade de pantalla y la
  aparición de la casa abajo en recapitulación, podio y resultado individual.
- Reduce a 2 segundos la pulsación sostenida de la casa para volver al inicio.

## 1.4.0-alpha.30 — 2026-10-14

- Gira el ícono de cada botón de esquina con la orientación de la tarjeta del
  jugador correspondiente.
- Añade personajes al recap y replica el podio Android con cortinas, bases,
  personajes ascendentes, partículas y nombres truncados con elipsis.
- Coordina la salida de los elementos del marco, el fade de pantalla y la
  aparición de la casa abajo en recapitulación, podio y resultado individual.
- Reduce a 2 segundos la pulsación sostenida de la casa para volver al inicio.

## 1.4.0-alpha.29 — 2026-10-14

- Combina en una transición la entrada de las tarjetas y el movimiento causado
  por mostrar u ocultar otros componentes.
- Añade el catálogo temporal de copa de Android: Memorama y Carrera de
  Reacciones, con selección y orden de rondas.
- Convierte criterios internos o lugares a puntos de copa, con empates
  compartidos, recapitulación por ronda y podio acumulado.
- Integra las insignias y personajes del podio y ajusta los resultados para
  pantallas móviles horizontales.

## 1.4.0-alpha.28 — 2026-10-14

- Aleja ligeramente los íconos del vértice de cada esquina, conservando su
  orientación diagonal de 45° y la separación del borde punteado.

## 1.4.0-alpha.27 — 2026-10-14

- Al iniciar cada ronda, todos los componentes compartidos visibles entran con
  la misma animación que usa el marco al mostrarlos durante la partida; los que
  comienzan ocultos permanecen ocultos.
- Desplaza más los íconos de esquina, en diagonal de 45° hacia el vértice de la
  esquina para alejarlos del borde punteado.

## 1.4.0-alpha.26 — 2026-10-14

- Adapta el aviso de principio a la identidad visual de la app con fondo
  violeta, texto blanco y acento rojo, manteniendo su tamaño y animación.
- Agranda los íconos de los botones de esquina y los acerca al centro circular,
  separándolos del borde punteado.

## 1.4.0-alpha.25 — 2026-10-14

- Corrige la apertura del aviso de principio: parte de un contenedor estrecho
  centrado y estira un único panel horizontalmente, arrastrando sus extremos.
  Mantiene fija la altura y usa un solo contorno redondeado, sin juntas entre
  piezas.

## 1.4.0-alpha.23 — 2026-10-14

- Añade un ícono SVG transparente opcional al área visible central de cada
  botón de esquina. Se configura por jugador o con un recurso común.
- Incluye cuatro vectores SVG provisionales tomados de los íconos de selección
  de la app Android. El controlador permite ciclarlos por jugador.

## 1.4.0-alpha.22 — 2026-10-14

- Configura por ronda el aviso de principio arriba o abajo. El aviso automático
  aparece al comenzar la ronda y su ciclo completo dura 2.25 s: el contenedor se
  revela y se oculta desde el centro sin escalar su contenido.

## 1.4.0-alpha.21 — 2026-10-13

- Amplía la reubicación de casa y HUD de 0.15 s a 0.45 s por defecto. La
  transición completa usa 1.5 veces la duración centralizada; cada tramo del
  fundido y el desplazamiento del control compañero duran 0.225 s.

## 1.4.0-alpha.20 — 2026-10-13

- Al mover la casa o el HUD, el control solicitado hace fundido de salida y
  entrada; si la nueva posición afecta al otro, este se desplaza suavemente.

## 1.4.0-alpha.19 — 2026-10-13

- Acerca las etiquetas al contorno de los cuartos de círculo; calcula su margen
  desde la orientación tangencial del perfil y el radio visible del botón.
- Conserva el fundido de reubicación de casa y HUD a la mitad de la duración
  compartida (0.15 s por defecto).

## 1.4.0-alpha.18 — 2026-10-13

- Acelera a la mitad el fundido al reubicar la casa o el HUD de vidas y tiempo
  (0.15 s por defecto). La pulsación de tres segundos para cancelar no cambia.

## 1.4.0-alpha.17 — 2026-10-13

- Separa proporciones por viewport: 24 % para móvil (<600 px de borde corto)
  y 22 % para tableta.
- Acerca las etiquetas a las esquinas calculando el contorno rotado; evita
  reservar como margen vacío todo el cuadrado del botón.
- Reduce el HUD en móviles sin alterar su escala de tableta.

## 1.4.0-alpha.16 — 2026-10-13

- Da prioridad visual y táctil a la shell sobre la escena anfitriona; los
  botones de esquina y la casa reciben los toques antes que sus controles.
- Aumenta 9 % los botones de esquina, compacta vidas/tiempo a 44 unidades de
  alto y reduce la casa a un diámetro adaptable de 60–72.
- Reduce y separa las tarjetas de jugador en pantallas horizontales cortas para
  evitar cruces con botones, casa y HUD.

## 1.4.0-alpha.15 — 2026-10-13

- Aumenta el límite independiente de cada botón de esquina de 5 a 7.5 clics
  por segundo y mide el intervalo con precisión de microsegundos.

## 1.4.0-alpha.14 — 2026-10-13

- Mantiene la GUI como capa superpuesta: casa, HUD y perfiles ya no reducen
  ni desplazan la región del minijuego; solo se consideran los márgenes seguros
  de la pantalla.
- Congela vidas y timer al agotarse cualquiera de los dos y notifica al
  minijuego para que envíe el resultado final de la ronda.
- Documenta que cada minijuego convierte su evaluación a puntos enteros; el
  marco los acumula y ordena el podio sin normalizar escalas.
- Fija la orientación horizontal en los proyectos Godot de referencia y la
  establece como requisito de integración.

## 1.4.0-alpha.13 — 2026-10-13

- Añade al conector solicitudes para mover la casa a cualquiera de los cuatro
  bordes y el HUD de vidas/tiempo arriba o abajo durante una ronda.
- Anima cada cambio con fundido de salida y entrada usando la duración común;
  publica también la nueva área disponible del minijuego.
- Incluye nombres visibles de jugadores en `RoundContext` y facilita leerlos
  desde el conector.
- Alinea la pulsación larga de la casa con los tres segundos acordados.

## 1.4.0-alpha.12 — 2026-10-13

- Reduce el desplazamiento visible del personaje de festejo y aumenta ligeramente
  la duración de cada tramo de su animación.
- Al ocultar los botones de esquina, desplaza las tarjetas de jugador hacia los
  bordes con una transición sincronizada; al mostrarlos, las devuelve a su sitio.
- Aclara que la duración compartida controla la aparición y ocultamiento de
  tarjetas, HUD y botones, no el festejo ni la casa.

## 1.4.0-alpha.11 — 2026-10-13

- El festejo inicia completamente fuera del viewport y entra y sale solo mediante
  movimiento; se quitó el recorte direccional que simulaba su aparición.
- Los botones de esquina usan tweens de Godot para entrar y salir en diagonal;
  un cambio de tamaño conserva la transición en curso.
- Reduce el control de casa a 94 px (65 % de su diámetro anterior) y ajusta el
  espacio reservado en el área de juego.
- Alinea casa y HUD en una sola fila centrada cuando comparten arriba o abajo;
  comprime el HUD para evitar traslapes en viewports estrechos.
- Quita del controlador temporal la sección y etiqueta de contexto. El contrato
  `RoundContext` sigue disponible para los minijuegos.

## 1.4.0-alpha.10 — 2026-10-13

- Separada la disponibilidad técnica del marco de la selección de componentes
  por ronda: el marco reporta todos los componentes disponibles y cada minijuego
  declara cuáles usa mediante `selected_shared_components`.
- El controlador muestra esta selección con claridad y abre el control de
  visibilidad apuntando primero a los botones de esquina para facilitar la
  prueba de su animación diagonal.
- Centralizada la transición de componentes compartidos en 0.3 s por defecto.

## 1.4.0-alpha.9 — 2026-10-13

- El juego puede proporcionar una textura común para los botones de esquina y
  una textura distinta por jugador; el controlador permite escogerlas. La
  shell recorta las texturas a la forma de cuarto de círculo.

## 1.4.0-alpha.8 — 2026-10-13

- Los botones de esquina entran y salen en diagonal hacia su esquina, al mismo
  tiempo y con la duración centralizada de la ronda.
- Al presionar un botón se ocultan sus sombras y aparece un oscurecimiento sutil;
  el efecto termina al soltarlo y no mueve el botón.

## 1.4.0-alpha.7 — 2026-10-13

- El personaje de festejo ahora se revela desde el borde interior de la tarjeta,
  sube por completo hacia el centro y queda unido al recuadro. Un recorte
  direccional impide que aparezca por el lado exterior.

## 1.4.0-alpha.6 — 2026-10-13

- El festejo ahora se desplaza en diagonal a 45° hacia el centro desde cada
  esquina.
- Evita duplicar el control de casa al reiniciar o cambiar de actividad.
- Aclara que los botones de esquina pueden mostrarse y ocultarse durante la
  partida con la transición configurada para esa ronda.

## 1.4.0-alpha.5 — 2026-10-13

- En rondas con turnos, limita la celebración al jugador activo y a su esquina
  y textura individual. Los resultados agregados ya no atribuyen festejos a
  integrantes de un equipo sin identificar quién anotó.

## 1.4.0-alpha.4 — 2026-10-13

- Permite habilitar por ronda tarjetas, botones de esquina, festejos y HUD;
  cada componente habilitado puede iniciar oculto y animarse al mostrarse.
- Permite desactivar por ronda las notificaciones de principios y agrega
  fundido de entrada y salida.
- Reduce el festejo, lo hace salir desde la tarjeta hacia el área de juego, sin
  pausa entre entrada y salida, y lo coloca detrás de la tarjeta.

## 1.4.0-alpha.3 — 2026-10-13

- Conecta el festejo de puntos con la shell compartida. El personaje aparece
  encima de la tarjeta del jugador y detrás del botón de esquina.

## 1.4.0-alpha.2 — 2026-10-13

- Reorganiza el controlador de ejemplo: primero se elige modalidad, luego se
  muestran los ajustes específicos y al final los compartidos.
- Muestra un control de esquina por cada jugador activo en cualquier partida
  multijugador, haya equipos o no; no muestra controles en asientos vacíos ni
  actividades individuales.

## 1.4.0-alpha.1 — 2026-10-13

- Permite ubicar el HUD compartido de vidas y tiempo arriba o abajo, con abajo
  como opción predeterminada. Si comparte borde con la casa, organiza ambos
  controles juntos para evitar superposición.

## 1.3.0-alpha.2 — 2026-10-13

- Rediseña el HUD de vidas y tiempo, la notificación de principios y las
  tarjetas de jugadores con la paleta ADO, bordes redondeados, relieve y
  acentos rojos o morados según la esquina.
- Sustituye el ícono de casa por una versión SVG fiel al `VectorDrawable` de
  Android; la pulsación sostenida para volver al inicio ahora dura un segundo.

## 1.3.0-alpha.1 — 2026-10-13

- Añade un contador común de vidas y un temporizador de ronda, configurables
  por definición y controlables desde el conector. La decisión de aprobar o
  terminar sigue a cargo del minijuego.
- Añade el aviso pequeño y no interactivo «Principio a desarrollar» al inicio
  de cada ronda, más una API para solicitar avisos desde el minijuego.
- Convierte el resultado individual en una ventana común con «Aprobado» o
  «No aprobado» y un botón para regresar al mapa.

## 1.2.0-alpha.1 — 2026-10-13

- Añade cuatro controles interactivos de esquina al shell multijugador; cada
  uno limita clics, emite la identidad del asiento y mantiene el cambio de
  tonalidad solo mientras se presiona, sin desplazarse ni dejar efecto posterior.
- No crea esos controles para actividades individuales.

## 1.1.0-alpha.1 — 2026-10-08

- Permite que la plataforma asigne asiento y equipo explícitos, conservando los
  valores predeterminados anteriores para consumidores existentes.
- Pasa nivel, dificultad, semilla, lugar, roster y destinatarios de marcador en
  el contexto de cada ronda.
- Añade consultas del conector para jugadores y destinatarios de puntuación.

## 1.0.0-alpha.1 — 2026-10-06

- Primera entrega alfa para integrar el marco en proyectos de minijuego.
- Incluye contratos de actividad, jugadores, equipos, turnos, resultados y GUI compartida.
