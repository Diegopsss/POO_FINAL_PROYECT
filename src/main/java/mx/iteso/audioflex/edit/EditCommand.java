/*
 * =============================================================================
 *  EditCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Define el contrato de una acción de edición que se puede deshacer:
 *    ejecutarla, deshacerla y describirla ("Recortar", "Pegar"...).
 *
 *  Relación con otras clases:
 *    La implementa AbstractEditCommand (y por medio de ella todos los
 *    comandos concretos). CommandHistory guarda objetos EditCommand en sus
 *    pilas de deshacer/rehacer.
 *
 *  Conceptos de POO aplicados:
 *    - Interfaz.
 *    - Patrón Command: cada acción del usuario se convierte en un OBJETO que
 *      sabe ejecutarse y deshacerse. Así se pueden guardar en una pila.
 *    - Polimorfismo: CommandHistory llama a execute()/undo() sin saber qué
 *      comando concreto es.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.exceptions.AudioProcessingException;

/**
 * Una operación de edición reversible (patrón Command).
 */
public interface EditCommand {

    /**
     * Aplica la operación al documento.
     *
     * @throws AudioProcessingException si la operación no se puede realizar
     *                                  (por ejemplo, pegar con el portapapeles vacío)
     */
    void execute() throws AudioProcessingException;

    /**
     * Revierte la operación, dejando el documento como estaba antes de {@link #execute()}.
     *
     * @throws IllegalStateException si el comando no se ha ejecutado
     */
    void undo();

    /**
     * @return descripción corta en español para el menú, por ejemplo "Recortar"
     */
    String getDescription();
}
