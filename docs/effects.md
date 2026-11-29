# Paquete `effects`

Aquí viven los efectos de audio: ganancia, fades, normalizar, reversa, eco, filtros y velocidad, más `EffectChain` para encadenarlos. Todo pasa por `AudioBuffer`: muestras `float` en el rango [-1, 1], guardadas por canal (`samples[canal][frame]`). Un efecto **nunca modifica el buffer que recibe**: trabaja sobre una copia y devuelve un buffer nuevo (ver [D7](DECISIONES.md)). Los parámetros inválidos se rechazan en el constructor con `IllegalArgumentException`; `apply()` no lanza excepciones checked (ver [D13](DECISIONES.md)).

**Revisa: Diego**

## Diagrama de clases

```mermaid
classDiagram
    class AudioEffect {
        <<interface>>
        +apply(AudioBuffer input) AudioBuffer
        +getName() String
        +applyToRange(AudioBuffer input, int startFrame, int endFrame) AudioBuffer
    }
    class AbstractEffect {
        <<abstract>>
        -String name
        +apply(AudioBuffer input) AudioBuffer
        #process(AudioBuffer copy) AudioBuffer
    }
    class EffectChain {
        -String name
        -List effects
        +add(AudioEffect effect) EffectChain
        +remove(AudioEffect effect) boolean
        +apply(AudioBuffer input) AudioBuffer
    }
    AudioEffect <|.. AbstractEffect
    AudioEffect <|.. EffectChain
    EffectChain o-- AudioEffect : contiene
    AbstractEffect <|-- GainEffect
    AbstractEffect <|-- FadeInEffect
    AbstractEffect <|-- FadeOutEffect
    AbstractEffect <|-- NormalizeEffect
    AbstractEffect <|-- ReverseEffect
    AbstractEffect <|-- EchoEffect
    AbstractEffect <|-- LowPassFilter
    AbstractEffect <|-- HighPassFilter
    AbstractEffect <|-- SpeedEffect
    NormalizeEffect ..> GainEffect : usa
    NormalizeEffect ..> AudioAnalyzer : peak
    GainEffect ..> AudioAnalyzer : dB
    SpeedEffect ..> Resampler : stretch
    AudioEffect ..> AudioBuffer : slice / replaceRange
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioEffect.java` | Interfaz: contrato de cualquier efecto (`apply`, `getName`, `applyToRange`). |
| `AbstractEffect.java` | Clase base: valida, copia la entrada y llama a `process()` (Template Method). |
| `EffectChain.java` | Lista ordenada de efectos que también es un efecto (Composite). |
| `GainEffect.java` | Multiplica el volumen por un factor (o por decibeles). |
| `FadeInEffect.java` | El volumen sube de 0 a 100% al inicio. |
| `FadeOutEffect.java` | El volumen baja de 100% a 0 al final. |
| `NormalizeEffect.java` | Ajusta el volumen para que el pico quede en un nivel objetivo (0.98). |
| `ReverseEffect.java` | Invierte el audio en el tiempo. |
| `EchoEffect.java` | Eco con retroalimentación (repeticiones cada vez más débiles). |
| `LowPassFilter.java` | Filtro paso-bajas RC de un polo: quita agudos. |
| `HighPassFilter.java` | Filtro paso-altas RC de un polo: quita graves. |
| `SpeedEffect.java` | Cambia velocidad y tono a la vez (interpolación lineal). |

---

## `AudioEffect.java`

**Para qué sirve**
Es el contrato común. Cualquier clase que sea un efecto (un eco, un filtro o una cadena entera) se usa igual: `effect.apply(buffer)`. La app y `ApplyEffectCommand` (paquete `edit`) solo conocen esta interfaz.

**Cómo funciona por dentro**
- `apply(AudioBuffer input)`: abstracto; devuelve un buffer nuevo.
- `getName()`: nombre en español para la interfaz.
- `applyToRange(input, startFrame, endFrame)`: método `default` (ya implementado en la interfaz). Hace tres pasos:
  1. `input.slice(startFrame, endFrame)` copia la selección a un buffer aparte.
  2. `apply(selection)` le aplica el efecto.
  3. `input.replaceRange(startFrame, endFrame, processed)` arma un buffer nuevo: lo que había antes de la selección + la selección procesada + lo que había después.

  Como `replaceRange` acepta un reemplazo de otra longitud, si el efecto cambia la duración (velocidad) el audio completo también cambia de duración. Esta operación vive en `core` para que `effects` no dependa de `edit` (ver [D14](DECISIONES.md)). Un rango inválido lanza `IndexOutOfBoundsException` (lo valida `slice`).

**Ejemplo de uso**
```java
AudioInfo info = new AudioInfo(44_100, 1, 16);
AudioBuffer tono = SignalGenerator.sine(info, 440, 2.0, 0.5f);
AudioEffect silenciar = new GainEffect(0f);
// Silencia solo del segundo 0.5 al 1.0; el resto queda igual
AudioBuffer out = silenciar.applyToRange(tono, info.secondsToFrames(0.5), info.secondsToFrames(1.0));
```

**Cómo se prueba**
- `EffectsTest.aplicarSoloAUnaSeleccion`: `GainEffect(0)` sobre los frames [3, 6) de un buffer de unos; verifica `{1,1,1,0,0,0,1,1,1,1}`.
- `AdvancedEffectsTest.cadenaConEfectosAvanzadosEnUnaSeleccion`: aplica velocidad 2x + eco a la primera mitad de un tono de 1 s; el resultado dura 0.75 s (0.25 + 0.5).
- Manual: abre `samples/pulsos.wav`, selecciona un tramo con el mouse en la forma de onda y aplica "Reversa": solo ese tramo debe cambiar.

---

## `AbstractEffect.java`

**Para qué sirve**
Base de los 9 efectos concretos. Hace lo que todos repetirían: guardar el nombre, revisar que la entrada no sea `null` y copiar el buffer. Cada subclase solo escribe su "receta" en `process()`.

**Cómo funciona por dentro**
- Constructor `protected AbstractEffect(String name)`: solo lo llaman las subclases con `super("...")`.
- `apply(input)` es **`final`** (ninguna subclase puede cambiarlo):
  1. `Objects.requireNonNull(input, ...)`.
  2. `new AudioBuffer(input)`: constructor copia (copia profunda de los arreglos).
  3. Si la copia está vacía (`isEmpty()`), la devuelve tal cual; así ningún `process()` tiene que preocuparse por buffers de 0 frames.
  4. Llama a `process(copy)`.
- `protected abstract AudioBuffer process(AudioBuffer copy)`: la subclase puede modificar la copia y devolverla, o devolver un buffer nuevo (como hace `SpeedEffect`, que cambia la longitud).
- `toString()` devuelve el nombre; las subclases lo sobrescriben para agregar sus parámetros.

Gracias a este diseño, la regla "no modificar la entrada" se garantiza en un solo lugar.

**Ejemplo de uso**
```java
AudioEffect efecto = new ReverseEffect();   // cualquier subclase
AudioBuffer original = SignalGenerator.sine(new AudioInfo(8000, 1, 16), 100, 1.0, 0.5f);
AudioBuffer resultado = efecto.apply(original); // original no cambia
System.out.println(efecto.getName());           // "Reversa"
```

**Cómo se prueba**
- `EffectsTest.ningunEfectoModificaLaEntrada`: recorre un arreglo de `AudioEffect` (ganancia, fades, normalizar, reversa), aplica cada uno y comprueba con `equals` que la entrada sigue idéntica a un `clone()` previo.
- `EffectsTest.bufferVacioNoFalla`: `FadeInEffect` sobre un buffer de 0 frames devuelve un buffer vacío (camino del paso 3).

---

## `EffectChain.java`

**Para qué sirve**
Agrupa varios efectos y los aplica en orden: la salida de uno es la entrada del siguiente. Como `EffectChain` también implementa `AudioEffect`, una cadena puede meterse dentro de otra cadena, y la app la trata igual que a un efecto simple (el preset "Radio vieja" de `EffectOption` es una cadena de 3 efectos).

**Cómo funciona por dentro**
- Guarda un `name` y una `List<AudioEffect> effects` (`ArrayList`).
- `add(effect)`: rechaza `null` y rechaza cualquier **ciclo**: tanto `effect == this` como agregar una cadena que, directa o indirectamente, ya contiene a esta (lo revisa con `contains`). Un ciclo causaría recursión infinita (`StackOverflowError`) en `apply()`. Compartir la misma subcadena en dos lugares sin formar ciclo sí está permitido. Devuelve `this` para encadenar llamadas (interfaz fluida).
- `contains(effect)`: busca un efecto en la cadena y, recursivamente, dentro de sus subcadenas.
- `remove`, `clear`, `size`, `isEmpty`: administran la lista.
- `getEffects()`: devuelve `Collections.unmodifiableList(effects)`; quien la reciba no puede modificarla.
- `apply(input)`: copia la entrada (`new AudioBuffer(input)`) y luego hace `current = effect.apply(current)` por cada efecto. No sabe qué tipo de efecto es cada uno: polimorfismo. Una cadena vacía devuelve solo la copia.
- `iterator()`: implementa `Iterable<AudioEffect>`, por eso se puede usar en un `for-each`.
- `toString()`: `"Nombre [efecto1 -> efecto2]"`, llamando al `toString()` de cada efecto (si uno es cadena, se anida).

**Ejemplo de uso**
```java
EffectChain radio = new EffectChain("Radio vieja")
        .add(new HighPassFilter(500))
        .add(new LowPassFilter(3000))
        .add(new NormalizeEffect(0.8f));
AudioBuffer tono = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 1.0, 0.5f);
AudioBuffer resultado = radio.apply(tono);
for (AudioEffect e : radio) {
    System.out.println(e);   // "Filtro paso-altas 500 Hz", ...
}
```

**Cómo se prueba**
- `EffectChainTest.aplicaLosEfectosEnOrden`: ganancia x2 y luego reversa sobre `{0.1, 0.2}` da `{0.4, 0.2}`.
- `EffectChainTest.unaCadenaPuedeContenerOtraCadena`: una cadena externa contiene dos veces una interna de x2 → 0.1 se vuelve 0.4; también verifica el texto de `toString()` anidado.
- `EffectChainTest.cadenaVaciaDevuelveUnaCopia`: igual en contenido (`assertEquals`) pero otro objeto (`assertNotSame`).
- `EffectChainTest.noPuedeContenerseASiMisma`: `chain.add(chain)` lanza `IllegalArgumentException`.
- `EffectChainTest.noSePermitenCiclosIndirectos`: si B contiene a A, `a.add(b)` lanza `IllegalArgumentException` (también con un nivel más, C → B → A); compartir una subcadena sin formar ciclo sí funciona.
- `EffectChainTest.laListaPublicaEsDeSoloLectura`: `getEffects().clear()` lanza `UnsupportedOperationException`; prueba el `for-each` y `remove`.
- Manual: en la pestaña Efectos elige "Preset: radio vieja" sobre `samples/acorde_estereo.wav`; debe sonar delgado, como radio AM.

---

## `GainEffect.java`

**Para qué sirve**
Sube o baja el volumen. Factor 2 = doble, 0.5 = mitad, 0 = silencio.

**Cómo funciona por dentro**
Multiplica cada muestra: `salida[i] = entrada[i] * factor`, en todos los canales (`process()`). El constructor rechaza factores negativos. No recorta: si el resultado pasa de 1.0, se saturará al guardar.
`fromDecibels(double)` es un método fábrica que convierte con `AudioAnalyzer.fromDecibels`: `factor = 10^(dB/20)`; +6 dB ≈ x2, -6 dB ≈ x0.5. La app crea este efecto así (el usuario escribe dB).

**Ejemplo de uso**
```java
AudioBuffer tono = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 1.0, 0.25f);
AudioBuffer masFuerte = new GainEffect(2f).apply(tono);          // pico 0.5
AudioBuffer masBajo = GainEffect.fromDecibels(-6).apply(tono);    // ~ mitad
```

**Cómo se prueba**
- `EffectsTest.gananciaMultiplica`: 0.25 x 2 = 0.5; `fromDecibels(6.0206)` da factor 2; factor -1 lanza `IllegalArgumentException`.
- Manual: aplica "Ganancia" +6 a `samples/tono_440hz.wav`; la etiqueta de estado debe mostrar el pico ~6 dB más alto.

---

## `FadeInEffect.java`

**Para qué sirve**
Hace que el audio "aparezca" poco a poco durante los primeros N segundos.

**Cómo funciona por dentro**
En `process()`: `fadeFrames = min(secondsToFrames(seconds), frameCount)` (si el fade es más largo que el audio, ocupa todo). Para cada frame `i < fadeFrames`:

```
factor = i / fadeFrames        // 0, 1/N, 2/N, ... (N-1)/N
salida[i] = entrada[i] * factor
```

Es una rampa lineal: a la mitad del fade el volumen está al 50%. Los frames después del fade no se tocan.

**Ejemplo de uso**
```java
AudioBuffer audio = SignalGenerator.sine(new AudioInfo(44_100, 2, 16), 440, 3.0, 0.5f);
AudioBuffer suave = new FadeInEffect(1.5).apply(audio);
```

**Cómo se prueba**
- `EffectsTest.fadeInEmpiezaEnSilencioYTerminaCompleto`: fade de 100 frames sobre unos → frame 0 = 0, frame 50 = 0.5, frame 100 y 999 = 1.
- `EffectsTest.bufferVacioNoFalla`.
- Manual: aplica "Fade in" de 1 s a `samples/ruido_blanco.wav`; en la forma de onda se ve un triángulo al inicio y se oye cómo sube.

---

## `FadeOutEffect.java`

**Para qué sirve**
Espejo de `FadeInEffect`: el volumen baja hasta 0 en los últimos N segundos.

**Cómo funciona por dentro**
`start = frameCount - fadeFrames`. Para cada `i` del fade:

```
factor = (fadeFrames - 1 - i) / fadeFrames   // (N-1)/N ... 1/N, 0
salida[start + i] = entrada[start + i] * factor
```

El último frame del audio queda exactamente en 0.

**Ejemplo de uso**
```java
AudioBuffer audio = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 3.0, 0.5f);
AudioBuffer conFinal = new FadeOutEffect(2.0).apply(audio);
```

**Cómo se prueba**
- `EffectsTest.fadeOutTerminaEnSilencio`: frame 899 (antes del fade) = 1, frame 999 = 0, frame 950 < 1.
- `EffectsTest.fadeMasLargoQueElAudioNoFalla`: fade de 10 s sobre 100 frames; no cambia la longitud y el último frame es 0.
- Manual: "Fade out" de 1 s a `samples/acorde_estereo.wav`; el final se desvanece.

---

## `NormalizeEffect.java`

**Para qué sirve**
Ajusta el volumen para que el pico (la muestra más alta en valor absoluto) quede en un nivel objetivo, por defecto `DEFAULT_TARGET_PEAK = 0.98` (≈ -0.2 dBFS). Un audio bajito queda lo más fuerte posible sin saturar.

**Cómo funciona por dentro**
Normalización por pico:

```
pico = AudioAnalyzer.peak(copy)
factor = objetivo / pico           // ej. 0.98 / 0.25 = 3.92
salida = GainEffect(factor).apply(copy)
```

Si el pico es 0 (silencio) devuelve la copia sin cambios para no dividir entre cero. No escribe su propio ciclo: reutiliza `GainEffect` (composición). El constructor exige `0 < targetPeak <= 1`. Si el audio ya es más fuerte que el objetivo, el factor es menor que 1 y lo baja. `Mixer` lo usa con objetivo 1.0 en la estrategia `NORMALIZE`.

**Ejemplo de uso**
```java
AudioBuffer bajito = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 1.0, 0.1f);
AudioBuffer normal = new NormalizeEffect().apply(bajito);       // pico 0.98
AudioBuffer medio = new NormalizeEffect(0.5f).apply(bajito);    // pico 0.5
```

**Cómo se prueba**
- `EffectsTest.normalizarLlevaElPicoAlObjetivo`: un seno de amplitud 0.1 queda con pico 0.98 (o 0.5 con objetivo 0.5); un buffer en silencio sale igual.
- Manual: baja `samples/tono_440hz.wav` con Ganancia -20 y luego Normalizar; el pico en la barra de estado vuelve a ≈ -0.2 dB.

---

## `ReverseEffect.java`

**Para qué sirve**
Reproduce el audio al revés. No tiene parámetros.

**Cómo funciona por dentro**
En `process()` intercambia el frame `i` con su espejo `last - i` (para todos los canales) hasta la mitad del audio. Es el algoritmo clásico para invertir un arreglo en el mismo lugar.

**Ejemplo de uso**
```java
AudioBuffer in = new AudioBuffer(new AudioInfo(1000, 1, 16), new float[][]{{0.1f, 0.2f, 0.3f}});
AudioBuffer out = new ReverseEffect().apply(in);   // {0.3, 0.2, 0.1}
```

**Cómo se prueba**
- `EffectsTest.reversaInvierteElOrden`: `{0.1,0.2,0.3}` → `{0.3,0.2,0.1}`, y dos reversas devuelven el original.
- Manual: aplica "Reversa" a `samples/barrido_100_8000hz.wav`; el barrido debe bajar de agudo a grave en lugar de subir.

---

## `EchoEffect.java`

**Para qué sirve**
Agrega eco: copias del sonido cada `delaySeconds`, cada una más débil que la anterior (`decay`).

**Cómo funciona por dentro**
Fórmula con retroalimentación (*feedback*):

```
salida[i] = entrada[i] + decay * salida[i - retardo]
```

La clave es que se suma la **salida** retrasada, no la entrada. Como `salida[i - retardo]` ya contiene sus propios ecos, cada eco produce otro eco: con `decay = 0.5` un clic se repite al 50%, 25%, 12.5%...

En el código, `delayFrames = secondsToFrames(delaySeconds)` y el ciclo va de izquierda a derecha sobre la misma copia (`copy.getSample(ch, i - delayFrames)` ya fue actualizado), así que el feedback sale "gratis" sin un arreglo extra. La duración no cambia: los ecos que caerían después del final se pierden. El constructor exige `delaySeconds > 0` y `0 <= decay < 1` (con `decay >= 1` cada eco sería igual o más fuerte y crecería sin fin). La app usa decay fijo de 0.5.

**Ejemplo de uso**
```java
AudioBuffer voz = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 2.0, 0.3f);
AudioBuffer conEco = new EchoEffect(0.25, 0.5f).apply(voz);
```

**Cómo se prueba**
- `AdvancedEffectsTest.ecoRepiteElImpulsoCadaVezMasDebil`: un solo clic (impulso) con retardo de 100 frames; verifica 1, 0.5, 0.25, 0.125 en los frames 0, 100, 200, 300, silencio en el 150 y que la longitud no cambia.
- `AdvancedEffectsTest.ecoValidaParametros`: retardo 0 o decay 1 lanzan `IllegalArgumentException`.
- Manual: aplica "Eco" de 0.25 s a `samples/pulsos.wav`; entre los pulsos aparecen repeticiones más débiles.

---

## `LowPassFilter.java`

**Para qué sirve**
Filtro paso-bajas: deja pasar los graves y atenúa los agudos por encima de `cutoffHz`. Suena "apagado", como música detrás de una pared. `AudioCompressor` también lo usa antes de bajar el sample rate (anti-aliasing).

**Cómo funciona por dentro**
Es la versión digital de un circuito RC (resistencia + capacitor). Cada muestra de salida se acerca a la entrada solo una fracción `alpha` del camino:

```
RC    = 1 / (2 * PI * corte)
dt    = 1 / sampleRate
alpha = dt / (RC + dt)                      // entre 0 y 1
salida[i] = salida[i-1] + alpha * (entrada[i] - salida[i-1])
```

Intuición: la salida "persigue" a la entrada con retraso. Un grave cambia despacio, así que la salida lo alcanza; un agudo sube y baja tan rápido que la salida no lo alcanza y queda aplanado. Con corte más bajo, `alpha` es más chico y el filtro suaviza más. `process()` empieza con `previousOutput = copy.getSample(ch, 0)` y recorre cada canal por separado. Es un filtro de un polo, suave: unos -6 dB por octava por encima del corte (ver [D18](DECISIONES.md)).

**Ejemplo de uso**
```java
AudioBuffer ruido = SignalGenerator.whiteNoise(new AudioInfo(44_100, 1, 16), 2.0, 0.5f, 42L);
AudioBuffer apagado = new LowPassFilter(800).apply(ruido);
```

**Cómo se prueba**
- `AdvancedEffectsTest.pasoBajasAtenuaAgudosYRespetaGraves`: con corte 500 Hz, un seno de 100 Hz conserva más del 90% de su RMS y uno de 8000 Hz queda en menos del 10%.
- Manual: aplica "Filtro paso-bajas" 800 Hz a `samples/barrido_100_8000hz.wav`; la segunda mitad del barrido (agudos) casi desaparece. Con `samples/ruido_blanco.wav` el siseo se vuelve un "rumor".

---

## `HighPassFilter.java`

**Para qué sirve**
Complemento del anterior: deja pasar los agudos y atenúa los graves debajo de `cutoffHz`. Suena "delgado", como teléfono.

**Cómo funciona por dentro**

```
RC    = 1 / (2 * PI * corte)
alpha = RC / (RC + dt)
salida[i] = alpha * (salida[i-1] + entrada[i] - entrada[i-1])
```

La salida reacciona a los **cambios** de la entrada (`entrada[i] - entrada[i-1]`) y va "olvidando" el valor anterior (se multiplica por `alpha < 1`). Un grave cambia poco de una muestra a otra → diferencia pequeña → se atenúa. Un agudo cambia mucho → pasa casi completo. Un valor constante (DC, frecuencia 0) no cambia nunca, así que la salida decae a 0.

Detalle del código: como la copia se sobrescribe en el mismo lugar, se guarda `previousInput` **antes** de escribir la salida; si no, `entrada[i-1]` ya sería una salida. La primera muestra se pone en 0 (`previousOutput = 0`).

**Ejemplo de uso**
```java
AudioBuffer audio = SignalGenerator.sweep(new AudioInfo(44_100, 1, 16), 100, 8000, 3.0, 0.5f);
AudioBuffer delgado = new HighPassFilter(1000).apply(audio);
```

**Cómo se prueba**
- `AdvancedEffectsTest.pasoAltasAtenuaGravesYRespetaAgudos`: corte 2000 Hz; 100 Hz queda bajo 10%, 10 kHz arriba de 80% (el comentario explica por qué no 100%: filtro de primer orden).
- `AdvancedEffectsTest.pasoAltasEliminaUnValorConstante`: 1 s de 0.5 constante termina en ≈ 0.
- Manual: "Filtro paso-altas" 1000 Hz sobre `samples/barrido_100_8000hz.wav`; el inicio grave casi no se oye.

---

## `SpeedEffect.java`

**Para qué sirve**
Cambia la velocidad como acelerar un disco: a 2x dura la mitad y suena más agudo; a 0.5x dura el doble y más grave. Es el único efecto que cambia la duración. Rango permitido: `MIN_FACTOR = 0.25` a `MAX_FACTOR = 4.0`.

**Cómo funciona por dentro**
`process()` calcula `newFrames = round(frameCount / factor)` (mínimo 1) y delega en `Resampler.stretch(copy, newFrames, copy.getInfo())`. Como se conserva el mismo sample rate, menos frames = menos tiempo y todas las frecuencias se multiplican por `factor`.

`Resampler.stretch` usa interpolación lineal. Para el frame nuevo `i` calcula la posición en el original:

```
paso     = (framesViejos - 1) / (framesNuevos - 1)
posicion = i * paso                 // ej. 4.25
izq = 4, der = 5, fraccion = 0.25
nuevo[i] = a + (b - a) * fraccion   // 75% del frame 4 + 25% del frame 5
```

Es el método más simple (puede producir algo de aliasing, ver [D18](DECISIONES.md)). Cambiar velocidad sin cambiar el tono (time-stretching) queda fuera del alcance.

**Ejemplo de uso**
```java
AudioBuffer tono = SignalGenerator.sine(new AudioInfo(44_100, 1, 16), 440, 1.0, 0.5f);
AudioBuffer ardilla = new SpeedEffect(2.0).apply(tono);   // 0.5 s, 880 Hz
AudioBuffer lento = new SpeedEffect(0.5).apply(tono);     // 2 s, 220 Hz
```

**Cómo se prueba**
- `AdvancedEffectsTest.velocidadCambiaDuracionYTono`: a 2x dura 0.5 s y a 0.5x dura 2 s; mide la frecuencia contando cruces por cero (≈880 y ≈220 Hz); factor 10 lanza `IllegalArgumentException`.
- `AdvancedEffectsTest.cadenaConEfectosAvanzadosEnUnaSeleccion` (velocidad dentro de una selección).
- Manual: "Velocidad" 1.5 sobre `samples/tono_440hz.wav`; la duración en la barra de estado baja y el tono sube.

---

## Cómo agregar un efecto nuevo

1. Crea `src/main/java/mx/iteso/audioflex/effects/MiEfecto.java` que **herede de `AbstractEffect`**.
2. En el constructor llama `super("Nombre en español")` y valida los parámetros con `IllegalArgumentException` (no lances excepciones checked, ver [D13](DECISIONES.md)). Guarda los parámetros como `private final`.
3. Implementa `protected AudioBuffer process(AudioBuffer copy)`: modifica `copy` con `getSample`/`setSample` y devuélvela, o devuelve un buffer nuevo si cambias la longitud. No necesitas copiar ni revisar `null` ni buffers vacíos: `AbstractEffect.apply()` ya lo hizo.
4. Sobrescribe `toString()` para mostrar los parámetros.
5. Agrega pruebas en `src/test/java/mx/iteso/audioflex/effects/` y, si quieres, súmalo a `EffectsTest.ningunEfectoModificaLaEntrada`.
6. Para que aparezca en la app, agrega una constante en el enum `app/EffectOption` con su fábrica (por ejemplo `INVERT("Invertir fase", null, 0, value -> new InvertEffect())`).

Ejemplo mínimo (está en el Javadoc de `AbstractEffect`):

```java
public class InvertEffect extends AbstractEffect {
    public InvertEffect() { super("Invertir fase"); }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        for (int ch = 0; ch < copy.getChannelCount(); ch++)
            for (int i = 0; i < copy.getFrameCount(); i++)
                copy.setSample(ch, i, -copy.getSample(ch, i));
        return copy;
    }
}
```

Automáticamente funciona con `applyToRange`, dentro de `EffectChain` y con deshacer/rehacer.

## Conceptos de POO en este paquete

- **Interfaz** → `AudioEffect` define qué hace un efecto sin decir cómo.
- **Método `default` en interfaz** → `AudioEffect.applyToRange`.
- **Clase abstracta + herencia** → `AbstractEffect` y sus 9 subclases.
- **Template Method** → `AbstractEffect.apply()` es `final` (validar + copiar) y llama al paso variable `process()`.
- **Composite** → `EffectChain` (compuesto) y los efectos simples (hojas) comparten `AudioEffect`; una cadena puede contener cadenas.
- **Polimorfismo** → `EffectChain.apply` llama `effect.apply(current)` sin saber el tipo; `EffectsTest.ningunEfectoModificaLaEntrada` recorre un `AudioEffect[]`.
- **Encapsulamiento y validación** → parámetros `private final` validados en cada constructor; `getEffects()` devuelve vista no modificable.
- **Inmutabilidad de la entrada** → ningún efecto modifica el buffer recibido ([D7](DECISIONES.md)).
- **Composición / reutilización** → `NormalizeEffect` delega en `GainEffect`; `SpeedEffect` delega en `Resampler`.
- **Método fábrica estático** → `GainEffect.fromDecibels`.
- **Sobrecarga de constructores** → `NormalizeEffect()` / `NormalizeEffect(float)`, `EffectChain()` / `EffectChain(String)`.
- **Interfaz fluida** → `EffectChain.add` devuelve `this`.
- **`Iterable`** → `EffectChain` se puede recorrer con `for-each`.
- **Constantes `static final`** → `SpeedEffect.MIN_FACTOR`, `MAX_FACTOR`, `NormalizeEffect.DEFAULT_TARGET_PEAK`.
- **Sobrescritura de `toString`** → cada efecto muestra sus parámetros.
