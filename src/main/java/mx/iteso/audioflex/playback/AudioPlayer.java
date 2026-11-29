/*
 * =============================================================================
 *  AudioPlayer.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Reproduce un AudioBuffer por las bocinas con controles de reproducir,
 *    pausar, detener, buscar (seek) y volumen. El sonido se envía en un HILO
 *    aparte para que la interfaz gráfica no se congele mientras suena.
 *
 *  Relación con otras clases:
 *    Recibe un AudioBuffer (core), usa SampleConverter para pasarlo a bytes,
 *    avisa a los PlaybackListener y lanza PlaybackException. La usan la app
 *    JavaFX, DemoConsola y Playlist.
 *
 *  Conceptos de POO aplicados:
 *    - Hilos (Thread): la reproducción corre en un hilo "trabajador".
 *    - Sincronización: synchronized, wait()/notifyAll() y variables volatile
 *      para que los dos hilos (interfaz y reproducción) se coordinen.
 *    - Patrón Observer: lista de PlaybackListener que reciben avisos.
 *    - Interfaz AutoCloseable: se puede usar en try-with-resources.
 *    - Enum (PlaybackState) para el estado; encapsulamiento de todo el estado
 *      interno; excepciones propias (PlaybackException).
 *    - Colecciones concurrentes: CopyOnWriteArrayList.
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;
import mx.iteso.audioflex.exceptions.PlaybackException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reproductor de audio basado en {@link SourceDataLine} de Java Sound.
 *
 * <p><b>Cómo funciona:</b> una {@code SourceDataLine} es un "tubo" hacia la tarjeta de
 * sonido. El hilo de reproducción toma pedacitos del buffer (unos 46 ms), les aplica el
 * volumen, los convierte a bytes de 16 bits y los escribe en el tubo. {@code write()} se
 * bloquea si el tubo está lleno, por eso no puede ejecutarse en el hilo de la interfaz.</p>
 *
 * <p><b>Comunicación entre hilos:</b> los métodos públicos ({@code play}, {@code pause},
 * {@code stop}) solo cambian el estado; el hilo de reproducción lo revisa antes de enviar
 * cada pedacito. Para no consumir CPU durante la pausa, el hilo se duerme con
 * {@code lock.wait()} hasta que {@code play()} o {@code stop()} lo despiertan con
 * {@code notifyAll()}.</p>
 *
 * <pre>{@code
 * try (AudioPlayer player = new AudioPlayer()) {
 *     player.load(audio);
 *     player.play();
 *     Thread.sleep(2000);   // escuchar 2 segundos
 * }                         // close() detiene la reproducción
 * }</pre>
 */
public class AudioPlayer implements AutoCloseable {

    /** Crea un reproductor detenido, sin audio cargado y con volumen al 100%. */
    public AudioPlayer() {
    }

    /** Tamaño de cada pedacito que se envía a la tarjeta (2048 frames ~ 46 ms a 44.1 kHz). */
    private static final int CHUNK_FRAMES = 2048;

    /** Objeto que usan ambos hilos para sincronizarse. */
    private final Object lock = new Object();

    /** Observadores. CopyOnWriteArrayList permite recorrerla mientras otro hilo la modifica. */
    private final List<PlaybackListener> listeners = new CopyOnWriteArrayList<>();

    private AudioBuffer buffer;
    private Thread playbackThread;
    /** Línea de salida abierta mientras se reproduce (null si está detenido). */
    private volatile SourceDataLine activeLine;

    // volatile: garantiza que si un hilo cambia el valor, el otro hilo lo vea de inmediato.
    private volatile PlaybackState state = PlaybackState.STOPPED;
    private volatile int positionFrame;
    private volatile float volume = 1.0f;

    // ------------------------------------------------------------------ controles

    /**
     * Carga un audio para reproducir. Si había algo sonando, se detiene.
     *
     * @param audio audio a reproducir; no puede ser null
     */
    public void load(AudioBuffer audio) {
        Objects.requireNonNull(audio, "El audio no puede ser null");
        stop();
        synchronized (lock) {
            this.buffer = audio;
            this.positionFrame = 0;
        }
    }

    /**
     * Empieza a reproducir desde la posición actual, o reanuda si estaba en pausa.
     * Si ya está reproduciendo, no hace nada.
     *
     * @throws PlaybackException si no hay audio cargado o no se pudo abrir la salida de sonido
     */
    public void play() throws PlaybackException {
        synchronized (lock) {
            if (buffer == null) {
                throw new PlaybackException("No hay audio cargado. Usa load() antes de play().");
            }
            if (state == PlaybackState.PLAYING) {
                return;
            }
            if (state == PlaybackState.PAUSED) {
                changeState(PlaybackState.PLAYING);
                lock.notifyAll(); // despierta al hilo que estaba esperando en pausa
                return;
            }
            // Estado STOPPED: hay que abrir la línea y crear un hilo nuevo.
            if (positionFrame >= buffer.getFrameCount()) {
                positionFrame = 0;
            }
            SourceDataLine line = openLine(buffer.getInfo());
            changeState(PlaybackState.PLAYING);
            playbackThread = new Thread(() -> runPlayback(line), "AudioFlex-Player");
            playbackThread.setDaemon(true); // no impide que el programa termine
            playbackThread.start();
        }
    }

    /** Pausa la reproducción (conservando la posición). Si no estaba sonando, no hace nada. */
    public void pause() {
        synchronized (lock) {
            if (state == PlaybackState.PLAYING) {
                changeState(PlaybackState.PAUSED);
            }
        }
    }

    /**
     * Detiene la reproducción y regresa la posición al inicio. Espera a que el hilo de
     * reproducción termine antes de regresar.
     */
    public void stop() {
        Thread worker;
        synchronized (lock) {
            positionFrame = 0;
            if (state == PlaybackState.STOPPED) {
                return;
            }
            changeState(PlaybackState.STOPPED);
            lock.notifyAll(); // por si el hilo estaba dormido en pausa
            worker = playbackThread;
        }
        // Esperamos FUERA del synchronized: el hilo necesita el lock para terminar.
        if (worker != null && worker != Thread.currentThread()) {
            try {
                worker.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Mueve la posición de reproducción. Funciona en cualquier estado.
     *
     * @param seconds posición en segundos; se ajusta al rango válido
     */
    public void seek(double seconds) {
        synchronized (lock) {
            if (buffer != null) {
                int frame = buffer.getInfo().secondsToFrames(Math.max(0, seconds));
                positionFrame = Math.min(frame, buffer.getFrameCount());
            }
        }
    }

    /** Detiene la reproducción. Permite usar el reproductor en try-with-resources. */
    @Override
    public void close() {
        stop();
    }

    // ------------------------------------------------------------------ propiedades

    /**
     * Cambia el volumen de reproducción (no modifica el audio cargado).
     *
     * @param volume valor entre 0.0 (silencio) y 1.0 (volumen original)
     * @throws IllegalArgumentException si está fuera de rango
     */
    public void setVolume(float volume) {
        if (volume < 0f || volume > 1f) {
            throw new IllegalArgumentException("El volumen debe estar entre 0 y 1: " + volume);
        }
        this.volume = volume;
    }

    /** @return volumen actual entre 0 y 1 */
    public float getVolume() {
        return volume;
    }

    /** @return estado actual del reproductor */
    public PlaybackState getState() {
        return state;
    }

    /** @return el audio cargado, o null si no hay ninguno */
    public AudioBuffer getBuffer() {
        return buffer;
    }

    /**
     * Posición de lo que se está ESCUCHANDO. {@code positionFrame} cuenta lo que ya se
     * envió a la línea, pero una parte sigue esperando en su buffer interno; la restamos
     * para que el cursor de la interfaz coincida con el sonido.
     *
     * @return posición actual en segundos
     */
    public double getPositionSeconds() {
        AudioBuffer current = buffer;
        if (current == null) {
            return 0;
        }
        int frame = positionFrame;
        SourceDataLine line = activeLine;
        if (line != null) {
            int pendingFrames = (line.getBufferSize() - line.available()) / line.getFormat().getFrameSize();
            frame = Math.max(0, frame - pendingFrames);
        }
        return current.getInfo().framesToSeconds(frame);
    }

    /** @return duración del audio cargado en segundos (0 si no hay audio) */
    public double getDurationSeconds() {
        AudioBuffer current = buffer;
        return current == null ? 0 : current.getDurationSeconds();
    }

    /**
     * Registra un observador.
     *
     * @param listener observador a agregar
     */
    public void addListener(PlaybackListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Quita un observador.
     *
     * @param listener observador a quitar
     */
    public void removeListener(PlaybackListener listener) {
        listeners.remove(listener);
    }

    // ------------------------------------------------------------------ internos

    /** Cambia el estado y avisa a los observadores. Debe llamarse con el lock tomado. */
    private void changeState(PlaybackState newState) {
        state = newState;
        for (PlaybackListener listener : listeners) {
            listener.onStateChanged(newState);
        }
    }

    /**
     * Abre la salida de audio. Siempre reproducimos en 16 bits porque es el formato que
     * aceptan todas las tarjetas de sonido, sin importar cómo venía el archivo.
     */
    private SourceDataLine openLine(AudioInfo info) throws PlaybackException {
        AudioFormat format = info.withBitsPerSample(16).toAudioFormat();
        try {
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            // Buffer interno de la línea = 4 pedacitos (~190 ms). Si fuera más grande, la
            // posición que reportamos (lo ya enviado) se adelantaría a lo que realmente suena.
            line.open(format, CHUNK_FRAMES * 4 * format.getFrameSize());
            return line;
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            throw new PlaybackException("No se pudo abrir la salida de audio para " + info, e);
        }
    }

    /** Código que ejecuta el hilo de reproducción. */
    private void runPlayback(SourceDataLine line) {
        boolean finishedNormally = false;
        activeLine = line;
        line.start();
        try {
            while (true) {
                AudioBuffer current;
                int start;
                int end;
                synchronized (lock) {
                    // Si está en pausa, detenemos la línea y dormimos hasta que nos despierten.
                    if (state == PlaybackState.PAUSED) {
                        line.stop();
                        while (state == PlaybackState.PAUSED) {
                            lock.wait();
                        }
                        line.start();
                    }
                    if (state == PlaybackState.STOPPED) {
                        break;
                    }
                    current = buffer;
                    start = positionFrame;
                    if (start >= current.getFrameCount()) {
                        finishedNormally = true;
                        break;
                    }
                    end = Math.min(start + CHUNK_FRAMES, current.getFrameCount());
                    positionFrame = end;
                }
                // write() puede bloquearse; por eso se hace fuera del synchronized.
                byte[] chunk = toPlaybackBytes(current, start, end);
                line.write(chunk, 0, chunk.length);
                double seconds = getPositionSeconds();
                for (PlaybackListener listener : listeners) {
                    listener.onPositionChanged(seconds);
                }
            }
            if (finishedNormally) {
                line.drain(); // espera a que suene lo que quedaba en el tubo
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            activeLine = null;
            line.stop();
            line.flush();
            line.close();
            synchronized (lock) {
                if (finishedNormally) {
                    positionFrame = 0;
                    changeState(PlaybackState.STOPPED);
                }
            }
        }
    }

    /** Toma los frames [start, end), les aplica el volumen y los pasa a bytes de 16 bits. */
    private byte[] toPlaybackBytes(AudioBuffer source, int start, int end) {
        int channels = source.getChannelCount();
        float[][] chunk = new float[channels][end - start];
        float currentVolume = volume;
        for (int ch = 0; ch < channels; ch++) {
            for (int i = 0; i < chunk[ch].length; i++) {
                chunk[ch][i] = source.getSample(ch, start + i) * currentVolume;
            }
        }
        return SampleConverter.samplesToBytes(chunk, source.getInfo().withBitsPerSample(16));
    }
}
