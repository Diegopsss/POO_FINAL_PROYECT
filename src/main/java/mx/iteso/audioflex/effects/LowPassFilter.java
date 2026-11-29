/*
 * =============================================================================
 *  LowPassFilter.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Filtro paso-bajas: deja pasar los sonidos graves y atenúa los agudos que
 *    están por encima de una frecuencia de corte. Suena "apagado", como música
 *    escuchada a través de una pared.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect. Es el complemento de HighPassFilter. También lo
 *    usa AudioCompressor antes de bajar el sample rate (anti-aliasing).
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de process()/toString().
 *    - Encapsulamiento y validación en el constructor.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Filtro paso-bajas de primer orden (el equivalente digital de un circuito RC).
 *
 * <p><b>Cómo funciona:</b> cada muestra de salida se acerca a la de entrada solo una
 * fracción {@code alpha} del camino:</p>
 * <pre>
 *     salida[i] = salida[i-1] + alpha * (entrada[i] - salida[i-1])
 * </pre>
 * <p>Es como un promedio que "suaviza" la señal: los cambios lentos (graves) alcanzan a
 * seguirse, pero los cambios rápidos (agudos) se aplanan. Con
 * {@code RC = 1 / (2*PI*corte)} y {@code dt = 1 / sampleRate}, se usa
 * {@code alpha = dt / (RC + dt)}. Es un filtro suave: en la frecuencia de corte el volumen
 * ya baja a ~70% (-3 dB), y muy por encima del corte cae a la mitad (-6 dB) cada vez que
 * la frecuencia se duplica (cada "octava").</p>
 */
public class LowPassFilter extends AbstractEffect {

    private final double cutoffHz;

    /**
     * @param cutoffHz frecuencia de corte en Hz (mayor que 0)
     * @throws IllegalArgumentException si no es positiva
     */
    public LowPassFilter(double cutoffHz) {
        super("Filtro paso-bajas");
        if (cutoffHz <= 0) {
            throw new IllegalArgumentException("La frecuencia de corte debe ser positiva: " + cutoffHz);
        }
        this.cutoffHz = cutoffHz;
    }

    /** @return frecuencia de corte en Hz */
    public double getCutoffHz() {
        return cutoffHz;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        double rc = 1.0 / (2 * Math.PI * cutoffHz);
        double dt = 1.0 / copy.getSampleRate();
        float alpha = (float) (dt / (rc + dt));

        for (int ch = 0; ch < copy.getChannelCount(); ch++) {
            float previousOutput = copy.getSample(ch, 0);
            for (int i = 1; i < copy.getFrameCount(); i++) {
                float output = previousOutput + alpha * (copy.getSample(ch, i) - previousOutput);
                copy.setSample(ch, i, output);
                previousOutput = output;
            }
        }
        return copy;
    }

    @Override
    public String toString() {
        return String.format("%s %.0f Hz", getName(), cutoffHz);
    }
}
