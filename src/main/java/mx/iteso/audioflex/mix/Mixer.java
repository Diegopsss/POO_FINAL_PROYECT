/*
 * =============================================================================
 *  Mixer.java  -  paquete mx.iteso.audioflex.mix
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Combina varias pistas (Track) en un solo audio estéreo: a cada pista le
 *    aplica su volumen, paneo y desfase, suma todas, y al final controla la
 *    saturación según la ClippingStrategy elegida.
 *
 *  Relación con otras clases:
 *    Contiene una lista de Track; usa ClippingStrategy, AudioAnalyzer
 *    (analysis) y NormalizeEffect (effects). Devuelve un AudioBuffer.
 *
 *  Conceptos de POO aplicados:
 *    - Composición/agregación: un Mixer TIENE muchas Track (List<Track>).
 *    - Colecciones: ArrayList y vista de solo lectura.
 *    - Excepciones propias: AudioProcessingException si no hay pistas o los
 *      sample rates no coinciden.
 *    - Enum como estrategia intercambiable (switch sobre ClippingStrategy).
 *    - Encapsulamiento: la lista interna nunca se expone modificable.
 * =============================================================================
 */
package mx.iteso.audioflex.mix;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Mezclador de pistas.
 *
 * <pre>{@code
 * Mixer mixer = new Mixer();
 * mixer.addTrack(new Track("Acorde", acorde, 0.8f, -0.5f, 0.0));  // a la izquierda
 * mixer.addTrack(new Track("Pulsos", pulsos, 1.0f,  0.5f, 0.5));  // a la derecha, medio segundo después
 * AudioBuffer mezcla = mixer.mix();
 * }</pre>
 *
 * <p><b>Cómo funciona:</b> mezclar es simplemente SUMAR las muestras de todas las pistas
 * en cada instante. El resultado siempre es estéreo; las pistas mono se copian a ambos
 * canales (antes de aplicar el paneo).</p>
 */
public class Mixer {

    private final List<Track> tracks = new ArrayList<>();
    private ClippingStrategy clippingStrategy = ClippingStrategy.NORMALIZE;
    private int lastClippedSamples;

    /** Crea un mezclador vacío que normaliza si la mezcla satura. */
    public Mixer() {
    }

    /**
     * Agrega una pista a la mezcla.
     *
     * @param track pista a agregar
     */
    public void addTrack(Track track) {
        tracks.add(Objects.requireNonNull(track, "La pista no puede ser null"));
    }

    /**
     * Quita una pista.
     *
     * @param track pista a quitar
     * @return {@code true} si estaba en la mezcla
     */
    public boolean removeTrack(Track track) {
        return tracks.remove(track);
    }

    /** @return vista de solo lectura de las pistas */
    public List<Track> getTracks() {
        return Collections.unmodifiableList(tracks);
    }

    /** @return la estrategia de saturación actual */
    public ClippingStrategy getClippingStrategy() {
        return clippingStrategy;
    }

    /** @param strategy estrategia de saturación a usar en las siguientes mezclas */
    public void setClippingStrategy(ClippingStrategy strategy) {
        this.clippingStrategy = Objects.requireNonNull(strategy);
    }

    /**
     * Cuántas muestras pasaban de [-1, 1] en la última mezcla ANTES de aplicar la
     * estrategia. Sirve para avisar al usuario que su mezcla saturaba.
     *
     * @return número de muestras saturadas en la última llamada a {@link #mix()}
     */
    public int getLastClippedSamples() {
        return lastClippedSamples;
    }

    /**
     * Combina todas las pistas no silenciadas. La duración sí toma en cuenta las pistas
     * silenciadas (como en cualquier editor multipista: silenciar no acorta la línea de
     * tiempo); si la más larga está silenciada, el final de la mezcla queda en silencio.
     *
     * @return audio estéreo con la mezcla; dura hasta que termina la última pista
     * @throws AudioProcessingException si no hay pistas o tienen sample rates distintos
     */
    public AudioBuffer mix() throws AudioProcessingException {
        if (tracks.isEmpty()) {
            throw new AudioProcessingException("No hay pistas para mezclar");
        }
        int sampleRate = tracks.get(0).getAudio().getSampleRate();
        double endSeconds = 0;
        for (Track track : tracks) {
            if (track.getAudio().getSampleRate() != sampleRate) {
                throw new AudioProcessingException("Todas las pistas deben tener el mismo sample rate. \""
                        + track.getName() + "\" tiene " + track.getAudio().getSampleRate()
                        + " Hz y se esperaban " + sampleRate + " Hz (usa la compresión para convertirla).");
            }
            endSeconds = Math.max(endSeconds, track.getEndSeconds());
        }

        AudioInfo outInfo = new AudioInfo(sampleRate, 2, 16);
        AudioBuffer result = new AudioBuffer(outInfo, outInfo.secondsToFrames(endSeconds));

        for (Track track : tracks) {
            if (!track.isMuted()) {
                addTrackTo(result, track);
            }
        }

        lastClippedSamples = AudioAnalyzer.countClippedSamples(result);
        return applyClippingStrategy(result);
    }

    /** Suma una pista al resultado respetando su desfase, volumen y paneo. */
    private void addTrackTo(AudioBuffer result, Track track) {
        AudioBuffer audio = track.getAudio();
        int offset = result.getInfo().secondsToFrames(track.getOffsetSeconds());
        float leftGain = track.getVolume() * track.getLeftGain();
        float rightGain = track.getVolume() * track.getRightGain();
        boolean isMono = audio.getChannelCount() == 1;

        for (int i = 0; i < audio.getFrameCount(); i++) {
            int target = offset + i;
            if (target >= result.getFrameCount()) {
                break; // por redondeo, el último frame puede quedar fuera
            }
            float left = audio.getSample(0, i);
            float right = isMono ? left : audio.getSample(1, i);
            result.setSample(0, target, result.getSample(0, target) + left * leftGain);
            result.setSample(1, target, result.getSample(1, target) + right * rightGain);
        }
    }

    private AudioBuffer applyClippingStrategy(AudioBuffer mixed) {
        switch (clippingStrategy) {
            case HARD_CLIP:
                for (int ch = 0; ch < mixed.getChannelCount(); ch++) {
                    for (int i = 0; i < mixed.getFrameCount(); i++) {
                        mixed.setSample(ch, i, SampleConverter.clamp(mixed.getSample(ch, i)));
                    }
                }
                return mixed;
            case NORMALIZE:
                return AudioAnalyzer.peak(mixed) > 1f ? new NormalizeEffect(1f).apply(mixed) : mixed;
            case NONE:
            default:
                return mixed;
        }
    }
}
