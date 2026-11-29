/*
 * Pruebas de AudioIOFactory: detección de extensiones, creación del
 * lector/escritor correcto (polimorfismo) y error en formatos desconocidos.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - @TempDir: JUnit inyecta una carpeta temporal (no ensucia el proyecto).
 *    - Polimorfismo: se verifica el objeto real detrás de una variable de
 *      tipo interfaz o clase abstracta.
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

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AudioIOFactoryTest {

    @TempDir
    Path tempDir;

    @Test
    void extraeLaExtensionEnMinusculas() {
        assertEquals("wav", AudioIOFactory.extensionOf(Path.of("carpeta/Mi Canción.WAV")));
        assertEquals("gz", AudioIOFactory.extensionOf(Path.of("a.tar.gz")));
        assertEquals("", AudioIOFactory.extensionOf(Path.of("sin_extension")));
    }

    @Test
    void eligeLaClaseSegunLaExtension() throws Exception {
        AudioReader reader = AudioIOFactory.getReader(Path.of("x.wav"));
        AudioWriter writer = AudioIOFactory.getWriter(Path.of("x.WAV"));
        assertInstanceOf(WavReader.class, reader);
        assertInstanceOf(WavWriter.class, writer);
        assertTrue(AudioIOFactory.isReadable(Path.of("x.wav")));
    }

    @Test
    void formatoDesconocidoLanzaExcepcion() {
        assertThrows(UnsupportedFormatException.class, () -> AudioIOFactory.getReader(Path.of("x.ogg")));
        assertThrows(UnsupportedFormatException.class, () -> AudioIOFactory.getWriter(Path.of("x")));
        assertFalse(AudioIOFactory.isReadable(Path.of("x.ogg")));
    }

    @Test
    void atajosDeLecturaEscrituraYConversion() throws Exception {
        AudioBuffer tone = SignalGenerator.sine(new AudioInfo(8000, 1, 16), 300, 0.2, 0.5f);
        Path a = tempDir.resolve("a.wav");
        Path b = tempDir.resolve("b.wave");
        AudioIOFactory.write(tone, a);
        AudioIOFactory.convert(a, b);
        assertEquals(AudioIOFactory.read(a), AudioIOFactory.read(b));
    }
}
