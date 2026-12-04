package mx.iteso.audioflex.app;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import mx.iteso.audioflex.compression.AudioCompressor;
import mx.iteso.audioflex.compression.CompressionPreset;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.edit.AudioEditor;
import mx.iteso.audioflex.edit.EditHistory;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.effects.EchoEffect;
import mx.iteso.audioflex.effects.FadeEffect;
import mx.iteso.audioflex.effects.GainEffect;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.effects.ReverseEffect;
import mx.iteso.audioflex.io.AudioIO;
import mx.iteso.audioflex.mix.Mixer;
import mx.iteso.audioflex.mix.Track;
import mx.iteso.audioflex.playback.AudioPlayer;

import java.io.File;
import java.nio.file.Path;

/**
 * Aplicación de escritorio que usa la librería: abrir, editar, aplicar efectos,
 * mezclar, reproducir y exportar (con o sin compresión).
 */
public class AudioFlexApp extends Application {

    private static final String[] EFFECTS = {"Ganancia", "Fade in", "Fade out", "Normalizar", "Reversa", "Eco"};

    private Stage stage;
    private String fileName;
    private EditHistory history;          // null mientras no haya archivo abierto
    private AudioBuffer clipboard;        // lo último que se copió o cortó
    private final AudioPlayer player = new AudioPlayer();

    private final WaveformView waveform = new WaveformView();
    private final Label infoLabel = new Label("Sin archivo");
    private final Label statusLabel = new Label("Listo.");
    private final Button playButton = new Button("▶ Reproducir");
    private final ComboBox<String> effectBox = new ComboBox<>();
    private final TextField parameterField = new TextField();

    // pestaña de mezcla
    private AudioBuffer secondTrack;
    private final Label secondTrackLabel = new Label("(ninguno)");
    private final Slider volume1 = new Slider(0, 2, 1);
    private final Slider volume2 = new Slider(0, 2, 1);
    private final Slider pan2 = new Slider(-1, 1, 0);
    private final Slider offset2 = new Slider(0, 10, 0);

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        BorderPane root = new BorderPane();
        root.setTop(new VBox(createMenu(), createToolBar()));
        root.setCenter(waveform);
        HBox statusBar = new HBox(20, statusLabel, infoLabel);
        statusBar.setPadding(new Insets(4, 10, 4, 10));
        root.setBottom(new VBox(createTabs(), statusBar));

        waveform.setOnSelectionChanged(this::updateInfo);
        startPlayheadTimer();

        stage.setTitle("AudioFlex Studio");
        stage.setScene(new Scene(root, 1000, 640));
        stage.show();
    }

    @Override
    public void stop() {
        player.close();
    }

    // ------------------------------------------------------------------ interfaz

    private MenuBar createMenu() {
        Menu file = new Menu("Archivo");
        file.getItems().addAll(
                menuItem("Abrir…", "Shortcut+O", this::open),
                menuItem("Exportar…", "Shortcut+S", this::export),
                menuItem("Salir", null, Platform::exit));
        Menu edit = new Menu("Editar");
        edit.getItems().addAll(
                menuItem("Deshacer", "Shortcut+Z", this::undo),
                menuItem("Rehacer", "Shortcut+Shift+Z", this::redo),
                menuItem("Cortar", "Shortcut+X", this::cut),
                menuItem("Copiar", "Shortcut+C", this::copy),
                menuItem("Pegar", "Shortcut+V", this::paste),
                menuItem("Borrar selección", "Delete", this::delete),
                menuItem("Recortar a la selección", "Shortcut+T", this::trim),
                menuItem("Seleccionar todo", "Shortcut+A", this::selectAll));
        return new MenuBar(file, edit);
    }

    private static MenuItem menuItem(String text, String shortcut, Runnable action) {
        MenuItem item = new MenuItem(text);
        if (shortcut != null) {
            item.setAccelerator(KeyCombination.keyCombination(shortcut));
        }
        item.setOnAction(e -> action.run());
        return item;
    }

    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(e -> action.run());
        return button;
    }

    private ToolBar createToolBar() {
        playButton.setOnAction(e -> togglePlay());
        Slider volume = new Slider(0, 1, 1);
        volume.valueProperty().addListener((obs, old, value) -> player.setVolume(value.floatValue()));
        return new ToolBar(button("Abrir", this::open), button("Exportar", this::export),
                playButton, button("■ Detener", this::stopPlayback), new Label("Volumen"), volume,
                button("↶ Deshacer", this::undo), button("↷ Rehacer", this::redo));
    }

    private TabPane createTabs() {
        FlowPane editTab = new FlowPane(8, 8,
                button("Cortar", this::cut), button("Copiar", this::copy), button("Pegar", this::paste),
                button("Borrar selección", this::delete), button("Recortar a la selección", this::trim),
                button("Seleccionar todo", this::selectAll), button("Agregar archivo al final…", this::append));
        editTab.setPadding(new Insets(10));

        effectBox.getItems().addAll(EFFECTS);
        effectBox.setValue(EFFECTS[0]);
        effectBox.setOnAction(e -> parameterField.setText(defaultParameter(effectBox.getValue())));
        parameterField.setText(defaultParameter(EFFECTS[0]));
        parameterField.setPrefColumnCount(6);
        HBox effectsTab = new HBox(8, new Label("Efecto:"), effectBox, new Label("Valor:"), parameterField,
                button("Aplicar", this::applyEffect),
                new Label("Ganancia: factor · Fades: segundos · Eco: retardo en s. Se aplica a la selección o a todo."));
        effectsTab.setAlignment(Pos.CENTER_LEFT);
        effectsTab.setPadding(new Insets(10));

        GridPane mixTab = new GridPane();
        mixTab.setHgap(10);
        mixTab.setVgap(6);
        mixTab.setPadding(new Insets(10));
        mixTab.addRow(0, new Label("Pista 1 (audio abierto) volumen"), volume1);
        mixTab.addRow(1, new Label("Pista 2"), button("Elegir archivo…", this::chooseSecondTrack), secondTrackLabel);
        mixTab.addRow(2, new Label("Volumen"), volume2, new Label("Paneo (izq ↔ der)"), pan2);
        mixTab.addRow(3, new Label("Empieza en (s)"), offset2, button("Mezclar", this::mix));
        for (Slider s : new Slider[]{volume1, volume2, pan2, offset2}) {
            s.setShowTickLabels(true);
        }

        TabPane tabs = new TabPane(new Tab("Edición", editTab), new Tab("Efectos", effectsTab), new Tab("Mezcla", mixTab));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    /** Mueve la línea roja mientras se reproduce (se ejecuta en cada cuadro de la pantalla). */
    private void startPlayheadTimer() {
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                boolean playing = player.isPlaying();
                playButton.setText(playing ? "⏸ Pausa" : "▶ Reproducir");
                if (playing) {
                    waveform.setPlayhead(player.getPositionSeconds());
                }
            }
        }.start();
    }

    // ------------------------------------------------------------------ archivos

    private File chooseAudioFile(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Audio (*.wav, *.mp3)", "*.wav", "*.mp3"));
        File samples = new File("samples");
        if (samples.isDirectory()) {
            chooser.setInitialDirectory(samples);
        }
        return chooser.showOpenDialog(stage);
    }

    private void open() {
        File file = chooseAudioFile("Abrir audio");
        if (file == null) {
            return;
        }
        try {
            AudioBuffer audio = AudioIO.load(file.toPath());
            fileName = file.getName();
            history = new EditHistory(audio);
            waveform.select(0, 0);
            refresh();
            setStatus("Abierto: " + fileName);
        } catch (Exception e) {
            showError("No se pudo abrir " + file.getName(), e);
        }
    }

    private void export() {
        if (!hasAudio()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exportar audio");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("WAV", "*.wav"),
                new FileChooser.ExtensionFilter("MP3", "*.mp3"));
        chooser.setInitialFileName("editado.wav");
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }

        String noCompression = "Sin compresión";
        ChoiceDialog<Object> dialog = new ChoiceDialog<>(noCompression, noCompression,
                CompressionPreset.HIGH, CompressionPreset.MEDIUM, CompressionPreset.LOW);
        dialog.setHeaderText("¿Con qué calidad se exporta?");
        Object choice = dialog.showAndWait().orElse(null);
        if (choice == null) {
            return;
        }

        try {
            Path target = file.toPath();
            AudioBuffer audio = history.getCurrent();
            if (choice instanceof CompressionPreset) {
                long size = AudioCompressor.compressAndSave(audio, (CompressionPreset) choice, target);
                setStatus("Exportado " + target.getFileName() + " (" + AudioCompressor.formatBytes(size) + ")");
            } else {
                AudioIO.save(audio, target);
                setStatus("Exportado " + target.getFileName());
            }
        } catch (Exception e) {
            showError("No se pudo exportar", e);
        }
    }

    // ------------------------------------------------------------------ edición

    /** Registra una nueva versión del audio (se puede deshacer). */
    private void change(AudioBuffer newVersion, String description) {
        history.change(newVersion);
        refresh();
        setStatus("Hecho: " + description);
    }

    private void undo() {
        if (history != null && history.undo()) {
            refresh();
            setStatus("Deshecho.");
        }
    }

    private void redo() {
        if (history != null && history.redo()) {
            refresh();
            setStatus("Rehecho.");
        }
    }

    private void cut() {
        if (hasSelection()) {
            int start = waveform.getSelectionStart();
            clipboard = history.getCurrent().slice(start, waveform.getSelectionEnd());
            change(AudioEditor.delete(history.getCurrent(), start, waveform.getSelectionEnd()), "Cortar");
            waveform.select(start, start);
        }
    }

    private void copy() {
        if (hasSelection()) {
            clipboard = history.getCurrent().slice(waveform.getSelectionStart(), waveform.getSelectionEnd());
            setStatus(String.format("Copiado (%.2f s).", clipboard.getDurationSeconds()));
        }
    }

    private void paste() {
        if (!hasAudio()) {
            return;
        }
        if (clipboard == null) {
            setStatus("Primero copia o corta un fragmento.");
            return;
        }
        try {
            change(AudioEditor.paste(history.getCurrent(), waveform.getSelectionStart(),
                    waveform.getSelectionEnd(), clipboard), "Pegar");
        } catch (Exception e) {
            showError("No se pudo pegar", e);
        }
    }

    private void delete() {
        if (hasSelection()) {
            int start = waveform.getSelectionStart();
            change(AudioEditor.delete(history.getCurrent(), start, waveform.getSelectionEnd()), "Borrar");
            waveform.select(start, start);
        }
    }

    private void trim() {
        if (hasSelection()) {
            change(AudioEditor.trim(history.getCurrent(), waveform.getSelectionStart(), waveform.getSelectionEnd()),
                    "Recortar");
            waveform.select(0, 0);
        }
    }

    private void selectAll() {
        if (hasAudio()) {
            waveform.select(0, history.getCurrent().getFrameCount());
        }
    }

    private void append() {
        if (!hasAudio()) {
            return;
        }
        File file = chooseAudioFile("Archivo para agregar al final");
        if (file == null) {
            return;
        }
        try {
            AudioBuffer other = AudioIO.load(file.toPath());
            change(AudioEditor.concatenate(history.getCurrent(), other), "Agregar " + file.getName());
        } catch (Exception e) {
            showError("No se pudo agregar el archivo", e);
        }
    }

    // ------------------------------------------------------------------ efectos

    private static String defaultParameter(String effect) {
        switch (effect) {
            case "Ganancia":
                return "1.5";
            case "Fade in":
            case "Fade out":
                return "1";
            case "Eco":
                return "0.25";
            default:
                return ""; // Normalizar y Reversa no usan valor
        }
    }

    private AudioEffect createEffect(String name, double value) {
        switch (name) {
            case "Ganancia":
                return new GainEffect((float) value);
            case "Fade in":
                return new FadeEffect(value, true);
            case "Fade out":
                return new FadeEffect(value, false);
            case "Normalizar":
                return new NormalizeEffect();
            case "Reversa":
                return new ReverseEffect();
            default:
                return new EchoEffect(value, 0.5f);
        }
    }

    private void applyEffect() {
        if (!hasAudio()) {
            return;
        }
        try {
            String text = parameterField.getText().trim();
            double value = text.isEmpty() ? 0 : Double.parseDouble(text);
            AudioEffect effect = createEffect(effectBox.getValue(), value);
            AudioBuffer current = history.getCurrent();
            AudioBuffer result = waveform.hasSelection()
                    ? effect.applyToRange(current, waveform.getSelectionStart(), waveform.getSelectionEnd())
                    : effect.apply(current);
            change(result, effect.getName());
        } catch (NumberFormatException e) {
            showError("Escribe un número válido", e);
        } catch (IllegalArgumentException e) {
            showError("Valor no válido", e);
        }
    }

    // ------------------------------------------------------------------ mezcla

    private void chooseSecondTrack() {
        File file = chooseAudioFile("Elegir la segunda pista");
        if (file == null) {
            return;
        }
        try {
            secondTrack = AudioIO.load(file.toPath());
            secondTrackLabel.setText(String.format("%s (%.2f s)", file.getName(), secondTrack.getDurationSeconds()));
        } catch (Exception e) {
            showError("No se pudo abrir la segunda pista", e);
        }
    }

    private void mix() {
        if (!hasAudio()) {
            return;
        }
        if (secondTrack == null) {
            setStatus("Elige el archivo de la pista 2.");
            return;
        }
        try {
            AudioBuffer first = history.getCurrent();
            // las dos pistas deben tener el mismo sample rate
            AudioBuffer second = AudioCompressor.resample(secondTrack, first.getSampleRate());
            Mixer mixer = new Mixer();
            mixer.addTrack(new Track(first, (float) volume1.getValue(), 0, 0));
            mixer.addTrack(new Track(second, (float) volume2.getValue(), (float) pan2.getValue(), offset2.getValue()));
            change(mixer.mix(), "Mezclar");
        } catch (Exception e) {
            showError("No se pudo mezclar", e);
        }
    }

    // ------------------------------------------------------------------ reproducción

    private void togglePlay() {
        if (!hasAudio()) {
            return;
        }
        if (player.isPlaying()) {
            player.pause();
            return;
        }
        try {
            if (player.getPositionSeconds() == 0) {
                // empieza donde está el cursor
                player.seek(history.getCurrent().getInfo().framesToSeconds(waveform.getSelectionStart()));
            }
            player.play();
        } catch (Exception e) {
            showError("No se pudo reproducir", e);
        }
    }

    private void stopPlayback() {
        player.stop();
        waveform.setPlayhead(-1);
    }

    // ------------------------------------------------------------------ utilidades

    /** Vuelve a dibujar todo después de un cambio en el audio. */
    private void refresh() {
        AudioBuffer audio = history.getCurrent();
        player.load(audio);
        waveform.setPlayhead(-1);
        waveform.setAudio(audio);
        stage.setTitle(fileName + " - AudioFlex Studio");
        updateInfo();
    }

    private void updateInfo() {
        if (history == null) {
            return;
        }
        AudioBuffer audio = history.getCurrent();
        String text = String.format("%s | %.2f s | pico %.1f dB | RMS %.1f dB", audio.getInfo(),
                audio.getDurationSeconds(), AudioBuffer.toDecibels(audio.getPeak()),
                AudioBuffer.toDecibels(audio.getRms()));
        if (waveform.hasSelection()) {
            text += String.format(" | selección %.2f – %.2f s",
                    audio.getInfo().framesToSeconds(waveform.getSelectionStart()),
                    audio.getInfo().framesToSeconds(waveform.getSelectionEnd()));
        }
        infoLabel.setText(text);
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    private boolean hasAudio() {
        if (history == null) {
            setStatus("Primero abre un archivo (Archivo > Abrir…).");
            return false;
        }
        return true;
    }

    private boolean hasSelection() {
        if (!hasAudio()) {
            return false;
        }
        if (!waveform.hasSelection()) {
            setStatus("Selecciona un fragmento arrastrando el mouse sobre la onda.");
            return false;
        }
        return true;
    }

    private static void showError(String header, Exception e) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(e.getMessage() != null ? e.getMessage() : e.toString());
        alert.showAndWait();
    }
}
