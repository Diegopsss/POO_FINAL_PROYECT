/*
 * =============================================================================
 *  HighPassFilter.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Filtro paso-altas: deja pasar los sonidos agudos y atenúa los graves que
 *    están por debajo de una frecuencia de corte. Suena "delgado", como una
 *    radio vieja o un teléfono.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect. Es el complemento de LowPassFilter.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de process()/toString().
 *    - Encapsulamiento y validación en el constructor.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Filtro paso-altas de primer orden.
 *
 * <p><b>Cómo funciona:</b> la salida reacciona a los <i>cambios</i> de la entrada
 * ({@code entrada[i] - entrada[i-1]}) y va "olvidando" el valor anterior:</p>
 * <pre>
 *     salida[i] = alpha * (salida[i-1] + entrada[i] - entrada[i-1])
 * </pre>
 * <p>Los sonidos graves cambian lento, así que su diferencia entre muestras es pequeña y
 * se atenúan; los agudos cambian rápido y pasan casi completos. Con
 * {@code RC = 1 / (2*PI*corte)}, se usa {@code alpha = RC / (RC + dt)}.</p>
 */
public class HighPassFilter extends AbstractEffect {

    private final double cutoffHz;

    /**
     * @param cutoffHz frecuencia de corte en Hz (mayor que 0)
     * @throws IllegalArgumentException si no es positiva
     */
    public HighPassFilter(double cutoffHz) {
        super("Filtro paso-altas");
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
        float alpha = (float) (rc / (rc + dt));

        for (int ch = 0; ch < copy.getChannelCount(); ch++) {
            float previousInput = copy.getSample(ch, 0);
            float previousOutput = 0f; // empezamos en 0: un valor constante (DC) se elimina
            copy.setSample(ch, 0, 0f);
            for (int i = 1; i < copy.getFrameCount(); i++) {
                float input = copy.getSample(ch, i); // leemos ANTES de sobrescribir
                float output = alpha * (previousOutput + input - previousInput);
                copy.setSample(ch, i, output);
                previousInput = input;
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
