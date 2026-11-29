# Paquete `playback`

Reproduce audio por las bocinas (`AudioPlayer`) con reproducir, pausar, detener, buscar y volumen, y ofrece una lista de reproducción genérica (`Playlist<T extends Playable>`).
El sonido se envía desde un **hilo aparte** para que la interfaz no se congele; por eso este paquete es el que más usa hilos y sincronización en todo el proyecto.

**Revisa:** Alejandro

## Diagrama de clases

```mermaid
classDiagram
    class AudioPlayer {
        -Object lock
        -volatile PlaybackState state
        -volatile int positionFrame
        -volatile float volume
        -volatile SourceDataLine activeLine
        +load(AudioBuffer)
        +play()
        +pause()
        +stop()
        +seek(double)
        +getPositionSeconds() double
        +addListener(PlaybackListener)
        +close()
    }
    class AutoCloseable {
        <<interface>>
    }
    class PlaybackState {
        <<enumeration>>
        STOPPED
        PLAYING
        PAUSED
    }
    class PlaybackListener {
        <<interface>>
        +onStateChanged(PlaybackState)
        +onPositionChanged(double)
    }
    class Playable {
        <<interface>>
        +getTitle() String
        +loadAudio() AudioBuffer
    }
    class FilePlayable {
        -Path path
    }
    class BufferPlayable {
        -AudioBuffer audio
    }
    class Playlist~T~ {
        -List~T~ items
        -int currentIndex
        -RepeatMode repeatMode
        +next() Optional~T~
        +previous() Optional~T~
        +playCurrent(AudioPlayer)
    }
    AutoCloseable <|.. AudioPlayer
    AudioPlayer --> PlaybackState
    AudioPlayer o-- PlaybackListener : avisa
    Playable <|.. FilePlayable
    Playable <|.. BufferPlayable
    Playlist~T~ o-- Playable : T extends Playable
    Playlist~T~ ..> AudioPlayer : usa
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioPlayer.java` | El reproductor: hilo de reproducción, controles, volumen, posición y avisos. |
| `PlaybackState.java` | Enum con los estados `STOPPED`, `PLAYING`, `PAUSED`. |
| `PlaybackListener.java` | Interfaz Observer para enterarse de cambios de estado y de posición. |
| `Playable.java` | Contrato de "algo que se puede reproducir" (título + audio). |
| `FilePlayable.java` | Elemento de playlist que lee su audio de un archivo solo cuando se necesita. |
| `BufferPlayable.java` | Elemento de playlist con el audio ya en memoria. |
| `Playlist.java` | Lista de reproducción genérica con actual, siguiente/anterior, repetir y shuffle. |

---

## `AudioPlayer.java`

**Para qué sirve**
Reproduce un `AudioBuffer` por la tarjeta de sonido. Lo usan la app JavaFX, `DemoConsola` y `Playlist`. Implementa `AutoCloseable` para usarse con try-with-resources.

**Cómo funciona por dentro**

*La línea de salida.* Java Sound ofrece `SourceDataLine`, un "tubo" hacia la tarjeta de sonido: escribes bytes con `line.write(...)` y la tarjeta los va tocando. `openLine()` siempre la abre en **16 bits** ([D8](DECISIONES.md)) con un buffer interno de `4 × CHUNK_FRAMES` (≈190 ms a 44.1 kHz, [D9](DECISIONES.md)).

*Dos hilos.* Hay dos hilos tocando el mismo objeto:

1. **Hilo de la interfaz** (o `main` en consola): llama a `play()`, `pause()`, `stop()`, `seek()`, `setVolume()`.
2. **Hilo trabajador** `"AudioFlex-Player"`: lo crea `play()` cuando el estado era `STOPPED`. Ejecuta `runPlayback(line)`. Es *daemon*, así que no impide que el programa termine.

Los métodos públicos **no tocan la tarjeta de sonido**: solo cambian el estado. El hilo trabajador revisa el estado antes de mandar cada pedacito.

*El ciclo del hilo trabajador* (`runPlayback`), simplificado:

```
line.start()
repetir:
    synchronized (lock):
        si state == PAUSED: line.stop(); mientras PAUSED: lock.wait(); line.start()
        si state == STOPPED: salir
        si positionFrame >= fin: finishedNormally = true; salir
        tomar [start, end) = siguiente pedacito de 2048 frames
        positionFrame = end
    // fuera del lock:
    bytes = aplicar volumen y convertir a 16 bits
    line.write(bytes)            // puede bloquearse
    avisar onPositionChanged(getPositionSeconds())
si terminó normal: line.drain()  // esperar a que suene lo último
finally: cerrar la línea; si terminó normal → positionFrame = 0 y estado STOPPED
```

*`synchronized (lock)`.* Todo lo que lee o cambia el estado "en conjunto" (estado + posición + buffer) se hace dentro de `synchronized (lock)`. Así, por ejemplo, el hilo trabajador no lee la posición a la mitad de un `seek()`. Se usa un objeto privado `lock` en lugar de `synchronized` en el método para que ningún código externo pueda tomar ese candado.

*`wait()` / `notifyAll()`.* Durante la pausa el hilo podría quedarse en un ciclo preguntando "¿ya me despausaron?", pero eso gastaría CPU al 100 %. En su lugar llama a `lock.wait()`, que **suelta el candado y duerme** al hilo. `play()` (al reanudar) y `stop()` llaman `lock.notifyAll()` para despertarlo. El `wait()` está dentro de un `while (state == PAUSED)` y no de un `if`, porque Java permite "despertares falsos" y hay que volver a revisar la condición.

*`volatile`.* `state`, `positionFrame`, `volume` y `activeLine` son `volatile`. Sin esto, un hilo podría quedarse con una copia vieja del valor (en caché del procesador) y no ver el cambio que hizo el otro. Ejemplo concreto: `getPositionSeconds()` y `setVolume()` **no** usan el candado, y aun así el otro hilo ve el valor nuevo gracias a `volatile`. `toPlaybackBytes()` lee `volume` una vez por pedacito, así que mover el slider de volumen se nota en ≈46 ms.

*¿Por qué `line.write()` está fuera del `synchronized`?* `write()` **se bloquea** cuando el tubo está lleno (espera a que la tarjeta toque lo que ya tiene). Si se hiciera con el candado tomado, `pause()`, `stop()` o `seek()` desde la interfaz tendrían que esperar a que `write()` terminara → la ventana se trabaría. Por eso dentro del candado solo se "reserva" el siguiente pedacito (se copian `current`, `start`, `end` a variables locales y se avanza `positionFrame`), y la conversión y el `write()` se hacen afuera.

*`stop()` y `join()`.* `stop()` cambia el estado a `STOPPED`, hace `notifyAll()` por si el hilo estaba en pausa y luego espera al hilo con `worker.join(1000)`. El `join` va **fuera** del `synchronized`: el trabajador necesita el candado para terminar, y si `stop()` lo tuviera tomado mientras espera, ambos se esperarían para siempre (*deadlock*). También se revisa `worker != Thread.currentThread()` para que un listener que llame `stop()` desde el propio hilo trabajador no se espere a sí mismo.

*Corrección de posición.* `positionFrame` cuenta lo que ya se **envió** a la línea, pero lo último enviado sigue esperando en el buffer interno de la línea y todavía no se escucha. `getPositionSeconds()` lo corrige:

```java
int pendingFrames = (line.getBufferSize() - line.available()) / line.getFormat().getFrameSize();
frame = Math.max(0, frame - pendingFrames);
```

`getBufferSize() - available()` = bytes que están en el tubo sin sonar; dividido entre el tamaño de frame = frames pendientes. Con el buffer por defecto (~0.5 s) el cursor rojo iba medio segundo adelantado; por eso además se abrió la línea con un buffer chico ([D9](DECISIONES.md)).

*Observer.* `changeState()` avisa a cada `PlaybackListener`. La lista es un `CopyOnWriteArrayList` para poder recorrerla en el hilo trabajador mientras la interfaz agrega o quita listeners sin `ConcurrentModificationException`. **Ojo:** los avisos llegan desde el hilo trabajador (o desde el hilo que llamó `play()`/`stop()`), nunca garantizado en el hilo de JavaFX.

*Otros detalles.*
- `play()` en `PLAYING` no hace nada; en `PAUSED` reanuda; en `STOPPED` abre una línea nueva y crea un hilo nuevo. Si la posición estaba al final, vuelve a 0.
- `load()` primero llama `stop()`.
- `seek()` funciona en cualquier estado y se ajusta a `[0, duración]`.
- Si no se puede abrir la tarjeta de sonido, `play()` lanza `PlaybackException` (checked, [D4](DECISIONES.md)).

**Ejemplo de uso**
```java
AudioBuffer audio = AudioIOFactory.read(Path.of("samples/acorde_estereo.wav"));
try (AudioPlayer player = new AudioPlayer()) {
    player.addListener(new PlaybackListener() {
        @Override
        public void onStateChanged(PlaybackState newState) {
            System.out.println("Estado: " + newState.getDisplayName());
        }
    });
    player.load(audio);
    player.setVolume(0.5f);
    player.seek(0.5);
    player.play();            // throws PlaybackException
    Thread.sleep(1000);
    player.pause();
    player.play();            // reanuda
    Thread.sleep(500);
}                             // close() → stop()
```

**Cómo se prueba**
`AudioPlayerTest` solo prueba lo que **no** necesita tarjeta de sonido (para que pase en cualquier computadora): `empiezaDetenidoYSinAudio`, `playSinAudioLanzaPlaybackException`, `validaElVolumen`, `seekSeAjustaAlRango`, `pauseYStopSinReproducirNoFallan`, `elEnumTieneNombresEnEspanol`.
La reproducción real se prueba a mano:
- `./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola` (paso 8 reproduce 3 s).
- En la app: reproducir, pausar, reanudar, detener, mover el volumen y comprobar que la línea roja coincide con lo que se oye (ver checklist en [app.md](app.md)).

---

## `PlaybackState.java`

**Para qué sirve**
Los tres estados del reproductor: `STOPPED`, `PLAYING`, `PAUSED`.

**Cómo funciona por dentro**
Enum con un atributo `displayName` ("Detenido", "Reproduciendo", "En pausa"), constructor y `getDisplayName()`. Es más seguro que usar `int` o `String`: el compilador no deja escribir un estado que no existe.

**Ejemplo de uso**
```java
if (player.getState() == PlaybackState.PLAYING) {
    player.pause();
}
System.out.println(PlaybackState.PAUSED.getDisplayName()); // "En pausa"
```

**Cómo se prueba**
`AudioPlayerTest.elEnumTieneNombresEnEspanol` y `empiezaDetenidoYSinAudio`.

---

## `PlaybackListener.java`

**Para qué sirve**
Interfaz del patrón **Observer**: quien quiera enterarse de lo que pasa en el reproductor (la interfaz gráfica, por ejemplo) la implementa y se registra con `addListener`.

**Cómo funciona por dentro**
- Dos métodos `default` vacíos: `onStateChanged(PlaybackState)` y `onPositionChanged(double)`. Quien implementa la interfaz solo sobrescribe el que le interesa.
- `onPositionChanged` se llama después de cada pedacito: ≈21 veces por segundo a 44.1 kHz (2048 frames ≈ 46 ms).
- **Importante:** se llaman desde el hilo de reproducción. En JavaFX hay que envolver cualquier cambio de la interfaz en `Platform.runLater(...)`.

**Ejemplo de uso**
```java
player.addListener(new PlaybackListener() {
    @Override
    public void onPositionChanged(double seconds) {
        System.out.printf("%.2f s%n", seconds);
    }
});
```

**Cómo se prueba**
No tiene lógica propia. Se prueba a mano en la app (la línea roja y el contador de tiempo avanzan; el botón cambia entre "Reproducir" y "Pausa").

---

## `Playable.java`

**Para qué sirve**
Contrato de "algo reproducible": `getTitle()` y `loadAudio()`. Gracias a esta interfaz la `Playlist` acepta archivos, audios en memoria o cualquier cosa futura.

**Cómo funciona por dentro**
`loadAudio()` declara `throws IOException, AudioFlexException` porque una implementación puede leer de disco ([D5](DECISIONES.md)).

**Ejemplo de uso**
```java
Playable p = new FilePlayable(Path.of("samples/tono_440hz.wav"));
AudioBuffer audio = p.loadAudio(); // throws IOException, AudioFlexException
```

**Cómo se prueba**
A través de `PlaylistTest`.

---

## `FilePlayable.java`

**Para qué sirve**
Elemento de playlist que solo guarda la **ruta**. El audio se lee hasta que se va a reproducir (**carga perezosa**), así una lista de 100 canciones no llena la memoria ([D20](DECISIONES.md)).

**Cómo funciona por dentro**
- `loadAudio()` = `AudioIOFactory.read(path)` (elige WAV o MP3 por la extensión).
- `getTitle()` = nombre del archivo.
- `equals`/`hashCode` basados en la ruta: dos `FilePlayable` con la misma ruta son iguales, lo que hace que `Playlist.remove()` e `indexOf` funcionen bien.
- Clase `final` e inmutable.

**Ejemplo de uso**
```java
FilePlayable f = new FilePlayable(Path.of("samples/acorde_estereo.mp3"));
System.out.println(f.getTitle()); // "acorde_estereo.mp3"
```

**Cómo se prueba**
`PlaylistTest.filePlayableUsaElNombreDelArchivo` (título y `equals`).

---

## `BufferPlayable.java`

**Para qué sirve**
Elemento de playlist con el audio ya en memoria (por ejemplo una mezcla que todavía no se guarda).

**Cómo funciona por dentro**
`loadAudio()` regresa el buffer guardado y **no declara excepciones**: al sobrescribir un método, una implementación puede lanzar *menos* excepciones checked que la interfaz. No sobrescribe `equals`, así que dos `BufferPlayable` son iguales solo si son el mismo objeto.

**Ejemplo de uso**
```java
BufferPlayable mezcla = new BufferPlayable("Mi mezcla", mixer.mix());
AudioBuffer audio = mezcla.loadAudio(); // no hace falta try/catch
```

**Cómo se prueba**
`PlaylistTest` usa `BufferPlayable` en todas sus pruebas (no necesita archivos).

---

## `Playlist.java`

**Para qué sirve**
Lista de reproducción: guarda elementos en orden, recuerda cuál es el actual, avanza/retrocede, repite, mezcla el orden y reproduce el actual en un `AudioPlayer`.

**Cómo funciona por dentro**
- **Genérico con límite:** `Playlist<T extends Playable>` ([D20](DECISIONES.md)). El compilador solo deja meter cosas reproducibles, y `next()` regresa `Optional<T>` con el tipo exacto (sin cast).
- `currentIndex = -1` significa lista vacía. `add()` pone el actual en 0 si estaba vacía.
- `RepeatMode` es un enum interno: `OFF` (al final `next()` regresa vacío y el actual no cambia), `ALL` (vuelve al inicio; `previous()` en el primero va al último), `ONE` (`next()` regresa el mismo).
- `remove()`, `move()` y `shuffle(Random)` **conservan el elemento actual**: guardan cuál era y recalculan su índice. `shuffle` recibe el `Random` para que las pruebas sean repetibles.
- `getItems()` regresa una vista **no modificable** (`Collections.unmodifiableList`). Implementa `Iterable<T>`, así que funciona en un for-each.
- `playCurrent(player)` lanza `PlaybackException` si está vacía; si no, `player.load(current.loadAudio())` y `player.play()`.

**Ejemplo de uso**
```java
Playlist<FilePlayable> lista = new Playlist<>("Demo");
lista.add(new FilePlayable(Path.of("samples/tono_440hz.wav")));
lista.add(new FilePlayable(Path.of("samples/acorde_estereo.mp3")));
lista.setRepeatMode(Playlist.RepeatMode.ALL);

try (AudioPlayer player = new AudioPlayer()) {
    lista.playCurrent(player);                       // throws IOException, AudioFlexException
    Thread.sleep(2000);
    FilePlayable siguiente = lista.next().orElseThrow(); // sin cast
    lista.playCurrent(player);
    Thread.sleep(2000);
}
for (FilePlayable f : lista) {
    System.out.println(f.getTitle());
}
```

**Cómo se prueba**
`PlaylistTest`: `navegaHaciaAdelanteYAtras`, `modosDeRepeticion`, `quitarYMoverConservanElActual`, `shuffleEsRepetibleConLaMismaSemilla` (también usa el `Iterable` con `forEach`), `listaVacia` (`playCurrent` lanza `PlaybackException`), `filePlayableUsaElNombreDelArchivo`.

---

## Conceptos de POO en este paquete

- **Hilos:** el reproductor usa un hilo trabajador para no congelar la interfaz.
- **Sincronización:** `synchronized` sobre un candado privado, `wait()`/`notifyAll()` para dormir durante la pausa, `volatile` para visibilidad entre hilos, `join()` fuera del candado para evitar deadlock.
- **Patrón Observer:** `AudioPlayer` (sujeto) y `PlaybackListener` (observadores), con métodos `default`.
- **Colecciones concurrentes:** `CopyOnWriteArrayList` para los listeners.
- **AutoCloseable / try-with-resources:** `AudioPlayer.close()` detiene la reproducción.
- **Enums con atributos:** `PlaybackState`; enum interno `Playlist.RepeatMode`.
- **Interfaces y polimorfismo:** `Playable` con dos implementaciones; la `Playlist` no sabe de dónde viene el audio.
- **Genéricos con límite:** `Playlist<T extends Playable>`.
- **Carga perezosa:** `FilePlayable` no lee el archivo hasta `loadAudio()`.
- **`equals`/`hashCode`** coherentes en `FilePlayable`; **Optional** e **Iterable** en `Playlist`.
- **Excepciones checked propias:** `PlaybackException`; sobrescritura que lanza menos excepciones (`BufferPlayable.loadAudio`).
