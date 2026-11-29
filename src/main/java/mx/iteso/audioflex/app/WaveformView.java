/*
 * =============================================================================
 *  WaveformView.java  -  paquete mx.iteso.audioflex.app
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Componente gráfico que DIBUJA la forma de onda del audio y permite
 *    seleccionar un fragmento arrastrando el mouse. También dibuja el cursor
 *    (dónde se pegaría) y la línea roja de reproducción.
 *
 *  Relación con otras clases:
 *    Usa WaveformData (analysis) para saber qué dibujar en cada columna de
 *    pixeles. AudioFlexApp lo coloca en la ventana y le pregunta la selección
 *    antes de recortar, cortar, aplicar efectos, etc.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende Region de JavaFX y sobrescribe layoutChildren() y
 *      computePrefHeight() para adaptarse al tamaño de la ventana.
 *    - Composición: contiene un Canvas.
 *    - Eventos/lambdas: manejadores de mouse (setOnMousePressed...).
 *    - Callback: Runnable que se ejecuta cuando cambia la selección.
 *    - Encapsulamiento: la selección solo se cambia con el mouse o con métodos
 *      públicos que validan.
 * =============================================================================
 */
package mx.iteso.audioflex.app;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import mx.iteso.audioflex.analysis.WaveformData;
import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Vista de la forma de onda con selección por mouse.
 *
 * <ul>
 *   <li><b>Clic:</b> coloca el cursor (posición donde se pega).</li>
 *   <li><b>Arrastrar:</b> selecciona un fragmento.</li>
 * </ul>
 */
public class WaveformView extends Region {

    private static final Color BACKGROUND = Color.web("#1e1f26");
    private static final Color WAVE = Color.web("#4fc3f7");
    private static final Color CENTER_LINE = Color.web("#3a3c48");
    private static final Color SELECTION = Color.web("#ffffff", 0.18);
    private static final Color CURSOR = Color.web("#ffd54f");
    private static final Color PLAYHEAD = Color.web("#ff5252");

    private final Canvas canvas = new Canvas();
    private AudioBuffer buffer;
    private int anchorFrame;            // donde se presionó el mouse
    private int selectionStart;         // en frames
    private int selectionEnd;           // en frames (excluido); igual a start = solo cursor
    private double playheadSeconds = -1;
    private Runnable onSelectionChanged = () -> { };

    /** Crea la vista vacía ("Abre un archivo..."). */
    public WaveformView() {
        getChildren().add(canvas);
        setMinHeight(120);
        canvas.setOnMousePressed(this::onMousePressed);
        canvas.setOnMouseDragged(this::onMouseDragged);
    }

    // ------------------------------------------------------------------ API pública

    /**
     * Cambia el audio mostrado. La selección se ajusta para que siga siendo válida.
     *
     * @param newBuffer audio a dibujar (null para dejar la vista vacía)
     */
    public void setBuffer(AudioBuffer newBuffer) {
        this.buffer = newBuffer;
        int max = newBuffer == null ? 0 : newBuffer.getFrameCount();
        selectionStart = Math.min(selectionStart, max);
        selectionEnd = Math.min(selectionEnd, max);
        redraw();
        onSelectionChanged.run();
    }

    /**
     * Mueve la línea de reproducción.
     *
     * @param seconds posición en segundos; negativo para ocultarla
     */
    public void setPlayheadSeconds(double seconds) {
        this.playheadSeconds = seconds;
        redraw();
    }

    /**
     * Selecciona un rango por código (por ejemplo "Seleccionar todo").
     *
     * @param start inicio en frames
     * @param end   fin en frames (excluido)
     */
    public void select(int start, int end) {
        if (buffer == null) {
            return;
        }
        int max = buffer.getFrameCount();
        selectionStart = Math.max(0, Math.min(start, max));
        selectionEnd = Math.max(selectionStart, Math.min(end, max));
        redraw();
        onSelectionChanged.run();
    }

    /** Quita la selección y deja el cursor al inicio. */
    public void clearSelection() {
        select(0, 0);
    }

    /** @return {@code true} si hay un fragmento seleccionado (no solo un cursor) */
    public boolean hasSelection() {
        return selectionEnd > selectionStart;
    }

    /** @return inicio de la selección (o posición del cursor), en frames */
    public int getSelectionStart() {
        return selectionStart;
    }

    /** @return fin de la selección (excluido), en frames */
    public int getSelectionEnd() {
        return selectionEnd;
    }

    /** @param callback código a ejecutar cada vez que cambia la selección */
    public void setOnSelectionChanged(Runnable callback) {
        this.onSelectionChanged = callback == null ? () -> { } : callback;
    }

    // ------------------------------------------------------------------ mouse

    private void onMousePressed(MouseEvent e) {
        if (buffer == null) {
            return;
        }
        anchorFrame = frameAt(e.getX());
        select(anchorFrame, anchorFrame);
    }

    private void onMouseDragged(MouseEvent e) {
        if (buffer == null) {
            return;
        }
        int frame = frameAt(e.getX());
        // Se puede arrastrar hacia la izquierda o la derecha del punto inicial.
        select(Math.min(anchorFrame, frame), Math.max(anchorFrame, frame));
    }

    /** Convierte una coordenada x (pixeles) a un frame del audio. */
    private int frameAt(double x) {
        double fraction = Math.max(0, Math.min(1, x / canvas.getWidth()));
        return (int) Math.round(fraction * buffer.getFrameCount());
    }

    /** Convierte un frame a coordenada x (pixeles). */
    private double xOf(int frame) {
        return buffer.getFrameCount() == 0 ? 0 : (double) frame / buffer.getFrameCount() * canvas.getWidth();
    }

    // ------------------------------------------------------------------ dibujo

    /** JavaFX llama a este método cuando la región cambia de tamaño. */
    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        redraw();
    }

    @Override
    protected double computePrefHeight(double width) {
        return 260;
    }

    private void redraw() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(BACKGROUND);
        g.fillRect(0, 0, width, height);

        double middle = height / 2;
        g.setStroke(CENTER_LINE);
        g.strokeLine(0, middle, width, middle);

        if (buffer == null || buffer.isEmpty() || width < 1) {
            g.setFill(Color.GRAY);
            g.fillText("Abre un archivo con Archivo > Abrir…", 20, middle - 10);
            return;
        }

        // Una línea vertical por columna de pixeles, del mínimo al máximo de esa zona.
        WaveformData data = WaveformData.of(buffer, (int) width);
        g.setStroke(WAVE);
        g.setLineWidth(1);
        double scale = middle * 0.95;
        for (int x = 0; x < data.getColumnCount(); x++) {
            double top = middle - Math.min(1, data.getMax(x)) * scale;
            double bottom = middle - Math.max(-1, data.getMin(x)) * scale;
            g.strokeLine(x + 0.5, top, x + 0.5, Math.max(bottom, top + 1));
        }

        if (hasSelection()) {
            double x1 = xOf(selectionStart);
            g.setFill(SELECTION);
            g.fillRect(x1, 0, xOf(selectionEnd) - x1, height);
        }
        g.setStroke(CURSOR);
        g.strokeLine(xOf(selectionStart) + 0.5, 0, xOf(selectionStart) + 0.5, height);

        if (playheadSeconds >= 0) {
            double x = xOf(buffer.getInfo().secondsToFrames(playheadSeconds));
            g.setStroke(PLAYHEAD);
            g.setLineWidth(2);
            g.strokeLine(x, 0, x, height);
        }
    }
}
