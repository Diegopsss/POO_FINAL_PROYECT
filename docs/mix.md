# Paquete `mix`

Este paquete combina varios audios en uno solo, como una consola de mezcla. Cada audio se envuelve en una `Track` (pista) con sus controles (volumen, paneo, desfase, silencio) y el `Mixer` las suma muestra por muestra. Todo trabaja con `AudioBuffer` (muestras `float` en [-1, 1] por canal); las pistas originales nunca se modifican: `mix()` crea un buffer nuevo. Como sumar puede pasar de 1.0, `ClippingStrategy` decide qué hacer con la saturación.

**Revisa: Diego**

## Diagrama de clases

```mermaid
classDiagram
    class Track {
        +float MAX_VOLUME$
        -String name
        -AudioBuffer audio
        -float volume
        -float pan
        -double offsetSeconds
        -boolean muted
        +getLeftGain() float
        +getRightGain() float
        +getEndSeconds() double
    }
    class Mixer {
        -List tracks
        -ClippingStrategy clippingStrategy
        -int lastClippedSamples
        +addTrack(Track track)
        +removeTrack(Track track) boolean
        +getTracks() List
        +setClippingStrategy(ClippingStrategy strategy)
        +mix() AudioBuffer
        +getLastClippedSamples() int
    }
    class ClippingStrategy {
        <<enumeration>>
        NONE
        HARD_CLIP
        NORMALIZE
        +getDisplayName() String
    }
    Mixer o-- "0..*" Track : tracks
    Mixer --> ClippingStrategy
    Track *-- AudioBuffer : audio
    Mixer ..> AudioBuffer : crea
    Mixer ..> AudioAnalyzer : peak, countClippedSamples
    Mixer ..> NormalizeEffect : NORMALIZE
    Mixer ..> SampleConverter : clamp
    Mixer ..> AudioProcessingException : lanza
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `Track.java` | Una pista: un `AudioBuffer` + volumen, paneo, desfase y silencio. |
| `Mixer.java` | Suma las pistas en un audio estéreo y controla la saturación. |
| `ClippingStrategy.java` | Enum con las 3 formas de manejar la saturación (`NONE`, `HARD_CLIP`, `NORMALIZE`). |

---

## `Track.java`

**Para qué sirve**
Representa un canal de la consola: el audio y sus controles de mezcla. A diferencia de `AudioInfo` (inmutable), `Track` es mutable porque el usuario mueve sus controles todo el tiempo, pero cada setter valida.

**Cómo funciona por dentro**
- Dos constructores (sobrecarga):
  - `Track(String name, AudioBuffer audio)`: centrada, volumen 1, empieza en 0. Rechaza `null` y audios con más de 2 canales (`IllegalArgumentException`).
  - `Track(name, audio, volume, pan, offsetSeconds)`: llama al primero con `this(name, audio)` y luego a los setters, así la validación no se repite.
- `setVolume`: entre 0 y `MAX_VOLUME` (2.0 = el doble).
- `setPan`: entre -1 (izquierda) y 1 (derecha).
- `setOffsetSeconds`: no negativo; es el segundo en que la pista empieza dentro de la mezcla.
- `setMuted`: silencia la pista sin quitarla.
- **Paneo lineal** (`getLeftGain` / `getRightGain`): al mover a la derecha se baja el canal izquierdo, y viceversa; el lado hacia el que se panea queda en 1.

  | pan | izquierda | derecha |
  |---|---|---|
  | -1 | 1 | 0 |
  | -0.5 | 1 | 0.5 |
  | 0 | 1 | 1 |
  | 0.5 | 0.5 | 1 |
  | 1 | 0 | 1 |

  Fórmula: `left = pan <= 0 ? 1 : 1 - pan`, `right = pan >= 0 ? 1 : 1 + pan`.
- `getEndSeconds()` = `offsetSeconds + audio.getDurationSeconds()`.
- `toString()`: por ejemplo `"Voz (vol 80%, paneo -0.50, inicia en 0.00 s)"`.

**Ejemplo de uso**
```java
AudioBuffer voz = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 2.0, 0.5f);
Track pista = new Track("Voz", voz);
pista.setVolume(0.8f);
pista.setPan(-0.5f);            // un poco a la izquierda
pista.setOffsetSeconds(1.0);    // entra en el segundo 1
System.out.println(pista.getRightGain()); // 0.5
```

**Cómo se prueba**
- `MixerTest.trackValidaSusControles`: volumen 3, paneo -1.5, desfase -1 y un audio de 6 canales lanzan `IllegalArgumentException`.
- `MixerTest.paneoReparteEntreCanales`: con pan -1 → (1, 0); con pan 0.5 → (0.5, 1).

---

## `Mixer.java`

**Para qué sirve**
Combina todas las pistas no silenciadas en un solo `AudioBuffer` **estéreo** (ver [D19](DECISIONES.md)). Mezclar es simplemente **sumar** las muestras de todas las pistas en cada instante. La **duración** del resultado sí toma en cuenta las pistas silenciadas (silenciar no acorta la línea de tiempo, igual que en un editor multipista): si la pista más larga está silenciada, el final de la mezcla queda en silencio.

**Cómo funciona por dentro**
- Guarda `List<Track> tracks` (`ArrayList`), la `clippingStrategy` (por defecto `NORMALIZE`) y `lastClippedSamples`.
- `addTrack` rechaza `null`; `removeTrack` quita; `getTracks()` devuelve `Collections.unmodifiableList` (nadie modifica la lista desde fuera).
- `mix()` (declara `throws AudioProcessingException`):
  1. Si no hay pistas → `AudioProcessingException("No hay pistas para mezclar")`.
  2. Toma el sample rate de la primera pista; si alguna otra tiene uno distinto → `AudioProcessingException`. (El `MixPanel` de la app evita esto convirtiendo antes con `Resampler.toSampleRate`.)
  3. Calcula `endSeconds` = el mayor `getEndSeconds()` de todas las pistas. Crea un buffer en silencio `AudioInfo(sampleRate, 2, 16)` de esa duración.
  4. Para cada pista no silenciada llama a `addTrackTo(result, track)`.
  5. Cuenta las muestras fuera de [-1, 1] con `AudioAnalyzer.countClippedSamples` y lo guarda en `lastClippedSamples` (la app lo muestra como aviso).
  6. Devuelve `applyClippingStrategy(result)`.
- `addTrackTo` (privado): convierte el desfase a frames (`offset`), calcula `leftGain = volume * getLeftGain()` y `rightGain = volume * getRightGain()`. Si la pista es mono, usa el mismo valor para ambos lados (se copia a los dos canales **antes** del paneo). Luego, frame por frame:

  ```
  mezcla[izq][offset + i] += muestraIzq * leftGain
  mezcla[der][offset + i] += muestraDer * rightGain
  ```

  Si por redondeo `offset + i` cae fuera del buffer, se detiene (`break`).
- `applyClippingStrategy` (privado) hace un `switch` sobre el enum:
  - `HARD_CLIP`: recorta cada muestra con `SampleConverter.clamp` (modifica el buffer recién creado, no una pista).
  - `NORMALIZE`: si `AudioAnalyzer.peak(mixed) > 1`, aplica `new NormalizeEffect(1f)`; baja todo el volumen para que el pico quede justo en 1.
  - `NONE`: lo deja como está (se recortará al guardar).

**Ejemplo de uso**
```java
import mx.iteso.audioflex.core.*;
import mx.iteso.audioflex.exceptions.AudioProcessingException;
import mx.iteso.audioflex.mix.*;

public class EjemploMezcla {
    public static void main(String[] args) throws AudioProcessingException {
        AudioInfo info = new AudioInfo(44_100, 1, 16);
        AudioBuffer grave = SignalGenerator.sine(info, 220, 2.0, 0.7f);
        AudioBuffer agudo = SignalGenerator.sine(info, 880, 1.0, 0.7f);

        Mixer mixer = new Mixer();
        mixer.addTrack(new Track("Grave", grave, 1.0f, -0.5f, 0.0)); // a la izquierda
        mixer.addTrack(new Track("Agudo", agudo, 0.8f, 0.5f, 0.5));  // derecha, entra en 0.5 s
        mixer.setClippingStrategy(ClippingStrategy.HARD_CLIP);

        AudioBuffer mezcla = mixer.mix();             // estéreo, 2.0 s
        System.out.println("Saturaban: " + mixer.getLastClippedSamples());
    }
}
```

**Cómo se prueba**
- `MixerTest.sumaPistasConVolumenPaneoYDesfase`: pista izquierda de 1 s (0.2) + pista derecha a volumen 0.5 que empieza en 0.5 s (0.4). Verifica que la mezcla es estéreo, dura 1.5 s, que en el frame 100 la izquierda vale 0.2 y la derecha 0, en el 700 la derecha vale 0.2 (0.4 × 0.5) y en el 1200 la izquierda ya terminó.
- `MixerTest.pistaSilenciadaNoSuena`: con `setMuted(true)` el pico de la mezcla es 0.
- `MixerTest.estrategiasDeSaturacion`: 0.8 + 0.7 = 1.5. Con `NONE` el pico es 1.5 y `getLastClippedSamples()` = 20 (10 frames × 2 canales); con `HARD_CLIP` y con `NORMALIZE` el pico es 1.
- `MixerTest.erroresEsperables`: mezclar sin pistas o con sample rates distintos (1000 vs 2000 Hz) lanza `AudioProcessingException`; `getTracks().clear()` lanza `UnsupportedOperationException`.
- Manual: abre `samples/acorde_estereo.wav`, en la pestaña **Mezcla** elige `samples/pulsos.wav` como pista 2, paneo de la pista 2 a la derecha y desfase 0.5 s. Con audífonos los pulsos deben oírse solo del lado derecho. Sube ambos volúmenes a 2 y prueba las tres estrategias: el mensaje de estado indica cuántas muestras saturaban.

---

## `ClippingStrategy.java`

**Para qué sirve**
Define qué hace el mezclador si la suma pasa de 1.0. **¿Qué es saturar?** Si dos pistas tienen 0.7 en el mismo instante, la suma es 1.4, pero el formato solo representa hasta 1.0; al guardar la onda queda "aplanada" en la punta y se oye distorsionada.

**Cómo funciona por dentro**
Es un `enum` con un atributo (`displayName`), constructor privado, `getDisplayName()` y `toString()` sobrescrito (así el `ComboBox` de `MixPanel` muestra el texto en español):

| Constante | Texto | Qué hace | Ventaja / desventaja |
|---|---|---|---|
| `NONE` | "Sin control" | Nada | Se recortará al guardar (distorsión). |
| `HARD_CLIP` | "Recortar" | Cada muestra a [-1, 1] | Conserva el volumen, pero distorsiona. |
| `NORMALIZE` | "Normalizar si satura" | Baja toda la mezcla para que el pico sea 1 | Sin distorsión, pero todo queda más bajo. Es el valor por defecto ([D19](DECISIONES.md)). |

El enum solo describe las opciones; la lógica de cada una está en `Mixer.applyClippingStrategy` (un `switch`). Es una versión sencilla del patrón Strategy: el comportamiento se elige en tiempo de ejecución sin cambiar el código de `Mixer`.

**Ejemplo de uso**
```java
Mixer mixer = new Mixer();
mixer.setClippingStrategy(ClippingStrategy.NONE);
for (ClippingStrategy s : ClippingStrategy.values()) {
    System.out.println(s.name() + " -> " + s.getDisplayName());
}
```

**Cómo se prueba**
- `MixerTest.estrategiasDeSaturacion` cubre las tres constantes.
- Manual: en la pestaña Mezcla, el combo muestra "Sin control", "Recortar" y "Normalizar si satura"; con volúmenes altos, "Recortar" suena más fuerte pero distorsionado y "Normalizar si satura" suena limpio y más bajo.

---

## Conceptos de POO en este paquete

- **Encapsulamiento con validación** → atributos `private` de `Track` con setters que lanzan `IllegalArgumentException`.
- **Composición / agregación** → una `Track` TIENE un `AudioBuffer`; un `Mixer` TIENE muchas `Track` (`List<Track>`).
- **Sobrecarga de constructores y encadenamiento con `this(...)`** → los dos constructores de `Track`.
- **Colecciones y vista de solo lectura** → `ArrayList` + `Collections.unmodifiableList` en `Mixer.getTracks()`.
- **Excepciones propias checked** → `Mixer.mix()` lanza `AudioProcessingException` para errores esperables (sin pistas, sample rates distintos) ([D4](DECISIONES.md)).
- **Enum con atributos y métodos** → `ClippingStrategy` (`displayName`, `getDisplayName`, `toString`).
- **Idea del patrón Strategy** → `ClippingStrategy` se cambia en tiempo de ejecución con `setClippingStrategy`; `Mixer` decide con un `switch`.
- **Reutilización entre paquetes** → `Mixer` usa `AudioAnalyzer` (analysis), `NormalizeEffect` (effects) y `SampleConverter` (core) en lugar de repetir código.
- **Constantes `static final`** → `Track.MAX_VOLUME` (la app lo usa como máximo del slider).
- **Sobrescritura de `toString`** → `Track` y `ClippingStrategy`.
- **Inmutabilidad de la entrada** → `mix()` crea un buffer nuevo; los audios de las pistas no se tocan ([D7](DECISIONES.md)).
