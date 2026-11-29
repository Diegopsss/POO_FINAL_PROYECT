/*
 * Pruebas del patrón Command: cada comando se ejecuta y se deshace dejando el
 * documento exactamente como estaba; CommandHistory maneja las pilas de
 * deshacer/rehacer, el límite y los errores.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - @BeforeEach: preparación común antes de cada prueba.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.effects.GainEffect;
import mx.iteso.audioflex.exceptions.AudioProcessingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandHistoryTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    private AudioDocument doc;
    private CommandHistory history;
    private Clipboard clipboard;

    private static AudioBuffer of(float... values) {
        return new AudioBuffer(MONO, new float[][]{values});
    }

    private float[] current() {
        return doc.getBuffer().getChannelData(0);
    }

    @BeforeEach
    void setUp() {
        doc = new AudioDocument("prueba.wav", of(1, 2, 3, 4, 5));
        history = new CommandHistory();
        clipboard = new Clipboard();
    }

    @Test
    void recortarYDeshacer() throws Exception {
        history.execute(new TrimCommand(doc, 1, 3));
        assertArrayEquals(new float[]{2, 3}, current());
        assertTrue(doc.isModified());
        assertTrue(history.undo());
        assertArrayEquals(new float[]{1, 2, 3, 4, 5}, current());
    }

    @Test
    void cortarYPegarEnOtraPosicion() throws Exception {
        history.execute(new CutCommand(doc, clipboard, 0, 2));       // [3,4,5], portapapeles [1,2]
        assertArrayEquals(new float[]{3, 4, 5}, current());
        history.execute(new PasteCommand(doc, clipboard, 3));         // al final
        assertArrayEquals(new float[]{3, 4, 5, 1, 2}, current());
        history.undo();
        history.undo();
        assertArrayEquals(new float[]{1, 2, 3, 4, 5}, current());
        assertFalse(clipboard.isEmpty()); // deshacer no vacía el portapapeles
    }

    @Test
    void pegarReemplazandoSeleccion() throws Exception {
        clipboard.set(of(9));
        history.execute(new PasteCommand(doc, clipboard, 1, 4));
        assertArrayEquals(new float[]{1, 9, 5}, current());
    }

    @Test
    void efectoEnSeleccionYAgregarAlFinal() throws Exception {
        history.execute(new ApplyEffectCommand(doc, new GainEffect(0), 1, 3));
        assertArrayEquals(new float[]{1, 0, 0, 4, 5}, current());
        history.execute(new AppendCommand(doc, of(6)));
        assertArrayEquals(new float[]{1, 0, 0, 4, 5, 6}, current());
        history.execute(new DeleteCommand(doc, 0, 3));
        assertArrayEquals(new float[]{4, 5, 6}, current());
        assertEquals(3, history.getUndoCount());
        assertEquals("Borrar", history.peekUndoDescription().orElseThrow());
    }

    @Test
    void rehacerYNuevoCambioBorraElRedo() throws Exception {
        history.execute(new DeleteCommand(doc, 0, 1));
        history.undo();
        assertTrue(history.canRedo());
        assertEquals("Borrar", history.peekRedoDescription().orElseThrow());
        assertTrue(history.redo());
        assertArrayEquals(new float[]{2, 3, 4, 5}, current());

        history.undo();
        history.execute(new TrimCommand(doc, 0, 2)); // un cambio nuevo
        assertFalse(history.canRedo());
    }

    @Test
    void comandoQueFallaNoCambiaNadaNiSeGuarda() {
        assertThrows(AudioProcessingException.class, () -> history.execute(new PasteCommand(doc, clipboard, 0)));
        assertThrows(AudioProcessingException.class, () -> history.execute(new TrimCommand(doc, 3, 3)));
        assertThrows(AudioProcessingException.class, () -> history.execute(new TrimCommand(doc, 0, 99)));
        assertFalse(history.canUndo());
        assertFalse(doc.isModified());
        assertArrayEquals(new float[]{1, 2, 3, 4, 5}, current());
    }

    @Test
    void historialVacioYLimite() throws Exception {
        assertFalse(history.undo());
        assertFalse(history.redo());
        assertTrue(history.peekUndoDescription().isEmpty());

        CommandHistory small = new CommandHistory(2);
        small.execute(new AppendCommand(doc, of(6)));
        small.execute(new AppendCommand(doc, of(7)));
        small.execute(new AppendCommand(doc, of(8)));
        assertEquals(2, small.getUndoCount()); // el primero se olvidó
        assertThrows(IllegalArgumentException.class, () -> new CommandHistory(0));
    }

    @Test
    void deshacerSinEjecutarLanzaExcepcion() {
        assertThrows(IllegalStateException.class, () -> new TrimCommand(doc, 0, 1).undo());
    }

    @Test
    void portapapeles() throws Exception {
        assertThrows(AudioProcessingException.class, clipboard::getContent);
        assertTrue(clipboard.peek().isEmpty());
        clipboard.copy(doc.getBuffer(), 0, 2);
        assertArrayEquals(new float[]{1, 2}, clipboard.getContent().getChannelData(0));
        clipboard.clear();
        assertTrue(clipboard.isEmpty());
        doc.markSaved();
        assertFalse(doc.isModified());
    }

    @Test
    void reemplazarTodoElAudio() throws Exception {
        history.execute(new ReplaceAudioCommand(doc, of(7, 7), "Mezclar"));
        assertArrayEquals(new float[]{7, 7}, current());
        assertEquals("Mezclar", history.peekUndoDescription().orElseThrow());
        history.undo();
        assertArrayEquals(new float[]{1, 2, 3, 4, 5}, current());
    }

    @Test
    void rehacerPegarUsaLoQueSePegoOriginalmente() throws Exception {
        clipboard.set(of(9));
        history.execute(new PasteCommand(doc, clipboard, 0));
        history.undo();
        clipboard.set(of(7, 7, 7)); // el portapapeles cambia entre deshacer y rehacer
        history.redo();
        assertArrayEquals(new float[]{9, 1, 2, 3, 4, 5}, current());
    }

    @Test
    void rehacerCortarNoSobrescribeElPortapapeles() throws Exception {
        history.execute(new CutCommand(doc, clipboard, 0, 1)); // portapapeles = [1]
        history.undo();
        clipboard.set(of(8));
        history.redo();
        assertArrayEquals(new float[]{8}, clipboard.getContent().getChannelData(0));
        assertArrayEquals(new float[]{2, 3, 4, 5}, current());
    }

    @Test
    void unRedoQueFallaNoPierdeElComando() throws Exception {
        EditCommand failsOnSecondRun = new EditCommand() { // clase anónima
            private int runs;

            @Override
            public void execute() throws AudioProcessingException {
                if (++runs > 1) {
                    throw new AudioProcessingException("falla al rehacer");
                }
            }

            @Override
            public void undo() {
            }

            @Override
            public String getDescription() {
                return "Prueba";
            }
        };
        history.execute(failsOnSecondRun);
        history.undo();
        assertThrows(AudioProcessingException.class, history::redo);
        assertTrue(history.canRedo()); // sigue disponible
    }
}
