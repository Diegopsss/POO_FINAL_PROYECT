/*
 * Pruebas de AudioInfo: validación del constructor, cálculos de tamaño/tiempo,
 * inmutabilidad (with...) y el contrato equals/hashCode.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.core;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFormat;

import static org.junit.jupiter.api.Assertions.*;

class AudioInfoTest {

    @Test
    void constructorRechazaValoresInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> new AudioInfo(0, 2, 16));
        assertThrows(IllegalArgumentException.class, () -> new AudioInfo(44100, 0, 16));
        assertThrows(IllegalArgumentException.class, () -> new AudioInfo(44100, 2, 12));
    }

    @Test
    void calculaBytesYTiempos() {
        AudioInfo info = AudioInfo.cdQuality();
        assertEquals(2, info.getBytesPerSample());
        assertEquals(4, info.getBytesPerFrame());
        assertEquals(176_400, info.getPcmSizeInBytes(44_100)); // 1 segundo de calidad CD
        assertEquals(0.5, info.framesToSeconds(22_050), 1e-9);
        assertEquals(22_050, info.secondsToFrames(0.5));
    }

    @Test
    void losMetodosWithNoModificanElOriginal() {
        AudioInfo original = AudioInfo.cdQuality();
        AudioInfo mono = original.withChannels(1);
        assertEquals(2, original.getChannels());
        assertEquals(1, mono.getChannels());
        assertEquals(22_050, original.withSampleRate(22_050).getSampleRate());
        assertEquals(8, original.withBitsPerSample(8).getBitsPerSample());
    }

    @Test
    void equalsYHashCodeSonConsistentes() {
        AudioInfo a = new AudioInfo(48_000, 2, 24);
        AudioInfo b = new AudioInfo(48_000, 2, 24);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, new AudioInfo(48_000, 1, 24));
        assertNotEquals(a, null);
    }

    @Test
    void convierteAAudioFormat() {
        AudioFormat f16 = new AudioInfo(22_050, 1, 16).toAudioFormat();
        assertEquals(AudioFormat.Encoding.PCM_SIGNED, f16.getEncoding());
        assertFalse(f16.isBigEndian());
        assertEquals(AudioFormat.Encoding.PCM_UNSIGNED, new AudioInfo(8000, 1, 8).toAudioFormat().getEncoding());
    }

    @Test
    void toStringEsLegible() {
        assertEquals("44100 Hz, estéreo, 16 bits", AudioInfo.cdQuality().toString());
    }
}
