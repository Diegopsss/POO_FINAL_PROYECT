# Arquitectura de AudioFlex Studio

Este documento da la **visión general**: cómo están organizadas las clases, cómo viaja el audio de un archivo a otro y dónde se documenta cada archivo del proyecto. El detalle de cada clase está en el documento de su paquete (tabla al final).

---

## 1. La idea central: todo pasa por `AudioBuffer`

Leer un WAV, aplicar un eco, mezclar dos pistas o comprimir a MP3 son tareas muy distintas, pero **todas reciben y devuelven un `AudioBuffer`**:

- un arreglo `float[canal][frame]` con las muestras normalizadas entre **-1.0 y 1.0**;
- un `AudioInfo` inmutable con el formato: sample rate, canales y bits por muestra.

Esto tiene tres ventajas:

1. **Independencia del formato.** Un efecto no sabe ni le importa si el audio venía de un MP3 o de un WAV de 24 bits. La conversión bytes ↔ float ocurre solo en los bordes (`io` y `playback`), dentro de `SampleConverter`.
2. **Trabajo en paralelo.** Cada integrante programa su paquete contra la misma clase, sin depender del código de los demás.
3. **Deshacer fácil.** Las operaciones nunca modifican el buffer que reciben, sino que crean uno nuevo ([D7](DECISIONES.md)). Así el historial solo guarda referencias a las versiones anteriores ([D16](DECISIONES.md)).

---

## 2. Paquetes y dependencias

```mermaid
flowchart TD
    app["app<br/>(interfaz JavaFX)"]
    examples["examples<br/>(DemoConsola, SampleGenerator)"]
    edit["edit<br/>(Command, deshacer)"]
    mix["mix<br/>(Track, Mixer)"]
    compression["compression<br/>(Builder, presets)"]
    effects["effects<br/>(Composite, Template Method)"]
    playback["playback<br/>(hilo, Observer, genéricos)"]
    io["io<br/>(Factory, Template Method)"]
    analysis["analysis<br/>(pico, RMS, onda)"]
    core["core<br/>(AudioBuffer, AudioInfo...)"]
    exceptions["exceptions"]

    app --> edit & mix & compression & effects & playback & io & analysis
    examples --> edit & mix & compression & effects & playback & io & analysis
    edit --> effects
    mix --> effects
    mix --> analysis
    compression --> effects
    compression --> io
    effects --> analysis
    playback --> io
    edit & mix & compression & effects & playback & io & analysis --> core
    edit & mix & compression & playback & io --> exceptions
```

Las flechas indican "usa a". Reglas que se respetan:

- **`core` no depende de nadie** (solo de Java). Es la base.
- **Ningún paquete de la librería depende de `app`.** La interfaz se podría reemplazar, por ejemplo por una web, sin tocar la librería.
- **`effects` no depende de `edit`.** Aplicar un efecto a una selección usa `AudioBuffer.replaceRange` de `core` ([D14](DECISIONES.md)).

---

## 3. Diagrama de clases

Para que se pueda leer, el diagrama muestra las clases y relaciones principales. Los diagramas completos de cada paquete están en su documento.

```mermaid
classDiagram
    direction LR

    class AudioInfo {
        -int sampleRate
        -int channels
        -int bitsPerSample
        +toAudioFormat() AudioFormat
        +withSampleRate(int) AudioInfo
    }
    class AudioBuffer {
        -AudioInfo info
        -float[][] samples
        +getSample(ch, frame) float
        +setSample(ch, frame, value)
        +slice(start, end) AudioBuffer
        +replaceRange(start, end, other) AudioBuffer
        +clone() AudioBuffer
    }
    AudioBuffer --> AudioInfo
    AudioBuffer ..|> Cloneable

    class AudioReader {
        <<abstract>>
        +read(Path) AudioBuffer
        #readFile(Path)* AudioBuffer
    }
    class AudioWriter {
        <<abstract>>
        +write(AudioBuffer, Path)
        #writeFile(AudioBuffer, Path)*
    }
    class AudioIOFactory {
        +getReader(Path)$ AudioReader
        +getWriter(Path)$ AudioWriter
        +convert(Path, Path)$
    }
    AudioReader <|-- WavReader
    AudioReader <|-- Mp3Reader
    AudioWriter <|-- WavWriter
    AudioWriter <|-- Mp3Writer
    AudioIOFactory ..> AudioReader : crea
    AudioIOFactory ..> AudioWriter : crea

    class AudioEffect {
        <<interface>>
        +apply(AudioBuffer) AudioBuffer
        +applyToRange(AudioBuffer, start, end) AudioBuffer
    }
    class AbstractEffect {
        <<abstract>>
        +apply(AudioBuffer) AudioBuffer
        #process(AudioBuffer)* AudioBuffer
    }
    class EffectChain {
        -List~AudioEffect~ effects
        +add(AudioEffect) EffectChain
    }
    AudioEffect <|.. AbstractEffect
    AudioEffect <|.. EffectChain
    EffectChain o--> "*" AudioEffect
    AbstractEffect <|-- GainEffect
    AbstractEffect <|-- EchoEffect
    AbstractEffect <|-- LowPassFilter
    AbstractEffect <|-- SpeedEffect
    AbstractEffect <|-- OtrosEfectos

    class EditCommand {
        <<interface>>
        +execute()
        +undo()
    }
    class AbstractEditCommand {
        <<abstract>>
        -AudioBuffer previous
        #compute(AudioBuffer)* AudioBuffer
    }
    class CommandHistory {
        -Deque~EditCommand~ undoStack
        -Deque~EditCommand~ redoStack
        +execute(EditCommand)
        +undo() boolean
        +redo() boolean
    }
    EditCommand <|.. AbstractEditCommand
    AbstractEditCommand <|-- TrimCommand
    AbstractEditCommand <|-- CutCommand
    AbstractEditCommand <|-- PasteCommand
    AbstractEditCommand <|-- ApplyEffectCommand
    AbstractEditCommand --> AudioDocument
    ApplyEffectCommand --> AudioEffect
    CommandHistory o--> EditCommand

    class Mixer {
        -List~Track~ tracks
        -ClippingStrategy clippingStrategy
        +mix() AudioBuffer
    }
    Mixer o--> "*" Track
    Track --> AudioBuffer
    Mixer --> ClippingStrategy

    class CompressionSettings {
        +builder()$ Builder
    }
    CompressionSettings *-- Builder : clase interna
    CompressionPreset --> CompressionSettings
    AudioCompressor ..> CompressionSettings
    AudioCompressor ..> CompressionReport : crea

    class AudioPlayer {
        -Thread playbackThread
        +play()
        +pause()
        +stop()
    }
    AudioPlayer ..|> AutoCloseable
    AudioPlayer o--> "*" PlaybackListener
    class Playlist~T~ {
        +next() Optional~T~
        +playCurrent(AudioPlayer)
    }
    Playlist ..> Playable
    Playable <|.. FilePlayable
    Playable <|.. BufferPlayable

    class AudioFlexException
    Exception <|-- AudioFlexException
    AudioFlexException <|-- UnsupportedFormatException
    AudioFlexException <|-- AudioProcessingException
    AudioFlexException <|-- PlaybackException
```

> `OtrosEfectos` representa a `FadeInEffect`, `FadeOutEffect`, `NormalizeEffect`, `ReverseEffect` y `HighPassFilter`, que siguen el mismo esquema (ver [effects.md](effects.md)).

---

## 4. Flujo de datos: abrir → procesar → guardar

```mermaid
flowchart LR
    A[("archivo<br/>.wav / .mp3")] -->|AudioIOFactory.getReader| B["WavReader /<br/>Mp3Reader"]
    B -->|"bytes PCM → float<br/>(SampleConverter)"| C["AudioBuffer"]

    C --> D{"Procesar"}
    D -->|"AudioEffect.apply<br/>EffectChain"| C2["AudioBuffer nuevo"]
    D -->|"EditCommand vía<br/>CommandHistory"| C2
    D -->|"Mixer.mix<br/>(varias Track)"| C2
    D -->|"AudioCompressor<br/>.applySettings"| C2

    C2 -->|AudioPlayer| E(("🔊 bocinas"))
    C2 -->|AudioIOFactory.getWriter| F["WavWriter /<br/>Mp3Writer"]
    F -->|"float → bytes PCM<br/>(+ codificación LAME en MP3)"| G[("archivo nuevo")]
    C2 -.->|WaveformData| H["WaveformView<br/>(dibujo)"]
```

Paso a paso, con un ejemplo concreto ("abrir un MP3, ponerle eco a un fragmento y exportarlo comprimido"):

| # | Qué pasa | Clase responsable |
|---|---|---|
| 1 | El usuario elige `acorde_estereo.mp3`. La fábrica ve la extensión y crea un `Mp3Reader`. | `AudioIOFactory` |
| 2 | `Mp3Reader` decodifica el MP3 a PCM de 16 bits con mp3spi/JLayer y lo convierte a `float`. | `Mp3Reader`, `SampleConverter` |
| 3 | Se crea un `AudioDocument` con ese buffer y la interfaz dibuja la onda. | `AudioDocument`, `WaveformData`, `WaveformView` |
| 4 | El usuario selecciona 1 s y elige "Eco". Se crea un `ApplyEffectCommand` y se ejecuta en el historial. | `EffectOption`, `ApplyEffectCommand`, `CommandHistory` |
| 5 | El comando guarda el buffer anterior y llama a `effect.applyToRange(...)`: se recorta la selección, se procesa y se vuelve a insertar con `replaceRange`. | `AbstractEditCommand`, `AudioEffect`, `EchoEffect`, `AudioBuffer` |
| 6 | El usuario escucha el resultado. El reproductor envía pedazos de ~46 ms a la tarjeta en un hilo aparte. | `AudioPlayer` |
| 7 | Exporta a `.mp3` con preset "Calidad media": se remuestrea a 32 kHz (con filtro anti-aliasing) y se codifica a 128 kbps. | `AudioCompressor`, `Resampler`, `LowPassFilter`, `Mp3Writer` |
| 8 | Se muestra el tamaño antes y después. | `CompressionReport` |

---

## 5. Patrones de diseño usados

| Patrón | Dónde | Para qué |
|---|---|---|
| **Template Method** | `AudioReader.read` / `readFile`, `AudioWriter.write` / `writeFile`, `AbstractEffect.apply` / `process`, `AbstractEditCommand.execute` / `compute` | La clase base fija los pasos comunes (validar, copiar, guardar el estado anterior) y cada subclase solo implementa su parte. |
| **Factory** | `AudioIOFactory`, `EffectOption.create`, `AudioInfo.cdQuality`, `GainEffect.fromDecibels` | Elegir o crear el objeto correcto sin que quien llama conozca la clase concreta. |
| **Composite** | `EffectChain` (implementa `AudioEffect` y contiene `AudioEffect`s) | Tratar una cadena de efectos igual que un solo efecto, incluso anidar cadenas. |
| **Command** | `EditCommand`, `AbstractEditCommand`, comandos concretos, `CommandHistory` | Convertir cada edición en un objeto que se puede deshacer y rehacer. |
| **Builder** | `CompressionSettings.Builder` | Configurar muchas opciones opcionales con nombre y validarlas juntas. |
| **Observer** | `AudioPlayer` + `PlaybackListener` | Avisar a la interfaz cuando cambia el estado o la posición, sin que el reproductor conozca la interfaz. |
| **Strategy** (con enum) | `ClippingStrategy` en `Mixer` | Elegir en tiempo de ejecución cómo controlar la saturación. |

La tabla completa de conceptos del curso está en [CONCEPTOS_POO.md](CONCEPTOS_POO.md).

---

## 6. Hilos

- **Reproducción:** `AudioPlayer` crea un hilo `AudioFlex-Player`. Se coordina con el hilo de la interfaz mediante `synchronized`, `wait`/`notifyAll` y variables `volatile` (ver [playback.md](playback.md)).
- **Interfaz:** abrir y exportar corren en un `javafx.concurrent.Task` para que la ventana no se congele. Los avisos del reproductor regresan al hilo de JavaFX con `Platform.runLater` (ver [app.md](app.md)).
- El resto de la librería **no usa hilos**: los efectos y la edición son rápidos para audios de algunos minutos.

---

## 7. Mapa de documentación: dónde se explica cada archivo

### Código fuente (`src/main/java/mx/iteso/audioflex/`)

| Paquete | Archivos | Documento |
|---|---|---|
| `core` | `AudioInfo`, `AudioBuffer`, `SampleConverter`, `SignalGenerator`, `Resampler` | [core.md](core.md) |
| `exceptions` | `AudioFlexException`, `UnsupportedFormatException`, `AudioProcessingException`, `PlaybackException` | [exceptions.md](exceptions.md) |
| `io` | `AudioReader`, `AudioWriter`, `WavReader`, `WavWriter`, `Mp3Reader`, `Mp3Writer`, `AudioIOFactory` | [io.md](io.md) |
| `compression` | `CompressionSettings`, `CompressionPreset`, `AudioCompressor`, `CompressionReport` | [compression.md](compression.md) |
| `effects` | `AudioEffect`, `AbstractEffect`, `EffectChain`, `GainEffect`, `FadeInEffect`, `FadeOutEffect`, `NormalizeEffect`, `ReverseEffect`, `EchoEffect`, `LowPassFilter`, `HighPassFilter`, `SpeedEffect` | [effects.md](effects.md) |
| `edit` | `AudioEditor`, `AudioDocument`, `Clipboard`, `EditCommand`, `AbstractEditCommand`, `CommandHistory`, `TrimCommand`, `DeleteCommand`, `CutCommand`, `PasteCommand`, `ApplyEffectCommand`, `AppendCommand`, `ReplaceAudioCommand` | [edit.md](edit.md) |
| `mix` | `Track`, `Mixer`, `ClippingStrategy` | [mix.md](mix.md) |
| `playback` | `AudioPlayer`, `PlaybackState`, `PlaybackListener`, `Playable`, `FilePlayable`, `BufferPlayable`, `Playlist` | [playback.md](playback.md) |
| `analysis` | `AudioAnalyzer`, `WaveformData` | [analysis.md](analysis.md) |
| `app` | `AudioFlexApp`, `Launcher`, `WaveformView`, `EffectOption`, `MixPanel` | [app.md](app.md) |
| `examples` | `DemoConsola`, `SampleGenerator` | [examples.md](examples.md) |

### Pruebas (`src/test/java/mx/iteso/audioflex/`)

Hay una o más clases de prueba por paquete, con el mismo nombre de paquete que el código que prueban. Cada documento de paquete tiene una sección **"Cómo se prueba"** que indica qué prueba cubre cada clase y qué verifica.

### Archivos de la raíz y carpetas de apoyo

| Archivo / carpeta | Para qué sirve |
|---|---|
| `pom.xml` | Configuración de Maven: Java 17, dependencias (mp3spi, jump3r, JavaFX, JUnit 5) y plugins (compilar, probar, `javafx:run`, `exec:java`). Cada sección tiene un comentario. |
| `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties` | Maven Wrapper: descarga y usa Maven 3.9.16 sin tener que instalarlo ([D1](DECISIONES.md)). |
| `.gitignore` | Archivos que git no debe subir: `target/` (compilados), `salida/` (lo que genera `DemoConsola`), configuración local del IDE. |
| `README.md` | Presentación del proyecto, instalación, cómo compilar, correr y probar. |
| `samples/` | Audios de prueba sintéticos. Cómo se generan: [examples.md](examples.md). |
| `docs/` | Esta documentación: arquitectura, un archivo por paquete, [CONCEPTOS_POO.md](CONCEPTOS_POO.md), [GUIA_REVISION.md](GUIA_REVISION.md) y [DECISIONES.md](DECISIONES.md). |
| `.idea/` | Configuración del proyecto de IntelliJ IDEA (no afecta la compilación con Maven). |
