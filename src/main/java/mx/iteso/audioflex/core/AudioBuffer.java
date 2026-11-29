/*
 * =============================================================================
 *  AudioBuffer.java  -  paquete mx.iteso.audioflex.core
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Es el "contenedor" del sonido en memoria. Guarda las muestras de cada
 *    canal como números float entre -1.0 y 1.0, más el formato (AudioInfo).
 *    Es la pieza central del proyecto: TODAS las operaciones (efectos, edición,
 *    mezcla, compresión, reproducción) reciben y/o devuelven un AudioBuffer.
 *
 *  Relación con otras clases:
 *    - Lo crean los lectores del paquete io (WavReader, Mp3Reader) y
 *      SignalGenerator; lo consumen los escritores, efectos, editor, mezclador,
 *      reproductor y analizador.
 *    - Usa AudioInfo para saber el sample rate y número de canales.
 *
 *  Conceptos de POO aplicados:
 *    - Encapsulamiento: el arreglo de muestras es private; se accede con
 *      getSample/setSample, que validan los índices. Los métodos que devuelven
 *      arreglos entregan COPIAS para que nadie modifique el buffer "por fuera".
 *    - Sobrecarga de constructores: vacío por tamaño, a partir de un arreglo, y
 *      constructor copia.
 *    - Interfaz Cloneable + @Override de clone(): copia PROFUNDA (deep copy).
 *    - Sobrescritura de equals, hashCode y toString.
 *    - Excepciones: IndexOutOfBoundsException e IllegalArgumentException.
 *    - Arreglos bidimensionales (float[canal][frame]).
 * =============================================================================
 */
package mx.iteso.audioflex.core;

import java.util.Arrays;
import java.util.Objects;

/**
 * Audio en memoria: muestras PCM normalizadas a {@code float} en el rango [-1, 1],
 * organizadas por canal, junto con su {@link AudioInfo}.
 *
 * <p><b>¿Por qué float entre -1 y 1?</b> Porque así todas las operaciones son
 * independientes de cómo venía el archivo (8, 16 o 24 bits). Subir el volumen al
 * doble es simplemente multiplicar por 2, sin importar el formato original. La
 * conversión a bytes se hace solo al leer o guardar (ver {@link SampleConverter}).</p>
 *
 * <p><b>Saturación (clipping):</b> durante el procesamiento se permite que una muestra
 * salga temporalmente del rango [-1, 1] (por ejemplo, al mezclar). El valor se
 * recorta al guardar o reproducir.</p>
 *
 * <p><b>Convención del proyecto:</b> los efectos y operaciones NO modifican el buffer
 * que reciben; devuelven uno nuevo. Así el original sigue disponible (útil para
 * deshacer).</p>
 */
public class AudioBuffer implements Cloneable {

    private final AudioInfo info;

    /**
     * Muestras organizadas como {@code samples[canal][frame]}.
     * No es final para que {@link #clone()} pueda reemplazarlo por una copia propia.
     */
    private float[][] samples;

    /**
     * Crea un buffer en silencio (todas las muestras en 0).
     *
     * @param info       formato del audio; no puede ser null
     * @param frameCount número de frames (muestras por canal); no negativo
     * @throws IllegalArgumentException si frameCount es negativo
     * @throws NullPointerException     si info es null
     */
    public AudioBuffer(AudioInfo info, int frameCount) {
        this.info = Objects.requireNonNull(info, "El AudioInfo no puede ser null");
        if (frameCount < 0) {
            throw new IllegalArgumentException("El número de frames no puede ser negativo: " + frameCount);
        }
        this.samples = new float[info.getChannels()][frameCount];
    }

    /**
     * Crea un buffer a partir de muestras ya existentes. El arreglo se COPIA, así que
     * modificar después el arreglo original no afecta al buffer.
     *
     * @param info    formato del audio; su número de canales debe coincidir con el arreglo
     * @param samples muestras como {@code samples[canal][frame]}; todos los canales
     *                deben tener la misma longitud
     * @throws IllegalArgumentException si el número de canales o las longitudes no coinciden
     * @throws NullPointerException     si algún argumento es null
     */
    public AudioBuffer(AudioInfo info, float[][] samples) {
        this.info = Objects.requireNonNull(info, "El AudioInfo no puede ser null");
        Objects.requireNonNull(samples, "El arreglo de muestras no puede ser null");
        if (samples.length != info.getChannels()) {
            throw new IllegalArgumentException("El AudioInfo dice " + info.getChannels()
                    + " canales pero el arreglo tiene " + samples.length);
        }
        int length = samples.length == 0 ? 0 : samples[0].length;
        this.samples = new float[samples.length][];
        for (int ch = 0; ch < samples.length; ch++) {
            if (samples[ch].length != length) {
                throw new IllegalArgumentException("Todos los canales deben tener la misma longitud");
            }
            this.samples[ch] = Arrays.copyOf(samples[ch], length);
        }
    }

    /**
     * Constructor copia: crea un buffer independiente con el mismo contenido que otro.
     *
     * @param other buffer a copiar
     */
    public AudioBuffer(AudioBuffer other) {
        this(other.info, other.samples); // el otro constructor ya hace la copia profunda
    }

    // ------------------------------------------------------------------ consulta

    /** @return el formato del audio */
    public AudioInfo getInfo() {
        return info;
    }

    /** @return muestras por segundo (atajo de {@code getInfo().getSampleRate()}) */
    public int getSampleRate() {
        return info.getSampleRate();
    }

    /** @return número de canales */
    public int getChannelCount() {
        return info.getChannels();
    }

    /** @return número de frames (muestras por canal) */
    public int getFrameCount() {
        return samples[0].length;
    }

    /** @return duración en segundos */
    public double getDurationSeconds() {
        return info.framesToSeconds(getFrameCount());
    }

    /** @return {@code true} si el buffer no tiene frames */
    public boolean isEmpty() {
        return getFrameCount() == 0;
    }

    /**
     * Lee una muestra.
     *
     * @param channel índice del canal (0 = izquierdo en estéreo)
     * @param frame   índice del frame
     * @return valor de la muestra (normalmente entre -1 y 1)
     * @throws IndexOutOfBoundsException si algún índice no existe
     */
    public float getSample(int channel, int frame) {
        checkIndexes(channel, frame);
        return samples[channel][frame];
    }

    /**
     * Escribe una muestra. No se recorta al rango [-1, 1] (ver nota de clipping de la clase).
     *
     * @param channel índice del canal
     * @param frame   índice del frame
     * @param value   nuevo valor
     * @throws IndexOutOfBoundsException si algún índice no existe
     */
    public void setSample(int channel, int frame, float value) {
        checkIndexes(channel, frame);
        samples[channel][frame] = value;
    }

    /**
     * Devuelve una COPIA de las muestras de un canal.
     *
     * @param channel índice del canal
     * @return arreglo nuevo con las muestras del canal
     * @throws IndexOutOfBoundsException si el canal no existe
     */
    public float[] getChannelData(int channel) {
        checkChannel(channel);
        return Arrays.copyOf(samples[channel], samples[channel].length);
    }

    /**
     * Devuelve una COPIA de todas las muestras como {@code [canal][frame]}.
     *
     * @return arreglo nuevo con todas las muestras
     */
    public float[][] getSamplesCopy() {
        float[][] copy = new float[samples.length][];
        for (int ch = 0; ch < samples.length; ch++) {
            copy[ch] = Arrays.copyOf(samples[ch], samples[ch].length);
        }
        return copy;
    }

    /**
     * Crea un buffer nuevo con un fragmento de este, de {@code startFrame} (incluido)
     * a {@code endFrame} (excluido), igual que {@code String.substring}.
     *
     * @param startFrame primer frame del fragmento
     * @param endFrame   frame donde termina el fragmento (no se incluye)
     * @return buffer nuevo con el fragmento
     * @throws IndexOutOfBoundsException si el rango no es válido
     */
    public AudioBuffer slice(int startFrame, int endFrame) {
        if (startFrame < 0 || endFrame > getFrameCount() || startFrame > endFrame) {
            throw new IndexOutOfBoundsException("Rango inválido [" + startFrame + ", " + endFrame
                    + ") para un buffer de " + getFrameCount() + " frames");
        }
        float[][] part = new float[samples.length][];
        for (int ch = 0; ch < samples.length; ch++) {
            part[ch] = Arrays.copyOfRange(samples[ch], startFrame, endFrame);
        }
        return new AudioBuffer(info, part);
    }

    /**
     * Crea un buffer nuevo donde el rango {@code [startFrame, endFrame)} se sustituye por
     * {@code replacement}. Es la operación básica sobre la que se construyen cortar, pegar
     * y aplicar un efecto solo a una selección:
     * <ul>
     *   <li>pegar en la posición p: {@code replaceRange(p, p, clip)}</li>
     *   <li>borrar un rango: {@code replaceRange(a, b, bufferVacio)}</li>
     * </ul>
     * El resultado conserva el AudioInfo de este buffer.
     *
     * @param startFrame  inicio del rango a sustituir
     * @param endFrame    fin del rango (excluido)
     * @param replacement audio que se pone en su lugar; debe tener los mismos canales y sample rate
     * @return buffer nuevo con el reemplazo
     * @throws IndexOutOfBoundsException si el rango no es válido
     * @throws IllegalArgumentException  si el reemplazo tiene otro número de canales o sample rate
     */
    public AudioBuffer replaceRange(int startFrame, int endFrame, AudioBuffer replacement) {
        Objects.requireNonNull(replacement, "El reemplazo no puede ser null");
        if (startFrame < 0 || endFrame > getFrameCount() || startFrame > endFrame) {
            throw new IndexOutOfBoundsException("Rango inválido [" + startFrame + ", " + endFrame
                    + ") para un buffer de " + getFrameCount() + " frames");
        }
        if (!isCompatibleWith(replacement)) {
            throw new IllegalArgumentException("Formatos incompatibles: " + info + " y " + replacement.info);
        }
        int newLength = startFrame + replacement.getFrameCount() + (getFrameCount() - endFrame);
        float[][] result = new float[samples.length][newLength];
        for (int ch = 0; ch < samples.length; ch++) {
            // System.arraycopy(origen, desdeOrigen, destino, desdeDestino, cuantos)
            System.arraycopy(samples[ch], 0, result[ch], 0, startFrame);
            System.arraycopy(replacement.samples[ch], 0, result[ch], startFrame, replacement.getFrameCount());
            System.arraycopy(samples[ch], endFrame, result[ch],
                    startFrame + replacement.getFrameCount(), getFrameCount() - endFrame);
        }
        return new AudioBuffer(info, result);
    }

    /**
     * Dos buffers son compatibles si se pueden unir: mismo número de canales y mismo
     * sample rate (los bits por muestra no importan porque en memoria todo es float).
     *
     * @param other otro buffer
     * @return {@code true} si se pueden concatenar, mezclar o pegar uno en el otro
     */
    public boolean isCompatibleWith(AudioBuffer other) {
        return info.getChannels() == other.info.getChannels()
                && info.getSampleRate() == other.info.getSampleRate();
    }

    // ------------------------------------------------------------------ validación

    private void checkChannel(int channel) {
        if (channel < 0 || channel >= samples.length) {
            throw new IndexOutOfBoundsException("Canal " + channel + " no existe (hay " + samples.length + ")");
        }
    }

    private void checkIndexes(int channel, int frame) {
        checkChannel(channel);
        if (frame < 0 || frame >= samples[channel].length) {
            throw new IndexOutOfBoundsException("Frame " + frame + " fuera de rango (hay " + getFrameCount() + ")");
        }
    }

    // ------------------------------------------------------------------ Object

    /**
     * Copia profunda: además de copiar el objeto, copia cada arreglo de muestras.
     * Con una copia superficial (la que hace {@code super.clone()} por sí solo) ambos
     * objetos compartirían los mismos arreglos y modificar uno cambiaría el otro.
     *
     * @return un AudioBuffer independiente con el mismo contenido
     */
    @Override
    public AudioBuffer clone() {
        try {
            AudioBuffer copy = (AudioBuffer) super.clone(); // copia superficial
            copy.samples = getSamplesCopy();                 // la hacemos profunda
            return copy;
        } catch (CloneNotSupportedException e) {
            // No puede pasar porque la clase implementa Cloneable.
            throw new AssertionError("AudioBuffer implementa Cloneable", e);
        }
    }

    /**
     * Dos buffers son iguales si tienen el mismo formato y exactamente las mismas muestras.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AudioBuffer)) {
            return false;
        }
        AudioBuffer other = (AudioBuffer) o;
        return info.equals(other.info) && Arrays.deepEquals(samples, other.samples);
    }

    @Override
    public int hashCode() {
        return 31 * info.hashCode() + Arrays.deepHashCode(samples);
    }

    @Override
    public String toString() {
        return String.format("AudioBuffer[%s, %d frames, %.2f s]", info, getFrameCount(), getDurationSeconds());
    }
}
