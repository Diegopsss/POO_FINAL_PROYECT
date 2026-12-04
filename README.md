# AudioFlex Studio

Librería en Java para **reproducir, editar, convertir, comprimir, aplicar efectos y mezclar** archivos de audio (WAV y MP3), con una aplicación de escritorio en JavaFX para probarla.

Proyecto integrador de **Programación Orientada a Objetos**, Ingeniería en Sistemas, ITESO.
Equipo: Eric, Diego y Alejandro.

### Qué se puede hacer

| Área | Funciones |
|---|---|
| Archivos | Leer y escribir **WAV** (8 y 16 bits) y **MP3**; convertir entre ellos. |
| Reproducción | Reproducir, pausar, detener y cambiar el volumen. |
| Edición | Recortar, cortar, copiar, pegar, borrar y agregar otro archivo al final, con **deshacer/rehacer**. |
| Efectos | Ganancia, fade in, fade out, normalizar, reversa y eco. Se aplican a todo el audio o solo a una selección. |
| Mezcla | Dos o más pistas con volumen, paneo y desfase. Si la suma satura, se baja el volumen automáticamente. |
| Compresión | 3 niveles de calidad (alta, media, baja): bajan el sample rate, pasan a mono, usan menos bits y menor bitrate de MP3. |

---

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 17 o superior | Para revisar: `java -version`. |
| Maven | no hace falta instalarlo | El proyecto trae el *Maven Wrapper* (`mvnw`). |
| Internet | solo la primera vez | Para descargar Maven y las dependencias. |

Dependencias (Maven las descarga solo):

- `mp3spi` + JLayer: leer MP3.
- `jump3r`: escribir MP3.
- JavaFX 21: interfaz gráfica.
- JUnit 5: pruebas.

## Compilar y correr

```bash
git clone https://github.com/Diegopsss/POO_FINAL_PROYECT.git
cd POO_FINAL_PROYECT

./mvnw clean package     # compila y corre las pruebas
./mvnw javafx:run        # abre la aplicación
```

En **Windows** usa `mvnw.cmd` en lugar de `./mvnw`.

**Desde IntelliJ IDEA:** abre la carpeta del proyecto (se importa como proyecto Maven) y ejecuta la clase `mx.iteso.audioflex.app.Launcher`. Se usa `Launcher` y no `AudioFlexApp` porque así Java no pide configurar los módulos de JavaFX.

### Uso de la aplicación

1. *Archivo → Abrir…* y elige un audio de `samples/`.
2. Arrastra el mouse sobre la onda para seleccionar un fragmento.
3. Usa las pestañas **Edición**, **Efectos** o **Mezcla**.
4. Deshaz con Ctrl/Cmd+Z y rehaz con Ctrl/Cmd+Shift+Z.
5. *Reproducir* para escuchar y *Exportar* para guardar como WAV o MP3, con o sin compresión.

### Demo de consola

```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola -Dexec.args="--sin-audio"
```

Lee los audios de `samples/`, aplica efectos, edita (con deshacer/rehacer), mezcla, comprime y guarda los resultados en `salida/`.

## Ejemplo de código

```java
// Leer: AudioIO elige WavIO o Mp3IO según la extensión
AudioBuffer audio = AudioIO.load(Path.of("samples/acorde_estereo.wav"));

// Aplicar efectos (cada uno regresa un audio nuevo; el original no cambia)
AudioBuffer resultado = new EchoEffect(0.2, 0.4f).apply(audio);
resultado = new NormalizeEffect().apply(resultado);

// Guardar como MP3
AudioIO.save(resultado, Path.of("salida/acorde.mp3"));

// Escuchar
AudioPlayer player = new AudioPlayer();
player.load(resultado);
player.play();
```

## Idea central

Todo el audio se carga en un **`AudioBuffer`**: muestras `float` entre -1 y 1 separadas por canal, más su formato (`AudioInfo`). Todas las operaciones reciben un `AudioBuffer` y regresan **uno nuevo**, sin modificar el original. Gracias a eso, deshacer/rehacer solo tiene que guardar las versiones anteriores.

```
archivo ──AudioIO──▶ AudioBuffer ──(efectos / edición / mezcla / compresión)──▶ AudioBuffer ──AudioIO──▶ archivo
                                                                                    └──AudioPlayer──▶ bocinas
```

## Estructura

```
src/main/java/mx/iteso/audioflex/
  core/          AudioInfo (formato, inmutable) y AudioBuffer (las muestras)
  exceptions/    AudioException
  io/            AudioIO (clase abstracta + fábrica), WavIO, Mp3IO
  effects/       AudioEffect (clase abstracta) y 5 efectos: Gain, Fade, Normalize, Reverse, Echo
  edit/          AudioEditor (recortar, borrar, pegar, concatenar) y EditHistory (deshacer/rehacer)
  compression/   CompressionPreset (enum) y AudioCompressor
  mix/           Track y Mixer
  playback/      AudioPlayer
  app/           AudioFlexApp (JavaFX), WaveformView, Launcher
  examples/      DemoConsola
src/test/java/   pruebas JUnit 5
samples/         audios de prueba (generados por código, sin derechos de autor)
```

| Paquete | Responsable |
|---|---|
| `core`, `exceptions` | los tres |
| `io`, `compression` | Eric |
| `effects`, `mix` | Diego |
| `edit`, `playback`, `app` | Alejandro |

## Conceptos de POO aplicados

| Concepto | Dónde |
|---|---|
| Encapsulamiento | Atributos `private` con getters en todas las clases; validación en constructores (`Track`, efectos). |
| Clase inmutable | `AudioInfo`: atributos `final`, sin setters. |
| Herencia y clases abstractas | `AudioEffect` → `GainEffect`, `FadeEffect`, …; `AudioIO` → `WavIO`, `Mp3IO`. |
| Polimorfismo | La app y la demo usan cualquier efecto como `AudioEffect`; `AudioIO.forFile()` regresa un `WavIO` o `Mp3IO`. |
| Sobrescritura | `apply()` en cada efecto; `equals`, `hashCode` y `toString` en `AudioInfo`. |
| Interfaces | `AudioPlayer` implementa `AutoCloseable` (se puede usar con *try-with-resources*). |
| Enum | `CompressionPreset`, con atributos y constructor. |
| Excepciones propias | `AudioException` (checked) para errores de archivos, formatos y reproducción. |
| Colecciones | `ArrayList` de pistas en `Mixer`; pilas (`ArrayDeque`) en `EditHistory`. |
| Miembros `static` | Métodos utilitarios de `AudioEditor`, `AudioCompressor` y la fábrica `AudioIO.forFile()`. |
| Patrón Factory | `AudioIO.forFile()` elige la clase según la extensión del archivo. |

## Archivos de prueba (`samples/`)

| Archivo | Contenido |
|---|---|
| `tono_440hz.wav` | La (440 Hz), mono, 2 s |
| `acorde_estereo.wav` | Acorde de Do mayor en estéreo, 2 s |
| `acorde_estereo.mp3` | El mismo acorde en MP3 (sirve para probar lectura de MP3) |
| `pulsos.wav` | 6 golpes cortos separados por silencio, 3 s (bueno para eco, reversa, cortar y pegar) |
