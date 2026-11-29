/*
 * Pruebas de Mp3Reader y Mp3Writer: conversión WAV -> MP3 -> memoria, efecto
 * del bitrate en el tamaño, y validaciones (bitrate, sample rate, canales).
 * Como el MP3 pierde información, no se comparan muestra por muestra sino
 * duración, formato y nivel de señal.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - @TempDir: JUnit inyecta una carpeta temporal (no ensucia el proyecto).
 *    - Polimorfismo: se verifica el objeto real detrás de una variable de
 *      tipo interfaz o clase abstracta.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class Mp3ReaderWriterTest {

    @TempDir
    Path tempDir;

    private static float peak(AudioBuffer buffer) {
        float max = 0;
        for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
            for (int i = 0; i < buffer.getFrameCount(); i++) {
                max = Math.max(max, Math.abs(buffer.getSample(ch, i)));
            }
        }
        return max;
    }

    @Test
    void guardarYLeerMp3ConservaFormatoYDuracion() throws Exception {
        AudioBuffer original = SignalGenerator.sine(AudioInfo.cdQuality(), 440, 1.0, 0.5f);
        Path file = tempDir.resolve("tono.mp3");

        new Mp3Writer(128).write(original, file);
        AudioBuffer read = new Mp3Reader().read(file);

        assertEquals(44_100, read.getSampleRate());
        assertEquals(2, read.getChannelCount());
        // El codificador agrega un poco de silencio (retardo), pero no más de ~0.1 s.
        assertEquals(1.0, read.getDurationSeconds(), 0.1);
        assertEquals(0.5f, peak(read), 0.1f);
    }

    @Test
    void menorBitrateProduceArchivoMasChico() throws Exception {
        AudioBuffer noise = SignalGenerator.whiteNoise(new AudioInfo(44_100, 1, 16), 1.0, 0.5f, 1);
        Path high = tempDir.resolve("alta.mp3");
        Path low = tempDir.resolve("baja.mp3");
        new Mp3Writer(256).write(noise, high);
        new Mp3Writer(64).write(noise, low);
        assertTrue(Files.size(low) < Files.size(high));
        assertTrue(Files.size(high) < 44_100 * 2); // mucho menor que el WAV equivalente
    }

    @Test
    void convertirWavAMp3ConLaFabrica() throws Exception {
        Path wav = tempDir.resolve("a.wav");
        Path mp3 = tempDir.resolve("a.mp3");
        AudioIOFactory.write(SignalGenerator.sine(new AudioInfo(22_050, 1, 16), 300, 0.5, 0.5f), wav);
        AudioIOFactory.convert(wav, mp3);
        assertInstanceOf(Mp3Reader.class, AudioIOFactory.getReader(mp3));
        assertEquals(22_050, AudioIOFactory.read(mp3).getSampleRate());
    }

    @Test
    void validaciones() {
        assertThrows(IllegalArgumentException.class, () -> new Mp3Writer(100));
        assertEquals(Mp3Writer.DEFAULT_BITRATE_KBPS, new Mp3Writer().getBitrateKbps());
        AudioBuffer oddRate = new AudioBuffer(new AudioInfo(37_000, 1, 16), 100);
        assertThrows(UnsupportedFormatException.class,
                () -> new Mp3Writer().write(oddRate, tempDir.resolve("x.mp3")));
        AudioBuffer surround = new AudioBuffer(new AudioInfo(44_100, 6, 16), 100);
        assertThrows(UnsupportedFormatException.class,
                () -> new Mp3Writer().write(surround, tempDir.resolve("y.mp3")));
    }

    @Test
    void archivoQueNoEsMp3() throws Exception {
        Path fake = tempDir.resolve("falso.mp3");
        Files.writeString(fake, "no soy un mp3");
        assertThrows(UnsupportedFormatException.class, () -> new Mp3Reader().read(fake));
    }
}
