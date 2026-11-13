# Aceptación manual

Checklist para director en iPhone y iPad físicos. Las pruebas automatizadas no sustituyen estos pasos; registrar dispositivo/OS y resultado al ejecutarlos.

La matriz [PS‑16](acceptance-matrix.md) conecta cada recorrido con sus fuentes
Android, pruebas iOS, dueño de implementación y guía correspondiente.

- [ ] Instalar build DEBUG en iPhone y iPad; confirmar que sólo entra a landscape en ambos sentidos.
- [ ] Ver la intro completa, incluido frame blanco final, y comprobar que HOME aparece con el fade y acepta acciones una sola vez.
- [ ] En HOME, revisar adaptación a pantalla, Individual, Multijugador, INFO y toggle de música; confirmar que Tienda, Guardar y Login no aparecen.
- [ ] Abrir INFO, comprobar que conserva la pantalla anterior al cerrar y que la acción externa/fallback no deja un overlay bloqueado.
- [ ] Abrir el mapa individual, esperar su estado listo, probar pan/pinch y verificar el indicador agregado `X/10`; abrir G2 y G9 y revisar arte, nombres y cinco niveles.
- [ ] Completar niveles en orden con el host disponible; confirmar que cancelación/error no suben progreso y que el estado desaparece al terminar la ejecución.
- [ ] Probar setup compacto y en iPad: proporción interna de tarjetas, selectores, puntero de equipos, slider de rondas, botón Siguiente, modal de nombres, campos de roster y regreso sin guardar.
- [ ] Probar selector en iPhone y iPad: tamaño de tarjetas, marcador animado de orden, desplazamiento/fades/indicador cuando haya más juegos, ayuda contextual al tocar Jugar desactivado y estados durante la transición.
- [ ] Probar setup con 2/3/4 jugadores, equipos activados/desactivados, nombres personalizados, selección de rondas disponibles y orden/nombre del roster.
- [ ] Iniciar niveles individuales de G2 y G9, y jugar Memorama y Carrera de Reacciones en copa; comprobar que Godot presenta el contenido seleccionado, que iOS no añade un botón nativo «Volver» y que conserva la casita propia del juego para salir.
- [ ] En Carrera de Reacciones, completar las cinco subrondas, confirmar el avance consecutivo del indicador, la reducción del tiempo de reacción y de espera, los coches con el color de cada esquina, los nombres legibles y la animación de puntos en cada frenado correcto; confirmar que se oye la música junto a los efectos.
- [ ] Completar y cancelar partidas individuales: sólo un COMPLETED válido acredita nivel; un resultado fallido/cancelado no cambia el progreso.
- [ ] Completar y reprobar un nivel individual: el minijuego debe quedarse congelado bajo el popup, sin parpadeo o fondo blanco; casita, bocina y HUD deben desaparecer con su transición. Cambiar la bocina en Godot y en la app, y confirmar que ambos estados y el audio coinciden.
- [ ] Cambiar la bocina repetidas veces en ambas direcciones antes de entrar y al salir de Godot; confirmar que el estado final, el icono y el audio coinciden al volver a cada pantalla.
- [ ] Ejecutar una copa completa: contenido y controles Godot, recap de cada ronda, podio, botón de salida y datos terminales aceptados por iOS; confirmar regreso a HOME sin Tienda ni Guardar/Login.
- [ ] Verificar música detenida en gameplay, pausa de app y recuperación de interrupción con el track/posición correctos.
- [ ] Terminar la app desde el sistema y relanzarla: una composición nueva debe mostrar valores iniciales; no debe asumirse que el sistema fuerza callbacks de cleanup en force-quit.

Estado de aceptación física actual: pendiente del director. La compilación y el arranque en simulador no sustituyen la revisión de gameplay, audio y tacto en dispositivos físicos.
