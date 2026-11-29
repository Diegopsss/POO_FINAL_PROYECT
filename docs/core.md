# Paquete `core`

`core` es la base de todo el proyecto. Aquí vive `AudioBuffer`, el "contenedor" de sonido en memoria: un arreglo `float[canal][frame]` con muestras entre -1 y 1, más su formato (`AudioInfo`). Todos los demás paquetes (io, effects, edit, mix, compression, playback, analysis) reciben y/o devuelven un `AudioBuffer`, así que ninguno tiene que saber si el audio venía de un WAV de 8 bits o de un MP3.
Además incluye tres clases utilitarias: `SampleConverter` (bytes ↔ float), `Resampler` (cambiar el número de frames) y `SignalGenerator` (crear audio sintético para pruebas y para `samples/`).

**Revisa:** los tres (Eric, Diego, Alejandro)

## Diagrama de clases

```mermaid
classDiagram
    class AudioInfo {
        <<inmutable>>
        +CD_SAMPLE_RATE int$
        -sampleRate int
        -channels int
        -bitsPerSample int
        +cdQuality() AudioInfo$
        +isSupportedBitDepth(int bits) boolean$
        +getBytesPerFrame() int
        +framesToSeconds(long frames) double
        +secondsToFrames(double seconds) int
        +withSampleRate(int hz) AudioInfo
        +withChannels(int n) AudioInfo
        +withBitsPerSample(int bits) AudioInfo
        +toAudioFormat() AudioFormat
    }
    class AudioBuffer {
        -info AudioInfo
        -samples float[][]
        +getSample(int ch, int frame) float
        +setSample(int ch, int frame, float v)
        +getChannelData(int ch) float[]
        +getSamplesCopy() float[][]
        +slice(int start, int end) AudioBuffer
        +replaceRange(int start, int end, AudioBuffer r) AudioBuffer
        +isCompatibleWith(AudioBuffer other) boolean
        +clone() AudioBuffer
    }
    class Cloneable {
        <<interface>>
    }
    class SampleConverter {
        <<utility>>
        +bytesToSamples(byte[] data, AudioInfo info) float[][]$
        +samplesToBytes(float[][] s, AudioInfo info) byte[]$
        +toBytes(AudioBuffer b) byte[]$
        +clamp(float s) float$
    }
    class Resampler {
        <<utility>>
        +stretch(AudioBuffer src, int frames, AudioInfo info) AudioBuffer$
        +toSampleRate(AudioBuffer src, int hz) AudioBuffer$
    }
    class SignalGenerator {
        <<utility>>
        +sine(AudioInfo, double hz, double s, float amp) AudioBuffer$
        +whiteNoise(AudioInfo, double s, float amp, long seed) AudioBuffer$
        +sweep(AudioInfo, double from, double to, double s, float amp) AudioBuffer$
        +silence(AudioInfo, double s) AudioBuffer$
    }
    class AudioFormat {
        <<Java Sound>>
    }
    Cloneable <|.. AudioBuffer
    AudioBuffer *-- AudioInfo : tiene
    AudioInfo ..> AudioFormat : toAudioFormat()
    SampleConverter ..> AudioInfo : usa
    SampleConverter ..> AudioBuffer : usa
    Resampler ..> AudioBuffer : crea
    SignalGenerator ..> AudioBuffer : crea
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioInfo.java` | "Ficha técnica" inmutable del audio: sample rate, canales y bits por muestra. |
| `AudioBuffer.java` | El audio en memoria: muestras `float` en [-1, 1] por canal + su `AudioInfo`. |
| `SampleConverter.java` | Traduce bytes PCM little-endian (8/16/24/32 bits) a `float` y de regreso. |
| `Resampler.java` | Estira o encoge un audio a otro número de frames con interpolación lineal. |
| `SignalGenerator.java` | Fabrica audio sintético: seno, ruido blanco, barrido y silencio. |

---

## `AudioInfo.java`

**Para qué sirve**

Describe el *formato* de un audio, sin contener sonido: cuántas muestras por segundo (`sampleRate`), cuántos canales (1 = mono, 2 = estéreo) y con cuántos bits se guarda cada muestra en disco (8, 16, 24 o 32). Cada `AudioBuffer` tiene uno.

**Cómo funciona por dentro**

- Es una clase `final` con tres atributos `private final` y sin setters → **inmutable**. Por eso varios buffers pueden compartir el mismo objeto sin riesgo, y no hace falta copiarlo (ver [D6](DECISIONES.md)).
- El constructor valida todo: `sampleRate > 0`, `channels >= 1` y `isSupportedBitDepth(bits)`; si no, lanza `IllegalArgumentException` ([D4](DECISIONES.md): errores de programación → excepciones no-checked).
- Para "cambiar" algo se crea otro objeto: `withSampleRate`, `withChannels`, `withBitsPerSample`.
- Cálculos útiles:
  - `getBytesPerSample()` = `bits / 8`; `getBytesPerFrame()` = bytes por muestra × canales (estéreo 16 bits = 4 bytes).
  - `getPcmSizeInBytes(frames)` = frames × bytes por frame (tamaño de los datos de un WAV, sin encabezado).
  - `framesToSeconds` divide entre el sample rate; `secondsToFrames` multiplica y **redondea** con `Math.round`.
- `toAudioFormat()` traduce a la clase `AudioFormat` de Java Sound. Convención del proyecto: 8 bits **sin signo** (`PCM_UNSIGNED`, como lo define WAV), 16/24/32 bits **con signo**, siempre little-endian (`bigEndian = false`).
- Sobrescribe `equals`/`hashCode` (compara los tres campos) y `toString` (`"44100 Hz, estéreo, 16 bits"`).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioInfo;
import javax.sound.sampled.AudioFormat;

AudioInfo cd = AudioInfo.cdQuality();                 // 44100 Hz, estéreo, 16 bits
AudioInfo voz = cd.withSampleRate(22_050).withChannels(1);
System.out.println(voz);                              // 22050 Hz, mono, 16 bits
System.out.println(cd);                               // cd no cambió

int unSegundo = cd.secondsToFrames(1.0);              // 44100
long bytes = cd.getPcmSizeInBytes(unSegundo);         // 176400
AudioFormat formatoJava = cd.toAudioFormat();         // PCM_SIGNED, little-endian
```

**Cómo se prueba**

`AudioInfoTest`:
- `constructorRechazaValoresInvalidos` — sample rate 0, 0 canales y 12 bits lanzan `IllegalArgumentException`.
- `calculaBytesYTiempos` — bytes por muestra/frame, 176,400 bytes por segundo en calidad CD, conversiones frames ↔ segundos.
- `losMetodosWithNoModificanElOriginal` — los `with...` devuelven objetos nuevos y el original queda igual (inmutabilidad).
- `equalsYHashCodeSonConsistentes` — objetos iguales tienen el mismo hash; distinto número de canales → no son iguales; `equals(null)` es `false`.
- `convierteAAudioFormat` — 16 bits → `PCM_SIGNED` little-endian; 8 bits → `PCM_UNSIGNED`.
- `toStringEsLegible` — el texto exacto `"44100 Hz, estéreo, 16 bits"`.

---

## `AudioBuffer.java`

**Para qué sirve**

Es el audio en memoria y la pieza central del proyecto. Guarda `float[canal][frame]` normalizado a [-1, 1]. Trabajar en `float` hace que todas las operaciones sean independientes del formato original: subir el volumen al doble es multiplicar por 2, venga de 8, 16 o 24 bits. La conversión a bytes solo ocurre al leer/guardar/reproducir.

**Cómo funciona por dentro**

- **Tres constructores (sobrecarga):**
  - `AudioBuffer(AudioInfo, int frameCount)` → buffer en silencio (Java inicializa los `float` en 0).
  - `AudioBuffer(AudioInfo, float[][] samples)` → valida que el número de canales coincida con el `AudioInfo` y que todos los canales midan lo mismo, y **copia** cada arreglo con `Arrays.copyOf`. Así, modificar después el arreglo original no afecta al buffer.
  - `AudioBuffer(AudioBuffer other)` → constructor copia; reutiliza el anterior con `this(other.info, other.samples)`, que ya hace la copia profunda.
- **Encapsulamiento:** `samples` es `private`. `getSample`/`setSample` validan índices (`checkIndexes`) y lanzan `IndexOutOfBoundsException`. `getChannelData` y `getSamplesCopy` devuelven **copias**, nunca el arreglo interno.
- `setSample` **no recorta** a [-1, 1]: durante el procesamiento (por ejemplo, al mezclar) una muestra puede pasarse; se recorta al guardar o reproducir (`SampleConverter.clamp`).
- `slice(start, end)` funciona como `String.substring`: `[start, end)`, con `Arrays.copyOfRange`.
- `replaceRange(start, end, replacement)` es la operación base de edición ([D14](DECISIONES.md)). Calcula la nueva longitud `start + replacement.frames + (frames - end)` y arma el resultado con tres `System.arraycopy` por canal: lo de antes del rango, el reemplazo y lo de después. Con ella se hacen pegar (`replaceRange(p, p, clip)`), borrar (`replaceRange(a, b, vacío)`) y aplicar un efecto solo a una selección. Exige `isCompatibleWith` (mismos canales y sample rate; los bits no importan porque en memoria todo es `float`).
- **Nunca modifica el buffer original** en `slice`/`replaceRange`: devuelve uno nuevo ([D7](DECISIONES.md)).
- **`clone()` con copia profunda** ([D6](DECISIONES.md)): `super.clone()` solo copia la referencia al arreglo (copia superficial); por eso después se hace `copy.samples = getSamplesCopy()`. Por esta razón `samples` no es `final`. `CloneNotSupportedException` no puede ocurrir y se convierte en `AssertionError`.
- `equals` usa `Arrays.deepEquals` (compara arreglos 2D por contenido), `hashCode` usa `Arrays.deepHashCode`, y `toString` da `"AudioBuffer[44100 Hz, estéreo, 16 bits, 44100 frames, 1.00 s]"`.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;

AudioInfo mono = new AudioInfo(8000, 1, 16);
AudioBuffer a = new AudioBuffer(mono, new float[][]{{0.1f, 0.2f, 0.3f, 0.4f}});

AudioBuffer medio = a.slice(1, 3);               // {0.2, 0.3}
AudioBuffer pegado = a.replaceRange(2, 2, medio); // {0.1, 0.2, 0.2, 0.3, 0.3, 0.4}
AudioBuffer sinMedio = a.replaceRange(1, 3, new AudioBuffer(mono, 0)); // {0.1, 0.4}

AudioBuffer copia = new AudioBuffer(a);          // o a.clone()
copia.setSample(0, 0, 0.9f);                     // 'a' sigue valiendo 0.1 en (0, 0)
System.out.println(a.getDurationSeconds());      // 4 / 8000 = 0.0005
```

**Cómo se prueba**

`AudioBufferTest`:
- `bufferNuevoEstaEnSilencio` — tamaño, canales y muestras en 0.
- `elConstructorCopiaElArregloRecibido` — cambiar el arreglo original no cambia el buffer.
- `rechazaCanalesInconsistentes` — canales que no coinciden, longitudes distintas y frames negativos → `IllegalArgumentException`.
- `constructorCopiaYCloneSonProfundos` — después de modificar el original, la copia y el clon conservan el valor viejo.
- `getChannelDataDevuelveCopia` — modificar lo devuelto no afecta al buffer.
- `sliceDevuelveElFragmentoPedido` y `validaIndices` — rangos correctos e `IndexOutOfBoundsException` en índices inválidos.
- `equalsHashCodeYToString`, `calculaLaDuracion` — contrato de `Object` y duración (66,150 frames a 44.1 kHz = 1.5 s).
- `replaceRangeSustituyeElFragmento` — sustituir, insertar al inicio, formatos incompatibles y `isCompatibleWith`.

---

## `SampleConverter.java`

**Para qué sirve**

Es el "traductor" entre los **bytes** de un archivo PCM y las muestras `float` de `AudioBuffer`. Lo usan `WavReader`, `WavWriter`, `Mp3Reader`, `Mp3Writer`, `AudioPlayer` y `Mixer`.

**Cómo funciona por dentro**

- Clase utilitaria: `final`, constructor `private`, todo `static` (como `java.lang.Math`).
- **Intercalado:** en el archivo los canales van alternados frame por frame: `L0 R0 L1 R1 ...`. `bytesToSamples` recorre `frame` y dentro `ch`, avanzando `pos` de `bytesPerSample` en `bytesPerSample`. Si al final sobran bytes que no completan un frame, se ignoran (`frames = data.length / bytesPerFrame`, división entera).
- **Decodificación little-endian (`decodeSample`)**: el byte menos significativo va primero. Para 16 bits:
  `(d[pos] & 0xFF) | (d[pos + 1] << 8)`.
  - `& 0xFF` convierte un `byte` (que en Java tiene signo, -128..127) a 0..255.
  - El byte **más significativo** se deja sin `& 0xFF` a propósito: al promoverse a `int` conserva el signo (*extensión de signo*), así el número final sale negativo cuando debe. Lo mismo para 24 bits (`d[pos + 2] << 16`) y 32 bits (`d[pos + 3] << 24`).
  - Luego se divide entre la escala: 2^7, 2^15, 2^23 o 2^31 (`SCALE_8`… `SCALE_32`; la de 32 bits es `double` para no perder precisión).
  - **8 bits es sin signo:** el silencio es 128, por eso se resta 128 antes de dividir.
- **Codificación (`encodeSample`)**: se multiplica por la escala, se redondea (`Math.round`), se recorta al rango del entero (`clampInt`, p. ej. -32768..32767) y se escriben los bytes con desplazamientos a la derecha: `(byte) v`, `(byte) (v >> 8)`, … En 8 bits se suma 128 al final.
- `samplesToBytes` primero aplica `clamp` a [-1, 1] a cada muestra; sin esto, un 1.2 en 16 bits "daría la vuelta" y se volvería un número negativo (un chasquido fuerte). Nota: 1.0 × 32768 = 32768 no cabe, así que se guarda como 32767; -1.0 sí cabe exacto (-32768).
- `toBytes(buffer)` es un atajo que usa el `AudioInfo` del propio buffer.

Ejemplo a mano: L = 0.5 → 0.5 × 32768 = 16384 = `0x4000` → bytes `00 40`; R = -1 → -32768 = `0x8000` → bytes `00 80`. Resultado intercalado: `00 40 00 80`.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;

AudioInfo info = new AudioInfo(8000, 2, 16);
byte[] bytes = SampleConverter.samplesToBytes(new float[][]{{0.5f}, {-1f}}, info);
// bytes = {0x00, 0x40, 0x00, (byte) 0x80}

float[][] deRegreso = SampleConverter.bytesToSamples(bytes, info);
// deRegreso[0][0] = 0.5f, deRegreso[1][0] = -1f

float recortada = SampleConverter.clamp(1.7f); // 1.0f
```

**Cómo se prueba**

`SampleConverterTest`:
- `idaYVueltaConservaLasMuestras` (parametrizada con 8, 16, 24 y 32 bits) — float → bytes → float da el mismo valor con tolerancia de un "escalón" de cuantización; también revisa el tamaño del arreglo de bytes.
- `usaLittleEndianEIntercalaCanales` — el ejemplo de arriba, byte por byte.
- `ochoBitsNoTienenSigno` — el silencio en 8 bits se guarda como 128.
- `recortaValoresFueraDeRango` — 2.0 se guarda como 32767 y -3.0 como -32768; `clamp(1.7f)` = 1.
- `ignoraBytesQueNoCompletanUnFrame` — 6 bytes en estéreo 16 bits = 1 frame (sobran 2).

Prueba manual: abrir `samples/tono_440hz.wav` con la app, guardarlo como WAV de 8 bits y escucharlo: debe sonar igual pero con un leve siseo (ruido de cuantización).

---

## `Resampler.java`

**Para qué sirve**

Cambia el número de frames de un audio calculando los valores intermedios. Se usa para dos cosas: **cambiar el sample rate** conservando la duración (`AudioCompressor`) y **cambiar la velocidad** (`SpeedEffect`, en `effects`). La interfaz (`MixPanel`) también lo usa para igualar el sample rate de dos pistas antes de mezclarlas. Una sola implementación compartida en vez de copiar el algoritmo.

**Cómo funciona por dentro**

- `stretch(source, newFrameCount, newInfo)`:
  - Exige que `newInfo` tenga los mismos canales (el remuestreo no mezcla canales).
  - Si el origen o el destino tienen 0 frames, devuelve un buffer en silencio de la longitud pedida.
  - Calcula `step = (oldCount - 1) / (newFrameCount - 1)`: así el primer frame nuevo cae en el primero viejo y el último en el último.
  - Para cada frame nuevo `i`: `position = i * step`; `left = (int) position`; `right = min(left + 1, oldCount - 1)`; `fraction = position - left`. El valor es `a + (b - a) * fraction` (**interpolación lineal**). Ejemplo: posición 4.25 → 75 % del frame 4 y 25 % del frame 5.
- `toSampleRate(source, newSampleRate)`: si el sample rate ya es el pedido, devuelve una copia. Si no, calcula `newFrames = round(frames * newRate / oldRate)` y llama a `stretch` con `getInfo().withSampleRate(...)`. La duración se conserva y por eso el tono no cambia.
- Limitación conocida ([D18](DECISIONES.md)): la interpolación lineal no filtra, así que al **bajar** el sample rate puede haber *aliasing*. Por eso `AudioCompressor` aplica antes un `LowPassFilter`.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.*;

AudioBuffer tono = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);
AudioBuffer a22k = Resampler.toSampleRate(tono, 22_050);   // 22050 frames, sigue durando 1 s

// Doble de velocidad: mitad de frames con el MISMO sample rate (dura 0.5 s y suena más agudo)
AudioBuffer rapido = Resampler.stretch(tono, tono.getFrameCount() / 2, tono.getInfo());
```

**Cómo se prueba**

`ResamplerTest`:
- `interpolaValoresIntermedios` — {0, 1} estirado a 3 frames da {0, 0.5, 1}.
- `cambiarSampleRateConservaLaDuracion` — 1 s a 44.1 kHz → 22,050 frames a 22.05 kHz, 1 s exacto; mismo sample rate → buffer igual.
- `casosLimite` — estirar un buffer vacío da silencio; pedir 0 frames da vacío; cambiar de canales lanza `IllegalArgumentException`.

Prueba manual: aplicar el efecto de velocidad a `samples/tono_440hz.wav` y escuchar que suena más agudo al acelerar.

---

## `SignalGenerator.java`

**Para qué sirve**

Fabrica audio con matemáticas. Con él se generaron los archivos de `samples/` (vía `SampleGenerator` del paquete `examples`) y lo usan casi todas las pruebas, para no depender de archivos reales ni de derechos de autor ([D10](DECISIONES.md)).

**Cómo funciona por dentro**

- Clase utilitaria con **métodos fábrica** `static` que devuelven un `AudioBuffer` listo. `checkCommon` valida `seconds >= 0` y `0 <= amplitude <= 1` (`IllegalArgumentException`). La longitud siempre es `info.secondsToFrames(seconds)`.
- `sine`: `muestra = amplitude * sin(2π · f · t)` con `t = frame / sampleRate`; el mismo valor se copia a todos los canales. Valida `frequency > 0`.
- `whiteNoise`: `random.nextFloat() * 2 - 1` (pasa de [0, 1) a [-1, 1)) por cada canal y frame. Usa `new Random(seed)`: **misma semilla → mismo ruido**, por eso las pruebas son repetibles.
- `sweep` (barrido o *chirp*): la frecuencia sube linealmente de `startHz` a `endHz`. En lugar de usar `sin(2π f t)` con una `f` que cambia (que provocaría saltos y clics), **acumula la fase**: en cada frame suma `2π · f / sampleRate`. La fase es la "integral" de la frecuencia.
- `silence`: simplemente `new AudioBuffer(info, frames)` (todo en 0).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.*;

AudioInfo mono = new AudioInfo(44_100, 1, 16);
AudioBuffer la = SignalGenerator.sine(mono, 440, 2.0, 0.8f);           // nota La, 2 s
AudioBuffer ruido = SignalGenerator.whiteNoise(mono, 1.0, 0.3f, 42L);
AudioBuffer barrido = SignalGenerator.sweep(mono, 100, 8000, 3.0, 0.5f);
AudioBuffer pausa = SignalGenerator.silence(mono, 0.5);
```

**Cómo se prueba**

`SignalGeneratorTest`:
- `elSenoTieneLaDuracionYAmplitudPedidas` — 1 s a 8 kHz = 8000 frames, pico de 0.5 y primera muestra 0 (`sin(0)`).
- `elRuidoConLaMismaSemillaEsIgual` — semilla 7 dos veces → iguales; semillas 7 y 8 → distintos.
- `silencioYBarrido` — silencio igual a un buffer nuevo; barrido de 2 s = 16,000 frames.
- `rechazaParametrosInvalidos` — frecuencia negativa, amplitud 1.5 y duración negativa.

Prueba manual: escuchar `samples/tono_440hz.wav`, `samples/ruido_blanco.wav` y `samples/barrido_100_8000hz.wav` (el barrido debe subir de grave a agudo sin clics).

---

## Conceptos de POO en este paquete

- **Encapsulamiento:** atributos `private` en `AudioInfo` y `AudioBuffer`; `getSample`/`setSample` validan índices; `getChannelData`/`getSamplesCopy` devuelven copias (copia defensiva).
- **Clase inmutable:** `AudioInfo` (`final`, campos `final`, métodos `with...`).
- **Sobrecarga de constructores:** los tres constructores de `AudioBuffer`, incluido el **constructor copia**.
- **Interfaz `Cloneable` y copia profunda vs. superficial:** `AudioBuffer.clone()` ([D6](DECISIONES.md)).
- **Sobrescritura (`@Override`) de `Object`:** `equals`, `hashCode`, `toString` en `AudioInfo` y `AudioBuffer`.
- **Miembros `static`:** constante `CD_SAMPLE_RATE`, método fábrica `AudioInfo.cdQuality()`, constantes `SCALE_*`.
- **Clases utilitarias:** `SampleConverter`, `Resampler`, `SignalGenerator` (`final`, constructor `private`, métodos `static`).
- **Métodos fábrica:** `SignalGenerator.sine/whiteNoise/sweep/silence`, `AudioInfo.cdQuality`.
- **Excepciones no-checked para errores de programación:** `IllegalArgumentException`, `IndexOutOfBoundsException`, `NullPointerException` vía `Objects.requireNonNull` ([D4](DECISIONES.md)).
- **Arreglos bidimensionales:** `float[canal][frame]`, `Arrays.copyOf`, `System.arraycopy`, `Arrays.deepEquals`.
- **Reutilización:** `Resampler` lo comparten `effects` y `compression`; `replaceRange` es la base de toda la edición ([D14](DECISIONES.md)).
