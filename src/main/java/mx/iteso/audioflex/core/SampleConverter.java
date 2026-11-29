/*
 * =============================================================================
 *  SampleConverter.java  -  paquete mx.iteso.audioflex.core
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Traduce entre los BYTES de un archivo de audio (PCM) y las muestras
 *    float [-1, 1] que usa AudioBuffer. Es el "traductor" que permite que el
 *    resto del proyecto no se preocupe por si el archivo era de 8, 16 o 24 bits.
 *
 *  Relación con otras clases:
 *    Lo usan WavReader/WavWriter, Mp3Reader/Mp3Writer y AudioPlayer.
 *    Necesita un AudioInfo para saber cuántos bytes ocupa cada muestra.
 *
 *  Conceptos de POO aplicados:
 *    - Clase utilitaria: final, constructor private y solo métodos static
 *      (no tiene sentido crear objetos de ella, igual que java.lang.Math).
 *    - Constantes static final.
 *    - Encapsulamiento: los métodos auxiliares de bajo nivel son private.
 * =============================================================================
 */
package mx.iteso.audioflex.core;

/**
 * Conversión entre bytes PCM little-endian y muestras {@code float} normalizadas.
 *
 * <p><b>Cómo funciona PCM:</b> cada muestra es un número entero. En 16 bits va de
 * -32768 a 32767. Para normalizarla dividimos entre 32768 y obtenemos un valor entre
 * -1 y 1. Para guardarla hacemos lo contrario: multiplicamos y redondeamos.</p>
 *
 * <p><b>Little-endian</b> significa que el byte menos significativo va primero. El
 * número 0x1234 en 16 bits se guarda como los bytes {@code 34 12}.</p>
 *
 * <p><b>Intercalado (interleaved):</b> en el archivo los canales van alternados frame
 * por frame: {@code L0 R0 L1 R1 L2 R2 ...}</p>
 */
public final class SampleConverter {

    /** Escala de 8 bits: 2^7. */
    private static final float SCALE_8 = 128f;
    /** Escala de 16 bits: 2^15. */
    private static final float SCALE_16 = 32_768f;
    /** Escala de 24 bits: 2^23. */
    private static final float SCALE_24 = 8_388_608f;
    /** Escala de 32 bits: 2^31 (como double para no perder precisión). */
    private static final double SCALE_32 = 2_147_483_648.0;

    private SampleConverter() {
        // Clase utilitaria: no se instancia.
    }

    /**
     * Convierte bytes PCM intercalados a muestras por canal.
     * Si sobran bytes que no completan un frame, se ignoran.
     *
     * @param data bytes PCM little-endian (8 bits sin signo; 16/24/32 con signo)
     * @param info formato de los bytes
     * @return muestras normalizadas como {@code [canal][frame]}
     */
    public static float[][] bytesToSamples(byte[] data, AudioInfo info) {
        int channels = info.getChannels();
        int bytesPerSample = info.getBytesPerSample();
        int frames = data.length / info.getBytesPerFrame();

        float[][] samples = new float[channels][frames];
        int pos = 0;
        for (int frame = 0; frame < frames; frame++) {
            for (int ch = 0; ch < channels; ch++) {
                samples[ch][frame] = decodeSample(data, pos, bytesPerSample);
                pos += bytesPerSample;
            }
        }
        return samples;
    }

    /**
     * Convierte muestras por canal a bytes PCM intercalados. Las muestras fuera de
     * [-1, 1] se recortan (clipping) para no "darle la vuelta" al número entero.
     *
     * @param samples muestras como {@code [canal][frame]}
     * @param info    formato de salida (su número de canales debe coincidir)
     * @return bytes PCM little-endian
     * @throws IllegalArgumentException si el número de canales no coincide
     */
    public static byte[] samplesToBytes(float[][] samples, AudioInfo info) {
        if (samples.length != info.getChannels()) {
            throw new IllegalArgumentException("Se esperaban " + info.getChannels()
                    + " canales y llegaron " + samples.length);
        }
        int channels = info.getChannels();
        int bytesPerSample = info.getBytesPerSample();
        int frames = samples.length == 0 ? 0 : samples[0].length;

        byte[] data = new byte[frames * info.getBytesPerFrame()];
        int pos = 0;
        for (int frame = 0; frame < frames; frame++) {
            for (int ch = 0; ch < channels; ch++) {
                encodeSample(clamp(samples[ch][frame]), data, pos, bytesPerSample);
                pos += bytesPerSample;
            }
        }
        return data;
    }

    /**
     * Atajo para convertir un AudioBuffer completo a bytes con su propio formato.
     *
     * @param buffer audio a convertir
     * @return bytes PCM little-endian
     */
    public static byte[] toBytes(AudioBuffer buffer) {
        return samplesToBytes(buffer.getSamplesCopy(), buffer.getInfo());
    }

    /**
     * Recorta un valor al rango [-1, 1].
     *
     * @param sample valor de la muestra
     * @return el valor recortado
     */
    public static float clamp(float sample) {
        return Math.max(-1f, Math.min(1f, sample));
    }

    // ------------------------------------------------------------------ bajo nivel

    /** Lee una muestra entera de {@code bytes} bytes a partir de {@code pos} y la normaliza. */
    private static float decodeSample(byte[] d, int pos, int bytes) {
        // "& 0xFF" convierte un byte (que en Java tiene signo) a su valor 0..255.
        // El byte más significativo NO lleva "& 0xFF" para conservar el signo del número.
        switch (bytes) {
            case 1:
                return ((d[pos] & 0xFF) - 128) / SCALE_8; // 8 bits sin signo: 128 es el silencio
            case 2:
                return ((d[pos] & 0xFF) | (d[pos + 1] << 8)) / SCALE_16;
            case 3:
                return ((d[pos] & 0xFF) | ((d[pos + 1] & 0xFF) << 8) | (d[pos + 2] << 16)) / SCALE_24;
            case 4:
                int v = (d[pos] & 0xFF) | ((d[pos + 1] & 0xFF) << 8)
                        | ((d[pos + 2] & 0xFF) << 16) | (d[pos + 3] << 24);
                return (float) (v / SCALE_32);
            default:
                throw new IllegalArgumentException("Bytes por muestra no soportados: " + bytes);
        }
    }

    /** Convierte una muestra normalizada a entero y escribe sus bytes en little-endian. */
    private static void encodeSample(float sample, byte[] d, int pos, int bytes) {
        switch (bytes) {
            case 1: {
                int v = clampInt(Math.round(sample * SCALE_8), -128, 127) + 128;
                d[pos] = (byte) v;
                break;
            }
            case 2: {
                int v = clampInt(Math.round(sample * SCALE_16), -32_768, 32_767);
                d[pos] = (byte) v;
                d[pos + 1] = (byte) (v >> 8);
                break;
            }
            case 3: {
                int v = clampInt(Math.round(sample * SCALE_24), -8_388_608, 8_388_607);
                d[pos] = (byte) v;
                d[pos + 1] = (byte) (v >> 8);
                d[pos + 2] = (byte) (v >> 16);
                break;
            }
            case 4: {
                long rounded = Math.round(sample * SCALE_32);
                int v = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, rounded));
                d[pos] = (byte) v;
                d[pos + 1] = (byte) (v >> 8);
                d[pos + 2] = (byte) (v >> 16);
                d[pos + 3] = (byte) (v >> 24);
                break;
            }
            default:
                throw new IllegalArgumentException("Bytes por muestra no soportados: " + bytes);
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
