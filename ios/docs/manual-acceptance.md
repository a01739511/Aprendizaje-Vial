# Aceptación manual

Checklist para director en iPhone y iPad físicos. Las pruebas automatizadas no sustituyen estos pasos; registrar dispositivo/OS y resultado al ejecutarlos.

La matriz [PS‑16](acceptance-matrix.md) conecta cada recorrido con sus fuentes
Android, pruebas iOS, dueño de implementación y guía correspondiente.

- [ ] Instalar build DEBUG en iPhone y iPad; confirmar que sólo entra a landscape en ambos sentidos.
- [ ] Ver la intro completa, incluido frame blanco final, y comprobar que HOME aparece con el fade y acepta acciones una sola vez.
- [ ] En HOME, revisar adaptación a pantalla, Individual, Multijugador, INFO y toggle de música; confirmar que Tienda, Guardar y Login no aparecen.
- [ ] Abrir INFO, comprobar que conserva la pantalla anterior al cerrar y que la acción externa/fallback no deja un overlay bloqueado.
- [ ] Abrir el mapa individual, esperar su estado listo, probar pan/pinch, seleccionar G2 y verificar popup y cinco niveles.
- [ ] Completar niveles en orden con el host disponible; confirmar que cancelación/error no suben progreso y que el estado desaparece al terminar la ejecución.
- [ ] Probar setup con 2/3/4 jugadores, equipos activados/desactivados, selección de 1/2 rondas disponibles y orden de roster.
- [ ] Iniciar copa y verificar placeholder. Probar Finalizar → setup y Back → HOME como destinos distintos.
- [ ] Verificar música detenida en gameplay, pausa de app y recuperación de interrupción con el track/posición correctos.
- [ ] Terminar la app desde el sistema y relanzarla: una composición nueva debe mostrar valores iniciales; no debe asumirse que el sistema fuerza callbacks de cleanup en force-quit.

Estado de aceptación física actual: pendiente del director. Las pruebas automatizadas de PS‑15 sólo validan documentación, recursos y generación DocC.
