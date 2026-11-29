/*
 * =============================================================================
 *  AbstractEditCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Base de todos los comandos de edición. Implementa deshacer de forma
 *    genérica: antes de ejecutar, guarda la versión anterior del audio; al
 *    deshacer, la restaura. Cada comando concreto solo dice cómo calcular el
 *    audio nuevo.
 *
 *  Relación con otras clases:
 *    Implementa EditCommand y modifica un AudioDocument. Heredan de ella
 *    TrimCommand, DeleteCommand, CutCommand, PasteCommand, ApplyEffectCommand,
 *    AppendCommand y ReplaceAudioCommand.
 *
 *  Conceptos de POO aplicados:
 *    - Clase abstracta + patrón Template Method: execute()/undo() son final y
 *      llaman al método abstracto compute().
 *    - Atributos protected/private y constructor protected.
 *    - Estado interno validado (IllegalStateException si se deshace antes de
 *      ejecutar).
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Objects;

/**
 * Comando de edición que se deshace guardando una "foto" del audio anterior.
 *
 * <p><b>¿Por qué guardar el audio completo?</b> Es la forma más sencilla y segura de
 * deshacer cualquier operación (incluidos efectos que no tienen inversa, como recortar
 * o normalizar). Como {@link AudioBuffer} nunca se modifica en las operaciones (siempre
 * se crea uno nuevo), guardar la referencia al anterior no cuesta copiar nada.</p>
 *
 * <p><b>Rehacer es exacto:</b> el resultado calculado la primera vez se guarda. Al rehacer
 * se reutiliza en lugar de volver a calcularlo, así "Pegar" vuelve a pegar lo mismo
 * aunque el portapapeles haya cambiado mientras tanto, y "Cortar" no lo sobrescribe.</p>
 */
public abstract class AbstractEditCommand implements EditCommand {

    private final AudioDocument document;
    private final String description;
    private AudioBuffer previous; // versión antes de ejecutar; null si no está aplicado
    private AudioBuffer base;     // audio sobre el que se calculó 'result'
    private AudioBuffer result;   // resultado calculado (se reutiliza al rehacer)

    /**
     * @param document    documento sobre el que actúa el comando
     * @param description descripción para el menú
     */
    protected AbstractEditCommand(AudioDocument document, String description) {
        this.document = Objects.requireNonNull(document, "El documento no puede ser null");
        this.description = Objects.requireNonNull(description);
    }

    @Override
    public final void execute() throws AudioProcessingException {
        AudioBuffer before = document.getBuffer();
        // Solo se calcula si es la primera vez o si el audio cambió desde entonces.
        // Al rehacer, 'before' es el mismo objeto que 'base' y se reutiliza el resultado.
        if (result == null || before != base) {
            result = compute(before); // si falla, el documento no cambia
            base = before;
        }
        previous = before;
        document.setBuffer(result);
    }

    @Override
    public final void undo() {
        if (previous == null) {
            throw new IllegalStateException("No se puede deshacer \"" + description + "\": no se ha ejecutado");
        }
        document.setBuffer(previous);
        previous = null;
    }

    @Override
    public String getDescription() {
        return description;
    }

    /** @return el documento sobre el que actúa */
    protected AudioDocument getDocument() {
        return document;
    }

    /**
     * Calcula el audio nuevo a partir del actual. No debe modificar {@code current}.
     *
     * @param current audio actual del documento
     * @return audio resultante
     * @throws AudioProcessingException si la operación no se puede realizar
     */
    protected abstract AudioBuffer compute(AudioBuffer current) throws AudioProcessingException;

    /**
     * Ayuda para las subclases: valida que un rango esté dentro del audio actual.
     *
     * @param current    audio actual
     * @param startFrame inicio
     * @param endFrame   fin (excluido)
     * @throws AudioProcessingException si el rango no es válido
     */
    protected static void checkRange(AudioBuffer current, int startFrame, int endFrame)
            throws AudioProcessingException {
        if (startFrame < 0 || endFrame > current.getFrameCount() || startFrame >= endFrame) {
            throw new AudioProcessingException("La selección [" + startFrame + ", " + endFrame
                    + ") no es válida para un audio de " + current.getFrameCount() + " frames");
        }
    }

    @Override
    public String toString() {
        return description;
    }
}
