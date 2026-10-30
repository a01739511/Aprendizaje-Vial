# La Ciudad Paciente

Paquete Godot individual para la construcción Escuela de Manejo (`puntos-calma`).
Los cinco niveles conservan esta misma escena y aumentan la dificultad mediante
la velocidad, la cadencia de eventos y las ventanas de reacción. La meta de
puntos se estima una sola vez al iniciar la ronda con la duración, el ritmo medio
de aparición de distracciones, la ráfaga inicial y los eventos de carretera
esperados. Equivale al 85 % de los puntos previstos y permanece fija durante la
partida; sólo aumenta el puntaje obtenido. El resultado individual lo entrega al
ActivityHost del marco compartido.

La música comienza con la ronda; los efectos cubren frenado, aparición y
deslizamiento de distracciones. El marco comparte el control de silencio.


La escena y los recursos visuales parten de `origin/feature/la-ciudad-paciente`
(04deb311b28a87fb9347de0955cad3a96a3c12bb), adaptados al contrato actual del
proyecto.
