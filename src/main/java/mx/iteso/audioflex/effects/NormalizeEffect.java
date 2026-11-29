/*
 * =============================================================================
 *  NormalizeEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Ajusta el volumen para que el pico más alto quede exactamente en un nivel
 *    objetivo (por defecto 0.98, casi el máximo). Sirve para que un audio muy
 *    bajito se escuche fuerte sin llegar a saturar.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect. Usa AudioAnalyzer.peak() para medir y reutiliza
 *    GainEffect para aplicar el cambio (composición).
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura.
 *    - Composición/reutilización: delega la multiplicación a GainEffect.
 *    - Sobrecarga de constructores (objetivo por defecto o elegido).
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Normalización por pico.
 */
public class NormalizeEffect extends AbstractEffect {

    /** Nivel objetivo por defecto: 0.98 (≈ -0.2 dBFS), deja un pequeño margen. */
    public static final float DEFAULT_TARGET_PEAK = 0.98f;

    private final float targetPeak;

    /** Normaliza al nivel por defecto ({@value #DEFAULT_TARGET_PEAK}). */
    public NormalizeEffect() {
        this(DEFAULT_TARGET_PEAK);
    }

    /**
     * @param targetPeak pico deseado, entre 0 (exclusivo) y 1
     * @throws IllegalArgumentException si está fuera de rango
     */
    public NormalizeEffect(float targetPeak) {
        super("Normalizar");
        if (targetPeak <= 0 || targetPeak > 1) {
            throw new IllegalArgumentException("El pico objetivo debe estar entre 0 y 1: " + targetPeak);
        }
        this.targetPeak = targetPeak;
    }

    /** @return pico objetivo */
    public float getTargetPeak() {
        return targetPeak;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        float currentPeak = AudioAnalyzer.peak(copy);
        if (currentPeak == 0f) {
            return copy; // silencio: no hay nada que normalizar (evitamos dividir entre 0)
        }
        // Si el pico es 0.25 y queremos 0.98, hay que multiplicar todo por 0.98 / 0.25 = 3.92
        return new GainEffect(targetPeak / currentPeak).apply(copy);
    }

    @Override
    public String toString() {
        return String.format("%s a %.2f", getName(), targetPeak);
    }
}
