/*
 * =============================================================================
 *  AudioEditor.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Reúne las operaciones básicas de edición sobre un AudioBuffer: recortar
 *    (quedarse solo con un fragmento), borrar un fragmento, insertar audio en
 *    una posición y concatenar varios audios uno tras otro.
 *
 *  Relación con otras clases:
 *    Trabaja sobre AudioBuffer (usa slice y replaceRange de core). Los comandos
 *    del patrón Command (TrimCommand, CutCommand, PasteCommand...) llaman a
 *    estos métodos para hacer el trabajo real.
 *
 *  Conceptos de POO aplicados:
 *    - Clase utilitaria: final, constructor private, métodos static.
 *    - Varargs (AudioBuffer... parts) en concatenate.
 *    - Excepciones propias: AudioProcessingException cuando los formatos no
 *      son compatibles (es un error esperable, por ejemplo unir un audio
 *      mono con uno estéreo).
 *    - Reutilización: delega en métodos de AudioBuffer en vez de repetir código.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Objects;

/**
 * Operaciones de edición. Ninguna modifica los buffers recibidos; todas devuelven uno nuevo.
 *
 * <p>Las posiciones se dan en <b>frames</b>. Para convertir desde segundos usa
 * {@code buffer.getInfo().secondsToFrames(segundos)}.</p>
 */
public final class AudioEditor {

    private AudioEditor() {
    }

    /**
     * Recorta: se queda SOLO con el fragmento {@code [startFrame, endFrame)}.
     *
     * @param buffer     audio original
     * @param startFrame inicio del fragmento a conservar
     * @param endFrame   fin del fragmento (excluido)
     * @return audio nuevo con solo ese fragmento
     * @throws IndexOutOfBoundsException si el rango no es válido
     */
    public static AudioBuffer trim(AudioBuffer buffer, int startFrame, int endFrame) {
        return buffer.slice(startFrame, endFrame);
    }

    /**
     * Borra el fragmento {@code [startFrame, endFrame)} y une lo que queda antes y después.
     *
     * @param buffer     audio original
     * @param startFrame inicio del fragmento a borrar
     * @param endFrame   fin del fragmento (excluido)
     * @return audio nuevo sin ese fragmento
     * @throws IndexOutOfBoundsException si el rango no es válido
     */
    public static AudioBuffer delete(AudioBuffer buffer, int startFrame, int endFrame) {
        AudioBuffer nothing = new AudioBuffer(buffer.getInfo(), 0);
        return buffer.replaceRange(startFrame, endFrame, nothing);
    }

    /**
     * Inserta audio en una posición, recorriendo hacia la derecha lo que había.
     *
     * @param buffer   audio original
     * @param position frame donde se inserta (0 = al inicio, frameCount = al final)
     * @param clip     audio a insertar
     * @return audio nuevo con el fragmento insertado
     * @throws AudioProcessingException  si el clip tiene otros canales o sample rate
     * @throws IndexOutOfBoundsException si la posición no es válida
     */
    public static AudioBuffer insert(AudioBuffer buffer, int position, AudioBuffer clip)
            throws AudioProcessingException {
        checkCompatible(buffer, clip);
        return buffer.replaceRange(position, position, clip);
    }

    /**
     * Une varios audios uno tras otro. El resultado usa el formato del primero.
     *
     * @param parts audios a unir, en orden (al menos uno)
     * @return audio nuevo con todos los fragmentos seguidos
     * @throws AudioProcessingException si no se recibe ningún audio o los formatos no son compatibles
     */
    public static AudioBuffer concatenate(AudioBuffer... parts) throws AudioProcessingException {
        if (parts == null || parts.length == 0) {
            throw new AudioProcessingException("Se necesita al menos un audio para concatenar");
        }
        AudioBuffer result = Objects.requireNonNull(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            checkCompatible(result, parts[i]);
            // Insertar al final equivale a concatenar.
            result = result.replaceRange(result.getFrameCount(), result.getFrameCount(), parts[i]);
        }
        return parts.length == 1 ? new AudioBuffer(result) : result;
    }

    /**
     * Verifica que dos audios se puedan unir.
     *
     * @param a primer audio
     * @param b segundo audio
     * @throws AudioProcessingException si tienen distinto número de canales o sample rate
     */
    static void checkCompatible(AudioBuffer a, AudioBuffer b) throws AudioProcessingException {
        Objects.requireNonNull(b, "El audio no puede ser null");
        if (!a.isCompatibleWith(b)) {
            throw new AudioProcessingException("No se pueden unir audios con formatos distintos ("
                    + a.getInfo() + " y " + b.getInfo() + "). Convierte primero uno al formato del otro.");
        }
    }
}
