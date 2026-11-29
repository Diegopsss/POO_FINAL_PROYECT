# Decisiones técnicas

Registro de las decisiones importantes del proyecto y **por qué** se tomaron. Si alguien cambia algo de esto, que agregue una entrada nueva en lugar de borrar la anterior.

---

## D1. Maven Wrapper en lugar de pedir Maven instalado
**Contexto:** no todos en el equipo tienen Maven instalado (en la máquina de Diego no estaba en el PATH).
**Decisión:** se incluye el *Maven Wrapper* (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/`), fijado a Maven 3.9.16.
**Motivo:** con solo tener el JDK, `./mvnw clean package` descarga la versión exacta de Maven la primera vez. Todos compilamos con la misma versión.

## D2. Compilar para Java 17
**Decisión:** `maven.compiler.release = 17`, aunque se desarrolle con un JDK más nuevo.
**Motivo:** es el mínimo que pide el proyecto y garantiza que el código funcione en las máquinas de todos. El compilador además avisa si alguien usa una función de Java más nueva por accidente.

## D3. JUnit 5.14.5 (no JUnit 6)
**Decisión:** se usa la última versión 5.x de JUnit Jupiter.
**Motivo:** el proyecto pide JUnit 5 y es lo que se ve en el curso. JUnit 6 ya existe, pero no aporta nada que necesitemos aquí.

## D4. Excepciones propias *checked*
**Decisión:** `AudioFlexException` hereda de `Exception` (checked), no de `RuntimeException`.
**Motivo:** los errores que representa (archivo con formato raro, tarjeta de sonido ocupada) son situaciones esperables que quien usa la librería debe atender. El compilador obliga a atraparlas o declararlas.
Los errores de programación (índice fuera de rango, parámetro inválido) usan las excepciones estándar no-checked (`IllegalArgumentException`, `IndexOutOfBoundsException`), como hace la propia librería de Java.

## D5. Lectores y escritores lanzan `IOException` además de las propias
**Decisión:** `AudioReader.read()` declara `throws IOException, UnsupportedFormatException`.
**Motivo:** un problema de disco (archivo inexistente, sin permisos) es distinto de un problema de formato, y Java ya tiene `IOException` para lo primero. No tiene sentido envolverla.

## D6. `AudioBuffer` implementa `Cloneable` con copia profunda, y además tiene constructor copia
**Decisión:** se ofrecen las dos formas de copiar.
**Motivo:** el proyecto pide `clone`/constructor copia, y tener ambas permite explicar la diferencia entre **copia superficial** (lo que hace `super.clone()`) y **copia profunda** (copiar también los arreglos). En código nuevo preferimos el constructor copia, que es más simple. `AudioInfo` no necesita copiarse porque es inmutable.

## D7. Las operaciones no modifican el buffer que reciben
**Decisión:** efectos, edición, mezcla y compresión devuelven un `AudioBuffer` nuevo.
**Motivo:** evita efectos secundarios sorpresa y simplifica deshacer/rehacer (el original sigue intacto). El costo de memoria es aceptable para audios de unos minutos.

## D8. El reproductor siempre usa 16 bits y aplica el volumen "por software"
**Decisión:** `AudioPlayer` convierte a 16 bits al reproducir y multiplica las muestras por el volumen, en lugar de usar el control de ganancia (`FloatControl`) de la tarjeta.
**Motivo:** 16 bits lo soportan todas las tarjetas de sonido, y no todas exponen `FloatControl.Type.MASTER_GAIN`. Así funciona igual en Windows, macOS y Linux.

## D9. Buffer pequeño en la línea de reproducción y corrección de posición
**Decisión:** la `SourceDataLine` se abre con un buffer de ~190 ms y `getPositionSeconds()` resta lo que todavía está en ese buffer.
**Motivo:** en una prueba real, con el buffer por defecto (~0.5 s) la posición reportada iba casi medio segundo adelantada respecto a lo que se escuchaba. Para la interfaz (cursor sobre la onda) importa que coincidan.

## D10. `SignalGenerator` en `core` y audios de prueba sintéticos
**Decisión:** los archivos de `samples/` se generan con `SampleGenerator` a partir de `SignalGenerator`.
**Motivo:** evita problemas de derechos de autor, cualquiera puede regenerarlos, y las pruebas unitarias pueden crear audio sin depender de archivos externos.

## D11. MP3: mp3spi (+JLayer) para leer y jump3r para escribir
**Decisión:** `com.googlecode.soundlibs:mp3spi:1.9.5.4` (trae `jlayer:1.0.1.4` y `tritonus-share`) para decodificar y `de.sciss:jump3r:1.0.5` para codificar. Ambas verificadas en Maven Central y probadas de ida y vuelta.
**Motivo:** las dos son Java puro (no requieren instalar LAME ni ffmpeg). Se excluye el `junit:3.8.2` que mp3spi declara como dependencia por error.

## D12. `Mp3Reader` usa las clases de mp3spi directamente
**Decisión:** se usa `new MpegAudioFileReader()` y `new MpegFormatConversionProvider()` en vez de `AudioSystem.getAudioInputStream(...)`.
**Motivo:** deja explícito qué librería decodifica y no depende del orden en que Java registra los proveedores. Se comprobó que tener mp3spi en el classpath no afecta la lectura de WAV (las pruebas de WAV siguen pasando, incluido el caso de un `.wav` falso).

## D13. Los efectos no lanzan excepciones checked
**Decisión:** `AudioEffect.apply()` no declara `throws`. Los parámetros inválidos se rechazan en el constructor de cada efecto con `IllegalArgumentException`.
**Motivo:** un efecto bien construido siempre puede procesar cualquier buffer, así que no hay un error "esperable" que atender. Esto mantiene simple el código de `EffectChain` y de quien encadena efectos. `AudioProcessingException` se reserva para edición y mezcla, donde sí hay errores esperables (formatos incompatibles, portapapeles vacío…). La compresión reporta sus errores con `IOException` y `UnsupportedFormatException`, porque todos vienen de leer o escribir archivos.

## D14. `AudioBuffer.replaceRange` como operación base de edición
**Decisión:** la operación "sustituir el rango [a, b) por otro audio" vive en `core` (`AudioBuffer.replaceRange`), y sobre ella se construyen insertar, borrar, concatenar y `AudioEffect.applyToRange`.
**Motivo:** así `effects` no depende de `edit` (Diego y Alejandro pueden trabajar sin pisarse) y no se repite la lógica de copiar arreglos en varios lugares.

## D15. El retardo del codificador MP3 no se recorta
**Decisión:** al leer un MP3 no se intenta eliminar el silencio que agrega el codificador (~50 ms).
**Motivo:** quitarlo con precisión requiere leer la etiqueta LAME/Xing del archivo, que mp3spi no expone. Las pruebas comparan la duración con una tolerancia de 0.1 s. Se documenta en el Javadoc de `Mp3Reader`.

## D16. Deshacer guardando el audio anterior (no operaciones inversas)
**Decisión:** `AbstractEditCommand` guarda la referencia al `AudioBuffer` anterior y deshacer simplemente lo restaura.
**Motivo:** muchas operaciones no tienen inversa (recortar, normalizar, filtros). Como los buffers nunca se modifican (D7), guardar la referencia no copia memoria extra. `CommandHistory` limita a 50 pasos para que la memoria no crezca sin fin.

## D17. `AudioDocument.setBuffer` con visibilidad de paquete
**Decisión:** solo las clases de `edit` pueden cambiar el audio de un documento.
**Motivo:** obliga a que todo cambio pase por un `EditCommand`, así nunca hay un cambio que no se pueda deshacer.

## D18. Filtros de primer orden y remuestreo lineal
**Decisión:** `LowPassFilter`/`HighPassFilter` son filtros RC de un polo y `Resampler` usa interpolación lineal.
**Motivo:** son los algoritmos más fáciles de explicar línea por línea en un curso de POO. Su limitación (atenuación suave, -6 dB/octava; algo de aliasing al remuestrear) está documentada en el Javadoc y las pruebas usan umbrales acordes.

## D19. La mezcla siempre sale en estéreo y por defecto se normaliza si satura
**Decisión:** `Mixer.mix()` produce estéreo y usa `ClippingStrategy.NORMALIZE` por defecto.
**Motivo:** el paneo solo tiene sentido en estéreo; y normalizar evita distorsión sin que el usuario tenga que entender qué es el clipping. Las otras estrategias (`NONE`, `HARD_CLIP`) se pueden elegir.

## D20. `Playlist<T extends Playable>` en lugar de `Playlist<AudioBuffer>`
**Decisión:** la lista es genérica con un límite (`extends Playable`), con dos implementaciones: `FilePlayable` (carga perezosa desde disco) y `BufferPlayable` (audio en memoria).
**Motivo:** muestra genéricos con límite (bounded generics) y evita cargar todos los archivos de la lista en memoria al mismo tiempo.

## D21. `CompressionSettings.Builder` valida contra los sample rates de MP3
**Decisión:** el Builder solo acepta sample rates que el formato MP3 soporta (8 a 48 kHz estándar).
**Motivo:** así un preset siempre se puede exportar tanto a WAV como a MP3 sin errores a la mitad del proceso.

## D22. JavaFX 21 (LTS) para la interfaz, con una clase `Launcher`
**Decisión:** la demo usa JavaFX `21.0.13` (no se necesitó Swing). Se corre con `./mvnw javafx:run`; para IntelliJ se agregó `app/Launcher`.
**Motivo:** JavaFX 21 es la versión LTS que funciona desde Java 17, y se probó que arranca con JDK 27. Cuando la clase con `main` hereda de `Application` y JavaFX está en el classpath, Java muestra "JavaFX runtime components are missing"; un `main` en una clase aparte evita ese chequeo. Se agregó `--enable-native-access=ALL-UNNAMED` para evitar la advertencia de acceso nativo de JDK 24 o superior.

## D23. Abrir y exportar en un hilo aparte (`Task`); efectos y edición en el hilo de la interfaz
**Decisión:** solo las operaciones de disco y de codificación MP3 corren en un `javafx.concurrent.Task`.
**Motivo:** decodificar o codificar un MP3 largo tarda segundos y congelaría la ventana. Los efectos y la edición, con audios de algunos minutos, tardan milisegundos; meterlos en hilos complicaría el código (y el deshacer) sin una ganancia visible.

## D24. Deshacer no quita la marca de "modificado"
**Decisión:** tras deshacer todos los cambios, el título conserva el `*` hasta que se exporta.
**Motivo:** saber si el audio volvió exactamente al estado guardado requiere comparar contra la versión guardada. Es una mejora posible, pero no aporta a los objetivos del curso.
