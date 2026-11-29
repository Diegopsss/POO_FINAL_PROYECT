# Conceptos de POO aplicados

Tabla para el profesor: relaciona cada tema del curso con las clases donde se aplica y con **la parte exacta del código** que conviene revisar. Las rutas son relativas a `src/main/java/mx/iteso/audioflex/`.

Además, cada archivo `.java` tiene en su encabezado una sección **"Conceptos de POO aplicados"** con el detalle de ese archivo.

---

## Fundamentos

| Concepto | Dónde se aplica | Qué observar |
|---|---|---|
| **Clase y objeto** | Todas; el objeto central es `core/AudioBuffer` | Un `AudioBuffer` agrupa datos (muestras + formato) con las operaciones que los manipulan (`slice`, `replaceRange`, `getSample`). |
| **Encapsulamiento** | `core/AudioBuffer`, `mix/Track`, `edit/AudioDocument`, `playback/AudioPlayer` | Atributos `private`. `AudioBuffer.getChannelData()` y `getSamplesCopy()` devuelven **copias**. Los setters de `Track` **validan** rangos. `AudioDocument.setBuffer()` tiene visibilidad **de paquete**: solo los comandos pueden cambiar el audio ([D17](DECISIONES.md)). |
| **Modificadores de acceso** | `private` (casi todos los atributos), `protected` (`AudioReader.readFile`, `AbstractEffect.process`, `AbstractEditCommand.compute`), sin modificador (`AudioDocument.setBuffer`, `AudioEditor.checkCompatible`), `public` (API) | Los cuatro niveles se usan con intención; cada uno está justificado en el comentario del método. |
| **Constructores y sobrecarga de constructores** | `core/AudioBuffer` (3 constructores, incluido el **constructor copia**), `mix/Track`, `io/Mp3Writer`, `edit/PasteCommand`, `edit/ApplyEffectCommand`, `effects/NormalizeEffect` | Encadenamiento con `this(...)` (por ejemplo `Mp3Writer()` llama a `this(DEFAULT_BITRATE_KBPS)`). |
| **Sobrecarga de métodos** | `analysis/AudioAnalyzer.peak(buffer)` / `peak(buffer, canal)`, `rms(...)`, `analysis/WaveformData.of(...)`, `compression/AudioCompressor.compress(..., settings)` / `compress(..., preset)` | Mismo nombre, distintos parámetros. |
| **Clases inmutables** | `core/AudioInfo`, `compression/CompressionSettings`, `compression/CompressionReport`, `analysis/WaveformData` | Clase `final`, atributos `final`, sin setters; los métodos `withXxx()` de `AudioInfo` devuelven un objeto **nuevo**. |
| **`static` y `final`** | Constantes (`AudioInfo.CD_SAMPLE_RATE`, `Mp3Writer.VALID_BITRATES`), clases utilitarias (`SampleConverter`, `SignalGenerator`, `Resampler`, `AudioAnalyzer`, `AudioEditor`, `AudioIOFactory`) con constructor `private`, bloque `static { }` en `AudioIOFactory` | Las clases utilitarias no se instancian, igual que `java.lang.Math`. |
| **Métodos de `Object`: `equals`, `hashCode`, `toString`** | `core/AudioInfo`, `core/AudioBuffer`, `compression/CompressionSettings`, `playback/FilePlayable`; `toString` en efectos, `Track`, `CompressionReport`, enums | `equals` y `hashCode` son consistentes, y se prueban en `AudioInfoTest` y `AudioBufferTest`. |
| **`clone` y copia profunda** | `core/AudioBuffer.clone()` (implementa `Cloneable`) y el constructor copia | `super.clone()` hace una copia superficial; luego se copia cada arreglo. La diferencia se explica en el código y en [D6](DECISIONES.md). |

## Herencia y polimorfismo

| Concepto | Dónde se aplica | Qué observar |
|---|---|---|
| **Herencia** | `WavReader`/`Mp3Reader` → `AudioReader`; `WavWriter`/`Mp3Writer` → `AudioWriter`; 9 efectos → `AbstractEffect`; 7 comandos → `AbstractEditCommand`; 3 excepciones → `AudioFlexException` → `Exception`; `app/AudioFlexApp` → `Application`; `app/WaveformView` → `Region`; `app/MixPanel` → `VBox` | Las subclases reutilizan validaciones y lógica común, y solo implementan lo propio. |
| **Clases abstractas** | `io/AudioReader`, `io/AudioWriter`, `effects/AbstractEffect`, `edit/AbstractEditCommand` | Tienen métodos `abstract` que obligan a las subclases a implementarlos, y métodos `final` que estas no pueden cambiar. |
| **Interfaces** | `effects/AudioEffect`, `edit/EditCommand`, `playback/PlaybackListener`, `playback/Playable`; también se implementan interfaces de Java: `Cloneable`, `AutoCloseable` (`AudioPlayer`), `Iterable` (`EffectChain`, `Playlist`) | Una clase puede implementar varias interfaces: `EffectChain implements AudioEffect, Iterable<AudioEffect>`. |
| **Métodos `default` en interfaces** | `effects/AudioEffect.applyToRange`, `playback/PlaybackListener` | `applyToRange` funciona para cualquier efecto sin que cada uno lo implemente. |
| **Sobrescritura (`@Override`)** | Todos los efectos (`process`, `toString`), lectores y escritores (`readFile`, `writeFile`), `AudioFlexApp.start/stop`, `WaveformView.layoutChildren` | Se usa siempre la anotación `@Override`. |
| **Polimorfismo** | `EffectChain.apply` recorre `List<AudioEffect>`; `CommandHistory` maneja `EditCommand`; `AudioIOFactory` devuelve `AudioReader`/`AudioWriter`; `AudioFlexApp.runCommand(EditCommand)` | Una misma llamada (`effect.apply(buffer)`) ejecuta código distinto según el objeto real. Lo demuestran `EffectsTest.ningunEfectoModificaLaEntrada` y `AudioIOFactoryTest.eligeLaClaseSegunLaExtension`. |
| **Composición y agregación** | `AudioBuffer` tiene un `AudioInfo`; `Track` tiene un `AudioBuffer`; `Mixer` tiene muchas `Track`; `EffectChain` tiene muchos `AudioEffect`; `CompressionPreset` tiene un `CompressionSettings`; `AudioFlexApp` se arma con `WaveformView`, `MixPanel`… | Se prefiere componer a heredar cuando la relación es "tiene un". Por ejemplo, `NormalizeEffect` reutiliza `GainEffect` en vez de heredar de él. |

## Tipos especiales

| Concepto | Dónde se aplica | Qué observar |
|---|---|---|
| **Enums con atributos y métodos** | `playback/PlaybackState`, `mix/ClippingStrategy`, `compression/CompressionPreset`, `app/EffectOption`, `playback/Playlist.RepeatMode` | `EffectOption` guarda en cada constante una **lambda** que fabrica el efecto. `CompressionPreset` contiene un objeto `CompressionSettings`. |
| **Clases internas** | `compression/CompressionSettings.Builder` (clase anidada `static`), `Playlist.RepeatMode` (enum anidado), clases anónimas (`PlaybackListener` y `Task` en `AudioFlexApp`) | El `Builder` puede usar el constructor `private` de la clase externa. |
| **Genéricos** | `playback/Playlist<T extends Playable>` (genérico **acotado**), `List<AudioEffect>`, `Deque<EditCommand>`, `Map<String, Supplier<AudioReader>>`, `Optional<T>` | `PlaylistTest.navegaHaciaAdelanteYAtras` muestra que `next()` devuelve el tipo exacto sin cast ([D20](DECISIONES.md)). |
| **Lambdas, referencias a método e interfaces funcionales** | `AudioIOFactory` (`WavReader::new` como `Supplier`), `EffectOption` (`DoubleFunction<AudioEffect>`), `MixPanel` (`Supplier`/`Consumer` como callbacks), manejadores de eventos en JavaFX | Permiten pasar comportamiento como parámetro y reducen el acoplamiento: `MixPanel` no conoce a `AudioFlexApp`. |

## Colecciones

| Colección | Dónde | Por qué esa |
|---|---|---|
| `ArrayList` / `List` | `EffectChain`, `Mixer`, `Playlist` | Orden de inserción y acceso por índice. |
| `ArrayDeque` como **pila** (`Deque`) | `edit/CommandHistory` (deshacer/rehacer) | `push`/`pop` en O(1); el último en entrar es el primero en salir. |
| `TreeMap` | `io/AudioIOFactory` (registro de formatos) | Búsqueda por extensión, con las claves ordenadas para los mensajes de error. |
| `Set.of` (inmutable) | `Mp3Writer.VALID_BITRATES`, `VALID_SAMPLE_RATES` | Búsqueda rápida con `contains`. |
| `CopyOnWriteArrayList` | `playback/AudioPlayer` (listeners) | Es segura cuando un hilo la recorre mientras otro la modifica. |
| Vistas no modificables (`Collections.unmodifiableList`) | `EffectChain.getEffects`, `Mixer.getTracks`, `Playlist.getItems` | Se protege la lista interna (encapsulamiento). |
| `Collections.shuffle` | `Playlist.shuffle` | Algoritmos de la librería estándar. |

## Excepciones

| Concepto | Dónde se aplica | Qué observar |
|---|---|---|
| **Jerarquía propia** | `exceptions/AudioFlexException` (base, *checked*) y sus subclases `UnsupportedFormatException`, `AudioProcessingException`, `PlaybackException` | Se pueden atrapar todas con un solo `catch (AudioFlexException e)` ([D4](DECISIONES.md)). |
| **Lanzar (`throw`) y declarar (`throws`)** | `AudioReader.read` (`throws IOException, UnsupportedFormatException`), `CommandHistory.execute`, `Mixer.mix`, `AudioPlayer.play` | Errores esperables → excepción checked; errores de programación → `IllegalArgumentException` / `IndexOutOfBoundsException`. |
| **Traducir excepciones conservando la causa** | `WavReader`, `Mp3Reader` (`UnsupportedAudioFileException` → `UnsupportedFormatException(msg, cause)`), `AudioPlayer.openLine` (`LineUnavailableException` → `PlaybackException`) | Constructor `(String, Throwable)`. |
| **try-with-resources** | `WavWriter`, `Mp3Reader`, `DemoConsola` (con `AudioPlayer`, que es `AutoCloseable`) | Cierre automático de recursos. |
| **finally** | `WavReader.readFile`, `Mp3Writer.writeFile`, `AudioPlayer.runPlayback` | Libera el stream, el codificador o la línea de audio aunque haya error. |
| **multi-catch** | `AudioPlayer.openLine`, `DemoConsola.main` | `catch (A \| B e)`. |
| **Pruebas de excepciones** | `assertThrows` en casi todas las clases de prueba | Ejemplo: `CommandHistoryTest.comandoQueFallaNoCambiaNadaNiSeGuarda`. |

## Hilos y concurrencia

| Concepto | Dónde se aplica | Qué observar |
|---|---|---|
| **Crear y arrancar un hilo** | `playback/AudioPlayer.play()` (`new Thread(...)`, `setDaemon`, `start`), `AudioFlexApp.startInBackground` | El hilo de reproducción escribe audio sin bloquear la interfaz. |
| **`synchronized`, `wait()`, `notifyAll()`** | `AudioPlayer` (pausa sin consumir CPU) | El hilo se duerme en pausa y `play()`/`stop()` lo despiertan. |
| **`volatile`** | `AudioPlayer.state`, `positionFrame`, `volume`, `activeLine` | Hace que un cambio hecho por un hilo sea visible de inmediato para el otro. |
| **`join()`** | `AudioPlayer.stop()` | Espera a que el hilo termine, **fuera** del bloque `synchronized` para evitar un bloqueo mutuo (deadlock). |
| **Hilos en JavaFX** | `AudioFlexApp`: `Task` para abrir/exportar, `Platform.runLater` para los avisos del reproductor | Solo el hilo de JavaFX puede modificar la interfaz. |

## Patrones de diseño

| Patrón | Clases | Prueba que lo demuestra |
|---|---|---|
| **Template Method** | `AudioReader`, `AudioWriter`, `AbstractEffect`, `AbstractEditCommand` | `WavReaderWriterTest.extensionIncorrectaLanzaUnsupportedFormat` (validación común en la base) |
| **Factory / método fábrica** | `AudioIOFactory`, `EffectOption`, `AudioInfo.cdQuality()`, `GainEffect.fromDecibels()`, `WaveformData.of()` | `AudioIOFactoryTest.eligeLaClaseSegunLaExtension` |
| **Composite** | `EffectChain` + `AudioEffect` | `EffectChainTest.unaCadenaPuedeContenerOtraCadena` |
| **Command** | `EditCommand`, `AbstractEditCommand`, 7 comandos, `CommandHistory` | `CommandHistoryTest` (todo el archivo) |
| **Builder** | `CompressionSettings.Builder` | `CompressionTest.builderEncadenaYValida` |
| **Observer** | `AudioPlayer` + `PlaybackListener` | Prueba manual en la app: el cursor rojo avanza al reproducir |
| **Strategy** (con enum) | `Mixer` + `ClippingStrategy` | `MixerTest.estrategiasDeSaturacion` |

## Pruebas unitarias (JUnit 5)

| Característica | Dónde |
|---|---|
| `@Test`, `assertEquals`, `assertThrows`, `assertInstanceOf`, `assertArrayEquals` con tolerancia | Todas las clases de prueba |
| Pruebas parametrizadas (`@ParameterizedTest`, `@ValueSource`) | `SampleConverterTest`, `WavReaderWriterTest` (8, 16, 24 y 32 bits) |
| Carpeta temporal (`@TempDir`) | `WavReaderWriterTest`, `Mp3ReaderWriterTest`, `CompressionTest`, `AudioIOFactoryTest` |
| Preparación común (`@BeforeEach`) | `CommandHistoryTest`, `PlaylistTest` |

En total hay **127 pruebas**. Se corren con `./mvnw test`.
