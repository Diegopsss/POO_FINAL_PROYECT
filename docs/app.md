# Paquete `app`

Aplicación de escritorio en **JavaFX** que demuestra la librería: abrir un WAV/MP3, ver la forma de onda, seleccionar con el mouse, editar con deshacer/rehacer, aplicar efectos, mezclar con otro archivo, escuchar y exportar con compresión.
Es solo la capa de **presentación**: no procesa audio por sí misma, conecta botones con clases de `io`, `edit`, `effects`, `mix`, `compression`, `playback` y `analysis`.

**Revisa:** Alejandro

## Diagrama de clases

```mermaid
classDiagram
    class Application {
        <<JavaFX>>
    }
    class Region {
        <<JavaFX>>
    }
    class VBox {
        <<JavaFX>>
    }
    class AudioFlexApp {
        -AudioDocument document
        -CommandHistory history
        -Clipboard clipboard
        -AudioPlayer player
        -WaveformView waveform
        +start(Stage)
        +stop()
        -runCommand(EditCommand)
        ~openFile(Path)
    }
    class WaveformView {
        -Canvas canvas
        -int selectionStart
        -int selectionEnd
        +setBuffer(AudioBuffer)
        +select(int, int)
        +setPlayheadSeconds(double)
    }
    class MixPanel {
        -Supplier currentAudio
        -Consumer onMixed
    }
    class EffectOption {
        <<enumeration>>
        GAIN
        FADE_IN
        ECHO
        RADIO
        +create(double) AudioEffect
    }
    class Launcher {
        +main(String[])$
    }
    Application <|-- AudioFlexApp
    Region <|-- WaveformView
    VBox <|-- MixPanel
    AudioFlexApp *-- WaveformView
    AudioFlexApp *-- MixPanel
    AudioFlexApp ..> EffectOption : llena el ComboBox
    Launcher ..> AudioFlexApp : main()
```

(`EffectOption` tiene 10 constantes; en el diagrama solo se muestran algunas.)

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioFlexApp.java` | Ventana principal: menús, barra de herramientas, pestañas y toda la conexión con la librería. |
| `WaveformView.java` | Componente que dibuja la onda y permite seleccionar arrastrando el mouse. |
| `EffectOption.java` | Catálogo (enum) de los efectos que ofrece la interfaz y cómo crear cada uno. |
| `MixPanel.java` | Pestaña "Mezcla": combina el audio abierto con un segundo archivo. |
| `Launcher.java` | `main` para ejecutar la app desde IntelliJ sin configurar módulos. |

## Cómo ejecutar la app

```bash
./mvnw javafx:run          # macOS / Linux
mvnw.cmd javafx:run        # Windows
```

El plugin `javafx-maven-plugin` (en `pom.xml`) arranca `AudioFlexApp` con los módulos de JavaFX ya configurados ([D22](DECISIONES.md)).

**Desde IntelliJ:** abre `Launcher.java` y dale *Run*. **No** ejecutes `AudioFlexApp` directamente: como hereda de `Application` y JavaFX está en el *classpath* (no en el *module-path*), Java muestra el error *"JavaFX runtime components are missing"*. Ese chequeo solo se hace cuando la clase con `main` hereda de `Application`; `Launcher` no hereda de nada, así que la app arranca normal.

Opcionalmente se le puede pasar un archivo para abrirlo al iniciar (argumento de programa, p. ej. `samples/pulsos.wav`).

## Cómo se conecta la interfaz con la librería

| Acción del usuario | Qué clase de la librería se usa |
|---|---|
| Abrir | `AudioIOFactory.read` (en un `Task`) → `new AudioDocument(...)` |
| Cortar / Pegar / Borrar / Recortar | `CutCommand`, `PasteCommand`, `DeleteCommand`, `TrimCommand` vía `runCommand` |
| Copiar | `Clipboard.copy` (no es comando: no cambia el documento) |
| Aplicar efecto | `EffectOption.create(valor)` → `ApplyEffectCommand` vía `runCommand` |
| Mezclar | `MixPanel` → `Mixer.mix()` → `ReplaceAudioCommand` vía `runCommand` |
| Deshacer / Rehacer | `CommandHistory.undo()` / `redo()` |
| Reproducir / Pausa / Detener / Volumen | `AudioPlayer` + un `PlaybackListener` |
| Exportar | `AudioCompressor.applySettings` + `WavWriter`/`Mp3Writer` (en un `Task`) → `CompressionReport` |
| Barra de estado (pico, RMS) | `AudioAnalyzer.peak/rms/toDecibels` |

La regla central: **toda modificación del audio pasa por `runCommand(EditCommand)`**, que llama `history.execute(...)` y luego `refreshAll()`. Por eso todo se puede deshacer (incluida la mezcla) y la vista siempre queda sincronizada con el documento.

## Hilos en JavaFX

JavaFX tiene un único hilo, el **JavaFX Application Thread**, que dibuja y atiende clics. Dos reglas:

1. **Solo ese hilo puede tocar controles** (labels, botones, canvas).
2. **No hay que bloquearlo**: si un clic tarda 3 s en responder, la ventana se congela 3 s.

Cómo se respeta en la app ([D23](DECISIONES.md)):

- **Abrir y exportar** (leer/codificar MP3 puede tardar segundos) usan `javafx.concurrent.Task`. El trabajo pesado va en `call()`, que corre en un hilo daemon `"AudioFlex-Tarea"`. Cuando termina, JavaFX ejecuta `setOnSucceeded` / `setOnFailed` **ya de regreso en el hilo de la interfaz**, así que ahí sí se puede actualizar la vista o mostrar un diálogo.
- **Reproducción:** el `AudioPlayer` avisa desde su propio hilo trabajador. El `PlaybackListener` de la app envuelve todo en `Platform.runLater(() -> ...)`, que "encola" el código para que lo ejecute el hilo de JavaFX.
- **Efectos y edición** corren directo en el hilo de la interfaz: con audios de unos minutos tardan milisegundos, y meterlos en hilos complicaría el deshacer.

---

## `AudioFlexApp.java`

**Para qué sirve**
La ventana principal. Hereda de `javafx.application.Application`.

**Cómo funciona por dentro**
- **Ciclo de vida:** JavaFX llama `start(Stage)` al iniciar (arma la ventana) y `stop()` al cerrar (`player.close()` para detener el sonido).
- **Modelo:** un `AudioDocument`, un `CommandHistory`, un `Clipboard` y un `AudioPlayer` como atributos.
- **Ventana:** `BorderPane` con menú + toolbar arriba, `WaveformView` al centro, y abajo un `TabPane` (Edición / Efectos / Mezcla) + barra de estado.
- **Atajos:** Ctrl/Cmd + O (abrir), S (exportar), Z (deshacer), Shift+Z (rehacer), X/C/V, T (recortar), A (seleccionar todo), Supr (borrar). `KeyCombination.SHORTCUT_DOWN` es Ctrl en Windows/Linux y Cmd en macOS.
- **`runCommand(EditCommand)`:** un solo método para todas las ediciones (**polimorfismo**). Atrapa `AudioFlexException` e `IllegalArgumentException` y las muestra con `showError`.
- **`refreshAll()`:** recarga el audio en el reproductor (`player.load` detiene lo que sonaba), redibuja la onda, actualiza etiquetas, título (`*` si hay cambios) y habilita/deshabilita Deshacer/Rehacer con su descripción ("Deshacer Recortar").
- **Pegar:** si hay selección la reemplaza; si no, inserta en el cursor (`PasteCommand(doc, clipboard, start, end)` con `start == end`).
- **Efectos:** el campo de texto acepta coma o punto decimal; si el número no es válido o está fuera de rango (lo valida el constructor del efecto, [D13](DECISIONES.md)), se muestra un error y no se crea comando. Con selección usa `ApplyEffectCommand(doc, effect, start, end)`; sin selección, a todo el audio.
- **Reproducir:** si estaba detenido, primero hace `seek` al cursor; si estaba sonando, el mismo botón pausa.
- **Exportar:** pide ruta y calidad (`ChoiceDialog` con "Sin compresión" o un `CompressionPreset`). Si el usuario no escribió extensión se usa la del filtro elegido. En el `Task` se aplican los ajustes, se escribe con `Mp3Writer(bitrate)` o el writer de la extensión, y se arma un `CompressionReport` cuyo "antes" es el tamaño del audio como WAV sin comprimir (44 bytes de encabezado + PCM). Al terminar, `document.markSaved()`.
- `createAudioFileChooser` y `showError` son `static` de visibilidad de paquete porque `MixPanel` también los usa.

**Ejemplo de uso**
No se usa desde código: se ejecuta con `./mvnw javafx:run` o con `Launcher`. Flujo típico: Archivo › Abrir `samples/pulsos.wav` → arrastrar sobre la onda → ✂ Cortar → clic al final → Pegar → ↶ Deshacer.

**Cómo se prueba**
Manual (ver checklist al final). Las piezas que usa están probadas por separado (`CommandHistoryTest`, `AudioPlayerTest`, pruebas de `io`, `effects`, `mix`, `compression`).

---

## `WaveformView.java`

**Para qué sirve**
Componente reutilizable que dibuja la onda, la selección (sombreado blanco), el cursor (línea amarilla) y la línea de reproducción (roja), y permite seleccionar con el mouse.

**Cómo funciona por dentro**
- Hereda de `Region` y contiene un `Canvas` (**composición**). Sobrescribe `layoutChildren()` (ajusta el canvas al tamaño de la ventana y redibuja) y `computePrefHeight()` (260 px).
- **Dibujo:** `WaveformData.of(buffer, ancho)` calcula, para cada columna de pixeles, el mínimo y el máximo del audio en esa zona; se dibuja una línea vertical de min a max por columna. Así un audio de millones de muestras se dibuja con ~1000 líneas.
- **Mouse:** al presionar guarda `anchorFrame` y pone el cursor; al arrastrar selecciona `[min(anchor, x), max(anchor, x))`, así se puede arrastrar a la izquierda o a la derecha. `frameAt(x)` y `xOf(frame)` convierten entre pixeles y frames con una regla de tres.
- La selección siempre se guarda en **frames**, que es lo que piden los comandos de `edit`.
- `select()` recorta los valores al rango válido; `setBuffer()` ajusta la selección si el audio nuevo es más corto (p. ej. tras recortar).
- `setOnSelectionChanged(Runnable)` es un **callback**: la app lo usa para actualizar la etiqueta "Selección: …".
- `setPlayheadSeconds(-1)` oculta la línea roja.

**Ejemplo de uso**
```java
WaveformView view = new WaveformView();
view.setBuffer(audio);
view.setOnSelectionChanged(() -> System.out.println(view.getSelectionStart() + ".." + view.getSelectionEnd()));
view.select(0, audio.getFrameCount());   // seleccionar todo
if (view.hasSelection()) { /* recortar, cortar... */ }
```
(Debe usarse dentro de una aplicación JavaFX ya iniciada.)

**Cómo se prueba**
Manual: abrir un archivo y ver la onda; arrastrar en ambas direcciones; redimensionar la ventana (la onda se redibuja); recortar y verificar que la selección no queda fuera del audio.

---

## `EffectOption.java`

**Para qué sirve**
Enum con los 10 efectos del menú desplegable: `GAIN`, `FADE_IN`, `FADE_OUT`, `NORMALIZE`, `REVERSE`, `ECHO`, `LOW_PASS`, `HIGH_PASS`, `SPEED` y el preset `RADIO`. Para cada uno guarda el nombre a mostrar, la etiqueta del parámetro (o `null` si no pide), un valor sugerido y **cómo crear el efecto**.

**Cómo funciona por dentro**
- Cada constante recibe una `DoubleFunction<AudioEffect>` (lambda o referencia a constructor como `FadeInEffect::new` o `GainEffect::fromDecibels`). `create(valor)` solo llama `factory.apply(valor)`: una especie de **Factory** dentro del enum.
- Los efectos sin parámetro ignoran el valor (`value -> new NormalizeEffect()`).
- `RADIO` regresa una `EffectChain` de 3 efectos (paso-altas 500 Hz, paso-bajas 3000 Hz, normalizar a 0.8): patrón **Composite**.
- `toString()` regresa el nombre en español, que es lo que muestra el `ComboBox`.
- La validación de rangos no está aquí: la hace el constructor de cada efecto con `IllegalArgumentException`.

**Ejemplo de uso**
```java
EffectOption option = EffectOption.ECHO;
if (option.hasParameter()) {
    System.out.println(option.getParameterLabel());       // "Retardo en segundos (...)"
}
AudioEffect effect = option.create(option.getDefaultValue());
AudioBuffer conEco = effect.apply(audio);
```

**Cómo se prueba**
`EffectOptionTest` (no necesita pantalla): `cadaOpcionCreaUnEfectoQueFunciona`, `elPresetDeRadioEsUnaCadena`, `valoresInvalidosLosRechazaElEfecto`.

---

## `MixPanel.java`

**Para qué sirve**
La pestaña "Mezcla": pista 1 = audio abierto, pista 2 = otro archivo. Sliders de volumen (0 a `Track.MAX_VOLUME`), paneo (-1 izquierda a 1 derecha) y desfase de la pista 2 (0–10 s), y un `ComboBox` con la `ClippingStrategy` (por defecto `NORMALIZE`, [D19](DECISIONES.md)).

**Cómo funciona por dentro**
- Hereda de `VBox` y se arma con un `GridPane` de controles.
- **Bajo acoplamiento:** no conoce a `AudioFlexApp`. Recibe tres interfaces funcionales:
  - `Supplier<AudioBuffer> currentAudio` → "dame el audio abierto".
  - `Consumer<AudioBuffer> onMixed` → "aquí está el resultado"; la app lo convierte en `ReplaceAudioCommand` para poder deshacerlo.
  - `Consumer<String> onMessage` → mensajes para la barra de estado.
- Si la pista 2 tiene otro sample rate, se convierte con `Resampler.toSampleRate` antes de mezclar.
- Crea un `Mixer`, agrega dos `Track`, llama `mix()` y reporta `getLastClippedSamples()`.
- La segunda pista se lee en el hilo de la interfaz (archivos de prueba cortos).

**Ejemplo de uso**
Así lo crea `AudioFlexApp`:
```java
MixPanel mixPanel = new MixPanel(
        () -> document == null ? null : document.getBuffer(),
        mixed -> runCommand(new ReplaceAudioCommand(document, mixed, "Mezclar")),
        this::setStatus);
```

**Cómo se prueba**
Manual (checklist). La lógica de mezcla está probada en las pruebas del paquete `mix`.

---

## `Launcher.java`

**Para qué sirve**
Un `main` que solo llama `AudioFlexApp.main(args)`. Existe para poder ejecutar la app con *Run* de IntelliJ (ver "Cómo ejecutar la app" arriba y [D22](DECISIONES.md)).

**Cómo funciona por dentro**
Clase `final` con constructor `private` y un `main` estático: **delegación** pura.

**Ejemplo de uso**
En IntelliJ: clic derecho en `Launcher.java` → *Run 'Launcher.main()'*.

**Cómo se prueba**
Manual: que la ventana abra desde IntelliJ sin el error *"JavaFX runtime components are missing"*.

---

## Checklist de prueba manual

Correr `./mvnw javafx:run` y marcar:

**Abrir y ver**
- [ ] Archivo › Abrir muestra la carpeta `samples/` y filtra `.wav`/`.mp3`.
- [ ] Abrir `pulsos.wav`: se ven 6 golpes; abajo dice formato, duración 3.00 s, pico y RMS.
- [ ] Abrir `acorde_estereo.mp3`: abre sin congelar la ventana.
- [ ] Abrir un archivo que no es audio (renombrar un `.txt` a `.wav`): aparece un diálogo de error, la app sigue funcionando.

**Selección**
- [ ] Clic en la onda: línea amarilla y "Cursor: x.xx s".
- [ ] Arrastrar a la derecha y a la izquierda: zona sombreada y "Selección: a – b s".
- [ ] Seleccionar todo (Ctrl/Cmd+A).

**Edición y deshacer**
- [ ] Cortar sin selección: mensaje en la barra de estado, nada cambia.
- [ ] Cortar un golpe → la duración baja; título con `*`.
- [ ] Clic al final → Pegar: el golpe aparece al final.
- [ ] Copiar + seleccionar otra zona + Pegar: reemplaza la selección.
- [ ] Recortar a la selección y Borrar selección funcionan.
- [ ] El menú dice "Deshacer Pegar"; Deshacer varias veces regresa al original; Rehacer vuelve a aplicar.
- [ ] Tras deshacer, hacer un cambio nuevo deshabilita Rehacer.

**Efectos**
- [ ] Cada efecto del `ComboBox` cambia la etiqueta y el valor sugerido; Normalizar/Reversa/Radio deshabilitan el campo.
- [ ] Ganancia +6 sobre una selección: solo esa zona crece.
- [ ] Velocidad 20 → diálogo "Valor no válido". Texto "abc" → diálogo de número inválido.
- [ ] Escribir `0,5` (con coma) funciona.

**Mezcla**
- [ ] Mezclar sin elegir pista 2 → mensaje.
- [ ] Abrir `tono_440hz.wav`, pista 2 = `pulsos.wav`, desfase 0.5 s → Mezclar: el resultado es estéreo; la barra muestra muestras saturadas.
- [ ] Deshacer quita la mezcla.

**Reproducción**
- [ ] Reproducir: suena y la línea roja avanza **al mismo tiempo** que el sonido.
- [ ] El botón cambia a "⏸ Pausa"; al pausar y reanudar sigue desde el mismo punto.
- [ ] Detener: la línea roja desaparece, el tiempo vuelve a 0.00.
- [ ] Mover el volumen mientras suena cambia el volumen de inmediato.
- [ ] Reproducir con el cursor a la mitad empieza desde ahí.
- [ ] Al llegar al final, el botón regresa a "▶ Reproducir".

**Exportar**
- [ ] Exportar como WAV "Sin compresión": diálogo con el reporte, el `*` desaparece del título.
- [ ] Exportar como MP3 con preset bajo: el reporte muestra el ahorro; el archivo se abre de nuevo en la app.
- [ ] Escribir un nombre sin extensión: se agrega la del filtro.
- [ ] Cerrar la ventana mientras suena: el sonido se detiene y el programa termina.

## Conceptos de POO en este paquete

- **Herencia de clases del framework:** `AudioFlexApp extends Application`, `WaveformView extends Region`, `MixPanel extends VBox`, sobrescribiendo métodos del ciclo de vida (`start`, `stop`, `layoutChildren`, `computePrefHeight`).
- **Composición:** la ventana se arma con objetos (`WaveformView`, `MixPanel`, controles).
- **Polimorfismo:** `runCommand(EditCommand)` sirve para cualquier comando; `EffectOption.create` siempre regresa un `AudioEffect`.
- **Enum con atributos y comportamiento:** `EffectOption` guarda una `DoubleFunction` por constante (Factory).
- **Interfaces funcionales y lambdas:** `Supplier`, `Consumer`, `Runnable`, referencias a métodos (`this::cut`, `FadeInEffect::new`).
- **Bajo acoplamiento con callbacks:** `MixPanel` y `WaveformView` no conocen a la app.
- **Patrón Observer:** clase anónima `PlaybackListener` registrada en el `AudioPlayer`.
- **Hilos:** `Task` para disco/MP3 y `Platform.runLater` para volver al hilo de JavaFX.
- **Manejo de excepciones:** todos los errores llegan al usuario como diálogo (`showError`), nunca como traza en consola.
- **Delegación:** `Launcher`.
