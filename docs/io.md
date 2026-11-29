# Paquete `io`

`io` es la frontera entre el disco y la memoria: convierte archivos `.wav` y `.mp3` en un `AudioBuffer` (muestras `float` en [-1, 1] por canal) y viceversa. El resto del proyecto nunca toca bytes ni formatos de archivo; solo pide "lee esta ruta" o "guarda este buffer" a través de `AudioIOFactory`.
Está construido con dos clases abstractas (`AudioReader`, `AudioWriter`) que fijan los pasos comunes (patrón **Template Method**) y cuatro subclases concretas, una por formato y dirección.

**Revisa:** Eric

## Diagrama de clases

```mermaid
classDiagram
    class AudioIOFactory {
        <<utility>>
        -READERS Map$
        -WRITERS Map$
        +getReader(Path p) AudioReader$
        +getWriter(Path p) AudioWriter$
        +read(Path p) AudioBuffer$
        +write(AudioBuffer b, Path p)$
        +convert(Path src, Path dst) AudioBuffer$
        +isReadable(Path p) boolean$
        +extensionOf(Path p) String$
    }
    class AudioReader {
        <<abstract>>
        +read(Path p) AudioBuffer
        +canRead(Path p) boolean
        +getSupportedExtensions() List~String~*
        #readFile(Path p) AudioBuffer*
    }
    class AudioWriter {
        <<abstract>>
        +write(AudioBuffer b, Path p)
        +canWrite(Path p) boolean
        +getSupportedExtensions() List~String~*
        #writeFile(AudioBuffer b, Path p)*
    }
    class WavReader
    class Mp3Reader
    class WavWriter
    class Mp3Writer {
        +DEFAULT_BITRATE_KBPS int$
        +VALID_BITRATES Set~Integer~$
        +VALID_SAMPLE_RATES Set~Integer~$
        -bitrateKbps int
        +Mp3Writer()
        +Mp3Writer(int bitrateKbps)
        +getBitrateKbps() int
    }
    AudioReader <|-- WavReader
    AudioReader <|-- Mp3Reader
    AudioWriter <|-- WavWriter
    AudioWriter <|-- Mp3Writer
    AudioIOFactory ..> AudioReader : crea
    AudioIOFactory ..> AudioWriter : crea
    AudioReader ..> AudioBuffer : devuelve
    AudioWriter ..> AudioBuffer : recibe
    WavReader ..> SampleConverter
    WavWriter ..> SampleConverter
    Mp3Reader ..> SampleConverter
    Mp3Writer ..> SampleConverter
    AudioReader ..> UnsupportedFormatException : lanza
    AudioWriter ..> UnsupportedFormatException : lanza
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioIOFactory.java` | Elige el lector/escritor según la extensión; atajos `read`, `write` y `convert`. |
| `AudioReader.java` | Clase abstracta de los lectores: valida la ruta y delega la decodificación. |
| `AudioWriter.java` | Clase abstracta de los escritores: valida, crea la carpeta destino y delega la codificación. |
| `WavReader.java` | Lee `.wav`/`.wave` (PCM 8/16/24/32 bits) con Java Sound. |
| `WavWriter.java` | Guarda `.wav` sin comprimir con los bits que indique el `AudioInfo`. |
| `Mp3Reader.java` | Decodifica `.mp3` a PCM de 16 bits con mp3spi/JLayer. |
| `Mp3Writer.java` | Codifica a `.mp3` con bitrate constante usando jump3r (LAME en Java). |

> Los ejemplos cortos de `WavReader`, `WavWriter`, `Mp3Reader` y `Mp3Writer` asumen los mismos `import` que los ejemplos completos (`java.nio.file.Path`, clases de `core` e `io`) y que están dentro de un método que declara `throws IOException, UnsupportedFormatException`.

---

## `AudioIOFactory.java`

**Para qué sirve**

Es el punto de entrada para leer, guardar y convertir archivos. Mira la extensión y devuelve el lector o escritor adecuado, **tipado como la clase abstracta** (`AudioReader`/`AudioWriter`). La usan la app, `DemoConsola` y `AudioCompressor`.

**Cómo funciona por dentro**

- Dos "registros" `static`: `Map<String, Supplier<AudioReader>> READERS` y su equivalente `WRITERS`, ambos `TreeMap` (las extensiones quedan ordenadas alfabéticamente para los mensajes).
- Se llenan en un **bloque `static`** (se ejecuta una vez al cargar la clase) con **referencias a constructor**: `READERS.put("wav", WavReader::new)`. Se guarda una *receta* (`Supplier`) y no un objeto, para que cada llamada reciba una instancia nueva.
- `getReader(path)`: busca `extensionOf(path)` en el mapa; si no hay, lanza `UnsupportedFormatException` con la lista de formatos soportados; si hay, `supplier.get()`.
- `extensionOf`: toma el nombre de archivo, busca el **último** punto y devuelve lo que sigue en minúsculas (`Locale.ROOT`). `"Mi Canción.WAV"` → `"wav"`, `"a.tar.gz"` → `"gz"`, sin punto → `""`.
- `read`, `write` y `convert` son atajos: `convert` = `read(source)` + `write(buffer, target)`, así WAV → MP3 es una sola línea.
- `"mp3"` se registra con `Mp3Writer::new` (bitrate por defecto, 192 kbps). Para otro bitrate hay que crear `new Mp3Writer(kbps)` a mano (es lo que hace `AudioCompressor`).
- `getReadableExtensions`/`getWritableExtensions` devuelven `Collections.unmodifiableSet(...)` para que nadie modifique el registro desde fuera.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.io.AudioReader;

import java.io.IOException;
import java.nio.file.Path;

static void ejemplo() throws IOException, UnsupportedFormatException {
    AudioBuffer audio = AudioIOFactory.read(Path.of("samples/acorde_estereo.wav"));
    AudioIOFactory.write(audio, Path.of("salida/copia.wav"));
    AudioIOFactory.convert(Path.of("samples/tono_440hz.wav"), Path.of("salida/tono.mp3"));

    AudioReader r = AudioIOFactory.getReader(Path.of("x.mp3")); // en realidad es un Mp3Reader
    System.out.println(AudioIOFactory.getReadableExtensions());  // [mp3, wav, wave]
}
```

**Cómo se prueba**

`AudioIOFactoryTest`:
- `extraeLaExtensionEnMinusculas` — mayúsculas, doble extensión y archivo sin extensión.
- `eligeLaClaseSegunLaExtension` — `x.wav` da un `WavReader` y `x.WAV` un `WavWriter` (`assertInstanceOf`, polimorfismo).
- `formatoDesconocidoLanzaExcepcion` — `.ogg` y sin extensión → `UnsupportedFormatException`; `isReadable` da `false`.
- `atajosDeLecturaEscrituraYConversion` — escribe `a.wav`, lo convierte a `b.wave` y ambos se leen iguales.

`Mp3ReaderWriterTest.convertirWavAMp3ConLaFabrica` — `convert` de WAV a MP3 y la fábrica entrega un `Mp3Reader`.

---

## `AudioReader.java`

**Para qué sirve**

Define qué debe hacer cualquier lector: recibir una ruta y devolver un `AudioBuffer`. Concentra las validaciones comunes para que cada formato solo escriba su parte específica.

**Cómo funciona por dentro**

Es un **Template Method**:

1. `read(path)` es `public final` (las subclases no pueden cambiar el orden de los pasos):
   - `Objects.requireNonNull(path)`.
   - Si `!Files.isRegularFile(path)` → `NoSuchFileException` (una `IOException`, ver [D5](DECISIONES.md)).
   - Si `!canRead(path)` → `UnsupportedFormatException` (`"WavReader no puede leer archivos .txt"`, usando `getClass().getSimpleName()`).
   - Llama a `readFile(path)`, el **paso variable**.
2. `getSupportedExtensions()` es `abstract`: cada subclase dice qué extensiones maneja.
3. `readFile(path)` es `protected abstract`: solo las subclases lo ven e implementan; cuando se llama, la ruta ya está validada.
4. `canRead` es concreto y compara `AudioIOFactory.extensionOf(path)` contra `getSupportedExtensions()`.
5. Su constructor es `protected`: solo las subclases lo llaman (una clase abstracta no se instancia directamente). `AudioWriter` hace lo mismo.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import mx.iteso.audioflex.io.AudioReader;
import mx.iteso.audioflex.io.WavReader;

import java.io.IOException;
import java.nio.file.Path;

static AudioBuffer leer(AudioReader reader, Path p) throws IOException, UnsupportedFormatException {
    if (!reader.canRead(p)) {
        System.out.println("Este lector solo acepta " + reader.getSupportedExtensions());
    }
    return reader.read(p); // polimorfismo: se ejecuta el readFile de WavReader o de Mp3Reader
}
// leer(new WavReader(), Path.of("samples/pulsos.wav"));
```

**Cómo se prueba**

Por medio de sus subclases, en `WavReaderWriterTest`:
- `archivoInexistenteLanzaNoSuchFile` — primer paso del template.
- `extensionIncorrectaLanzaUnsupportedFormat` — segundo paso (`canRead`).

---

## `AudioWriter.java`

**Para qué sirve**

Lo mismo que `AudioReader`, pero para guardar: recibe un `AudioBuffer` y una ruta, hace las validaciones comunes y delega la codificación.

**Cómo funciona por dentro**

- `write(buffer, path)` es `public final` (Template Method):
  1. `requireNonNull` de buffer y ruta.
  2. Si `!canWrite(path)` → `UnsupportedFormatException`.
  3. Crea la carpeta destino si no existe: `Files.createDirectories(path.toAbsolutePath().getParent())`.
  4. Llama a `writeFile(buffer, path)` (`protected abstract`). Si el archivo existe, se sobrescribe.
- `getSupportedExtensions()` abstracto y `canWrite` concreto, igual que en el lector.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import mx.iteso.audioflex.io.AudioWriter;
import mx.iteso.audioflex.io.Mp3Writer;
import mx.iteso.audioflex.io.WavWriter;

import java.io.IOException;
import java.nio.file.Path;

static void guardarEnAmbos() throws IOException, UnsupportedFormatException {
    AudioBuffer tono = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);
    AudioWriter[] writers = {new WavWriter(), new Mp3Writer(128)};
    String[] nombres = {"salida/nueva/tono.wav", "salida/nueva/tono.mp3"};
    for (int i = 0; i < writers.length; i++) {
        writers[i].write(tono, Path.of(nombres[i])); // crea "salida/nueva" si no existe
    }
}
```

**Cómo se prueba**

`WavReaderWriterTest`:
- `creaLaCarpetaDestinoSiNoExiste` — guarda en `sub/carpeta/x.wav` dentro de una carpeta temporal y verifica que el archivo exista.
- `extensionIncorrectaLanzaUnsupportedFormat` — `WavWriter` con un `.txt`.

---

## `WavReader.java`

**Para qué sirve**

Lee archivos `.wav`/`.wave` con la API estándar de Java (`javax.sound.sampled`) y los convierte a `AudioBuffer`, respetando la profundidad original (8, 16, 24 o 32 bits).

**Cómo funciona por dentro**

`readFile(path)`:
1. `AudioSystem.getAudioInputStream(file)` lee el encabezado. Si Java no lo reconoce, lanza `UnsupportedAudioFileException`, que se **traduce** a `UnsupportedFormatException` conservando la causa.
2. `chooseInfo(format, path)` decide el `AudioInfo` en memoria: mismo sample rate y canales; si el archivo es PCM entero (`PCM_SIGNED`/`PCM_UNSIGNED`) con 8/16/24/32 bits se respetan los bits, si no (p. ej. WAV de punto flotante) se pide 16 bits. Canales o sample rate desconocidos → `UnsupportedFormatException`.
3. Si el formato del archivo no coincide exactamente con `info.toAudioFormat()` (por ejemplo, big-endian o float), se pide a Java Sound que lo convierta con `AudioSystem.getAudioInputStream(target, stream)`; si no puede (`isConversionSupported`), `UnsupportedFormatException`.
4. `stream.readAllBytes()` → `SampleConverter.bytesToSamples(data, info)` → `new AudioBuffer(info, ...)`.
5. El `finally` cierra el stream.

**Ejemplo de uso**

```java
AudioBuffer audio = new WavReader().read(Path.of("samples/tono_440hz.wav"));
System.out.println(audio); // AudioBuffer[44100 Hz, ..., x frames, y s]
```
(dentro de un método que declare `throws IOException, UnsupportedFormatException`).

**Cómo se prueba**

`WavReaderWriterTest`:
- `guardarYLeerConservaElAudio` (parametrizada 8, 16 y 24 bits) — guarda y relee: mismo `AudioInfo`, mismos frames y muestras iguales dentro de un escalón de cuantización.
- `archivoInexistenteLanzaNoSuchFile`, `archivoQueNoEsWavLanzaUnsupportedFormat`, `extensionIncorrectaLanzaUnsupportedFormat`.

Prueba manual: abrir en la app cualquier archivo de `samples/` y verificar que la forma de onda y la duración coinciden con lo que muestra un reproductor externo.

---

## `WavWriter.java`

**Para qué sirve**

Guarda un `AudioBuffer` como `.wav` PCM sin comprimir, con los bits por muestra de su `AudioInfo`.

**Cómo funciona por dentro**

- `SampleConverter.toBytes(buffer)` convierte las muestras a bytes little-endian (recortando a [-1, 1]).
- Envuelve esos bytes en un `AudioInputStream` (con `info.toAudioFormat()` y el número de frames) y llama a `AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file)`. Java Sound escribe el encabezado de 44 bytes; nosotros solo damos los datos.
- `try-with-resources` cierra el stream automáticamente.
- Su `writeFile` solo declara `IOException`: está permitido que un método sobrescrito declare *menos* excepciones que el original.

**Ejemplo de uso**

```java
AudioBuffer silencio = new AudioBuffer(new AudioInfo(8000, 1, 16), 8000); // 1 s
new WavWriter().write(silencio, Path.of("salida/silencio.wav"));          // 44 + 16000 bytes
```

**Cómo se prueba**

`WavReaderWriterTest`:
- `elArchivoTieneElTamanoEsperado` — 1 s mono 16 bits a 8 kHz pesa exactamente `44 + 16000` bytes.
- `guardarYLeerConservaElAudio` y `creaLaCarpetaDestinoSiNoExiste`.

---

## `Mp3Reader.java`

**Para qué sirve**

Lee archivos `.mp3`. Como el MP3 está comprimido, primero hay que **decodificarlo** a PCM; eso lo hace la librería mp3spi (con JLayer) ([D11](DECISIONES.md)). Siempre entrega audio de 16 bits.

**Cómo funciona por dentro**

1. Usa las clases de mp3spi **directamente** — `new MpegAudioFileReader().getAudioInputStream(file)` — en lugar de `AudioSystem`, para que quede explícito qué librería trabaja y no depender del orden de registro de proveedores ([D12](DECISIONES.md)). `UnsupportedAudioFileException` → `UnsupportedFormatException`.
2. Crea `AudioInfo(sampleRate, canales, 16)` a partir del formato MPEG; si es inválido, cierra el stream y lanza `UnsupportedFormatException`.
3. `new MpegFormatConversionProvider().getAudioInputStream(info.toAudioFormat(), source)` convierte de MPEG a PCM 16 bits little-endian; luego `readAllBytes()` + `SampleConverter.bytesToSamples`. Los dos streams (`source` y `pcmStream`) se abren en el **mismo** try-with-resources: si abrir el segundo falla, Java cierra el primero automáticamente.
4. Errores: `IllegalArgumentException` del convertidor → `UnsupportedFormatException`; cualquier otra `RuntimeException` de JLayer (archivo corrupto) → `IOException`.
- **Retardo del codificador:** un MP3 trae unos ~50 ms de silencio extra; no se recorta ([D15](DECISIONES.md)), por eso las pruebas comparan la duración con tolerancia de 0.1 s.

**Ejemplo de uso**

```java
AudioBuffer mp3 = new Mp3Reader().read(Path.of("samples/acorde_estereo.mp3"));
System.out.println(mp3.getInfo().getBitsPerSample()); // 16
```

**Cómo se prueba**

`Mp3ReaderWriterTest`:
- `guardarYLeerMp3ConservaFormatoYDuracion` — tono de 1 s a 128 kbps: se relee con 44.1 kHz, 2 canales, duración 1 ± 0.1 s y pico 0.5 ± 0.1 (el MP3 pierde información, así que no se compara muestra por muestra).
- `archivoQueNoEsMp3` — un `.mp3` con texto → `UnsupportedFormatException`.

Prueba manual: escuchar `samples/acorde_estereo.mp3` en la app y compararlo con `samples/acorde_estereo.wav`.

---

## `Mp3Writer.java`

**Para qué sirve**

Guarda un `AudioBuffer` como `.mp3` con **bitrate constante** (CBR) usando jump3r, el codificador LAME escrito en Java puro ([D11](DECISIONES.md)). Más kbps = mejor calidad y archivo más grande. Lo usa `AudioCompressor` con el bitrate de cada preset.

**Cómo funciona por dentro**

- Constructores sobrecargados: `Mp3Writer()` usa `DEFAULT_BITRATE_KBPS` (192); `Mp3Writer(int kbps)` valida contra `VALID_BITRATES` (8…320) y lanza `IllegalArgumentException` si no es estándar.
- `writeFile(buffer, path)`:
  1. Validaciones de formato MP3: máximo 2 canales y sample rate en `VALID_SAMPLE_RATES` (8 k a 48 k); si no → `UnsupportedFormatException`.
  2. El codificador recibe PCM 16 bits con signo little-endian: `info.withBitsPerSample(16)` + `SampleConverter.samplesToBytes`.
  3. Crea `new LameEncoder(pcmFormat, bitrateKbps, channelMode, QUALITY_MIDDLE, false)`; `channelMode` es `MONO` o `JOINT_STEREO`; `false` = sin VBR (bitrate constante).
  4. **Codificación por bloques:** pide `getPCMBufferSize()` (cuántos bytes PCM acepta por llamada) y `getMP3BufferSize()` (tamaño del bloque de salida). En un `while` va pasando trozos con `encodeBuffer(pcm, position, length, block)` y escribe lo producido en un `ByteArrayOutputStream`.
  5. `encodeFinish(block)` vacía lo que el codificador tenía pendiente (los últimos frames MP3). El `finally` hace `encoder.close()`.
  6. `Files.write(path, mp3.toByteArray())`.
- Idea de la compresión (en el Javadoc de la clase): el codificador analiza las frecuencias de cada bloque y descarta lo que el oído casi no percibe; 128 kbps ocupa ~11 veces menos que un WAV de calidad CD (1411 kbps).

**Ejemplo de uso**

```java
AudioBuffer tono = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);
Mp3Writer writer = new Mp3Writer(128);
writer.write(tono, Path.of("salida/tono_128.mp3"));  // ~16 KB por segundo
System.out.println(writer.getBitrateKbps());         // 128
```

**Cómo se prueba**

`Mp3ReaderWriterTest`:
- `menorBitrateProduceArchivoMasChico` — el mismo ruido a 64 kbps pesa menos que a 256 kbps, y ambos mucho menos que el WAV.
- `validaciones` — bitrate 100 → `IllegalArgumentException`; constructor vacío = 192 kbps; 37,000 Hz y 6 canales → `UnsupportedFormatException`.
- `guardarYLeerMp3ConservaFormatoYDuracion` y `convertirWavAMp3ConLaFabrica`.

Prueba manual: exportar el mismo audio a 64 y a 320 kbps y escuchar ambos; a 64 kbps los agudos se oyen "aguados".

---

## Conceptos de POO en este paquete

- **Clases abstractas:** `AudioReader` y `AudioWriter` (no se instancian; obligan a implementar `readFile`/`writeFile` y `getSupportedExtensions`).
- **Patrón Template Method:** `read()`/`write()` son `final` y definen los pasos; el paso variable es `protected abstract`.
- **Herencia y sobrescritura (`@Override`):** `WavReader`, `Mp3Reader`, `WavWriter`, `Mp3Writer`.
- **Polimorfismo:** la fábrica devuelve `AudioReader`/`AudioWriter`; quien llama no sabe si es WAV o MP3. `AudioCompressor` elige el escritor en tiempo de ejecución.
- **Patrón Factory:** `AudioIOFactory.getReader/getWriter`.
- **Modificador `protected`:** `readFile`/`writeFile` solo visibles para subclases.
- **Colecciones y genéricos:** `Map<String, Supplier<AudioReader>>` (`TreeMap`), `List.of`, `Set.of`, `Collections.unmodifiableSet`.
- **Interfaces funcionales y referencias a constructor:** `Supplier` y `WavReader::new`.
- **Miembros `static`:** bloque `static` de inicialización, constantes `DEFAULT_BITRATE_KBPS`, `VALID_BITRATES`, `VALID_SAMPLE_RATES`.
- **Sobrecarga de constructores y encapsulamiento:** `Mp3Writer()` / `Mp3Writer(int)` con `bitrateKbps` `private final` validado.
- **Excepciones checked y traducción de excepciones:** `UnsupportedAudioFileException` → `UnsupportedFormatException` con `cause`; `IOException` sin envolver ([D5](DECISIONES.md)).
- **`try-with-resources` / `finally`:** cierre de streams y del codificador.
- **Composición con librerías externas:** mp3spi/JLayer para decodificar, jump3r para codificar.
