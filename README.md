# AudioFlex Studio

Librería en Java para **reproducir, editar, convertir, comprimir, aplicar efectos y mezclar** archivos de audio, con una aplicación de escritorio de demostración.

Proyecto integrador de **Programación Orientada a Objetos** — Ingeniería en Sistemas, ITESO.
Equipo: Eric, Diego y Alejandro.

> **Estado:** Etapa 3 terminada: toda la librería (WAV/MP3, 9 efectos, edición con deshacer/rehacer, compresión, mezcla, playlist).
> Falta la etapa 4: interfaz JavaFX, `DemoConsola` y la documentación completa de `docs/`.

---

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 17 o superior | Se probó con JDK 27. `java -version` para revisar. |
| Maven | **no hace falta instalarlo** | El proyecto trae el *Maven Wrapper* (`mvnw`), que descarga Maven 3.9.16 la primera vez. |
| Internet | solo la primera vez | Para descargar Maven y las dependencias. |

## Compilar y probar

Desde la carpeta del proyecto:

```bash
# macOS / Linux
./mvnw clean package        # compila, corre todas las pruebas y genera target/audioflex-studio-1.0-SNAPSHOT.jar
./mvnw test                 # solo las pruebas

# Windows
mvnw.cmd clean package
```

Si ya tienes Maven instalado, puedes usar `mvn` en lugar de `./mvnw`.

### Abrir en IntelliJ IDEA

*File → Open…* y elige la carpeta del proyecto (o el `pom.xml`). IntelliJ lo reconoce como proyecto Maven automáticamente.

## Archivos de prueba (`samples/`)

Son audios **sintéticos** generados con código (tonos, ruido, barrido y pulsos), así no hay problemas de derechos de autor. Para regenerarlos:

```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.SampleGenerator
```

| Archivo | Contenido | Sirve para probar |
|---|---|---|
| `tono_440hz.wav` | La (440 Hz), mono, 2 s | ganancia, fades, compresión |
| `acorde_estereo.wav` | Do mayor; izquierda Do+Mi, derecha Mi+Sol, 2 s | estéreo → mono, paneo, mezcla |
| `ruido_blanco.wav` | ruido aleatorio (semilla 42), 1 s | filtros paso-bajas / paso-altas |
| `barrido_100_8000hz.wav` | tono que sube de 100 a 8000 Hz, 3 s | filtros, velocidad |
| `pulsos.wav` | 6 golpes cortos separados por silencio, 3 s | eco, reversa, recortar |
| `acorde_estereo.mp3` | el acorde anterior en MP3 a 128 kbps (36 KB vs 348 KB del WAV) | lectura de MP3, conversión |

## Ejemplo de uso

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.effects.*;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.playback.AudioPlayer;
import java.nio.file.Path;

AudioBuffer audio = AudioIOFactory.read(Path.of("samples/acorde_estereo.wav"));
System.out.println(audio);  // AudioBuffer[44100 Hz, estéreo, 16 bits, 88200 frames, 2.00 s]

try (AudioPlayer player = new AudioPlayer()) {
    player.load(audio);
    player.play();          // suena en un hilo aparte
    Thread.sleep(2000);
}

// Aplicar varios efectos seguidos y guardar como MP3
AudioEffect cadena = new EffectChain()
        .add(new NormalizeEffect())
        .add(new FadeOutEffect(1.0));
AudioIOFactory.write(cadena.apply(audio), Path.of("salida/acorde.mp3"));
```

## Idea central

Todo el audio se carga en un **`AudioBuffer`**: muestras `float` entre -1 y 1, separadas por canal, más su formato (`AudioInfo`). Todas las operaciones reciben y devuelven un `AudioBuffer`, por eso cada integrante puede trabajar en su paquete sin depender de los demás.

```
archivo .wav ──WavReader──▶ AudioBuffer ──(efectos / edición / mezcla)──▶ AudioBuffer ──WavWriter──▶ archivo .wav
                                 │
                                 └──AudioPlayer──▶ bocinas
```

## Estructura de carpetas

```
pom.xml                  configuración de Maven (dependencias y plugins)
mvnw, mvnw.cmd, .mvn/    Maven Wrapper
samples/                 audios de prueba sintéticos
docs/                    documentación detallada (DECISIONES.md, y más en etapas siguientes)
src/main/java/mx/iteso/audioflex/
  core/                  AudioBuffer, AudioInfo, SampleConverter, SignalGenerator, Resampler
  exceptions/            AudioFlexException y sus subclases
  io/                    AudioReader/AudioWriter (abstractas), WavReader/Writer, Mp3Reader/Writer, AudioIOFactory
  compression/           CompressionSettings (Builder), CompressionPreset, AudioCompressor, CompressionReport
  effects/               AudioEffect, AbstractEffect, EffectChain y 9 efectos
  edit/                  AudioEditor, AudioDocument, Clipboard, CommandHistory y los comandos (patrón Command)
  mix/                   Track, Mixer, ClippingStrategy
  analysis/              AudioAnalyzer (pico, RMS, decibeles), WaveformData (datos para dibujar la onda)
  playback/              AudioPlayer, PlaybackState, PlaybackListener, Playlist<T>, Playable y sus implementaciones
  examples/              SampleGenerator
src/test/java/...        pruebas JUnit 5 (una clase de prueba por clase principal)
```

## Documentación

- [`docs/DECISIONES.md`](docs/DECISIONES.md): decisiones técnicas importantes y su motivo.
