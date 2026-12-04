package mx.iteso.audioflex.app;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import mx.iteso.audioflex.core.AudioBuffer;

/** Dibuja la forma de onda y permite seleccionar un fragmento arrastrando el mouse. */
public class WaveformView extends Pane {

    private final Canvas canvas = new Canvas();
    private AudioBuffer audio;
    private int anchor;          // frame donde se presionó el mouse
    private int selectionStart;  // en frames
    private int selectionEnd;    // en frames (sin incluir)
    private double playhead = -1; // segundos; -1 = no se dibuja
    private Runnable onSelectionChanged = () -> { };

    public WaveformView() {
        getChildren().add(canvas);
        setPrefHeight(260);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        canvas.widthProperty().addListener(e -> redraw());
        canvas.heightProperty().addListener(e -> redraw());

        canvas.setOnMousePressed(e -> {
            if (audio != null) {
                anchor = frameAt(e.getX());
                select(anchor, anchor);
            }
        });
        canvas.setOnMouseDragged(e -> {
            if (audio != null) {
                int frame = frameAt(e.getX());
                select(Math.min(anchor, frame), Math.max(anchor, frame));
            }
        });
    }

    public void setAudio(AudioBuffer audio) {
        this.audio = audio;
        int max = audio == null ? 0 : audio.getFrameCount();
        select(Math.min(selectionStart, max), Math.min(selectionEnd, max));
    }

    public void select(int start, int end) {
        int max = audio == null ? 0 : audio.getFrameCount();
        selectionStart = Math.max(0, Math.min(start, max));
        selectionEnd = Math.max(selectionStart, Math.min(end, max));
        redraw();
        onSelectionChanged.run();
    }

    public boolean hasSelection() {
        return selectionEnd > selectionStart;
    }

    public int getSelectionStart() {
        return selectionStart;
    }

    public int getSelectionEnd() {
        return selectionEnd;
    }

    public void setPlayhead(double seconds) {
        playhead = seconds;
        redraw();
    }

    public void setOnSelectionChanged(Runnable action) {
        onSelectionChanged = action;
    }

    private int frameAt(double x) {
        double fraction = Math.max(0, Math.min(1, x / canvas.getWidth()));
        return (int) Math.round(fraction * audio.getFrameCount());
    }

    private double xOf(int frame) {
        return audio.isEmpty() ? 0 : (double) frame / audio.getFrameCount() * canvas.getWidth();
    }

    private void redraw() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        double middle = height / 2;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.web("#1e1f26"));
        g.fillRect(0, 0, width, height);

        if (audio == null || audio.isEmpty() || width < 1) {
            g.setFill(Color.GRAY);
            g.fillText("Abre un archivo con Archivo > Abrir…", 20, middle);
            return;
        }

        // Para cada columna de pixeles dibujamos una línea del mínimo al máximo de sus muestras
        g.setStroke(Color.web("#4fc3f7"));
        g.setLineWidth(1);
        double framesPerPixel = audio.getFrameCount() / width;
        for (int x = 0; x < (int) width; x++) {
            int from = (int) (x * framesPerPixel);
            int to = Math.min(audio.getFrameCount(), Math.max(from + 1, (int) ((x + 1) * framesPerPixel)));
            float min = 0;
            float max = 0;
            for (int i = from; i < to; i++) {
                for (int ch = 0; ch < audio.getChannels(); ch++) {
                    min = Math.min(min, audio.getSample(ch, i));
                    max = Math.max(max, audio.getSample(ch, i));
                }
            }
            double top = middle - Math.min(1, max) * middle * 0.95;
            double bottom = middle - Math.max(-1, min) * middle * 0.95;
            g.strokeLine(x + 0.5, top, x + 0.5, Math.max(bottom, top + 1));
        }

        if (hasSelection()) {
            g.setFill(Color.web("#ffffff", 0.18));
            g.fillRect(xOf(selectionStart), 0, xOf(selectionEnd) - xOf(selectionStart), height);
        }
        g.setStroke(Color.web("#ffd54f"));
        g.strokeLine(xOf(selectionStart), 0, xOf(selectionStart), height);
        if (playhead >= 0) {
            double x = xOf(audio.getInfo().secondsToFrames(playhead));
            g.setStroke(Color.web("#ff5252"));
            g.setLineWidth(2);
            g.strokeLine(x, 0, x, height);
        }
    }
}
