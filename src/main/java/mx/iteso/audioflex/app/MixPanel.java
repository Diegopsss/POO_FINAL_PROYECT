/*
 * =============================================================================
 *  MixPanel.java  -  paquete mx.iteso.audioflex.app
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Pestaña "Mezcla" de la aplicación: permite combinar el audio abierto
 *    (pista 1) con otro archivo (pista 2), ajustando volumen, paneo y desfase
 *    de cada una, y elegir cómo controlar la saturación.
 *
 *  Relación con otras clases:
 *    Usa Track, Mixer y ClippingStrategy (mix), AudioIOFactory (io) y
 *    Resampler (core). No modifica el documento directamente: entrega el
 *    resultado a AudioFlexApp por medio de un callback (Consumer), y la app
 *    lo aplica con un ReplaceAudioCommand para poder deshacerlo.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende VBox (un contenedor de JavaFX).
 *    - Composición: está formado por controles (Slider, ComboBox, Button...).
 *    - Interfaces funcionales como parámetros (Supplier, Consumer): el panel
 *      no conoce a AudioFlexApp, solo "pide" el audio y "avisa" el resultado.
 *      Esto reduce el acoplamiento entre clases.
 *    - Manejo de excepciones mostrando mensajes al usuario.
 * =============================================================================
 */
package mx.iteso.audioflex.app;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.Resampler;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.mix.ClippingStrategy;
import mx.iteso.audioflex.mix.Mixer;
import mx.iteso.audioflex.mix.Track;

import java.io.File;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Panel de mezcla de dos pistas.
 */
public class MixPanel extends VBox {

    private final Supplier<AudioBuffer> currentAudio;
    private final Consumer<AudioBuffer> onMixed;
    private final Consumer<String> onMessage;

    private final Slider volume1 = slider(0, Track.MAX_VOLUME, 1);
    private final Slider pan1 = slider(-1, 1, 0);
    private final Slider volume2 = slider(0, Track.MAX_VOLUME, 1);
    private final Slider pan2 = slider(-1, 1, 0);
    private final Slider offset2 = slider(0, 10, 0);
    private final ComboBox<ClippingStrategy> clipping = new ComboBox<>();
    private final Label secondFileLabel = new Label("(ninguno)");
    private AudioBuffer secondAudio;

    /**
     * @param currentAudio proveedor del audio abierto (pista 1)
     * @param onMixed      qué hacer con el resultado de la mezcla
     * @param onMessage    cómo mostrar mensajes al usuario (barra de estado)
     */
    public MixPanel(Supplier<AudioBuffer> currentAudio, Consumer<AudioBuffer> onMixed, Consumer<String> onMessage) {
        this.currentAudio = currentAudio;
        this.onMixed = onMixed;
        this.onMessage = onMessage;

        clipping.getItems().addAll(ClippingStrategy.values());
        clipping.setValue(ClippingStrategy.NORMALIZE);

        Button chooseButton = new Button("Elegir archivo…");
        chooseButton.setOnAction(e -> chooseSecondFile());
        Button mixButton = new Button("Mezclar y reemplazar");
        mixButton.setDefaultButton(true);
        mixButton.setOnAction(e -> mix());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(6);
        int row = 0;
        grid.addRow(row++, new Label("Pista 1 (audio abierto)"));
        grid.addRow(row++, new Label("Volumen"), volume1, new Label("Paneo (izq ↔ der)"), pan1);
        grid.addRow(row++, new Label("Pista 2"), chooseButton, secondFileLabel);
        grid.addRow(row++, new Label("Volumen"), volume2, new Label("Paneo (izq ↔ der)"), pan2);
        grid.addRow(row++, new Label("Empieza en (s)"), offset2);
        grid.addRow(row, new Label("Si satura"), clipping, mixButton);

        getChildren().add(grid);
        setPadding(new Insets(10));
    }

    private static Slider slider(double min, double max, double value) {
        Slider s = new Slider(min, max, value);
        s.setShowTickLabels(true);
        s.setMajorTickUnit((max - min) / 4);
        s.setPrefWidth(180);
        return s;
    }

    private void chooseSecondFile() {
        FileChooser chooser = AudioFlexApp.createAudioFileChooser("Elegir la segunda pista");
        Window window = getScene() == null ? null : getScene().getWindow();
        File file = chooser.showOpenDialog(window);
        if (file == null) {
            return;
        }
        try {
            secondAudio = AudioIOFactory.read(file.toPath());
            secondFileLabel.setText(file.getName() + " (" + String.format("%.2f s", secondAudio.getDurationSeconds()) + ")");
        } catch (Exception ex) {
            AudioFlexApp.showError("No se pudo abrir la segunda pista", ex);
        }
    }

    private void mix() {
        AudioBuffer first = currentAudio.get();
        if (first == null) {
            onMessage.accept("Primero abre un archivo (será la pista 1).");
            return;
        }
        if (secondAudio == null) {
            onMessage.accept("Elige el archivo de la pista 2.");
            return;
        }
        try {
            // Si la pista 2 tiene otro sample rate, la convertimos para que se puedan mezclar.
            AudioBuffer second = secondAudio;
            if (second.getSampleRate() != first.getSampleRate()) {
                second = Resampler.toSampleRate(second, first.getSampleRate());
            }
            Mixer mixer = new Mixer();
            mixer.setClippingStrategy(clipping.getValue());
            mixer.addTrack(new Track("Pista 1", first, (float) volume1.getValue(), (float) pan1.getValue(), 0));
            mixer.addTrack(new Track("Pista 2", second, (float) volume2.getValue(), (float) pan2.getValue(),
                    offset2.getValue()));
            AudioBuffer result = mixer.mix();
            onMixed.accept(result);
            onMessage.accept("Mezcla lista. Muestras que saturaban: " + mixer.getLastClippedSamples()
                    + " (estrategia: " + clipping.getValue() + ")");
        } catch (Exception ex) {
            AudioFlexApp.showError("No se pudo mezclar", ex);
        }
    }
}
