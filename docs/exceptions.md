# Paquete `exceptions`

Define la jerarquía de excepciones propias de AudioFlex. Todas heredan de `AudioFlexException`, que a su vez hereda de `Exception` (son **checked**, ver [D4](DECISIONES.md)). Representan errores *esperables* al trabajar con un `AudioBuffer`: un archivo con formato no soportado, una operación de edición/mezcla que no tiene sentido con esos datos, o una salida de audio no disponible.
Los errores de programación (índice fuera de rango, parámetro inválido) **no** usan estas clases: usan `IllegalArgumentException` / `IndexOutOfBoundsException` de Java.

**Revisa:** los tres (Eric, Diego, Alejandro)

## Diagrama de clases

```mermaid
classDiagram
    class Exception {
        <<java.lang>>
    }
    class AudioFlexException {
        -serialVersionUID long$
        +AudioFlexException(String message)
        +AudioFlexException(String message, Throwable cause)
    }
    class UnsupportedFormatException {
        +UnsupportedFormatException(String message)
        +UnsupportedFormatException(String message, Throwable cause)
    }
    class AudioProcessingException {
        +AudioProcessingException(String message)
        +AudioProcessingException(String message, Throwable cause)
    }
    class PlaybackException {
        +PlaybackException(String message)
        +PlaybackException(String message, Throwable cause)
    }
    Exception <|-- AudioFlexException
    AudioFlexException <|-- UnsupportedFormatException
    AudioFlexException <|-- AudioProcessingException
    AudioFlexException <|-- PlaybackException
    AudioIOFactory ..> UnsupportedFormatException : lanza
    AudioReader ..> UnsupportedFormatException : lanza
    AudioWriter ..> UnsupportedFormatException : lanza
    AudioEditor ..> AudioProcessingException : lanza
    Mixer ..> AudioProcessingException : lanza
    AudioPlayer ..> PlaybackException : lanza
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioFlexException.java` | Excepción base: permite atrapar cualquier error de la librería con un solo `catch`. |
| `UnsupportedFormatException.java` | El archivo o formato no se puede leer/escribir (extensión, codificación, sample rate…). |
| `AudioProcessingException.java` | Una operación de edición o mezcla no se puede completar con los datos recibidos. |
| `PlaybackException.java` | No se puede reproducir: no hay audio cargado o la salida de sonido no está disponible. |

## ¿Checked o no-checked? (resumen)

| Situación | Excepción | ¿Por qué? |
|---|---|---|
| El archivo no existe / no hay permisos | `IOException` (de Java) | Ya existe en Java para problemas de disco; no se envuelve ([D5](DECISIONES.md)). |
| El archivo es `.ogg`, o un `.wav` falso | `UnsupportedFormatException` | Esperable: el usuario puede elegir cualquier archivo. |
| Pegar con el portapapeles vacío, mezclar sin pistas | `AudioProcessingException` | Esperable: depende de lo que haga el usuario. |
| `play()` sin audio, tarjeta de sonido ocupada | `PlaybackException` | Esperable: depende del sistema. |
| Volumen 1.5, frecuencia negativa, índice inválido | `IllegalArgumentException`, `IndexOutOfBoundsException` | Error de programación: se corrige el código, no se "atiende". |
| Efecto mal configurado | `IllegalArgumentException` en el constructor | Los efectos no lanzan checked ([D13](DECISIONES.md)). |

---

## `AudioFlexException.java`

**Para qué sirve**

Es la superclase de todas las excepciones del proyecto. Quien use la librería puede escribir `catch (AudioFlexException e)` y atrapar cualquiera de las tres subclases. Así lo hacen `AudioFlexApp` (por ejemplo en `runCommand`) y `DemoConsola` (`catch (IOException | AudioFlexException e)`).

**Cómo funciona por dentro**

- `extends Exception` → es **checked**: el compilador obliga a atraparla o a declararla con `throws` ([D4](DECISIONES.md)).
- Dos constructores (sobrecarga):
  - `AudioFlexException(String message)` — solo el mensaje, en español y entendible para el usuario (la app lo muestra tal cual en un diálogo).
  - `AudioFlexException(String message, Throwable cause)` — además guarda la excepción original. Sirve para **traducir** excepciones de otras librerías sin perder la información para depurar (`e.getCause()`).
- Ambos solo llaman a `super(...)`; no agregan atributos.
- `serialVersionUID = 1L`: `Exception` implementa `Serializable`, y declarar esta constante evita la advertencia del compilador.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioFlexException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.playback.AudioPlayer;

import java.io.IOException;
import java.nio.file.Path;

try {
    AudioBuffer audio = AudioIOFactory.read(Path.of("samples/tono_440hz.wav"));
    AudioPlayer player = new AudioPlayer();
    player.load(audio);
    player.play();
} catch (IOException e) {
    System.out.println("Problema con el archivo: " + e.getMessage());
} catch (AudioFlexException e) {   // atrapa UnsupportedFormatException y PlaybackException
    System.out.println("No se pudo: " + e.getMessage());
}
```

**Cómo se prueba**

No tiene una clase de prueba propia (no tiene lógica, solo constructores). Se prueba **indirectamente** cada vez que una prueba espera una de sus subclases (ver abajo). Prueba manual: en la app, intentar abrir un archivo que no sea audio: el diálogo de error debe mostrar el mensaje en español, lo que confirma que `AudioFlexApp` atrapa la clase base.

---

## `UnsupportedFormatException.java`

**Para qué sirve**

Indica que un archivo no se puede leer o escribir porque su **formato** no está soportado: extensión desconocida (`.ogg`), contenido que no corresponde a la extensión (un `.wav` que en realidad es texto), codificación que Java no sabe convertir, o un formato que MP3 no admite (más de 2 canales, sample rate raro).

**Cómo funciona por dentro**

- Hereda de `AudioFlexException` y solo define los dos constructores con `super(...)`.
- Quién la lanza (paquete `io`):
  - `AudioIOFactory.getReader/getWriter` — no hay lector/escritor para esa extensión.
  - `AudioReader.read` / `AudioWriter.write` — la extensión no corresponde a ese lector/escritor.
  - `WavReader` y `Mp3Reader` — **traducen** `UnsupportedAudioFileException` de Java Sound / mp3spi a esta excepción, pasando la original como `cause`.
  - `Mp3Writer` — más de 2 canales o sample rate fuera de `VALID_SAMPLE_RATES`.
- `AudioCompressor.compress` la propaga con `throws`.

**Ejemplo de uso**

```java
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.io.AudioReader;

import java.nio.file.Path;

try {
    AudioReader reader = AudioIOFactory.getReader(Path.of("cancion.ogg"));
} catch (UnsupportedFormatException e) {
    // "No se pueden leer archivos ".ogg". Formatos soportados: [mp3, wav, wave]"
    System.out.println(e.getMessage());
}
```

**Cómo se prueba**

- `AudioIOFactoryTest.formatoDesconocidoLanzaExcepcion` — `.ogg` para leer y un archivo sin extensión para escribir.
- `WavReaderWriterTest.archivoQueNoEsWavLanzaUnsupportedFormat` — un `.wav` con texto adentro.
- `WavReaderWriterTest.extensionIncorrectaLanzaUnsupportedFormat` — `WavReader`/`WavWriter` con un `.txt`.
- `Mp3ReaderWriterTest.archivoQueNoEsMp3` — un `.mp3` falso.
- `Mp3ReaderWriterTest.validaciones` — sample rate de 37,000 Hz y audio de 6 canales al guardar MP3.

---

## `AudioProcessingException.java`

**Para qué sirve**

Indica que una operación sobre el audio no se pudo hacer con los datos recibidos: concatenar audios con distinto formato, pegar con el portapapeles vacío, seleccionar un rango inválido, mezclar sin pistas o con sample rates distintos.

**Cómo funciona por dentro**

- Hereda de `AudioFlexException`; dos constructores con `super(...)`.
- Quién la lanza en el código actual:
  - `edit`: `AudioEditor.concatenate` / `insert` (formatos distintos, nada que concatenar), `AbstractEditCommand` (selección fuera de rango o vacía), `Clipboard.getContent` (portapapeles vacío), `PasteCommand` (posición inválida).
  - `mix`: `Mixer.mix` (sin pistas, o pistas con distinto sample rate).
- Los efectos **no** la lanzan: rechazan parámetros inválidos en su constructor con `IllegalArgumentException` ([D13](DECISIONES.md)).
- Como `CommandHistory.execute` declara `throws AudioProcessingException`, la app atrapa el error y el historial no guarda el comando fallido (el documento no cambia).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.edit.AudioEditor;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

AudioBuffer mono = new AudioBuffer(new AudioInfo(44_100, 1, 16), 100);
AudioBuffer estereo = new AudioBuffer(AudioInfo.cdQuality(), 100);
try {
    AudioBuffer unido = AudioEditor.concatenate(mono, estereo);
} catch (AudioProcessingException e) {
    System.out.println(e.getMessage()); // "No se pueden unir audios con formatos distintos (...)"
}
```

**Cómo se prueba**

- `AudioEditorTest.formatosIncompatiblesLanzanExcepcion` — concatenar/insertar mono con estéreo y `concatenate()` sin argumentos.
- `CommandHistoryTest.comandoQueFallaNoCambiaNadaNiSeGuarda` — pegar con portapapeles vacío y recortes inválidos; verifica además que el documento no cambió y no se guardó en el historial.
- `CommandHistoryTest.portapapeles` — `Clipboard.getContent()` vacío.
- `MixerTest.erroresEsperables` — mezclar sin pistas y con sample rates distintos.

---

## `PlaybackException.java`

**Para qué sirve**

Indica que no se puede reproducir: no se ha cargado ningún audio, la lista de reproducción está vacía, o el sistema operativo no dio acceso a la salida de sonido.

**Cómo funciona por dentro**

- Hereda de `AudioFlexException`; dos constructores con `super(...)`.
- Quién la lanza:
  - `AudioPlayer.play()` — si no se llamó antes a `load(...)`.
  - `AudioPlayer` al abrir la `SourceDataLine`: traduce `LineUnavailableException` de Java Sound a `PlaybackException` conservando la causa.
  - `Playlist.playCurrent(...)` — si la lista está vacía (usa `Optional.orElseThrow`).

**Ejemplo de uso**

```java
import mx.iteso.audioflex.exceptions.PlaybackException;
import mx.iteso.audioflex.playback.AudioPlayer;

AudioPlayer player = new AudioPlayer();
try {
    player.play(); // no se cargó audio
} catch (PlaybackException e) {
    System.out.println(e.getMessage()); // "No hay audio cargado. Usa load() antes de play()."
}
```

**Cómo se prueba**

- `AudioPlayerTest.playSinAudioLanzaPlaybackException` — `play()` sin `load()`.
- `PlaylistTest.listaVacia` — `playCurrent` sobre una lista vacía.
- Prueba manual: con otra aplicación usando la tarjeta de sonido en modo exclusivo (en Windows), darle *Play* en la app: debe aparecer un mensaje de error en lugar de que el programa truene.

---

## Conceptos de POO en este paquete

- **Herencia:** `Exception` → `AudioFlexException` → tres subclases; **jerarquía de excepciones propia**.
- **Polimorfismo:** una `UnsupportedFormatException` también *es* una `AudioFlexException` y una `Exception`; un solo `catch (AudioFlexException e)` atrapa las tres.
- **Sobrecarga de constructores:** con y sin `cause` en las cuatro clases.
- **Reutilización con `super(...)`:** ninguna subclase repite lógica; todo lo guarda `Throwable`.
- **Excepciones checked vs. unchecked:** el compilador obliga a atender las propias ([D4](DECISIONES.md)); los errores de programación usan las estándar no-checked.
- **Encadenamiento de excepciones (`cause`):** traducir excepciones de librerías externas (`UnsupportedAudioFileException`, `LineUnavailableException`) a las propias sin perder el detalle.
- **Miembros `static final`:** `serialVersionUID`.
