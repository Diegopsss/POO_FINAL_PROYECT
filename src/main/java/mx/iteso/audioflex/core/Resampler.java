/*
 * =============================================================================
 *  Resampler.java  -  paquete mx.iteso.audioflex.core
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    "Estira" o "encoge" un audio a un nuevo número de frames calculando los
 *    valores intermedios con interpolación lineal. Se usa para dos cosas:
 *      1) cambiar el sample rate (compresión), y
 *      2) cambiar la velocidad (SpeedEffect).
 *
 *  Relación con otras clases:
 *    Recibe y devuelve AudioBuffer. Lo usan SpeedEffect (effects),
 *    AudioCompressor (compression) y MixPanel (app).
 *
 *  Conceptos de POO aplicados:
 *    - Clase utilitaria: final, constructor private, método static.
 *    - Reutilización: una sola implementación compartida por tres paquetes
 *      en lugar de copiar el algoritmo.
 * =============================================================================
 */
package mx.iteso.audioflex.core;

/**
 * Remuestreo por interpolación lineal.
 *
 * <p><b>Idea:</b> si el audio nuevo tiene la mitad de frames, el frame nuevo {@code i}
 * corresponde a la posición {@code 2i} del original. Si la posición cae "entre" dos
 * frames (por ejemplo 4.25), se toma un promedio ponderado: 75% del frame 4 y 25% del
 * frame 5. Es el método más simple; programas profesionales usan filtros más
 * elaborados, pero para el curso es suficiente y fácil de seguir.</p>
 */
public final class Resampler {

    private Resampler() {
    }

    /**
     * Crea un buffer con {@code newFrameCount} frames a partir de {@code source}.
     *
     * @param source        audio original
     * @param newFrameCount número de frames del resultado (no negativo)
     * @param newInfo       formato del resultado; debe tener los mismos canales que el original
     * @return audio remuestreado
     * @throws IllegalArgumentException si los canales no coinciden o newFrameCount es negativo
     */
    public static AudioBuffer stretch(AudioBuffer source, int newFrameCount, AudioInfo newInfo) {
        if (newInfo.getChannels() != source.getChannelCount()) {
            throw new IllegalArgumentException("El remuestreo no cambia el número de canales");
        }
        AudioBuffer result = new AudioBuffer(newInfo, newFrameCount);
        int oldCount = source.getFrameCount();
        if (oldCount == 0 || newFrameCount == 0) {
            return result;
        }
        // Cuántos frames del original "avanzamos" por cada frame nuevo.
        double step = newFrameCount > 1 ? (double) (oldCount - 1) / (newFrameCount - 1) : 0;
        for (int i = 0; i < newFrameCount; i++) {
            double position = i * step;
            int left = (int) position;                    // frame anterior
            int right = Math.min(left + 1, oldCount - 1); // frame siguiente
            float fraction = (float) (position - left);   // qué tan cerca está del siguiente
            for (int ch = 0; ch < source.getChannelCount(); ch++) {
                float a = source.getSample(ch, left);
                float b = source.getSample(ch, right);
                result.setSample(ch, i, a + (b - a) * fraction);
            }
        }
        return result;
    }

    /**
     * Cambia el sample rate conservando la duración (el tono no cambia).
     *
     * @param source        audio original
     * @param newSampleRate sample rate deseado
     * @return audio con el nuevo sample rate
     */
    public static AudioBuffer toSampleRate(AudioBuffer source, int newSampleRate) {
        if (newSampleRate == source.getSampleRate()) {
            return new AudioBuffer(source);
        }
        AudioInfo newInfo = source.getInfo().withSampleRate(newSampleRate);
        int newFrames = (int) Math.round((double) source.getFrameCount() * newSampleRate / source.getSampleRate());
        return stretch(source, newFrames, newInfo);
    }
}
