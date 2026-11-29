/*
 * =============================================================================
 *  Playlist.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Lista de reproducción: guarda elementos en orden, recuerda cuál es el
 *    actual, permite avanzar/retroceder, mezclar el orden (shuffle), repetir
 *    y reproducir el elemento actual en un AudioPlayer.
 *
 *  Relación con otras clases:
 *    Contiene elementos de tipo T (cualquier Playable: FilePlayable,
 *    BufferPlayable...). Usa AudioPlayer para reproducir.
 *
 *  Conceptos de POO aplicados:
 *    - Genéricos con límite: Playlist<T extends Playable>. El compilador
 *      garantiza que solo entren cosas reproducibles, y quien saca un
 *      elemento recibe su tipo exacto sin hacer cast.
 *    - Colecciones: List<T>, Collections.shuffle, vista no modificable.
 *    - Implementa Iterable<T>: se puede recorrer con for-each.
 *    - Optional<T> para "puede que no haya elemento actual".
 *    - Enum interno (RepeatMode).
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.exceptions.AudioFlexException;
import mx.iteso.audioflex.exceptions.PlaybackException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Lista de reproducción genérica.
 *
 * <pre>{@code
 * Playlist<FilePlayable> lista = new Playlist<>("Demo");
 * lista.add(new FilePlayable(Path.of("samples/tono_440hz.wav")));
 * lista.add(new FilePlayable(Path.of("samples/acorde_estereo.mp3")));
 * lista.playCurrent(player);
 * lista.next();
 * }</pre>
 *
 * @param <T> tipo de los elementos; cualquier clase que implemente {@link Playable}
 */
public class Playlist<T extends Playable> implements Iterable<T> {

    /** Qué pasa al llegar al final de la lista. */
    public enum RepeatMode {
        /** Se detiene al terminar el último elemento. */
        OFF,
        /** Vuelve al primer elemento. */
        ALL,
        /** Repite el elemento actual. */
        ONE
    }

    private final String name;
    private final List<T> items = new ArrayList<>();
    private int currentIndex = -1; // -1 = lista vacía
    private RepeatMode repeatMode = RepeatMode.OFF;

    /**
     * @param name nombre de la lista
     */
    public Playlist(String name) {
        this.name = Objects.requireNonNull(name);
    }

    /** @return nombre de la lista */
    public String getName() {
        return name;
    }

    /**
     * Agrega un elemento al final. Si la lista estaba vacía, se vuelve el actual.
     *
     * @param item elemento a agregar
     */
    public void add(T item) {
        items.add(Objects.requireNonNull(item));
        if (currentIndex < 0) {
            currentIndex = 0;
        }
    }

    /**
     * Quita un elemento.
     *
     * @param item elemento a quitar
     * @return {@code true} si estaba en la lista
     */
    public boolean remove(T item) {
        int index = items.indexOf(item);
        if (index < 0) {
            return false;
        }
        items.remove(index);
        if (items.isEmpty()) {
            currentIndex = -1;
        } else if (index < currentIndex || currentIndex >= items.size()) {
            currentIndex--; // ajustamos para seguir apuntando al mismo elemento
        }
        return true;
    }

    /**
     * Mueve un elemento a otra posición (por ejemplo al arrastrarlo en la interfaz).
     *
     * @param from posición actual
     * @param to   posición nueva
     * @throws IndexOutOfBoundsException si alguna posición no existe
     */
    public void move(int from, int to) {
        T current = getCurrent().orElse(null);
        T item = items.remove(from);
        items.add(to, item);
        if (current != null) {
            currentIndex = items.indexOf(current);
        }
    }

    /** @return el elemento actual, o vacío si la lista no tiene elementos */
    public Optional<T> getCurrent() {
        return currentIndex < 0 ? Optional.empty() : Optional.of(items.get(currentIndex));
    }

    /** @return índice del elemento actual (-1 si la lista está vacía) */
    public int getCurrentIndex() {
        return currentIndex;
    }

    /**
     * Cambia el elemento actual.
     *
     * @param index nuevo índice
     * @throws IndexOutOfBoundsException si no existe
     */
    public void setCurrentIndex(int index) {
        Objects.checkIndex(index, items.size());
        currentIndex = index;
    }

    /**
     * Avanza al siguiente elemento según el modo de repetición.
     *
     * @return el nuevo elemento actual, o vacío si se llegó al final (modo OFF)
     */
    public Optional<T> next() {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        if (repeatMode == RepeatMode.ONE) {
            return getCurrent();
        }
        if (currentIndex + 1 < items.size()) {
            currentIndex++;
            return getCurrent();
        }
        if (repeatMode == RepeatMode.ALL) {
            currentIndex = 0;
            return getCurrent();
        }
        return Optional.empty(); // fin de la lista; el actual no cambia
    }

    /**
     * Retrocede al elemento anterior (en el primero se queda en el primero, o va al
     * último si el modo es ALL).
     *
     * @return el nuevo elemento actual
     */
    public Optional<T> previous() {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        if (currentIndex > 0) {
            currentIndex--;
        } else if (repeatMode == RepeatMode.ALL) {
            currentIndex = items.size() - 1;
        }
        return getCurrent();
    }

    /**
     * Mezcla el orden al azar. El elemento actual sigue siendo el mismo.
     *
     * @param random generador aleatorio (pasarlo permite pruebas repetibles)
     */
    public void shuffle(Random random) {
        T current = getCurrent().orElse(null);
        Collections.shuffle(items, random);
        if (current != null) {
            currentIndex = items.indexOf(current);
        }
    }

    /** @return modo de repetición */
    public RepeatMode getRepeatMode() {
        return repeatMode;
    }

    /** @param repeatMode nuevo modo de repetición */
    public void setRepeatMode(RepeatMode repeatMode) {
        this.repeatMode = Objects.requireNonNull(repeatMode);
    }

    /** @return número de elementos */
    public int size() {
        return items.size();
    }

    /** @return {@code true} si no hay elementos */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** @return vista de solo lectura de los elementos */
    public List<T> getItems() {
        return Collections.unmodifiableList(items);
    }

    /**
     * Carga el elemento actual en el reproductor y empieza a reproducirlo.
     *
     * @param player reproductor a usar
     * @throws PlaybackException  si la lista está vacía o no se puede reproducir
     * @throws IOException        si falla la lectura del archivo
     * @throws AudioFlexException si el formato no está soportado
     */
    public void playCurrent(AudioPlayer player) throws IOException, AudioFlexException {
        T current = getCurrent().orElseThrow(() -> new PlaybackException("La lista \"" + name + "\" está vacía"));
        player.load(current.loadAudio());
        player.play();
    }

    @Override
    public Iterator<T> iterator() {
        return getItems().iterator();
    }

    @Override
    public String toString() {
        return name + " (" + items.size() + " elementos)";
    }
}
