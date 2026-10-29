# La Ciudad Paciente

Paquete Godot individual para la construcción Escuela de Manejo (`puntos-calma`).
Los cinco niveles conservan esta misma escena y aumentan la dificultad mediante
la velocidad, la cadencia de eventos y las ventanas de reacción. La meta de
puntos se estima una sola vez al iniciar la ronda: usa la duración del nivel,
el ritmo medio de aparición de distracciones, la ráfaga inicial y los eventos de
carretera esperados. La meta equivale al 85 % de los puntos previstos para los
obstáculos que se podrían resolver; el puntaje acumulado no vuelve a modificarla.
El resultado individual lo entrega al ActivityHost del marco compartido.


La escena y los recursos visuales parten de `origin/feature/la-ciudad-paciente`
(04deb311b28a87fb9347de0955cad3a96a3c12bb), adaptados al contrato actual del
proyecto.
