/*
 * =============================================================================
 *  WaveformData.java  -  paquete mx.iteso.audioflex.analysis
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Prepara los datos para DIBUJAR la forma de onda. Un audio de 3 segundos
 *    tiene 132,300 muestras, pero la pantalla solo tiene ~1000 pixeles de
 *    ancho; esta clase agrupa las muestras por columna y guarda el mínimo y el
 *    máximo de cada grupo, que es justo lo que se dibuja (una línea vertical
 *    de min a max por cada pixel).
 *
 *  Relación con otras clases:
 *    Se crea a partir de un AudioBuffer (core). La usa WaveformView (app)
 *    para pintar en un Canvas.
 *
 *  Conceptos de POO aplicados:
 *    - Clase inmutable (final, atributos final, copias defensivas).
 *    - Método fábrica static (of) en lugar de constructor público.
 *    - Sobrecarga: of(buffer, columnas) y of(buffer, inicio, fin, columnas).
 *    - Separación de responsabilidades: calcula los datos pero NO dibuja
 *      (así se puede probar sin interfaz gráfica).
 * =============================================================================
 */
package mx.iteso.audioflex.analysis;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Arrays;

/**
 * Resumen min/max de un audio para dibujar su forma de onda.
 *
 * <p>Los canales se combinan: para cada columna se toma el mínimo y el máximo entre
 * todos los canales.</p>
 */
public final class WaveformData {

    private final float[] mins;
    private final float[] maxs;
    private final int startFrame;
    private final int endFrame;

    private WaveformData(float[] mins, float[] maxs, int startFrame, int endFrame) {
        this.mins = mins;
        this.maxs = maxs;
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    /**
     * Calcula la forma de onda de todo el audio.
     *
     * @param buffer  audio a resumir
     * @param columns número de columnas (normalmente el ancho en pixeles)
     * @return los datos de la forma de onda
     */
    public static WaveformData of(AudioBuffer buffer, int columns) {
        return of(buffer, 0, buffer.getFrameCount(), columns);
    }

    /**
     * Calcula la forma de onda de un fragmento (para hacer zoom).
     *
     * @param buffer     audio a resumir
     * @param startFrame primer frame visible
     * @param endFrame   último frame visible (excluido)
     * @param columns    número de columnas (mayor que 0)
     * @return los datos de la forma de onda
     * @throws IllegalArgumentException si columns no es positivo o el rango no es válido
     */
    public static WaveformData of(AudioBuffer buffer, int startFrame, int endFrame, int columns) {
        if (columns <= 0) {
            throw new IllegalArgumentException("El número de columnas debe ser positivo: " + columns);
        }
        if (startFrame < 0 || endFrame > buffer.getFrameCount() || startFrame > endFrame) {
            throw new IllegalArgumentException("Rango inválido: [" + startFrame + ", " + endFrame + ")");
        }
        float[] mins = new float[columns];
        float[] maxs = new float[columns];
        double framesPerColumn = (double) (endFrame - startFrame) / columns;

        for (int col = 0; col < columns; col++) {
            int from = startFrame + (int) Math.floor(col * framesPerColumn);
            int to = startFrame + (int) Math.floor((col + 1) * framesPerColumn);
            to = Math.max(to, from + 1);           // cada columna mira al menos un frame
            to = Math.min(to, endFrame);
            float min = 0f;
            float max = 0f;
            for (int i = from; i < to; i++) {
                for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
                    float s = buffer.getSample(ch, i);
                    min = Math.min(min, s);
                    max = Math.max(max, s);
                }
            }
            mins[col] = min;
            maxs[col] = max;
        }
        return new WaveformData(mins, maxs, startFrame, endFrame);
    }

    /** @return número de columnas */
    public int getColumnCount() {
        return mins.length;
    }

    /**
     * Mínimo de la columna. Por diseño nunca es mayor que 0 (y {@link #getMax} nunca es
     * menor que 0): así cada línea dibujada siempre toca el eje central, como en cualquier
     * editor de audio, aunque la columna solo tenga valores positivos o solo negativos.
     *
     * @param column índice de la columna
     * @return mínimo de esa columna, o 0 si todas sus muestras son positivas
     */
    public float getMin(int column) {
        return mins[column];
    }

    /**
     * @param column índice de la columna
     * @return máximo de esa columna, o 0 si todas sus muestras son negativas (ver {@link #getMin})
     */
    public float getMax(int column) {
        return maxs[column];
    }

    /** @return copia de todos los mínimos */
    public float[] getMins() {
        return Arrays.copyOf(mins, mins.length);
    }

    /** @return copia de todos los máximos */
    public float[] getMaxs() {
        return Arrays.copyOf(maxs, maxs.length);
    }

    /** @return primer frame representado */
    public int getStartFrame() {
        return startFrame;
    }

    /** @return frame donde termina lo representado (excluido) */
    public int getEndFrame() {
        return endFrame;
    }
}
