# AudioFlex Studio

Librería en Java para **reproducir, editar, convertir, comprimir, aplicar efectos y mezclar** archivos de audio (WAV y MP3), con una aplicación de escritorio en JavaFX que sirve de demostración.

Proyecto integrador de **Programación Orientada a Objetos**, Ingeniería en Sistemas, ITESO.
Equipo: Eric, Diego y Alejandro.

### Qué se puede hacer

| Área | Funciones |
|---|---|
| Archivos | Leer y escribir **WAV** (8/16/24/32 bits) y **MP3**; convertir entre ellos. |
| Reproducción | Reproducir, pausar, detener, buscar y cambiar el volumen (en un hilo aparte); listas de reproducción. |
| Edición | Recortar, cortar, copiar, pegar, borrar y concatenar, con **deshacer/rehacer**. |
| Efectos | Ganancia, fade in, fade out, normalizar, reversa, eco, filtro paso-bajas, filtro paso-altas y velocidad. Se pueden **encadenar** y aplicar solo a una selección. |
| Mezcla | Varias pistas con volumen, paneo y desfase, y control de saturación. |
| Compresión | Cambiar sample rate, estéreo → mono, bits por muestra y bitrate del MP3; 3 presets; reporte de tamaño antes/después. |
| Análisis | Pico, RMS, decibeles y datos para dibujar la forma de onda. |

---

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 17 o superior | Se probó con JDK 27. Para revisar: `java -version`. |
| Maven | **no hace falta instalarlo** | El proyecto trae el *Maven Wrapper* (`mvnw`), que descarga Maven 3.9.16 la primera vez. |
| Internet | solo la primera vez | Para descargar Maven y las dependencias. |

Dependencias (las descarga Maven automáticamente):

- `mp3spi` 1.9.5.4 + JLayer: leer MP3.
- `jump3r` 1.0.5: escribir MP3.
- JavaFX 21.0.13: interfaz.
- JUnit 5.14.5: pruebas.

Por qué se eligieron: [docs/DECISIONES.md](docs/DECISIONES.md).

## Instalar y compilar

```bash
git clone https://github.com/Diegopsss/POO_FINAL_PROYECT.git
cd POO_FINAL_PROYECT

./mvnw clean package          # compila, corre las 127 pruebas y genera target/audioflex-studio-1.0-SNAPSHOT.jar
```

En **Windows** usa `mvnw.cmd` en lugar de `./mvnw`. Si ya tienes Maven instalado, también funciona `mvn`.

## Correr la aplicación (JavaFX)

```bash
./mvnw javafx:run
```

**Desde IntelliJ IDEA:** *File → Open…* → elige la carpeta del proyecto (se importa como proyecto Maven) y ejecuta la clase `mx.iteso.audioflex.app.Launcher`. En [docs/app.md](docs/app.md) se explica por qué se usa `Launcher` y no `AudioFlexApp`.

Uso rápido:

1. *Archivo → Abrir…* y elige algo de `samples/`.
2. Arrastra sobre la onda para seleccionar un fragmento.
3. Usa la pestaña **Edición**, **Efectos** o **Mezcla**.
4. Deshaz con Ctrl/Cmd+Z y rehaz con Ctrl/Cmd+Shift+Z.
5. *Reproducir* para escuchar y *Exportar* para guardar como WAV o MP3, con o sin compresión.

## Correr la demo de consola

```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola
# sin sonido:
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola -Dexec.args="--sin-audio"
```

Hace un recorrido por toda la librería y guarda los resultados en `salida/`.

## Correr las pruebas

```bash
./mvnw test                                   # todas
./mvnw test -Dtest=CommandHistoryTest         # una clase
./mvnw test -Dtest='EffectsTest,MixerTest'    # varias
```

## Ejemplo de código

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.effects.*;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.playback.AudioPlayer;
import java.nio.file.Path;

// Leer (la fábrica elige WavReader o Mp3Reader según la extensión)
AudioBuffer audio = AudioIOFactory.read(Path.of("samples/acorde_estereo.wav"));
System.out.println(audio);   // AudioBuffer[44100 Hz, estéreo, 16 bits, 88200 frames, 2.00 s]

// Encadenar efectos (patrón Composite) y guardar como MP3
AudioEffect cadena = new EffectChain()
        .add(new EchoEffect(0.2, 0.4f))
        .add(new NormalizeEffect())
        .add(new FadeOutEffect(1.0));
AudioBuffer resultado = cadena.apply(audio);           // el original no cambia
AudioIOFactory.write(resultado, Path.of("salida/acorde.mp3"));

// Escuchar (en un hilo aparte)
try (AudioPlayer player = new AudioPlayer()) {
    player.load(resultado);
    player.play();
    Thread.sleep(2000);
}
```

Más ejemplos: `examples/DemoConsola.java` y la sección "Ejemplo de uso" de cada documento en `docs/`.

## Idea central

Todo el audio se carga en un **`AudioBuffer`**: muestras `float` entre -1 y 1, separadas por canal, más su formato (`AudioInfo`). Todas las operaciones reciben y devuelven un `AudioBuffer`, así cada integrante pudo trabajar en su paquete sin depender de los demás.

```
archivo ──AudioReader──▶ AudioBuffer ──(efectos / edición / mezcla / compresión)──▶ AudioBuffer ──AudioWriter──▶ archivo
                                                                                        └──AudioPlayer──▶ bocinas
```

## Archivos de prueba (`samples/`)

Son audios **sintéticos** generados con código, así no hay problemas de derechos de autor. Para regenerarlos:

```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.SampleGenerator
```

| Archivo | Contenido | Sirve para probar |
|---|---|---|
| `tono_440hz.wav` | La (440 Hz), mono, 2 s | ganancia, fades, compresión |
| `acorde_estereo.wav` | Do mayor; izquierda Do+Mi, derecha Mi+Sol, 2 s | estéreo → mono, paneo, mezcla |
| `acorde_estereo.mp3` | el acorde anterior en MP3 a 128 kbps (33 KB vs 345 KB del WAV) | lectura de MP3, conversión |
| `ruido_blanco.wav` | ruido aleatorio (semilla 42), 1 s | filtros |
| `barrido_100_8000hz.wav` | tono que sube de 100 a 8000 Hz, 3 s | filtros paso-bajas / paso-altas, velocidad |
| `pulsos.wav` | 6 golpes cortos separados por silencio, 3 s | eco, reversa, cortar y pegar |

## Estructura de carpetas

```
pom.xml                  configuración de Maven (dependencias y plugins, comentados)
mvnw, mvnw.cmd, .mvn/    Maven Wrapper
samples/                 audios de prueba sintéticos
docs/                    documentación (ver abajo)
src/main/java/mx/iteso/audioflex/
  core/                  AudioBuffer, AudioInfo, SampleConverter, SignalGenerator, Resampler
  exceptions/            AudioFlexException y sus subclases
  io/                    AudioReader/AudioWriter (abstractas), WavReader/Writer, Mp3Reader/Writer, AudioIOFactory
  compression/           CompressionSettings (Builder), CompressionPreset, AudioCompressor, CompressionReport
  effects/               AudioEffect, AbstractEffect, EffectChain y 9 efectos
  edit/                  AudioEditor, AudioDocument, Clipboard, CommandHistory y comandos (patrón Command)
  mix/                   Track, Mixer, ClippingStrategy
  playback/              AudioPlayer, PlaybackState, PlaybackListener, Playlist<T>, Playable y sus implementaciones
  analysis/              AudioAnalyzer, WaveformData
  app/                   AudioFlexApp (JavaFX), Launcher, WaveformView, EffectOption, MixPanel
  examples/              DemoConsola, SampleGenerator
src/test/java/...        127 pruebas JUnit 5, organizadas por paquete
```

## Documentación

| Documento | Contenido |
|---|---|
| [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) | Visión general, diagrama de clases, flujo de datos y mapa de dónde se explica cada archivo |
| [docs/CONCEPTOS_POO.md](docs/CONCEPTOS_POO.md) | Tabla de temas del curso → clases donde se aplican |
| [docs/GUIA_REVISION.md](docs/GUIA_REVISION.md) | Qué revisa cada integrante, en qué orden y qué probar |
| [docs/DECISIONES.md](docs/DECISIONES.md) | Decisiones técnicas y su motivo |
| `docs/<paquete>.md` | Un documento por paquete: [core](docs/core.md), [exceptions](docs/exceptions.md), [io](docs/io.md), [compression](docs/compression.md), [effects](docs/effects.md), [edit](docs/edit.md), [mix](docs/mix.md), [playback](docs/playback.md), [analysis](docs/analysis.md), [app](docs/app.md), [examples](docs/examples.md) |
