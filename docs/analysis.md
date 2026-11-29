# Paquete `analysis`

Este paquete **mide** el audio sin modificarlo. `AudioAnalyzer` calcula niveles (pico, RMS, decibeles, muestras saturadas) y `WaveformData` resume millones de muestras en unas cuantas columnas para poder dibujar la forma de onda. Ambas clases solo leen un `AudioBuffer` (muestras `float` en [-1, 1] por canal); ninguna escribe en él. Lo usan otros paquetes: `effects` (`NormalizeEffect`, `GainEffect`), `mix` (`Mixer`) y la app (barra de estado y `WaveformView`).

**Revisa: los tres (Eric, Diego, Alejandro)**

## Diagrama de clases

```mermaid
classDiagram
    class AudioAnalyzer {
        <<utility>>
        +double SILENCE_DB$
        +peak(AudioBuffer buffer)$ float
        +peak(AudioBuffer buffer, int channel)$ float
        +rms(AudioBuffer buffer)$ double
        +rms(AudioBuffer buffer, int channel)$ double
        +countClippedSamples(AudioBuffer buffer)$ int
        +toDecibels(double amplitude)$ double
        +fromDecibels(double decibels)$ double
    }
    class WaveformData {
        <<final>>
        -float[] mins
        -float[] maxs
        -int startFrame
        -int endFrame
        +of(AudioBuffer buffer, int columns)$ WaveformData
        +of(AudioBuffer buffer, int startFrame, int endFrame, int columns)$ WaveformData
        +getColumnCount() int
        +getMin(int column) float
        +getMax(int column) float
        +getMins() float[]
        +getMaxs() float[]
    }
    AudioAnalyzer ..> AudioBuffer : lee
    WaveformData ..> AudioBuffer : lee
    NormalizeEffect ..> AudioAnalyzer
    GainEffect ..> AudioAnalyzer
    Mixer ..> AudioAnalyzer
    WaveformView ..> WaveformData
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioAnalyzer.java` | Utilidades estáticas: pico, RMS, conversión a/desde dB y conteo de muestras saturadas. |
| `WaveformData.java` | Resumen min/max por columna para dibujar la forma de onda (y hacer zoom). |

---

## `AudioAnalyzer.java`

**Para qué sirve**
Responder "¿qué tan fuerte está este audio?" y "¿satura?". Lo usa la barra de estado de la app (`pico -3.2 dB | RMS -12.5 dB`), `NormalizeEffect` para saber cuánto amplificar, `GainEffect` para trabajar en dB y `Mixer` para contar y corregir la saturación.

**Cómo funciona por dentro**
Es una clase utilitaria: `final`, constructor `private` (nadie puede crear objetos) y todos los métodos `static`.

- **Pico**: `peak(buffer, channel)` recorre un canal y se queda con el mayor `Math.abs(muestra)`. `peak(buffer)` (sobrecarga) llama al anterior por cada canal y toma el máximo. Si el pico pasa de 1.0, el audio satura.
- **RMS** (*root mean square*, raíz del promedio de los cuadrados) mide la energía promedio, que se parece más a qué tan fuerte se *oye*:

  ```
  RMS = sqrt( (s0² + s1² + ... + sN-1²) / N )
  ```

  Se elevan al cuadrado para que las muestras negativas no cancelen a las positivas. Un seno de amplitud A tiene pico A y RMS A/√2 ≈ 0.707·A. `rms(buffer)` junta todas las muestras de todos los canales (usa `double` y un contador `long`); `rms(buffer, channel)` solo uno. Ambos devuelven 0 si el buffer está vacío (evitan dividir entre 0).
- **Muestras saturadas**: `countClippedSamples` cuenta las muestras con `|s| > 1` en todos los canales (cada canal cuenta por separado; 1.0 exacto no cuenta). `Mixer` guarda el resultado en `lastClippedSamples`.
- **Decibeles (dBFS)**: el oído percibe el volumen de forma logarítmica, por eso se usan dB:

  ```
  dB = 20 * log10(amplitud)        toDecibels
  amplitud = 10^(dB / 20)          fromDecibels
  ```

  0 dBFS = 1.0 (el máximo); -6 dB ≈ 0.5; +6 dB ≈ x2. El silencio sería -infinito, así que `toDecibels` devuelve la constante `SILENCE_DB = -120` para amplitudes ≤ 0 y nunca baja de ese valor.

**Ejemplo de uso**
```java
AudioBuffer tono = SignalGenerator.sine(new AudioInfo(44_100, 2, 16), 440, 1.0, 0.5f);
float pico = AudioAnalyzer.peak(tono);                       // 0.5
double rms = AudioAnalyzer.rms(tono);                        // ~0.354
double picoDb = AudioAnalyzer.toDecibels(pico);              // ~ -6.02
int saturadas = AudioAnalyzer.countClippedSamples(tono);     // 0
double factor = AudioAnalyzer.fromDecibels(-6);              // ~0.501
System.out.printf("pico %.1f dB, RMS %.1f dB%n", picoDb, AudioAnalyzer.toDecibels(rms));
```

**Cómo se prueba**
- `AudioAnalyzerTest.picoYRmsDeUnSeno`: seno estéreo de amplitud 0.8 → pico 0.8 y RMS 0.8/√2 (total y del canal 1).
- `AudioAnalyzerTest.picoPorCanal`: canal 0 `{0.1, -0.7}` → 0.7 (usa valor absoluto), canal 1 `{0.3, 0.2}` → 0.3, total 0.7.
- `AudioAnalyzerTest.decibeles`: 1.0 → 0 dB, 0.5 → -6.02 dB, 0 → `SILENCE_DB`, y -6.0206 dB → 0.5.
- `AudioAnalyzerTest.silencioYSaturacion`: RMS de un buffer vacío es 0; en `{1.5, 0.2}, {-1.2, 1}` hay 2 saturadas (el 1 exacto no cuenta).
- Manual: abre `samples/tono_440hz.wav` y lee la barra de estado: el RMS debe estar unos 3 dB por debajo del pico (propio de un seno). Aplica Ganancia +6 y verifica que ambos suben ~6 dB.

---

## `WaveformData.java`

**Para qué sirve**
Preparar los datos para **dibujar** la forma de onda. Un audio de 3 s a 44.1 kHz tiene 132,300 frames, pero la ventana tiene ~1000 pixeles de ancho. Esta clase divide el audio en `columns` grupos y guarda, por grupo, el mínimo y el máximo. `WaveformView` (app) dibuja una línea vertical de `min` a `max` en cada pixel. La clase calcula pero **no dibuja**, así que se puede probar sin interfaz gráfica.

**Cómo funciona por dentro**
- Constructor `private`; los objetos se crean con el método fábrica `of(...)`.
- `of(buffer, columns)` es atajo de `of(buffer, 0, buffer.getFrameCount(), columns)` (todo el audio).
- `of(buffer, startFrame, endFrame, columns)` (zoom a un fragmento):
  1. Valida `columns > 0` y `0 <= startFrame <= endFrame <= frameCount`; si no, `IllegalArgumentException`.
  2. `framesPerColumn = (endFrame - startFrame) / columns` (como `double`, puede tener decimales).
  3. Para cada columna `col`: `from = startFrame + floor(col * framesPerColumn)` y `to = startFrame + floor((col+1) * framesPerColumn)`. Se fuerza `to >= from + 1` (cada columna mira al menos un frame, útil cuando hay más columnas que frames) y `to <= endFrame`.
  4. Recorre esos frames **en todos los canales** y guarda el menor y el mayor valor. Los canales se combinan: el máximo puede venir del canal derecho y el mínimo del izquierdo.
  5. `min` y `max` empiezan en 0, así la línea dibujada siempre toca el centro. Consecuencia: si todas las muestras de una columna son positivas, `getMin` devuelve 0 (no el mínimo real); igual con `getMax` si todas son negativas.
- Es **inmutable**: clase `final`, atributos `final`, sin setters, y `getMins()`/`getMaxs()` devuelven copias (`Arrays.copyOf`), así que modificar el arreglo devuelto no cambia el objeto.
- `getStartFrame()` / `getEndFrame()` dicen qué rango representa.

**Ejemplo de uso**
```java
AudioBuffer audio = SignalGenerator.sine(new AudioInfo(44_100, 2, 16), 440, 3.0, 0.5f);
WaveformData todo = WaveformData.of(audio, 1000);                // 1000 columnas
WaveformData zoom = WaveformData.of(audio, 44_100, 88_200, 800); // solo del segundo 1 al 2
for (int x = 0; x < todo.getColumnCount(); x++) {
    float arriba = todo.getMax(x);
    float abajo = todo.getMin(x);
    // dibujar una línea vertical de abajo a arriba en la columna x
}
```

**Cómo se prueba**
- `WaveformDataTest.calculaMinYMaxPorColumna`: 4 frames estéreo en 2 columnas; columna 0 → min -0.2, max 0.4 (el 0.4 viene del otro canal); columna 1 → min -0.6, max 0.5.
- `WaveformDataTest.masColumnasQueFrames`: 8 columnas con 4 frames no falla; columna 0 tiene max 0.1.
- `WaveformDataTest.zoomAUnFragmento`: rango [2, 4) en 1 columna → min -0.6, `getStartFrame()` 2, `getEndFrame()` 4; modificar `getMins()[0]` no altera el objeto (copia defensiva).
- `WaveformDataTest.validaciones`: 0 columnas o rango invertido (3 a 1) lanzan `IllegalArgumentException`.
- Manual: abre `samples/barrido_100_8000hz.wav` y `samples/pulsos.wav`; la forma de onda debe verse como una banda pareja y como bloques separados, respectivamente. Cambia el tamaño de la ventana: se recalcula con el nuevo ancho.

---

## Conceptos de POO en este paquete

- **Clase utilitaria** → `AudioAnalyzer`: `final`, constructor `private`, métodos `static` (como `Math`).
- **Sobrecarga de métodos** → `peak(buffer)` / `peak(buffer, channel)`, `rms(...)` igual, y `WaveformData.of(buffer, columns)` / `of(buffer, start, end, columns)`.
- **Constantes `static final`** → `AudioAnalyzer.SILENCE_DB`.
- **Clase inmutable** → `WaveformData`: `final`, atributos `final`, sin setters.
- **Copias defensivas** → `getMins()` / `getMaxs()` devuelven `Arrays.copyOf`.
- **Método fábrica estático** → `WaveformData.of(...)` en lugar de un constructor público.
- **Separación de responsabilidades** → `WaveformData` calcula y `WaveformView` (app) dibuja; `AudioAnalyzer` mide y los efectos/mezclador deciden qué hacer con la medida.
- **Reutilización** → el mismo `AudioAnalyzer` sirve a `effects`, `mix` y `app`.
- **Validación con excepciones no checked** → `IllegalArgumentException` en `WaveformData.of`.
