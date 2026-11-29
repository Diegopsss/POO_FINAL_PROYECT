/*
 * Pruebas del paquete compression: el Builder (valores por defecto, encadenado
 * y validación), los presets y el compresor (formato resultante y tamaños
 * reales antes/después en WAV y MP3).
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - @TempDir: JUnit inyecta una carpeta temporal (no ensucia el proyecto).
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.compression;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.io.AudioIOFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CompressionTest {

    @TempDir
    Path tempDir;

    private final AudioBuffer stereoTone = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);

    @Test
    void builderConValoresPorDefectoNoCambiaNada() {
        CompressionSettings s = CompressionSettings.builder().build();
        assertNull(s.getSampleRate());
        assertFalse(s.isMono());
        assertEquals(192, s.getMp3BitrateKbps());
        assertEquals(AudioInfo.cdQuality(), s.resultingInfo(AudioInfo.cdQuality()));
    }

    @Test
    void builderEncadenaYValida() {
        CompressionSettings s = CompressionSettings.builder().sampleRate(22_050).mono(true).bitsPerSample(8).build();
        assertEquals(new AudioInfo(22_050, 1, 8), s.resultingInfo(AudioInfo.cdQuality()));
        assertEquals(s, CompressionSettings.builder().bitsPerSample(8).mono(true).sampleRate(22_050).build());
        assertThrows(IllegalArgumentException.class, () -> CompressionSettings.builder().sampleRate(12_345).build());
        assertThrows(IllegalArgumentException.class, () -> CompressionSettings.builder().bitsPerSample(12).build());
        assertThrows(IllegalArgumentException.class, () -> CompressionSettings.builder().mp3Bitrate(100).build());
    }

    @Test
    void hayTresPresetsConCalidadDecreciente() {
        assertEquals(3, CompressionPreset.values().length);
        assertTrue(CompressionPreset.HIGH.getSettings().getMp3BitrateKbps()
                > CompressionPreset.MEDIUM.getSettings().getMp3BitrateKbps());
        assertTrue(CompressionPreset.MEDIUM.getSettings().getMp3BitrateKbps()
                > CompressionPreset.LOW.getSettings().getMp3BitrateKbps());
        assertTrue(CompressionPreset.LOW.getSettings().isMono());
        assertEquals("Calidad media", CompressionPreset.MEDIUM.toString());
    }

    @Test
    void applySettingsCambiaElFormatoYConservaLaDuracion() {
        AudioBuffer out = new AudioCompressor().applySettings(stereoTone, CompressionPreset.LOW.getSettings());
        assertEquals(new AudioInfo(22_050, 1, 8), out.getInfo());
        assertEquals(1.0, out.getDurationSeconds(), 0.001);
        assertEquals(2, stereoTone.getChannelCount()); // el original no cambia
    }

    @Test
    void comprimirWavReduceElTamanoProporcionalmente() throws Exception {
        Path source = tempDir.resolve("original.wav");
        AudioIOFactory.write(stereoTone, source);
        CompressionReport r = new AudioCompressor().compress(source, tempDir.resolve("baja.wav"), CompressionPreset.LOW);
        // 44.1k->22.05k (1/2), estéreo->mono (1/2), 16->8 bits (1/2): 1/8 del tamaño
        assertEquals(8.0, r.getRatio(), 0.05);
        assertEquals(87.5, r.getSavedPercent(), 0.5);
        assertEquals(Files.size(source), r.getOriginalBytes());
    }

    @Test
    void comprimirAMp3ConCadaPreset() throws Exception {
        Path source = tempDir.resolve("original.wav");
        AudioIOFactory.write(stereoTone, source);
        AudioCompressor compressor = new AudioCompressor();
        long previous = Long.MAX_VALUE;
        for (CompressionPreset preset : CompressionPreset.values()) {
            CompressionReport r = compressor.compress(source, tempDir.resolve(preset + ".mp3"), preset);
            assertTrue(r.getCompressedBytes() < r.getOriginalBytes());
            assertTrue(r.getCompressedBytes() < previous, "cada preset debería ser más chico que el anterior");
            previous = r.getCompressedBytes();
            assertTrue(r.toString().contains("Ahorro"));
        }
    }

    @Test
    void estimacionDeTamano() {
        AudioCompressor c = new AudioCompressor();
        CompressionSettings s = CompressionSettings.builder().mp3Bitrate(128).build();
        assertEquals(16_000, c.estimateSize(stereoTone, s, true)); // 128 kbps x 1 s / 8
        assertEquals(44 + 176_400, c.estimateSize(stereoTone, s, false));
    }

    @Test
    void formatoDeBytes() {
        assertEquals("500 B", CompressionReport.formatBytes(500));
        assertEquals("1.5 KB", CompressionReport.formatBytes(1536));
        assertEquals("2.00 MB", CompressionReport.formatBytes(2 * 1024 * 1024));
    }

    @Test
    void elReporteDeUnMp3IndicaDieciseisBits() throws Exception {
        Path source = tempDir.resolve("original.wav");
        AudioIOFactory.write(stereoTone, source);
        CompressionReport mp3 = new AudioCompressor().compress(source, tempDir.resolve("baja.mp3"), CompressionPreset.LOW);
        CompressionReport wav = new AudioCompressor().compress(source, tempDir.resolve("baja.wav"), CompressionPreset.LOW);
        assertEquals(16, mp3.getCompressedInfo().getBitsPerSample()); // MP3 siempre trabaja a 16 bits
        assertEquals(8, wav.getCompressedInfo().getBitsPerSample());
    }
}
