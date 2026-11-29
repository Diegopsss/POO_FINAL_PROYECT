/*
 * Pruebas de AudioPlayer que NO necesitan tarjeta de sonido (para que pasen en
 * cualquier computadora o servidor): estado inicial, validaciones, seek y
 * listeners. La reproducción real se prueba a mano con la app o DemoConsola.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.PlaybackException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AudioPlayerTest {

    @Test
    void empiezaDetenidoYSinAudio() {
        AudioPlayer player = new AudioPlayer();
        assertEquals(PlaybackState.STOPPED, player.getState());
        assertNull(player.getBuffer());
        assertEquals(0, player.getDurationSeconds());
    }

    @Test
    void playSinAudioLanzaPlaybackException() {
        assertThrows(PlaybackException.class, () -> new AudioPlayer().play());
    }

    @Test
    void validaElVolumen() {
        AudioPlayer player = new AudioPlayer();
        player.setVolume(0.25f);
        assertEquals(0.25f, player.getVolume());
        assertThrows(IllegalArgumentException.class, () -> player.setVolume(1.5f));
        assertThrows(IllegalArgumentException.class, () -> player.setVolume(-0.1f));
    }

    @Test
    void seekSeAjustaAlRango() {
        AudioPlayer player = new AudioPlayer();
        player.load(new AudioBuffer(new AudioInfo(1000, 1, 16), 2000)); // 2 segundos
        assertEquals(2.0, player.getDurationSeconds(), 1e-9);
        player.seek(1.5);
        assertEquals(1.5, player.getPositionSeconds(), 1e-9);
        player.seek(10);
        assertEquals(2.0, player.getPositionSeconds(), 1e-9);
        player.seek(-3);
        assertEquals(0.0, player.getPositionSeconds(), 1e-9);
    }

    @Test
    void pauseYStopSinReproducirNoFallan() {
        try (AudioPlayer player = new AudioPlayer()) {
            player.pause();
            player.stop();
            assertEquals(PlaybackState.STOPPED, player.getState());
        }
    }

    @Test
    void elEnumTieneNombresEnEspanol() {
        assertEquals("En pausa", PlaybackState.PAUSED.getDisplayName());
    }
}
