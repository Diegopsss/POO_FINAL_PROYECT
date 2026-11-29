# Paquete `examples`

Programas con `main` que **usan** la librería pero no forman parte de ella: `DemoConsola` (recorrido por todas las funciones sin interfaz gráfica) y `SampleGenerator` (crea los audios de prueba de `samples/`).
Son la "guía rápida" del proyecto: si quieres saber cómo se usa una clase, busca primero aquí.

**Revisa:** los tres (Eric, Diego y Alejandro)

## Diagrama de clases

```mermaid
classDiagram
    class DemoConsola {
        <<utility>>
        +main(String[])$
    }
    class SampleGenerator {
        <<utility>>
        -AudioInfo MONO$
        -AudioInfo STEREO$
        +main(String[])$
        -chord()$ AudioBuffer
        -pulses()$ AudioBuffer
        -withFades(AudioBuffer)$ AudioBuffer
    }
    class SignalGenerator {
        <<core>>
    }
    class AudioIOFactory {
        <<io>>
    }
    class Mp3Writer {
        <<io>>
    }
    SampleGenerator ..> SignalGenerator : genera señales
    SampleGenerator ..> AudioIOFactory : guarda WAV
    SampleGenerator ..> Mp3Writer : guarda MP3
    DemoConsola ..> AudioIOFactory
    DemoConsola ..> CommandHistory
    DemoConsola ..> Mixer
    DemoConsola ..> AudioCompressor
    DemoConsola ..> AudioPlayer
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `DemoConsola.java` | Demostración por consola de leer, analizar, efectos, edición con deshacer, mezcla, compresión, conversión y reproducción. Guarda resultados en `salida/`. |
| `SampleGenerator.java` | Genera los 6 archivos sintéticos de `samples/` ([D10](DECISIONES.md)). |

---

## `DemoConsola.java`

**Para qué sirve**
Muestra en pocas líneas por tarea cómo usar la API pública de casi todos los paquetes. Es útil para revisar que la librería funciona sin abrir la interfaz y como ejemplo para copiar.

**Cómo correrlo**
```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola
# sin reproducir sonido (por ejemplo en una computadora sin bocinas):
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola -Dexec.args="--sin-audio"
```
En IntelliJ: *Run* sobre `DemoConsola` (el directorio de trabajo debe ser la raíz del proyecto para que encuentre `samples/`).

**Cómo funciona por dentro**
Todo va dentro de un `try` que atrapa `IOException | AudioFlexException` (multi-catch) y `InterruptedException`. Los pasos numerados que imprime:

| Paso | Qué hace | Clases que muestra |
|---|---|---|
| 1 | Lee `pulsos.wav` y `acorde_estereo.mp3` (la fábrica elige el lector por la extensión). | `AudioIOFactory`, `AudioBuffer.toString()` |
| 2 | Imprime pico y RMS en dB. | `AudioAnalyzer` |
| 3 | Eco + normalizar + fade out encadenados y guardados en `salida/pulsos_con_eco.wav`. | `EffectChain` (Composite), `EchoEffect`, `NormalizeEffect`, `FadeOutEffect` |
| 4 | Corta el primer segundo, lo pega al final, deshace dos veces y comprueba que volvió al original (`equals`). | `AudioDocument`, `CommandHistory`, `Clipboard`, `CutCommand`, `PasteCommand` |
| 5 | Mezcla acorde (vol 0.8, paneo -0.6) con pulsos (vol 1.0, paneo 0.6, desfase 0.5 s) → `salida/mezcla.wav`. | `Mixer`, `Track` |
| 6 | Comprime `mezcla.wav` a MP3 con cada `CompressionPreset` e imprime el ahorro. | `AudioCompressor`, `CompressionReport` |
| 7 | Convierte `tono_440hz.wav` a MP3 en una línea. | `AudioIOFactory.convert` |
| 8 | Reproduce la mezcla 3 s al 50 % de volumen (se omite con `--sin-audio`). | `AudioPlayer` con try-with-resources |

Detalles a notar:
- En el paso 4, después de deshacer, `doc.getBuffer()` es **el mismo objeto** que `pulses` (deshacer restaura la referencia, [D16](DECISIONES.md)).
- En el paso 8, el `main` duerme 3 s con `Thread.sleep` mientras el hilo del reproductor manda el sonido; al salir del `try` se llama `close()` → `stop()`.
- Si algo falla, imprime `Error: <mensaje>` en `System.err` en lugar de una traza larga.

**Ejemplo de uso**
El paso 4, aislado (lo mismo que hace la demo):
```java
AudioBuffer pulses = AudioIOFactory.read(Path.of("samples/pulsos.wav"));
AudioDocument doc = new AudioDocument("pulsos", pulses);
CommandHistory history = new CommandHistory();
Clipboard clipboard = new Clipboard();
int oneSecond = pulses.getInfo().secondsToFrames(1.0);
history.execute(new CutCommand(doc, clipboard, 0, oneSecond));
history.execute(new PasteCommand(doc, clipboard, doc.getBuffer().getFrameCount()));
history.undo();
history.undo();
System.out.println(doc.getBuffer().equals(pulses)); // true
```

**Cómo se prueba**
No tiene prueba unitaria (es un programa de demostración). Checklist manual:
- [ ] Correrla con `--sin-audio`: imprime los pasos 1 a 7 y "Listo. Revisa la carpeta …/salida".
- [ ] El paso 4 imprime `Tras deshacer dos veces vuelve al original: true`.
- [ ] En el paso 6 el preset de menor calidad da el archivo más chico.
- [ ] En `salida/` aparecen `pulsos_con_eco.wav`, `mezcla.wav`, `mezcla_<preset>.mp3` (uno por preset) y `tono_440hz.mp3`, y todos se pueden abrir en la app.
- [ ] Sin `--sin-audio` se escuchan 3 s de la mezcla y el programa termina solo.

---

## `SampleGenerator.java`

**Para qué sirve**
Crea los archivos de `samples/` con matemáticas (senos, ruido, barrido), así no hay problemas de derechos de autor y cualquiera los puede regenerar ([D10](DECISIONES.md)). Las pruebas unitarias no dependen de estos archivos: crean su audio con `SignalGenerator` directamente.

**Cómo correrlo**
```bash
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.SampleGenerator
# en otra carpeta (primer argumento):
./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.SampleGenerator -Dexec.args="otra_carpeta"
```

**Cómo funciona por dentro**
- Dos formatos base: `MONO` = 44 100 Hz, 1 canal, 16 bits; `STEREO` = `AudioInfo.cdQuality()` (44 100 Hz, 2 canales, 16 bits).
- `save(buffer, path)` escribe con `AudioIOFactory.write` (elige `WavWriter` por la extensión) e imprime el resultado.
- `withFades(buffer)`: rampa de volumen de 10 ms al inicio y al final. Sin ella, el sonido empieza y termina "de golpe" y se oye un clic. **Modifica el buffer que recibe** (con `setSample`); es válido aquí porque el buffer se acaba de crear y nadie más lo usa, pero la librería en sí nunca hace esto ([D7](DECISIONES.md)).
- `chord()` y `pulses()` arman las señales que no da `SignalGenerator` directamente (ver tabla).
- `main` declara `throws Exception`: en un programa de utilería basta con que se detenga mostrando el error.

**Ejemplo de uso**
Crear una señal propia con la misma técnica:
```java
AudioInfo mono = new AudioInfo(AudioInfo.CD_SAMPLE_RATE, 1, 16);
AudioBuffer la = SignalGenerator.sine(mono, 440, 2.0, 0.5f);
AudioIOFactory.write(la, Path.of("salida/mi_tono.wav"));
```

**Cómo se prueba**
No tiene prueba unitaria. Checklist manual:
- [ ] Correrlo imprime 6 líneas (una por archivo) y "Listo. Archivos generados en …".
- [ ] `git status` no muestra cambios en `samples/` si nadie cambió el generador (la salida es determinista: el ruido usa semilla fija 42).
- [ ] Los 6 archivos se abren en la app con la duración de la tabla siguiente.

---

## Los archivos de `samples/`

Todos son 44 100 Hz y 16 bits.

| Archivo | Canales / duración | Cómo se generó | Sirve para probar |
|---|---|---|---|
| `tono_440hz.wav` | mono, 2 s | `SignalGenerator.sine(MONO, 440, 2.0, 0.5f)` + `withFades`. Un La (440 Hz) a amplitud 0.5. | ganancia, fades, compresión, conversión a MP3 |
| `acorde_estereo.wav` | estéreo, 2 s | `chord()` + `withFades`: tres senos de amplitud 0.3: Do4 (261.63 Hz), Mi4 (329.63 Hz), Sol4 (392.00 Hz). Canal **izquierdo = Do + Mi**, canal **derecho = Mi + Sol** (pico máximo 0.6). Los canales son distintos a propósito para notar el paneo y la conversión a mono. | estéreo → mono, paneo, mezcla |
| `acorde_estereo.mp3` | estéreo, ≈2 s | El mismo `chord()` + `withFades`, escrito con `new Mp3Writer(128)` (128 kbps). Pesa ~10 veces menos que el WAV. Al leerlo dura un poco más por el silencio que agrega el codificador ([D15](DECISIONES.md)). | lectura de MP3, conversión, compresión |
| `ruido_blanco.wav` | mono, 1 s | `SignalGenerator.whiteNoise(MONO, 1.0, 0.3f, 42L)` + `withFades`. Valores aleatorios con semilla 42, así siempre sale el mismo archivo. Tiene todas las frecuencias. | filtros paso-bajas / paso-altas (se oye cómo cambia el "color" del ruido) |
| `barrido_100_8000hz.wav` | mono, 3 s | `SignalGenerator.sweep(MONO, 100, 8000, 3.0, 0.5f)` + `withFades`. Tono que sube de 100 Hz a 8000 Hz. | filtros (el volumen baja al pasar la frecuencia de corte), velocidad |
| `pulsos.wav` | mono, 3 s | `pulses()`: parte de `SignalGenerator.silence(MONO, 3.0)` y cada 0.5 s escribe un "golpe" de 0.15 s: seno de 660 Hz multiplicado por `0.8 · e^(-30t)` (se apaga rápido). Caben 6 golpes (en 0, 0.5, 1.0, 1.5, 2.0 y 2.5 s). No lleva `withFades` porque el golpe empieza en `sin(0) = 0` y ya termina casi en silencio. | eco, reversa, recortar, cortar/pegar |

## Conceptos de POO en este paquete

- **Método `static main` como punto de entrada** y clases utilitarias (`final`, constructor `private`).
- **Uso de la API pública solamente** (encapsulamiento): ninguna clase de aquí accede a algo de visibilidad de paquete de otra.
- **Polimorfismo:** `AudioEffect chain = new EffectChain(...)`; `EditCommand` en `CommandHistory`; `AudioIOFactory` elige `AudioReader`/`AudioWriter` según la extensión.
- **Composición / reutilización:** `SampleGenerator` arma todo con `SignalGenerator` y `AudioIOFactory` en vez de escribir los WAV a mano.
- **Manejo de excepciones:** multi-catch (`IOException | AudioFlexException`), try-with-resources con `AudioPlayer`, re-marcar la interrupción con `Thread.currentThread().interrupt()`.
- **Patrones vistos en acción:** Composite (`EffectChain`), Command (`CutCommand`/`PasteCommand` + `CommandHistory`), Factory (`AudioIOFactory`), Observer/hilos (`AudioPlayer`).
