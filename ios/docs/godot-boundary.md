# Integración Godot

## Arquitectura

`AprendizajeVialApplicationDelegate` deja que `GDTApplicationDelegate` inicialice el runtime una sola vez durante el lanzamiento productivo. En los UI tests, los argumentos de dependencias de prueba omiten la inicialización de Godot. Al entrar al gameplay, `ContentView` monta un único `GDTViewController` detrás de la intro blanca y espera su duración completa antes de mostrar la ruta Godot. La transición coordina ese prewarm visual con la cobertura de audio, y luego disuelve la marca sobre el motor. Al retirar el controlador del árbol nativo, Godot detiene el renderizado; la aplicación conserva el mismo controlador para la siguiente partida. La salida del juego se controla con la casita de la interfaz Godot; la capa nativa sólo muestra mensajes de estado y deja pasar los toques al motor.

`GodotIndividualGameplayHostCoordinator` y `GodotCupGameplayHostCoordinator` implementan los seams existentes (`GameplayHosting` y `CupGameplayHosting`). Entregan contextos versión 1 y filtran resultados por versión, sesión, juego y estado de entrega. Individual sólo acredita nivel cuando el resultado válido termina con `passed != false`. La copa envía la lista de rondas al framework Godot, que ejecuta las partidas, muestra los recaps y el podio compartidos, y entrega a Swift puntos, IDs completados y entradas del podio antes de volver a HOME.

El protocolo reside en `GodotProtocolBridge.gd`, un autoload añadido a `project.binary` en la copia de build. Reproduce la interfaz Android `AprendizajeVialProtocol` (`start_game`, `cancel_game`, `hostReady`, `publishResult`) y sincroniza el audio con la app mediante `AUDIO_STATE` y `AUDIO_ENABLED_REQUEST`. Swift escribe solicitudes/resultados y el estado de audio en `Documents`; Godot consume el mailbox desde `user://`. El host del proyecto Godot informa `hostReady` después de precargar y calentar las escenas del catálogo; el puente mantiene `START` pendiente hasta recibir esa señal. El build compila el puente a bytecode `.gdc` con el editor Godot 4.7.2 y agrega ese bytecode junto con el `.gd.remap` al PCK. La copia de `la-ciudad-paciente.pck` se reconstruye con offsets y MD5 actualizados, sin editar el PCK o las fuentes Android.

## Runtime y artefactos

El build enlaza estáticamente `libgodot.a` y `libMoltenVK.a`, y empaqueta `<nombre del ejecutable>.pck` (en esta app, `Aprendizaje Vial.pck`). Usa Godot 4.7.2, la misma versión que exportó el PCK Android. El editor también debe estar instalado para compilar el puente; se detecta como `godot` en `PATH` o `/Applications/Godot.app/Contents/MacOS/Godot`, y `GODOT_EDITOR` permite indicar otra ruta. La plantilla oficial local es `ios/.build/Godot/ios.zip` o la instalada en `~/Library/Application Support/Godot/export_templates/4.7.2.stable/ios.zip`; se valida su SHA-256 antes de extraerla.

La fuente empaquetada es `android/app/src/main/assets/godot/la-ciudad-paciente.pck`, SHA-256 `ec581be95ef64baa22e6670c9a7300c55cdd86e905c87a2ede684dc1639d5a92`. El PCK mide 38,550,796 bytes y está exportado con Godot 4.7.2 (formato v4). Incluye el Framework `1.4.0-alpha.35`, las escenas individuales de La Ciudad Paciente y Cruza La Calle, y las escenas compartidas del host. Puntos de calma conserva su popup de resultado sobre el minijuego congelado y su meta fija calculada al inicio para aproximadamente 85 % de aciertos; ahora reproduce música y tres efectos desde el audio compartido. Cruza La Calle ocupa G2 (ESCUELA), ofrece cinco niveles, escala la distancia a 16, 24, 28, 36 y 40 cruces en total, aumenta tráfico y obstáculos por nivel, comparte las tres vidas del HUD ubicado arriba y no usa temporizador. En G2, la música proporcionada para Cruza La Calle se integra en el PCK con bus limitado, ganancia calibrada y el control Master del marco. El build agrega el autoload iOS en una copia bajo DerivedData y valida este hash antes de prepararla, por lo que ambos minijuegos se incluyen en el runtime iOS.

La plantilla 4.7.2 distribuye una biblioteca de simulador etiquetada universal que contiene sólo `x86_64`. El simulador Apple Silicon exige arm64, por lo que `build_godot_ios_simulator_arm64.sh` compila esa slice desde la fuente Godot 4.7.2 con SCons y el build phase la combina con la slice x86_64. El dispositivo usa la biblioteca oficial `ios-arm64`. No se cambia la plataforma Mach-O de una biblioteca de dispositivo para hacerla pasar por simulador.

`GodotRuntimeBridge.mm` implementa los símbolos SDL que la plantilla necesita y hooks vacíos para plugins Apple nativos; el protocolo de esta app está implementado en GDScript, no como un plugin iOS. `-ObjC` no se fuerza al enlazar, ya que el template archiva otro `_main` de su app SwiftUI de ejemplo.

## Límites del producto

La integración no añade tienda, inicio de sesión, backend, sincronización o almacenamiento persistente. Las implementaciones `Placeholder*HostCoordinator` y las vistas blancas de gameplay sólo se usan al lanzar los UI tests con dependencias de prueba. En builds normales Debug/Release se usan los hosts Godot.

## Referencias

- [Hosts nativos](<../Aprendizaje Vial/Aprendizaje Vial/GodotGameplayHost.swift>), [bridge del runtime](<../Aprendizaje Vial/Aprendizaje Vial/GodotRuntimeBridge.mm>) y [autoload](<../Aprendizaje Vial/Aprendizaje Vial/GodotProtocolBridge.gd>).
- [Preparación de runtime](../tools/prepare_godot_ios_runtime.sh), [construcción de slice arm64](../tools/build_godot_ios_simulator_arm64.sh) y [reconstrucción del PCK](../tools/patch_godot_ios_pack.py).
- Contrato Android de mensajes en `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameContracts.kt` (ruta textual del mismo `origin/main`).
