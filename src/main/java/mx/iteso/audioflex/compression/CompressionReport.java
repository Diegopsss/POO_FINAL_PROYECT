/*
 * =============================================================================
 *  CompressionReport.java  -  paquete mx.iteso.audioflex.compression
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Resume el resultado de una compresión: tamaño antes y después, porcentaje
 *    ahorrado y formato antes y después. Su toString() da un texto listo para
 *    mostrar al usuario.
 *
 *  Relación con otras clases:
 *    Lo crea AudioCompressor; lo muestran la app y DemoConsola.
 *
 *  Conceptos de POO aplicados:
 *    - Clase inmutable (final, atributos final, sin setters): un "objeto de
 *      valor" que solo transporta datos.
 *    - Métodos calculados (getRatio, getSavedPercent) en lugar de guardar
 *      datos repetidos.
 *    - Método static utilitario (formatBytes) y sobrescritura de toString.
 * =============================================================================
 */
package mx.iteso.audioflex.compression;

import mx.iteso.audioflex.core.AudioInfo;

import java.util.Locale;

/**
 * Reporte de tamaño antes y después de comprimir.
 */
public final class CompressionReport {

    private final long originalBytes;
    private final long compressedBytes;
    private final AudioInfo originalInfo;
    private final AudioInfo compressedInfo;
    private final String targetFormat;

    /**
     * @param originalBytes   tamaño del archivo original en bytes
     * @param compressedBytes tamaño del archivo comprimido en bytes
     * @param originalInfo    formato original
     * @param compressedInfo  formato después de aplicar los ajustes
     * @param targetFormat    extensión del archivo destino, p. ej. "mp3"
     */
    public CompressionReport(long originalBytes, long compressedBytes,
                             AudioInfo originalInfo, AudioInfo compressedInfo, String targetFormat) {
        this.originalBytes = originalBytes;
        this.compressedBytes = compressedBytes;
        this.originalInfo = originalInfo;
        this.compressedInfo = compressedInfo;
        this.targetFormat = targetFormat;
    }

    /** @return tamaño original en bytes */
    public long getOriginalBytes() {
        return originalBytes;
    }

    /** @return tamaño comprimido en bytes */
    public long getCompressedBytes() {
        return compressedBytes;
    }

    /** @return formato original */
    public AudioInfo getOriginalInfo() {
        return originalInfo;
    }

    /** @return formato del resultado */
    public AudioInfo getCompressedInfo() {
        return compressedInfo;
    }

    /** @return extensión del archivo resultante */
    public String getTargetFormat() {
        return targetFormat;
    }

    /**
     * Razón de compresión: cuántas veces más chico es el resultado. 10 significa "10 a 1".
     *
     * @return original / comprimido (0 si el comprimido mide 0)
     */
    public double getRatio() {
        return compressedBytes == 0 ? 0 : (double) originalBytes / compressedBytes;
    }

    /**
     * @return porcentaje de espacio ahorrado (negativo si el archivo creció)
     */
    public double getSavedPercent() {
        return originalBytes == 0 ? 0 : 100.0 * (originalBytes - compressedBytes) / originalBytes;
    }

    /**
     * Da formato legible a un tamaño: 1536 da "1.5 KB".
     *
     * @param bytes tamaño en bytes
     * @return texto con la unidad adecuada (B, KB o MB)
     */
    public static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT,
                "Antes: %s (%s)%nDespués: %s (%s, %s)%nAhorro: %.1f%% (%.1f:1)",
                formatBytes(originalBytes), originalInfo,
                formatBytes(compressedBytes), compressedInfo, targetFormat.toUpperCase(Locale.ROOT),
                getSavedPercent(), getRatio());
    }
}
