/*
 * =============================================================================
 *  CompressionPreset.java  -  paquete mx.iteso.audioflex.compression
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Ofrece tres configuraciones de compresión listas para usar: calidad
 *    alta (HIGH), media (MEDIUM) y baja (LOW), para que el usuario no tenga que saber qué es un
 *    sample rate o un bitrate.
 *
 *  Relación con otras clases:
 *    Cada constante contiene un CompressionSettings creado con su Builder.
 *    Lo usan AudioCompressor, la app (lista desplegable) y DemoConsola.
 *
 *  Conceptos de POO aplicados:
 *    - Enum con atributos, constructor y métodos.
 *    - Composición: cada constante TIENE un CompressionSettings.
 *    - Sobrescritura de toString() en un enum (para mostrarlo en la interfaz).
 * =============================================================================
 */
package mx.iteso.audioflex.compression;

/**
 * Presets de compresión.
 *
 * <table>
 *   <caption>Valores de cada preset</caption>
 *   <tr><th>Preset</th><th>Sample rate</th><th>Canales</th><th>Bits (WAV)</th><th>MP3</th></tr>
 *   <tr><td>HIGH (alta)</td><td>44,100 Hz</td><td>originales</td><td>16</td><td>192 kbps</td></tr>
 *   <tr><td>MEDIUM (media)</td><td>32,000 Hz</td><td>originales</td><td>16</td><td>128 kbps</td></tr>
 *   <tr><td>LOW (baja)</td><td>22,050 Hz</td><td>mono</td><td>8</td><td>64 kbps</td></tr>
 * </table>
 */
public enum CompressionPreset {

    /** Casi sin pérdida audible. Para música. */
    HIGH("Alta calidad", CompressionSettings.builder()
            .sampleRate(44_100).bitsPerSample(16).mp3Bitrate(192).build()),

    /** Buen balance entre tamaño y calidad. */
    MEDIUM("Calidad media", CompressionSettings.builder()
            .sampleRate(32_000).bitsPerSample(16).mp3Bitrate(128).build()),

    /** Archivo muy pequeño; suficiente para voz. */
    LOW("Calidad baja (voz)", CompressionSettings.builder()
            .sampleRate(22_050).mono(true).bitsPerSample(8).mp3Bitrate(64).build());

    private final String displayName;
    private final CompressionSettings settings;

    CompressionPreset(String displayName, CompressionSettings settings) {
        this.displayName = displayName;
        this.settings = settings;
    }

    /** @return nombre en español para la interfaz */
    public String getDisplayName() {
        return displayName;
    }

    /** @return la configuración de este preset */
    public CompressionSettings getSettings() {
        return settings;
    }

    /** @return el nombre en español (así se ve bien en un ComboBox de JavaFX) */
    @Override
    public String toString() {
        return displayName;
    }
}
