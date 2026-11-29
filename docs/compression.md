# Paquete `compression`

`compression` reduce el tamaño de un audio. Toma un `AudioBuffer` (muestras `float` en [-1, 1] por canal), le baja la calidad según una "receta" (`CompressionSettings`) — menos sample rate, mono, menos bits — y lo guarda como WAV o como MP3 con cierto bitrate. Al final entrega un `CompressionReport` con el tamaño antes y después.
No implementa algoritmos propios de audio: **reutiliza** `Resampler` (core), `LowPassFilter` (effects) y los escritores de `io`.

**Revisa:** Eric

## Diagrama de clases

```mermaid
classDiagram
    class AudioCompressor {
        +applySettings(AudioBuffer in, CompressionSettings s) AudioBuffer
        +compress(Path src, Path dst, CompressionSettings s) CompressionReport
        +compress(Path src, Path dst, CompressionPreset p) CompressionReport
        +estimateSize(AudioBuffer in, CompressionSettings s, boolean asMp3) long
        -toMono(AudioBuffer in) AudioBuffer
    }
    class CompressionSettings {
        <<inmutable>>
        -sampleRate Integer
        -mono boolean
        -bitsPerSample Integer
        -mp3BitrateKbps int
        +builder() Builder$
        +resultingInfo(AudioInfo original) AudioInfo
    }
    class Builder {
        +sampleRate(int hz) Builder
        +mono(boolean mono) Builder
        +bitsPerSample(int bits) Builder
        +mp3Bitrate(int kbps) Builder
        +build() CompressionSettings
    }
    class CompressionPreset {
        <<enumeration>>
        HIGH
        MEDIUM
        LOW
        +getDisplayName() String
        +getSettings() CompressionSettings
    }
    class CompressionReport {
        <<inmutable>>
        +getOriginalBytes() long
        +getCompressedBytes() long
        +getRatio() double
        +getSavedPercent() double
        +formatBytes(long bytes) String$
    }
    CompressionSettings +-- Builder : clase interna
    Builder ..> CompressionSettings : crea
    CompressionPreset *-- CompressionSettings : tiene
    AudioCompressor ..> CompressionSettings : usa
    AudioCompressor ..> CompressionPreset : usa
    AudioCompressor ..> CompressionReport : crea
    AudioCompressor ..> Resampler : core
    AudioCompressor ..> LowPassFilter : effects
    AudioCompressor ..> AudioIOFactory : io
    AudioCompressor ..> Mp3Writer : io
    CompressionReport --> AudioInfo
    CompressionSettings ..> Mp3Writer : valida con sus constantes
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `CompressionSettings.java` | "Receta" inmutable de compresión, construida con el patrón Builder. |
| `CompressionPreset.java` | Enum con tres recetas listas: `HIGH`, `MEDIUM`, `LOW`. |
| `AudioCompressor.java` | Aplica la receta a un buffer o a un archivo y estima tamaños. |
| `CompressionReport.java` | Resultado: bytes antes/después, razón de compresión y % ahorrado. |

**¿Dónde se ahorra espacio?** En un WAV el tamaño de los datos es `sampleRate × canales × bytesPorMuestra × segundos`, así que bajar cualquiera de los tres reduce el archivo en la misma proporción. En un MP3 el tamaño depende casi solo del bitrate: `kbps × 1000 / 8 × segundos`.

---

## `CompressionSettings.java`

**Para qué sirve**

Guarda qué cambios hacer: sample rate destino, si convertir a mono, bits por muestra (para WAV) y bitrate (para MP3). Cada opción es opcional: lo que no se indica se conserva igual que en el audio original.

**Cómo funciona por dentro**

- `sampleRate` y `bitsPerSample` son `Integer` (no `int`) para poder valer `null` = "no cambiar". `mono` por defecto es `false` y el bitrate por defecto es `Mp3Writer.DEFAULT_BITRATE_KBPS` (192).
- **Patrón Builder:** el constructor es `private` y recibe un `Builder`. La única forma de crear el objeto es `CompressionSettings.builder()...build()`. Cada método del Builder asigna un valor y hace `return this`, por eso se pueden encadenar llamadas en cualquier orden.
- `Builder` es una **clase interna `static`**: no necesita una instancia de `CompressionSettings` para existir, y puede leer/escribir los campos privados de la clase externa.
- `build()` valida **todo junto** antes de crear el objeto (`IllegalArgumentException`):
  - el sample rate debe estar en `Mp3Writer.VALID_SAMPLE_RATES` — así cualquier receta se puede exportar a WAV **y** a MP3 sin fallar a la mitad ([D21](DECISIONES.md));
  - los bits deben pasar `AudioInfo.isSupportedBitDepth`;
  - el bitrate debe estar en `Mp3Writer.VALID_BITRATES`.
- `resultingInfo(original)` calcula el `AudioInfo` final: toma el valor de la receta si existe, si no el del original; con `mono` los canales son 1.
- Inmutable (campos `final`, sin setters) y con `equals`/`hashCode`/`toString` sobrescritos (`Objects.equals` maneja bien los `null`).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.compression.CompressionSettings;
import mx.iteso.audioflex.core.AudioInfo;

CompressionSettings voz = CompressionSettings.builder()
        .sampleRate(22_050)
        .mono(true)
        .mp3Bitrate(96)
        .build();

AudioInfo resultado = voz.resultingInfo(AudioInfo.cdQuality());
System.out.println(resultado);   // 22050 Hz, mono, 16 bits  (los bits no se tocaron)
System.out.println(voz);         // CompressionSettings[sampleRate=22050 Hz, mono, bits=originales, mp3=96 kbps]
```

**Cómo se prueba**

`CompressionTest`:
- `builderConValoresPorDefectoNoCambiaNada` — sin llamadas, `getSampleRate()` es `null`, no es mono, bitrate 192 y `resultingInfo` devuelve el mismo formato.
- `builderEncadenaYValida` — el formato resultante de 22.05 kHz/mono/8 bits; el orden de las llamadas no importa (`equals`); 12,345 Hz, 12 bits y 100 kbps lanzan `IllegalArgumentException`.

---

## `CompressionPreset.java`

**Para qué sirve**

Tres configuraciones listas para que el usuario no tenga que saber qué es un sample rate o un bitrate. La app las muestra en una lista desplegable.

| Preset | `toString()` | Sample rate | Canales | Bits (WAV) | MP3 |
|---|---|---|---|---|---|
| `HIGH` | Alta calidad | 44,100 Hz | originales | 16 | 192 kbps |
| `MEDIUM` | Calidad media | 32,000 Hz | originales | 16 | 128 kbps |
| `LOW` | Calidad baja (voz) | 22,050 Hz | mono | 8 | 64 kbps |

**Cómo funciona por dentro**

- Es un `enum` con **atributos** (`displayName`, `settings`), **constructor** (implícitamente privado) y **métodos** (`getDisplayName`, `getSettings`).
- Cada constante se construye con el Builder de `CompressionSettings`. Como el `enum` se inicializa al cargarse, si algún preset tuviera un valor inválido el error aparecería en cuanto se use la clase.
- `toString()` se sobrescribe para devolver el nombre en español; así un `ComboBox` de JavaFX lo muestra bonito sin código extra.
- `values()` (lo genera Java) permite recorrer los tres, como hace la prueba.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.compression.CompressionPreset;

for (CompressionPreset p : CompressionPreset.values()) {
    System.out.println(p + " -> " + p.getSettings());
}
int kbps = CompressionPreset.LOW.getSettings().getMp3BitrateKbps(); // 64
```

**Cómo se prueba**

`CompressionTest.hayTresPresetsConCalidadDecreciente` — hay exactamente 3, el bitrate baja de `HIGH` a `MEDIUM` a `LOW`, `LOW` es mono y `MEDIUM.toString()` es `"Calidad media"`.

---

## `AudioCompressor.java`

> **Nota sobre el reporte:** si el destino es `.mp3`, el formato "después" se reporta con **16 bits** (método `AudioCompressor.savedInfo`), porque el MP3 siempre se codifica y decodifica a 16 bits; los bits por muestra del preset solo aplican a WAV. Lo verifica `CompressionTest.elReporteDeUnMp3IndicaDieciseisBits`.

**Para qué sirve**

Aplica una receta de compresión: en memoria (`applySettings`), de archivo a archivo (`compress`), o solo calcula cuánto pesaría (`estimateSize`), útil para mostrarlo en la interfaz antes de exportar.

**Cómo funciona por dentro**

`applySettings(input, settings)` — nunca modifica `input` ([D7](DECISIONES.md)); empieza con `new AudioBuffer(input)`:
1. **Mono** (si se pide y hay más de un canal): `toMono` promedia los canales frame por frame (`suma / canales`). Se promedia en vez de sumar para que no sature. Se hace primero porque así los pasos siguientes procesan menos datos.
2. **Sample rate** (si se pide uno distinto):
   - Si se **baja**, primero aplica un filtro **anti-aliasing**: `new LowPassFilter(targetRate * 0.45).apply(result)`. Un formato de `N` Hz solo puede representar frecuencias hasta `N / 2` (frecuencia de Nyquist); lo que esté arriba, al remuestrear, se "refleja" como ruido metálico (*aliasing*). El corte se pone en 45 % del nuevo sample rate, un poco abajo del límite, porque el filtro es de primer orden y atenúa suavemente ([D18](DECISIONES.md)).
   - Después `Resampler.toSampleRate(result, targetRate)`, que conserva la duración.
3. **Bits**: aquí solo cambia la "etiqueta". Se crea el buffer final con `settings.resultingInfo(input.getInfo())`. La pérdida real ocurre al guardar el WAV, cuando `SampleConverter` redondea a menos bits.

`compress(source, target, settings)`:
1. `AudioIOFactory.read(source)` → `applySettings`.
2. Elige el escritor (**polimorfismo**, variable de tipo `AudioWriter`): si la extensión del destino es `mp3` crea `new Mp3Writer(settings.getMp3BitrateKbps())` para respetar el bitrate de la receta; si no, `AudioIOFactory.getWriter(target)` (WAV usa los bits de la receta).
3. `writer.write(compressed, target)` y devuelve `new CompressionReport(Files.size(source), Files.size(target), ...)` — tamaños **reales** en disco.

`compress(source, target, preset)` es una **sobrecarga** que solo hace `compress(source, target, preset.getSettings())`.

`estimateSize(input, settings, asMp3)`: MP3 → `kbps × 1000 / 8 × segundos`; WAV → `44 + getPcmSizeInBytes(frames)` con el formato resultante (44 = encabezado WAV).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.compression.*;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import java.io.IOException;
import java.nio.file.Path;

static void ejemplo() throws IOException, UnsupportedFormatException {
    AudioCompressor compressor = new AudioCompressor();

    // 1) De archivo a archivo con un preset
    CompressionReport r = compressor.compress(
            Path.of("samples/acorde_estereo.wav"), Path.of("salida/acorde.mp3"), CompressionPreset.LOW);
    System.out.println(r);

    // 2) En memoria y estimando tamaños
    AudioBuffer tono = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);
    AudioBuffer chico = compressor.applySettings(tono, CompressionPreset.LOW.getSettings());
    System.out.println(chico.getInfo());                       // 22050 Hz, mono, 8 bits
    CompressionSettings s = CompressionSettings.builder().mp3Bitrate(128).build();
    System.out.println(compressor.estimateSize(tono, s, true)); // 16000 bytes
}
```

**Cómo se prueba**

`CompressionTest`:
- `applySettingsCambiaElFormatoYConservaLaDuracion` — con `LOW` el resultado es 22,050 Hz / mono / 8 bits, sigue durando 1 s, y el original sigue en estéreo.
- `comprimirWavReduceElTamanoProporcionalmente` — WAV con `LOW`: ½ (sample rate) × ½ (mono) × ½ (bits) = 1/8 → razón 8.0 y 87.5 % de ahorro; `getOriginalBytes()` coincide con el archivo.
- `comprimirAMp3ConCadaPreset` — a MP3 con los tres presets: cada uno pesa menos que el original y menos que el preset anterior; el `toString` contiene "Ahorro".
- `estimacionDeTamano` — 128 kbps × 1 s = 16,000 bytes; WAV CD de 1 s = 44 + 176,400.

Prueba manual: comprimir `samples/ruido_blanco.wav` con `LOW` (a WAV y a MP3) y compararlo con el original: debe sonar más "opaco" (sin los agudos que el filtro anti-aliasing quitó, corte ≈ 9.9 kHz) pero sin silbidos metálicos. `samples/acorde_estereo.wav` comprimido con `LOW` debe seguir sonando igual de afinado, solo en mono.

---

## `CompressionReport.java`

**Para qué sirve**

Resume el resultado de una compresión para mostrarlo al usuario: tamaño antes y después, formato antes y después, razón de compresión y porcentaje ahorrado.

**Cómo funciona por dentro**

- **Objeto de valor inmutable:** clase `final`, cinco campos `private final`, solo getters.
- **Métodos calculados** en lugar de guardar datos repetidos:
  - `getRatio()` = original / comprimido (10 = "10 a 1"); devuelve 0 si el comprimido mide 0 (evita dividir entre cero).
  - `getSavedPercent()` = `100 × (original − comprimido) / original`; puede ser **negativo** si el archivo creció (por ejemplo, al "comprimir" un audio de 22 kHz con el preset `HIGH`, que lo sube a 44.1 kHz).
- `formatBytes(long)` es `static`: `< 1024` → `"500 B"`, `< 1 MB` → `"1.5 KB"`, si no `"2.00 MB"`. Usa `Locale.ROOT` para que el decimal sea punto en cualquier computadora.
- `toString()` arma un texto de tres líneas con `%n` (valores ilustrativos):
  ```
  Antes: 172.3 KB (44100 Hz, estéreo, 16 bits)
  Después: 8.0 KB (22050 Hz, mono, 16 bits, MP3)
  Ahorro: 95.4% (21.6:1)
  ```

**Ejemplo de uso**

```java
import mx.iteso.audioflex.compression.CompressionReport;
import mx.iteso.audioflex.core.AudioInfo;

CompressionReport r = new CompressionReport(
        176_444, 22_094, AudioInfo.cdQuality(), new AudioInfo(22_050, 1, 8), "wav");
System.out.println(r.getRatio());                     // ~7.99
System.out.println(r.getSavedPercent());              // ~87.5
System.out.println(CompressionReport.formatBytes(1536)); // 1.5 KB
System.out.println(r);
```

**Cómo se prueba**

- `CompressionTest.formatoDeBytes` — `"500 B"`, `"1.5 KB"`, `"2.00 MB"`.
- `CompressionTest.comprimirWavReduceElTamanoProporcionalmente` — `getRatio`, `getSavedPercent` y `getOriginalBytes` con archivos reales.
- `CompressionTest.comprimirAMp3ConCadaPreset` — `getCompressedBytes` y `toString`.

---

## Conceptos de POO en este paquete

- **Patrón Builder:** `CompressionSettings.builder()...build()`, con validación conjunta en `build()` ([D21](DECISIONES.md)).
- **Clase interna estática:** `CompressionSettings.Builder`.
- **Clases inmutables / objetos de valor:** `CompressionSettings` y `CompressionReport`.
- **Enum con atributos, constructor y métodos:** `CompressionPreset`, con `toString()` sobrescrito.
- **Composición:** cada `CompressionPreset` *tiene* un `CompressionSettings`; `AudioCompressor` usa `Resampler`, `LowPassFilter`, `AudioIOFactory` y `Mp3Writer` en vez de reimplementarlos.
- **Sobrecarga de métodos:** `compress(..., CompressionSettings)` y `compress(..., CompressionPreset)`.
- **Polimorfismo:** el escritor se guarda en una variable `AudioWriter` (WAV o MP3 según el destino); `LowPassFilter` se usa a través de `apply()` de su clase abstracta.
- **Wrapper `Integer` vs. `int`:** `null` significa "conservar el original".
- **Sobrescritura de `Object`:** `equals`, `hashCode`, `toString` en `CompressionSettings`; `toString` en `CompressionReport`.
- **Miembros `static`:** `builder()`, `formatBytes()`.
- **Excepciones:** `IllegalArgumentException` en `build()`; `IOException` y `UnsupportedFormatException` propagadas con `throws` en `compress`.
