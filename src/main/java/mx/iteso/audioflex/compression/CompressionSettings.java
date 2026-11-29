/*
 * =============================================================================
 *  CompressionSettings.java  -  paquete mx.iteso.audioflex.compression
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Guarda la "receta" de compresión: a qué sample rate bajar, si convertir
 *    a mono, con cuántos bits guardar (WAV) y con qué bitrate (MP3). Cada
 *    opción es opcional: si no se indica, se conserva la del audio original.
 *
 *  Relación con otras clases:
 *    La crea su clase interna Builder o un CompressionPreset; la usa
 *    AudioCompressor para procesar el audio.
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Builder: la clase interna static Builder permite configurar
 *      solo las opciones que interesan, con llamadas encadenadas, y build()
 *      valida todo junto antes de crear el objeto.
 *    - Clase inmutable: atributos final y constructor private (solo el
 *      Builder puede crearla).
 *    - Clase interna estática (static nested class).
 *    - Uso de Integer (puede ser null = "no cambiar") vs int.
 *    - Sobrescritura de equals, hashCode y toString.
 * =============================================================================
 */
package mx.iteso.audioflex.compression;

import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.io.Mp3Writer;

import java.util.Objects;

/**
 * Configuración de compresión, construida con el patrón Builder.
 *
 * <pre>{@code
 * CompressionSettings ajustes = CompressionSettings.builder()
 *         .sampleRate(22_050)
 *         .mono(true)
 *         .mp3Bitrate(96)
 *         .build();
 * }</pre>
 *
 * <p><b>¿Por qué un Builder?</b> Con un constructor normal tendríamos
 * {@code new CompressionSettings(22050, true, null, 96)}: es fácil confundir el orden y
 * no se entiende qué significa cada valor. Con el Builder cada valor tiene nombre y los
 * que no se indican toman su valor por defecto.</p>
 */
public final class CompressionSettings {

    private final Integer sampleRate;     // null = conservar el original
    private final boolean mono;
    private final Integer bitsPerSample;  // null = conservar el original
    private final int mp3BitrateKbps;

    /** Solo el Builder puede llamar a este constructor. */
    private CompressionSettings(Builder builder) {
        this.sampleRate = builder.sampleRate;
        this.mono = builder.mono;
        this.bitsPerSample = builder.bitsPerSample;
        this.mp3BitrateKbps = builder.mp3BitrateKbps;
    }

    /**
     * Punto de entrada del Builder.
     *
     * @return un Builder nuevo con todos los valores por defecto (sin cambios, MP3 a 192 kbps)
     */
    public static Builder builder() {
        return new Builder();
    }

    /** @return sample rate destino, o {@code null} si se conserva el original */
    public Integer getSampleRate() {
        return sampleRate;
    }

    /** @return {@code true} si se convierte a mono */
    public boolean isMono() {
        return mono;
    }

    /** @return bits por muestra destino (para WAV), o {@code null} si se conservan */
    public Integer getBitsPerSample() {
        return bitsPerSample;
    }

    /** @return bitrate para guardar en MP3, en kbps */
    public int getMp3BitrateKbps() {
        return mp3BitrateKbps;
    }

    /**
     * Calcula el formato que tendrá un audio después de aplicar estos ajustes.
     *
     * @param original formato original
     * @return formato resultante
     */
    public AudioInfo resultingInfo(AudioInfo original) {
        int rate = sampleRate != null ? sampleRate : original.getSampleRate();
        int channels = mono ? 1 : original.getChannels();
        int bits = bitsPerSample != null ? bitsPerSample : original.getBitsPerSample();
        return new AudioInfo(rate, channels, bits);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CompressionSettings)) {
            return false;
        }
        CompressionSettings other = (CompressionSettings) o;
        return mono == other.mono
                && mp3BitrateKbps == other.mp3BitrateKbps
                && Objects.equals(sampleRate, other.sampleRate)
                && Objects.equals(bitsPerSample, other.bitsPerSample);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sampleRate, mono, bitsPerSample, mp3BitrateKbps);
    }

    @Override
    public String toString() {
        return "CompressionSettings[sampleRate=" + (sampleRate == null ? "original" : sampleRate + " Hz")
                + ", " + (mono ? "mono" : "canales originales")
                + ", bits=" + (bitsPerSample == null ? "originales" : bitsPerSample)
                + ", mp3=" + mp3BitrateKbps + " kbps]";
    }

    // =========================================================================

    /**
     * Constructor paso a paso de {@link CompressionSettings}. Cada método devuelve el mismo
     * Builder ({@code return this}) para poder encadenar llamadas.
     */
    public static final class Builder {

        private Integer sampleRate;
        private boolean mono;
        private Integer bitsPerSample;
        private int mp3BitrateKbps = Mp3Writer.DEFAULT_BITRATE_KBPS;

        private Builder() {
        }

        /**
         * @param hz sample rate destino (debe ser uno que acepte el MP3, p. ej. 22050 o 44100)
         * @return este Builder
         */
        public Builder sampleRate(int hz) {
            this.sampleRate = hz;
            return this;
        }

        /**
         * @param mono {@code true} para mezclar todos los canales en uno
         * @return este Builder
         */
        public Builder mono(boolean mono) {
            this.mono = mono;
            return this;
        }

        /**
         * @param bits profundidad para WAV: 8, 16, 24 o 32
         * @return este Builder
         */
        public Builder bitsPerSample(int bits) {
            this.bitsPerSample = bits;
            return this;
        }

        /**
         * @param kbps bitrate para MP3 (ver {@link Mp3Writer#VALID_BITRATES})
         * @return este Builder
         */
        public Builder mp3Bitrate(int kbps) {
            this.mp3BitrateKbps = kbps;
            return this;
        }

        /**
         * Valida todos los valores y crea la configuración.
         *
         * @return la configuración inmutable
         * @throws IllegalArgumentException si algún valor no es válido
         */
        public CompressionSettings build() {
            if (sampleRate != null && !Mp3Writer.VALID_SAMPLE_RATES.contains(sampleRate)) {
                throw new IllegalArgumentException("Sample rate no permitido: " + sampleRate
                        + ". Usa uno de " + Mp3Writer.VALID_SAMPLE_RATES);
            }
            if (bitsPerSample != null && !AudioInfo.isSupportedBitDepth(bitsPerSample)) {
                throw new IllegalArgumentException("Bits por muestra no soportados: " + bitsPerSample);
            }
            if (!Mp3Writer.VALID_BITRATES.contains(mp3BitrateKbps)) {
                throw new IllegalArgumentException("Bitrate MP3 no válido: " + mp3BitrateKbps);
            }
            return new CompressionSettings(this);
        }
    }
}
