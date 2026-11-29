/*
 * Pruebas de WavReader y WavWriter: guardar y volver a leer (ida y vuelta) en
 * varias profundidades, y manejo de errores (archivo inexistente, archivo que
 * no es WAV, extensión equivocada).
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Pruebas parametrizadas (@ParameterizedTest): una prueba, varios valores.
 *    - @TempDir: JUnit inyecta una carpeta temporal (no ensucia el proyecto).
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WavReaderWriterTest {

    @TempDir
    Path tempDir; // JUnit crea una carpeta temporal y la borra al terminar

    @ParameterizedTest
    @ValueSource(ints = {8, 16, 24})
    void guardarYLeerConservaElAudio(int bits) throws Exception {
        AudioInfo info = new AudioInfo(22_050, 2, bits);
        AudioBuffer original = SignalGenerator.sine(info, 440, 0.25, 0.8f);
        Path file = tempDir.resolve("prueba_" + bits + ".wav");

        new WavWriter().write(original, file);
        AudioBuffer read = new WavReader().read(file);

        assertEquals(info, read.getInfo());
        assertEquals(original.getFrameCount(), read.getFrameCount());
        float tolerance = 1.5f / (1 << (bits - 1));
        for (int i = 0; i < original.getFrameCount(); i += 97) {
            assertEquals(original.getSample(1, i), read.getSample(1, i), tolerance);
        }
    }

    @Test
    void elArchivoTieneElTamanoEsperado() throws Exception {
        AudioBuffer buffer = new AudioBuffer(new AudioInfo(8000, 1, 16), 8000);
        Path file = tempDir.resolve("uno.wav");
        new WavWriter().write(buffer, file);
        assertEquals(44 + 16_000, Files.size(file)); // encabezado WAV + datos
    }

    @Test
    void creaLaCarpetaDestinoSiNoExiste() throws Exception {
        Path file = tempDir.resolve("sub/carpeta/x.wav");
        new WavWriter().write(new AudioBuffer(AudioInfo.cdQuality(), 10), file);
        assertTrue(Files.exists(file));
    }

    @Test
    void archivoInexistenteLanzaNoSuchFile() {
        assertThrows(NoSuchFileException.class, () -> new WavReader().read(tempDir.resolve("no_existe.wav")));
    }

    @Test
    void archivoQueNoEsWavLanzaUnsupportedFormat() throws Exception {
        Path fake = tempDir.resolve("falso.wav");
        Files.writeString(fake, "esto no es audio");
        assertThrows(UnsupportedFormatException.class, () -> new WavReader().read(fake));
    }

    @Test
    void extensionIncorrectaLanzaUnsupportedFormat() throws Exception {
        Path txt = tempDir.resolve("nota.txt");
        Files.writeString(txt, "hola");
        assertThrows(UnsupportedFormatException.class, () -> new WavReader().read(txt));
        assertThrows(UnsupportedFormatException.class,
                () -> new WavWriter().write(new AudioBuffer(AudioInfo.cdQuality(), 1), txt));
    }
}
