/*
 * =============================================================================
 *  AudioFlexApp.java  -  paquete mx.iteso.audioflex.app
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Ventana principal de la aplicación de demostración. Permite abrir un
 *    WAV/MP3, ver su forma de onda, seleccionar un fragmento, editar (cortar,
 *    copiar, pegar, recortar, borrar) con deshacer/rehacer, aplicar efectos,
 *    mezclar con otro archivo, escucharlo y exportarlo con compresión.
 *
 *  Relación con otras clases:
 *    Es la capa de PRESENTACIÓN: no procesa audio por sí misma, solo conecta
 *    los controles gráficos con la librería:
 *      io (abrir/exportar), edit (documento, comandos, historial, portapapeles),
 *      effects (mediante EffectOption), mix (mediante MixPanel), compression
 *      (exportar), playback (AudioPlayer), analysis (niveles) y WaveformView.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende javafx.application.Application y sobrescribe
 *      start() y stop() (métodos del ciclo de vida que llama JavaFX).
 *    - Composición: la ventana se arma con objetos (WaveformView, MixPanel...).
 *    - Polimorfismo: todos los botones de edición crean un EditCommand
 *      distinto pero se ejecutan con el mismo método runCommand().
 *    - Hilos: abrir y exportar corren en un Task (hilo aparte) para no
 *      congelar la ventana; Platform.runLater regresa al hilo de JavaFX.
 *    - Clase anónima / lambdas para eventos y el PlaybackListener (Observer).
 *    - Manejo de excepciones: todos los errores se muestran en un diálogo.
 * =============================================================================
 */
package mx.iteso.audioflex.app;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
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
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.compression.AudioCompressor;
import mx.iteso.audioflex.compression.CompressionPreset;
import mx.iteso.audioflex.compression.CompressionReport;
import mx.iteso.audioflex.compression.CompressionSettings;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.edit.ApplyEffectCommand;
import mx.iteso.audioflex.edit.AudioDocument;
import mx.iteso.audioflex.edit.Clipboard;
import mx.iteso.audioflex.edit.CommandHistory;
import mx.iteso.audioflex.edit.CutCommand;
import mx.iteso.audioflex.edit.DeleteCommand;
import mx.iteso.audioflex.edit.EditCommand;
import mx.iteso.audioflex.edit.PasteCommand;
import mx.iteso.audioflex.edit.ReplaceAudioCommand;
import mx.iteso.audioflex.edit.TrimCommand;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.exceptions.AudioFlexException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.io.AudioWriter;
import mx.iteso.audioflex.io.Mp3Writer;
import mx.iteso.audioflex.playback.AudioPlayer;
import mx.iteso.audioflex.playback.PlaybackListener;
import mx.iteso.audioflex.playback.PlaybackState;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Aplicación de escritorio de AudioFlex Studio.
 *
 * <p>Se ejecuta con {@code ./mvnw javafx:run}. Desde IntelliJ, ejecuta la clase
 * {@link Launcher} (ver su Javadoc para saber por qué).</p>
 */
public class AudioFlexApp extends Application {

    private static final String TITLE = "AudioFlex Studio";
    private static final String NO_COMPRESSION = "Sin compresión (formato actual)";

    // --- Modelo (la librería) ---
    private AudioDocument document;
    private final CommandHistory history = new CommandHistory();
    private final Clipboard clipboard = new Clipboard();
    private final AudioPlayer player = new AudioPlayer();

    // --- Vista ---
    private Stage stage;
    private final WaveformView waveform = new WaveformView();
    private final Label infoLabel = new Label();
    private final Label selectionLabel = new Label();
    private final Label statusLabel = new Label("Listo.");
    private final Label timeLabel = new Label("0.00 s");
    private final Button playButton = new Button("▶ Reproducir");
    private final MenuItem undoItem = new MenuItem("Deshacer");
    private final MenuItem redoItem = new MenuItem("Rehacer");
    private final Button undoButton = new Button("↶ Deshacer");
    private final Button redoButton = new Button("↷ Rehacer");
    private final ComboBox<EffectOption> effectBox = new ComboBox<>();
    private final TextField parameterField = new TextField();
    private final Label parameterLabel = new Label();

    /** Crea la aplicación. JavaFX la instancia por nosotros al llamar a {@code launch()}. */
    public AudioFlexApp() {
    }

    /**
     * Punto de entrada cuando se ejecuta con el plugin de JavaFX.
     *
     * @param args argumentos de línea de comandos (opcional: ruta de un archivo a abrir)
     */
    public static void main(String[] args) {
        launch(args);
    }

    // =====================================================================
    //  Ciclo de vida
    // =====================================================================

    /** JavaFX llama a este método al iniciar: aquí se arma la ventana. */
    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;

        BorderPane root = new BorderPane();
        root.setTop(new VBox(createMenuBar(), createToolBar()));
        root.setCenter(waveform);
        root.setBottom(new VBox(createTabs(), createStatusBar()));

        waveform.setOnSelectionChanged(this::updateSelectionLabel);
        player.addListener(new PlaybackListener() {
            // Los avisos llegan desde el hilo de reproducción: Platform.runLater pasa el
            // trabajo al hilo de JavaFX, el único que puede tocar la interfaz.
            @Override
            public void onStateChanged(PlaybackState newState) {
                Platform.runLater(() -> updatePlayButton(newState));
            }

            @Override
            public void onPositionChanged(double seconds) {
                Platform.runLater(() -> {
                    waveform.setPlayheadSeconds(seconds);
                    timeLabel.setText(String.format("%.2f s", seconds));
                });
            }
        });

        refreshAll();
        primaryStage.setTitle(TITLE);
        primaryStage.setScene(new Scene(root, 1000, 640));
        primaryStage.show();

        // Si se pasó un archivo como argumento, se abre al iniciar.
        Parameters parameters = getParameters(); // es null si la app no se inició con launch()
        if (parameters != null && !parameters.getUnnamed().isEmpty()) {
            openFile(Path.of(parameters.getUnnamed().get(0)));
        }
    }

    /** JavaFX llama a este método al cerrar la ventana. */
    @Override
    public void stop() {
        player.close();
    }

    // =====================================================================
    //  Construcción de la interfaz
    // =====================================================================

    private MenuBar createMenuBar() {
        MenuItem open = item("Abrir…", new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN), this::chooseAndOpen);
        MenuItem export = item("Exportar…", new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN), this::export);
        MenuItem exit = item("Salir", null, Platform::exit);
        Menu file = new Menu("Archivo", null, open, export, new SeparatorMenuItem(), exit);

        undoItem.setAccelerator(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN));
        undoItem.setOnAction(e -> undo());
        redoItem.setAccelerator(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN));
        redoItem.setOnAction(e -> redo());
        Menu edit = new Menu("Editar", null, undoItem, redoItem, new SeparatorMenuItem(),
                item("Cortar", new KeyCodeCombination(KeyCode.X, KeyCombination.SHORTCUT_DOWN), this::cut),
                item("Copiar", new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN), this::copy),
                item("Pegar", new KeyCodeCombination(KeyCode.V, KeyCombination.SHORTCUT_DOWN), this::paste),
                item("Borrar selección", new KeyCodeCombination(KeyCode.DELETE), this::delete),
                item("Recortar a la selección", new KeyCodeCombination(KeyCode.T, KeyCombination.SHORTCUT_DOWN), this::trim),
                new SeparatorMenuItem(),
                item("Seleccionar todo", new KeyCodeCombination(KeyCode.A, KeyCombination.SHORTCUT_DOWN), this::selectAll));
        return new MenuBar(file, edit);
    }

    private static MenuItem item(String text, KeyCombination shortcut, Runnable action) {
        MenuItem menuItem = new MenuItem(text);
        if (shortcut != null) {
            menuItem.setAccelerator(shortcut);
        }
        menuItem.setOnAction(e -> action.run());
        return menuItem;
    }

    private ToolBar createToolBar() {
        Button open = button("📂 Abrir", this::chooseAndOpen);
        Button export = button("💾 Exportar", this::export);
        playButton.setOnAction(e -> togglePlay());
        Button stopButton = button("■ Detener", this::stopPlayback);
        undoButton.setOnAction(e -> undo());
        redoButton.setOnAction(e -> redo());

        Slider volume = new Slider(0, 1, 1);
        volume.setPrefWidth(100);
        volume.valueProperty().addListener((obs, oldValue, newValue) -> player.setVolume(newValue.floatValue()));

        return new ToolBar(open, export, new Label(" "), playButton, stopButton, timeLabel,
                new Label("  Volumen"), volume, new Label(" "), undoButton, redoButton);
    }

    private TabPane createTabs() {
        // --- Pestaña Edición ---
        FlowPane editPane = new FlowPane(8, 8,
                button("✂ Cortar", this::cut), button("Copiar", this::copy), button("Pegar", this::paste),
                button("Borrar selección", this::delete), button("Recortar a la selección", this::trim),
                button("Seleccionar todo", this::selectAll));
        editPane.setPadding(new Insets(10));

        // --- Pestaña Efectos ---
        effectBox.getItems().addAll(EffectOption.values());
        effectBox.setOnAction(e -> updateParameterField());
        effectBox.setValue(EffectOption.GAIN);
        updateParameterField();
        parameterField.setPrefColumnCount(6);
        Button apply = button("Aplicar", this::applySelectedEffect);
        apply.setDefaultButton(true);
        HBox effectsPane = new HBox(8, new Label("Efecto:"), effectBox, parameterLabel, parameterField, apply,
                new Label("(se aplica a la selección, o a todo si no hay selección)"));
        effectsPane.setAlignment(Pos.CENTER_LEFT);
        effectsPane.setPadding(new Insets(10));

        // --- Pestaña Mezcla ---
        MixPanel mixPanel = new MixPanel(
                () -> document == null ? null : document.getBuffer(),
                mixed -> runCommand(new ReplaceAudioCommand(document, mixed, "Mezclar")),
                this::setStatus);

        TabPane tabs = new TabPane(
                new Tab("Edición", editPane),
                new Tab("Efectos", effectsPane),
                new Tab("Mezcla", mixPanel));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    private HBox createStatusBar() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(16, statusLabel, spacer, selectionLabel, infoLabel);
        bar.setPadding(new Insets(4, 10, 4, 10));
        bar.setStyle("-fx-background-color: #e8e8e8;");
        return bar;
    }

    private static Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> action.run());
        return b;
    }

    // =====================================================================
    //  Archivo: abrir y exportar
    // =====================================================================

    /**
     * Crea un selector de archivos que muestra solo los formatos soportados.
     *
     * @param title título de la ventana
     * @return el selector configurado
     */
    static FileChooser createAudioFileChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Audio (*.wav, *.mp3)", "*.wav", "*.mp3"),
                new FileChooser.ExtensionFilter("WAV", "*.wav"),
                new FileChooser.ExtensionFilter("MP3", "*.mp3"));
        File samples = new File("samples");
        if (samples.isDirectory()) {
            chooser.setInitialDirectory(samples);
        }
        return chooser;
    }

    private void chooseAndOpen() {
        File file = createAudioFileChooser("Abrir audio").showOpenDialog(stage);
        if (file != null) {
            openFile(file.toPath());
        }
    }

    /**
     * Abre un archivo en un hilo aparte (un MP3 largo puede tardar en decodificarse).
     *
     * @param path archivo a abrir
     */
    void openFile(Path path) {
        setStatus("Abriendo " + path.getFileName() + "…");
        Task<AudioBuffer> task = new Task<>() {
            @Override
            protected AudioBuffer call() throws Exception {
                return AudioIOFactory.read(path); // corre en otro hilo
            }
        };
        task.setOnSucceeded(e -> {               // de regreso en el hilo de JavaFX
            player.stop();
            document = new AudioDocument(path.getFileName().toString(), task.getValue());
            history.clear();
            waveform.clearSelection();
            refreshAll();
            setStatus("Abierto: " + path.getFileName());
        });
        task.setOnFailed(e -> {
            setStatus("No se pudo abrir el archivo.");
            showError("No se pudo abrir " + path.getFileName(), task.getException());
        });
        startInBackground(task);
    }

    private void export() {
        if (!requireDocument()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exportar audio");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("WAV", "*.wav"),
                new FileChooser.ExtensionFilter("MP3", "*.mp3"));
        chooser.setInitialFileName(baseName(document.getName()) + "_editado.wav");
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        Path target = file.toPath();
        if (AudioIOFactory.extensionOf(target).isEmpty()) {
            // Si el usuario no escribió extensión, usamos la del filtro elegido.
            String ext = chooser.getSelectedExtensionFilter().getDescription().toLowerCase(Locale.ROOT);
            target = Path.of(target + "." + ext);
        }

        ChoiceDialog<Object> qualityDialog = new ChoiceDialog<>(NO_COMPRESSION, NO_COMPRESSION,
                CompressionPreset.HIGH, CompressionPreset.MEDIUM, CompressionPreset.LOW);
        qualityDialog.setTitle("Calidad");
        qualityDialog.setHeaderText("¿Con qué calidad se exporta?");
        qualityDialog.setContentText("Calidad:");
        Object choice = qualityDialog.showAndWait().orElse(null);
        if (choice == null) {
            return;
        }
        CompressionSettings settings = choice instanceof CompressionPreset
                ? ((CompressionPreset) choice).getSettings()
                : CompressionSettings.builder().build();

        AudioBuffer audio = document.getBuffer();
        Path finalTarget = target;
        setStatus("Exportando " + target.getFileName() + "…");
        Task<CompressionReport> task = new Task<>() {
            @Override
            protected CompressionReport call() throws Exception {
                AudioCompressor compressor = new AudioCompressor();
                AudioBuffer compressed = compressor.applySettings(audio, settings);
                AudioWriter writer = "mp3".equals(AudioIOFactory.extensionOf(finalTarget))
                        ? new Mp3Writer(settings.getMp3BitrateKbps())
                        : AudioIOFactory.getWriter(finalTarget);
                writer.write(compressed, finalTarget);
                // "Antes" = lo que ocuparía el audio actual como WAV sin comprimir.
                long before = 44 + audio.getInfo().getPcmSizeInBytes(audio.getFrameCount());
                return new CompressionReport(before, Files.size(finalTarget), audio.getInfo(),
                        AudioCompressor.savedInfo(compressed.getInfo(), finalTarget),
                        AudioIOFactory.extensionOf(finalTarget));
            }
        };
        task.setOnSucceeded(e -> {
            document.markSaved();
            refreshTitle();
            setStatus("Exportado: " + finalTarget);
            Alert alert = new Alert(Alert.AlertType.INFORMATION, task.getValue().toString());
            alert.setTitle("Exportación terminada");
            alert.setHeaderText(finalTarget.getFileName().toString());
            alert.showAndWait();
        });
        task.setOnFailed(e -> {
            setStatus("Error al exportar.");
            showError("No se pudo exportar", task.getException());
        });
        startInBackground(task);
    }

    private static void startInBackground(Task<?> task) {
        Thread thread = new Thread(task, "AudioFlex-Tarea");
        thread.setDaemon(true);
        thread.start();
    }

    private static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }

    // =====================================================================
    //  Edición (todo pasa por runCommand para poder deshacer)
    // =====================================================================

    /**
     * Ejecuta un comando de edición, lo guarda en el historial y refresca la vista.
     * Gracias al polimorfismo, sirve para cualquier EditCommand.
     */
    private void runCommand(EditCommand command) {
        try {
            history.execute(command);
            refreshAll();
            setStatus("Hecho: " + command.getDescription());
        } catch (AudioFlexException ex) {
            showError("No se pudo " + command.getDescription().toLowerCase(Locale.ROOT), ex);
        } catch (IllegalArgumentException ex) {
            showError("Valor no válido", ex);
        }
    }

    private void undo() {
        String description = history.peekUndoDescription().orElse("");
        if (history.undo()) {
            refreshAll();
            setStatus("Deshecho: " + description);
        }
    }

    private void redo() {
        String description = history.peekRedoDescription().orElse("");
        try {
            if (history.redo()) {
                refreshAll();
                setStatus("Rehecho: " + description);
            }
        } catch (AudioFlexException ex) {
            showError("No se pudo rehacer", ex);
        }
    }

    private void cut() {
        if (requireSelection()) {
            runCommand(new CutCommand(document, clipboard, waveform.getSelectionStart(), waveform.getSelectionEnd()));
            waveform.select(waveform.getSelectionStart(), waveform.getSelectionStart());
        }
    }

    private void copy() {
        if (requireSelection()) {
            clipboard.copy(document.getBuffer(), waveform.getSelectionStart(), waveform.getSelectionEnd());
            setStatus(String.format("Copiado al portapapeles (%.2f s).", selectionSeconds()));
        }
    }

    private void paste() {
        if (requireDocument()) {
            // Con selección se reemplaza; sin selección se inserta en el cursor.
            runCommand(new PasteCommand(document, clipboard, waveform.getSelectionStart(), waveform.getSelectionEnd()));
        }
    }

    private void delete() {
        if (requireSelection()) {
            runCommand(new DeleteCommand(document, waveform.getSelectionStart(), waveform.getSelectionEnd()));
            waveform.select(waveform.getSelectionStart(), waveform.getSelectionStart());
        }
    }

    private void trim() {
        if (requireSelection()) {
            runCommand(new TrimCommand(document, waveform.getSelectionStart(), waveform.getSelectionEnd()));
            waveform.clearSelection();
        }
    }

    private void selectAll() {
        if (requireDocument()) {
            waveform.select(0, document.getBuffer().getFrameCount());
        }
    }

    private void updateParameterField() {
        EffectOption option = effectBox.getValue();
        parameterLabel.setText(option.getParameterLabel());
        parameterField.setDisable(!option.hasParameter());
        parameterField.setText(option.hasParameter() ? String.valueOf(option.getDefaultValue()) : "");
    }

    private void applySelectedEffect() {
        if (!requireDocument()) {
            return;
        }
        EffectOption option = effectBox.getValue();
        double value = 0;
        if (option.hasParameter()) {
            try {
                value = Double.parseDouble(parameterField.getText().trim().replace(',', '.'));
            } catch (NumberFormatException ex) {
                showError("Escribe un número válido para \"" + option.getParameterLabel() + "\"", ex);
                return;
            }
        }
        AudioEffect effect;
        try {
            effect = option.create(value); // el constructor del efecto valida el rango
        } catch (IllegalArgumentException ex) {
            showError("Valor no válido", ex);
            return;
        }
        EditCommand command = waveform.hasSelection()
                ? new ApplyEffectCommand(document, effect, waveform.getSelectionStart(), waveform.getSelectionEnd())
                : new ApplyEffectCommand(document, effect);
        runCommand(command);
    }

    // =====================================================================
    //  Reproducción
    // =====================================================================

    private void togglePlay() {
        if (!requireDocument()) {
            return;
        }
        if (player.getState() == PlaybackState.PLAYING) {
            player.pause();
            return;
        }
        try {
            if (player.getState() == PlaybackState.STOPPED) {
                // Empezar desde el cursor (o el inicio de la selección).
                player.seek(document.getBuffer().getInfo().framesToSeconds(waveform.getSelectionStart()));
            }
            player.play();
        } catch (AudioFlexException ex) {
            showError("No se pudo reproducir", ex);
        }
    }

    private void stopPlayback() {
        player.stop();
        waveform.setPlayheadSeconds(-1);
        timeLabel.setText("0.00 s");
    }

    private void updatePlayButton(PlaybackState state) {
        playButton.setText(state == PlaybackState.PLAYING ? "⏸ Pausa" : "▶ Reproducir");
        if (state == PlaybackState.STOPPED) {
            waveform.setPlayheadSeconds(-1);
        }
    }

    // =====================================================================
    //  Actualización de la vista
    // =====================================================================

    /** Sincroniza toda la interfaz con el estado actual del documento. */
    private void refreshAll() {
        AudioBuffer buffer = document == null ? null : document.getBuffer();
        if (buffer != null) {
            player.load(buffer); // detiene lo que sonaba y carga la versión nueva
        }
        waveform.setBuffer(buffer);
        updateInfoLabel();
        updateSelectionLabel();
        refreshTitle();

        undoItem.setDisable(!history.canUndo());
        redoItem.setDisable(!history.canRedo());
        undoButton.setDisable(!history.canUndo());
        redoButton.setDisable(!history.canRedo());
        undoItem.setText("Deshacer " + history.peekUndoDescription().orElse(""));
        redoItem.setText("Rehacer " + history.peekRedoDescription().orElse(""));
    }

    private void refreshTitle() {
        if (stage != null) {
            stage.setTitle(document == null ? TITLE
                    : document.getName() + (document.isModified() ? " *" : "") + " - " + TITLE);
        }
    }

    private void updateInfoLabel() {
        if (document == null) {
            infoLabel.setText("Sin archivo");
            return;
        }
        AudioBuffer b = document.getBuffer();
        infoLabel.setText(String.format("%s | %.2f s | pico %.1f dB | RMS %.1f dB", b.getInfo(),
                b.getDurationSeconds(), AudioAnalyzer.toDecibels(AudioAnalyzer.peak(b)),
                AudioAnalyzer.toDecibels(AudioAnalyzer.rms(b))));
    }

    private void updateSelectionLabel() {
        if (document == null) {
            selectionLabel.setText("");
        } else if (waveform.hasSelection()) {
            AudioInfo info = document.getBuffer().getInfo();
            selectionLabel.setText(String.format("Selección: %.2f – %.2f s (%.2f s)",
                    info.framesToSeconds(waveform.getSelectionStart()),
                    info.framesToSeconds(waveform.getSelectionEnd()), selectionSeconds()));
        } else {
            selectionLabel.setText(String.format("Cursor: %.2f s",
                    document.getBuffer().getInfo().framesToSeconds(waveform.getSelectionStart())));
        }
    }

    private double selectionSeconds() {
        return document.getBuffer().getInfo()
                .framesToSeconds(waveform.getSelectionEnd() - waveform.getSelectionStart());
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    private boolean requireDocument() {
        if (document == null) {
            setStatus("Primero abre un archivo (Archivo > Abrir…).");
            return false;
        }
        return true;
    }

    private boolean requireSelection() {
        if (!requireDocument()) {
            return false;
        }
        if (!waveform.hasSelection()) {
            setStatus("Selecciona un fragmento arrastrando el mouse sobre la onda.");
            return false;
        }
        return true;
    }

    /**
     * Muestra un diálogo de error con el mensaje de la excepción.
     *
     * @param header resumen del problema
     * @param error  excepción ocurrida (puede ser null)
     */
    static void showError(String header, Throwable error) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(error == null || error.getMessage() == null ? String.valueOf(error) : error.getMessage());
        alert.showAndWait();
    }
}
