/*
 * Pruebas de Playlist<T extends Playable>: navegación, modos de repetición,
 * quitar/mover conservando el elemento actual, shuffle repetible y el tipo
 * genérico (los elementos salen con su tipo exacto, sin cast).
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - @BeforeEach: preparación común antes de cada prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.PlaybackException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PlaylistTest {

    private Playlist<BufferPlayable> list;
    private BufferPlayable a;
    private BufferPlayable b;
    private BufferPlayable c;

    @BeforeEach
    void setUp() {
        AudioBuffer audio = new AudioBuffer(new AudioInfo(1000, 1, 16), 10);
        a = new BufferPlayable("A", audio);
        b = new BufferPlayable("B", audio);
        c = new BufferPlayable("C", audio);
        list = new Playlist<>("Prueba");
        list.add(a);
        list.add(b);
        list.add(c);
    }

    @Test
    void navegaHaciaAdelanteYAtras() {
        assertEquals(a, list.getCurrent().orElseThrow());
        BufferPlayable next = list.next().orElseThrow(); // sin cast gracias a los genéricos
        assertEquals("B", next.getTitle());
        list.next();
        assertTrue(list.next().isEmpty()); // modo OFF: fin de la lista
        assertEquals(c, list.getCurrent().orElseThrow());
        assertEquals(b, list.previous().orElseThrow());
    }

    @Test
    void modosDeRepeticion() {
        list.setCurrentIndex(2);
        list.setRepeatMode(Playlist.RepeatMode.ALL);
        assertEquals(a, list.next().orElseThrow());
        assertEquals(c, list.previous().orElseThrow());
        list.setRepeatMode(Playlist.RepeatMode.ONE);
        assertEquals(c, list.next().orElseThrow());
    }

    @Test
    void quitarYMoverConservanElActual() {
        list.setCurrentIndex(1); // B
        assertTrue(list.remove(a));
        assertEquals(b, list.getCurrent().orElseThrow());
        list.move(0, 1);         // [C, B]
        assertEquals(b, list.getCurrent().orElseThrow());
        assertEquals(1, list.getCurrentIndex());
        assertFalse(list.remove(a));
    }

    @Test
    void shuffleEsRepetibleConLaMismaSemilla() {
        Playlist<BufferPlayable> other = new Playlist<>("Otra");
        list.forEach(other::add); // Iterable
        list.shuffle(new Random(3));
        other.shuffle(new Random(3));
        assertEquals(list.getItems(), other.getItems());
        assertEquals(a, list.getCurrent().orElseThrow());
    }

    @Test
    void listaVacia() {
        Playlist<FilePlayable> empty = new Playlist<>("Vacía");
        assertTrue(empty.getCurrent().isEmpty());
        assertTrue(empty.next().isEmpty());
        assertThrows(PlaybackException.class, () -> empty.playCurrent(new AudioPlayer()));
    }

    @Test
    void filePlayableUsaElNombreDelArchivo() {
        FilePlayable f = new FilePlayable(Path.of("samples/tono_440hz.wav"));
        assertEquals("tono_440hz.wav", f.getTitle());
        assertEquals(f, new FilePlayable(Path.of("samples/tono_440hz.wav")));
    }
}
