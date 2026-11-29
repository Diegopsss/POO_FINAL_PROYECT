# Paquete `edit`

Operaciones de edición de audio (recortar, borrar, cortar, copiar, pegar, concatenar, aplicar efectos) **con deshacer y rehacer**.
Las operaciones "puras" viven en `AudioEditor`; cada acción del usuario se convierte en un objeto comando (patrón **Command**) que `CommandHistory` ejecuta y guarda en dos pilas.
Todo trabaja en **frames** (un frame = una muestra por canal en un instante). Para pasar de segundos a frames: `buffer.getInfo().secondsToFrames(segundos)`.

**Revisa:** Alejandro

## Diagrama de clases

```mermaid
classDiagram
    class EditCommand {
        <<interface>>
        +execute()
        +undo()
        +getDescription() String
    }
    class AbstractEditCommand {
        <<abstract>>
        -AudioDocument document
        -AudioBuffer previous
        +execute()
        +undo()
        #compute(AudioBuffer current) AudioBuffer
    }
    class AudioDocument {
        -String name
        -AudioBuffer buffer
        -boolean modified
        +getBuffer() AudioBuffer
        ~setBuffer(AudioBuffer)
    }
    class CommandHistory {
        -Deque~EditCommand~ undoStack
        -Deque~EditCommand~ redoStack
        +execute(EditCommand)
        +undo() boolean
        +redo() boolean
    }
    class Clipboard
    class AudioEditor {
        <<utility>>
        +trim()$
        +delete()$
        +insert()$
        +concatenate()$
    }
    EditCommand <|.. AbstractEditCommand
    AbstractEditCommand <|-- TrimCommand
    AbstractEditCommand <|-- DeleteCommand
    AbstractEditCommand <|-- CutCommand
    AbstractEditCommand <|-- PasteCommand
    AbstractEditCommand <|-- ApplyEffectCommand
    AbstractEditCommand <|-- AppendCommand
    AbstractEditCommand <|-- ReplaceAudioCommand
    AbstractEditCommand --> AudioDocument : modifica
    CommandHistory o-- EditCommand : guarda
    CutCommand --> Clipboard
    PasteCommand --> Clipboard
    TrimCommand ..> AudioEditor : usa
    DeleteCommand ..> AudioEditor : usa
    CutCommand ..> AudioEditor : usa
    AppendCommand ..> AudioEditor : usa
```

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `AudioEditor.java` | Operaciones básicas (recortar, borrar, insertar, concatenar) como métodos `static`. |
| `AudioDocument.java` | El audio que se está editando (versión actual + nombre + "¿tiene cambios?"). |
| `Clipboard.java` | Portapapeles de audio para copiar/cortar/pegar. |
| `EditCommand.java` | Interfaz de una acción que se puede ejecutar y deshacer. |
| `AbstractEditCommand.java` | Base de todos los comandos: implementa deshacer guardando el audio anterior. |
| `CommandHistory.java` | Pilas de deshacer/rehacer. |
| `TrimCommand.java` | "Recortar": conserva solo la selección. |
| `DeleteCommand.java` | "Borrar": quita la selección. |
| `CutCommand.java` | "Cortar": copia la selección al portapapeles y la quita. |
| `PasteCommand.java` | "Pegar": inserta el portapapeles en un punto o reemplaza la selección. |
| `ApplyEffectCommand.java` | Aplica cualquier `AudioEffect` a todo el audio o a la selección. |
| `AppendCommand.java` | Agrega otro audio al final. |
| `ReplaceAudioCommand.java` | Sustituye todo el audio (lo usa la app para la mezcla). |

## El patrón Command en 1 minuto

En lugar de que el botón "Recortar" modifique el audio directamente, el botón **crea un objeto** `TrimCommand` y se lo pasa a `CommandHistory`. Ese objeto sabe hacer dos cosas: `execute()` y `undo()`. Como es un objeto, se puede **guardar en una pila** y deshacer después.

Los roles del patrón en este paquete:

| Rol | Clase |
|---|---|
| Comando (interfaz) | `EditCommand` |
| Comandos concretos | `TrimCommand`, `CutCommand`, `PasteCommand`, … |
| Receptor (lo que se modifica) | `AudioDocument` |
| Invocador (ejecuta y recuerda) | `CommandHistory` |
| Cliente (crea los comandos) | `AudioFlexApp`, `DemoConsola` |

### Ejemplo paso a paso de las pilas

Documento inicial: `[1, 2, 3, 4, 5]` (cada número es un frame).

| Paso | Acción | Audio del documento | Pila deshacer (tope a la izquierda) | Pila rehacer |
|---|---|---|---|---|
| 0 | — | `[1,2,3,4,5]` | vacía | vacía |
| 1 | `execute(Cortar 0..2)` | `[3,4,5]` (portapapeles = `[1,2]`) | `Cortar` | vacía |
| 2 | `execute(Pegar en 3)` | `[3,4,5,1,2]` | `Pegar, Cortar` | vacía |
| 3 | `undo()` | `[3,4,5]` | `Cortar` | `Pegar` |
| 4 | `undo()` | `[1,2,3,4,5]` | vacía | `Cortar, Pegar` |
| 5 | `redo()` | `[3,4,5]` | `Cortar` | `Pegar` |
| 6 | `execute(Borrar 0..1)` | `[4,5]` | `Borrar, Cortar` | **vacía** |

Fíjate en el paso 6: un cambio nuevo **vacía la pila de rehacer**, igual que en Word. Ya no tiene sentido "rehacer Pegar" porque el audio cambió por otro camino.

Cada comando guarda, al ejecutarse, la referencia al audio que había antes (`previous`). Deshacer = volver a poner ese audio. No se calcula ninguna operación inversa ([D16](DECISIONES.md)).

---

## `AudioEditor.java`

**Para qué sirve**
Reúne las operaciones de edición sobre un `AudioBuffer`: `trim`, `delete`, `insert` y `concatenate`. No sabe nada de deshacer; los comandos la usan para hacer el trabajo real.

**Cómo funciona por dentro**
- Es una clase utilitaria: `final`, constructor `private`, todo `static`.
- No repite lógica de arreglos: todo se apoya en dos métodos de `core` ([D14](DECISIONES.md)):
  - `trim` → `buffer.slice(start, end)`.
  - `delete` → `buffer.replaceRange(start, end, <audio vacío>)`.
  - `insert` → `buffer.replaceRange(pos, pos, clip)` (reemplazar un rango de tamaño 0 = insertar).
  - `concatenate(AudioBuffer... parts)` → inserta cada parte al final del resultado acumulado. Si solo recibe uno, devuelve una **copia** (para no regresar el mismo objeto).
- `checkCompatible(a, b)` (visibilidad de paquete) lanza `AudioProcessingException` si los audios tienen distinto número de canales o sample rate. La profundidad de bits sí puede ser distinta.
- Ningún método modifica sus parámetros ([D7](DECISIONES.md)).
- Errores de índice (`trim`/`delete` fuera de rango) lanzan `IndexOutOfBoundsException` (error de programación, [D4](DECISIONES.md)); formatos incompatibles lanzan `AudioProcessingException` (error esperable).

**Ejemplo de uso**
```java
AudioBuffer audio = AudioIOFactory.read(Path.of("samples/pulsos.wav"));
int unSegundo = audio.getInfo().secondsToFrames(1.0);

AudioBuffer primerSegundo = AudioEditor.trim(audio, 0, unSegundo);
AudioBuffer sinPrimerSegundo = AudioEditor.delete(audio, 0, unSegundo);
AudioBuffer dosVeces = AudioEditor.concatenate(audio, audio);      // varargs
AudioBuffer conPausa = AudioEditor.insert(audio, unSegundo, primerSegundo);
```

**Cómo se prueba**
`AudioEditorTest`: `recortarConservaSoloElFragmento`, `borrarQuitaElFragmento`, `insertarRecorreLoQueSigue`, `concatenarUneEnOrden` (incluye que con un solo audio devuelve otro objeto), `formatosIncompatiblesLanzanExcepcion` (mono + estéreo, y `concatenate()` sin argumentos), `distintaProfundidadDeBitsSiEsCompatible`.

---

## `AudioDocument.java`

**Para qué sirve**
Representa "el archivo abierto": su nombre, la **versión actual** del audio y si tiene cambios sin guardar (`isModified()`, que la app usa para poner `*` en el título).

**Cómo funciona por dentro**
- `getBuffer()` es público; `setBuffer()` tiene **visibilidad de paquete** (sin `public`). Desde fuera de `edit` no se puede cambiar el audio: hay que pasar por un comando, y así **todo cambio se puede deshacer** ([D17](DECISIONES.md)).
- `setBuffer()` marca `modified = true`; `markSaved()` lo regresa a `false` (la app lo llama al exportar). Como deshacer también pasa por `setBuffer()`, el documento sigue "modificado" aunque se deshagan todos los cambios ([D24](DECISIONES.md)).
- Es el **receptor** del patrón Command.

**Ejemplo de uso**
```java
AudioDocument doc = new AudioDocument("pulsos.wav", AudioIOFactory.read(Path.of("samples/pulsos.wav")));
System.out.println(doc.getBuffer().getDurationSeconds()); // 3.0
System.out.println(doc.isModified());                     // false
// doc.setBuffer(...) NO compila fuera del paquete edit: hay que usar un comando.
```

**Cómo se prueba**
Indirectamente en `CommandHistoryTest`: `recortarYDeshacer` (queda modificado tras un comando), `comandoQueFallaNoCambiaNadaNiSeGuarda` (sigue sin modificar si el comando falla), `portapapeles` (`markSaved()` limpia la marca).

---

## `Clipboard.java`

**Para qué sirve**
Guarda un fragmento copiado o cortado para pegarlo después, incluso en otro documento. La app tiene un solo `Clipboard`.

**Cómo funciona por dentro**
- `copy(source, start, end)` guarda `source.slice(...)` (ya es copia). `set(audio)` guarda una copia con el constructor copia.
- `getContent()` devuelve **otra copia** y lanza `AudioProcessingException` si está vacío. Así nadie puede modificar el contenido "por fuera" (encapsulamiento defensivo).
- `peek()` devuelve `Optional<AudioBuffer>` para quien prefiera no manejar excepciones.
- Copiar **no** es un comando: no cambia el documento, así que no hay nada que deshacer.

**Ejemplo de uso**
```java
Clipboard clipboard = new Clipboard();
clipboard.copy(audio, 0, 1000);
if (!clipboard.isEmpty()) {
    AudioBuffer fragmento = clipboard.getContent(); // throws AudioProcessingException
}
clipboard.peek().ifPresent(a -> System.out.println(a.getDurationSeconds()));
```

**Cómo se prueba**
`CommandHistoryTest.portapapeles` (vacío lanza excepción, `peek()` vacío, copiar, `clear()`), y `cortarYPegarEnOtraPosicion` (deshacer no vacía el portapapeles).

---

## `EditCommand.java`

**Para qué sirve**
La interfaz del patrón Command: `execute()`, `undo()` y `getDescription()` (texto para el menú, p. ej. "Deshacer Recortar").

**Cómo funciona por dentro**
- `execute()` declara `throws AudioProcessingException` porque una edición puede fallar por razones esperables (portapapeles vacío, selección inválida).
- `undo()` no declara excepciones checked: si el comando se ejecutó, deshacer siempre es posible. Si no se ejecutó, `IllegalStateException`.
- `CommandHistory` solo conoce esta interfaz → **polimorfismo**.

**Ejemplo de uso**
```java
EditCommand cmd = new TrimCommand(doc, 0, 1000); // se maneja por la interfaz
history.execute(cmd);
System.out.println(cmd.getDescription());        // "Recortar"
```

**Cómo se prueba**
A través de todos los comandos en `CommandHistoryTest`.

---

## `AbstractEditCommand.java`

**Para qué sirve**
Base de los 7 comandos. Implementa `execute()` y `undo()` una sola vez; cada subclase solo escribe `compute(current)`, que dice cómo calcular el audio nuevo.

**Cómo funciona por dentro**
Patrón **Template Method**: `execute()` y `undo()` son `final` (las subclases no pueden cambiarlos) y llaman al método abstracto `compute()`.

```java
public final void execute() throws AudioProcessingException {
    AudioBuffer before = document.getBuffer();
    AudioBuffer after = compute(before); // si falla, el documento no cambia
    previous = before;
    document.setBuffer(after);
}
```

- El orden importa: primero se calcula, **luego** se guarda `previous` y se cambia el documento. Si `compute()` lanza excepción, nada cambió.
- `undo()` restaura `previous` y lo pone en `null`. Si `previous` ya era `null` (nunca se ejecutó) lanza `IllegalStateException`.
- Guardar la referencia es barato porque los buffers no se modifican ([D7](DECISIONES.md), [D16](DECISIONES.md)).
- `checkRange(current, start, end)` es un `protected static` que las subclases usan para validar la selección (exige `start < end`).
- Rehacer = volver a llamar `execute()`. Pero `compute()` **no se recalcula**: el comando guardó el resultado la primera vez (`base` y `result`) y, como el audio actual es el mismo objeto que `base`, lo reutiliza. Así "Pegar" vuelve a pegar exactamente lo mismo aunque el portapapeles haya cambiado, y "Cortar" no sobrescribe el portapapeles (pruebas `rehacerPegarUsaLoQueSePegoOriginalmente` y `rehacerCortarNoSobrescribeElPortapapeles`).

**Ejemplo de uso**
Cómo se escribiría un comando nuevo (por ejemplo, "Silenciar todo"):
```java
public class SilenceCommand extends AbstractEditCommand {
    public SilenceCommand(AudioDocument document) {
        super(document, "Silenciar");
    }
    @Override
    protected AudioBuffer compute(AudioBuffer current) {
        return new AudioBuffer(current.getInfo(), current.getFrameCount()); // todo en 0
    }
}
```
(Puede vivir en cualquier paquete: `compute()` y el constructor son `protected`, accesibles desde cualquier subclase. La subclase nunca toca `setBuffer()`; eso lo hace `execute()` de la clase base.)

**Cómo se prueba**
`CommandHistoryTest.deshacerSinEjecutarLanzaExcepcion` y `comandoQueFallaNoCambiaNadaNiSeGuarda`; el resto de las pruebas de comandos verifican que deshacer deja el documento exactamente igual.

---

## `CommandHistory.java`

**Para qué sirve**
El **invocador**: ejecuta comandos y los recuerda en dos pilas para deshacer (Ctrl+Z) y rehacer.

**Cómo funciona por dentro**
- Dos `Deque<EditCommand>` (`ArrayDeque`) usadas como **pila** con `push`/`pop`/`peek`.
- `execute(c)`: ejecuta `c`; si no falló, lo mete a `undoStack` y vacía `redoStack`. Si `c.execute()` lanza excepción, el comando **no** se guarda.
- Límite de pasos (por defecto `DEFAULT_LIMIT = 50`): si se pasa, `removeLast()` quita el más antiguo, que está al fondo de la pila. Evita que la memoria crezca sin fin, porque cada paso guarda un audio completo.
- `undo()`: `pop` de deshacer → `undo()` → `push` a rehacer. Regresa `false` si no había nada.
- `redo()`: lo contrario, pero declara `throws AudioProcessingException` porque vuelve a llamar `execute()`. Usa `peek` primero y solo hace `pop` si `execute()` funcionó: un rehacer que falla no pierde el comando (prueba `unRedoQueFallaNoPierdeElComando`).
- `peekUndoDescription()` / `peekRedoDescription()` devuelven `Optional<String>` para el texto del menú.
- `clear()` se usa al abrir otro archivo.

**Ejemplo de uso**
```java
AudioDocument doc = new AudioDocument("pulsos", audio);
CommandHistory history = new CommandHistory();
Clipboard clipboard = new Clipboard();
int unSegundo = audio.getInfo().secondsToFrames(1.0);

history.execute(new CutCommand(doc, clipboard, 0, unSegundo));               // throws AudioProcessingException
history.execute(new PasteCommand(doc, clipboard, doc.getBuffer().getFrameCount()));
System.out.println(history.peekUndoDescription().orElse(""));                 // "Pegar"
history.undo();
history.undo();                    // el documento vuelve al audio original
history.redo();                    // vuelve a cortar
```

**Cómo se prueba**
`CommandHistoryTest`: `rehacerYNuevoCambioBorraElRedo`, `historialVacioYLimite` (undo/redo vacíos regresan `false`, límite de 2 olvida el primero, límite 0 lanza `IllegalArgumentException`), `comandoQueFallaNoCambiaNadaNiSeGuarda`, `efectoEnSeleccionYAgregarAlFinal` (cuenta de pasos y descripción).

---

## `TrimCommand.java`

**Para qué sirve**
"Recortar a la selección": se queda solo con `[start, end)` y descarta lo demás.

**Cómo funciona por dentro**
`compute()` valida con `checkRange` y llama a `AudioEditor.trim`. Descripción: `"Recortar"`.

**Ejemplo de uso**
```java
history.execute(new TrimCommand(doc, 0, doc.getBuffer().getInfo().secondsToFrames(0.5)));
```

**Cómo se prueba**
`CommandHistoryTest.recortarYDeshacer`; rangos inválidos (`3..3`, `0..99`) en `comandoQueFallaNoCambiaNadaNiSeGuarda`.

---

## `DeleteCommand.java`

**Para qué sirve**
"Borrar selección": quita `[start, end)` y une lo de antes con lo de después, **sin** tocar el portapapeles.

**Cómo funciona por dentro**
`checkRange` + `AudioEditor.delete`. Descripción: `"Borrar"`.

**Ejemplo de uso**
```java
history.execute(new DeleteCommand(doc, 0, 1000));
```

**Cómo se prueba**
`CommandHistoryTest.efectoEnSeleccionYAgregarAlFinal` (última parte) y `rehacerYNuevoCambioBorraElRedo`.

---

## `CutCommand.java`

**Para qué sirve**
"Cortar": copia la selección al portapapeles y la borra del audio.

**Cómo funciona por dentro**
`compute()`: `checkRange` → `clipboard.copy(current, start, end)` → `AudioEditor.delete(...)`. El `Clipboard` se recibe en el constructor (no lo crea: **composición/inyección**). Al deshacer, el audio regresa pero el portapapeles **conserva** lo cortado (como en un editor de texto).

**Ejemplo de uso**
```java
history.execute(new CutCommand(doc, clipboard, 0, 1000));
```

**Cómo se prueba**
`CommandHistoryTest.cortarYPegarEnOtraPosicion`.

---

## `PasteCommand.java`

**Para qué sirve**
"Pegar": inserta el contenido del portapapeles. Tiene dos constructores (**sobrecarga**):
- `PasteCommand(doc, clipboard, position)` → inserta en un punto.
- `PasteCommand(doc, clipboard, start, end)` → **reemplaza** la selección por lo pegado.

**Cómo funciona por dentro**
`compute()` lee `clipboard.getContent()` (lanza excepción si está vacío), valida la posición (aquí sí se permite `start == end`), verifica compatibilidad con `AudioEditor.checkCompatible` y usa `current.replaceRange(start, end, clip)`. El primer constructor simplemente llama al segundo con `start == end`.

**Ejemplo de uso**
```java
clipboard.copy(doc.getBuffer(), 0, 1000);
history.execute(new PasteCommand(doc, clipboard, 0));           // insertar al inicio
history.execute(new PasteCommand(doc, clipboard, 2000, 3000));  // reemplazar [2000, 3000)
```

**Cómo se prueba**
`CommandHistoryTest`: `cortarYPegarEnOtraPosicion`, `pegarReemplazandoSeleccion`, y portapapeles vacío en `comandoQueFallaNoCambiaNadaNiSeGuarda`.

---

## `ApplyEffectCommand.java`

**Para qué sirve**
Une los paquetes `effects` y `edit`: aplica **cualquier** `AudioEffect` (un filtro, un eco o una `EffectChain` completa) y permite deshacerlo.

**Cómo funciona por dentro**
- Dos constructores: todo el audio, o solo `[start, end)`. Para "todo el audio" se usa la constante interna `WHOLE = -1`.
- `compute()`: si es todo, `effect.apply(current)`; si es selección, `checkRange` + `effect.applyToRange(current, start, end)`.
- La descripción es el nombre del efecto (`effect.getName()`), así el menú dice "Deshacer Eco", por ejemplo.

**Ejemplo de uso**
```java
history.execute(new ApplyEffectCommand(doc, new NormalizeEffect()));
history.execute(new ApplyEffectCommand(doc, new GainEffect(0.5f), 0, 1000)); // solo la selección
```

**Cómo se prueba**
`CommandHistoryTest.efectoEnSeleccionYAgregarAlFinal` (ganancia 0 sobre `[1, 3)` deja `[1, 0, 0, 4, 5]`).

---

## `AppendCommand.java`

**Para qué sirve**
"Agregar al final": concatena otro audio al documento.

**Cómo funciona por dentro**
`compute()` = `AudioEditor.concatenate(current, other)`. Falla con `AudioProcessingException` si los formatos no son compatibles.

**Ejemplo de uso**
```java
AudioBuffer otro = AudioIOFactory.read(Path.of("samples/tono_440hz.wav"));
history.execute(new AppendCommand(doc, otro));
```

**Cómo se prueba**
`CommandHistoryTest.efectoEnSeleccionYAgregarAlFinal` y `historialVacioYLimite` (se usa para llenar el historial).

---

## `ReplaceAudioCommand.java`

**Para qué sirve**
Sustituye **todo** el audio por otro ya calculado. La app lo usa con el resultado del `Mixer` para que "Mezclar" también se pueda deshacer.

**Cómo funciona por dentro**
`compute()` ignora el audio actual y regresa `replacement`. La descripción se pasa en el constructor (p. ej. `"Mezclar"`). No declara `throws` en `compute()`: una subclase puede lanzar menos excepciones que el método que sobrescribe.

**Ejemplo de uso**
```java
AudioBuffer mezcla = mixer.mix();
history.execute(new ReplaceAudioCommand(doc, mezcla, "Mezclar"));
```

**Cómo se prueba**
`CommandHistoryTest.reemplazarTodoElAudio`.

---

## Conceptos de POO en este paquete

- **Patrón Command:** cada acción es un objeto (`EditCommand`) que se ejecuta, se deshace y se guarda en una pila.
- **Clase abstracta + Template Method:** `AbstractEditCommand` fija el algoritmo (`execute`/`undo` son `final`) y deja a las subclases solo `compute()`.
- **Herencia y polimorfismo:** 7 comandos concretos; `CommandHistory` y la app los tratan a todos como `EditCommand`.
- **Encapsulamiento con visibilidad de paquete:** `AudioDocument.setBuffer()` solo es accesible desde `edit` ([D17](DECISIONES.md)).
- **Copias defensivas:** `Clipboard` copia al guardar y al leer.
- **Colecciones:** `Deque`/`ArrayDeque` como pila.
- **Optional:** `peekUndoDescription()`, `Clipboard.peek()`.
- **Sobrecarga de constructores:** `PasteCommand`, `ApplyEffectCommand`.
- **Clase utilitaria y varargs:** `AudioEditor.concatenate(AudioBuffer... parts)`.
- **Excepciones checked vs. unchecked:** `AudioProcessingException` para errores esperables, `IllegalStateException`/`IndexOutOfBoundsException` para errores de programación ([D4](DECISIONES.md)).
