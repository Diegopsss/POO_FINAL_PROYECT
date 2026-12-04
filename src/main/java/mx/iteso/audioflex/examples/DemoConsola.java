package mx.iteso.audioflex.examples;

import mx.iteso.audioflex.compression.AudioCompressor;
import mx.iteso.audioflex.compression.CompressionPreset;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.edit.AudioEditor;
import mx.iteso.audioflex.edit.EditHistory;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.effects.EchoEffect;
import mx.iteso.audioflex.effects.FadeEffect;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.io.AudioIO;
import mx.iteso.audioflex.mix.Mixer;
import mx.iteso.audioflex.mix.Track;
import mx.iteso.audioflex.playback.AudioPlayer;

import java.nio.file.Path;

/**
 * Recorrido rápido por la librería sin interfaz gráfica.
 * Lee los audios de samples/ y guarda los resultados en salida/.
 * Con el argumento --sin-audio no reproduce nada.
 */
public class DemoConsola {

    public static void main(String[] args) throws Exception {
        boolean playSound = !(args.length > 0 && args[0].equals("--sin-audio"));

        // 1. Leer archivos (WAV y MP3)
        AudioBuffer pulsos = AudioIO.load(Path.of("samples/pulsos.wav"));
        AudioBuffer acorde = AudioIO.load(Path.of("samples/acorde_estereo.mp3"));
        System.out.println("pulsos.wav:         " + pulsos);
        System.out.println("acorde_estereo.mp3: " + acorde);

        // 2. Efectos (polimorfismo: todos son AudioEffect)
        AudioEffect[] effects = {new EchoEffect(0.2, 0.4f), new NormalizeEffect(), new FadeEffect(1.0, false)};
        AudioBuffer conEfectos = pulsos;
        for (AudioEffect effect : effects) {
            conEfectos = effect.apply(conEfectos);
            System.out.println("Aplicado: " + effect.getName());
        }
        AudioIO.save(conEfectos, Path.of("salida/pulsos_con_eco.wav"));

        // 3. Edición con deshacer / rehacer
        EditHistory history = new EditHistory(pulsos);
        int unSegundo = pulsos.getInfo().secondsToFrames(1);
        history.change(AudioEditor.trim(history.getCurrent(), 0, unSegundo));
        System.out.printf("Recortado a %.2f s%n", history.getCurrent().getDurationSeconds());
        history.undo();
        System.out.printf("Deshacer -> %.2f s%n", history.getCurrent().getDurationSeconds());
        history.redo();
        System.out.printf("Rehacer  -> %.2f s%n", history.getCurrent().getDurationSeconds());

        // 4. Mezcla de dos pistas
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track(acorde));
        mixer.addTrack(new Track(AudioCompressor.resample(pulsos, acorde.getSampleRate()), 0.8f, -0.5f, 0.5));
        AudioBuffer mezcla = mixer.mix();
        AudioIO.save(mezcla, Path.of("salida/mezcla.wav"));
        System.out.println("Mezcla: " + mezcla);

        // 5. Compresión con los tres presets
        for (CompressionPreset preset : CompressionPreset.values()) {
            Path target = Path.of("salida/mezcla_" + preset.name().toLowerCase() + ".mp3");
            long size = AudioCompressor.compressAndSave(mezcla, preset, target);
            System.out.println(preset + ": " + AudioCompressor.formatBytes(size));
        }

        // 6. Reproducir
        if (playSound) {
            try (AudioPlayer player = new AudioPlayer()) {
                player.load(mezcla);
                player.play();
                System.out.println("Reproduciendo la mezcla...");
                Thread.sleep((long) (mezcla.getDurationSeconds() * 1000) + 300);
            }
        }
        System.out.println("Listo. Revisa la carpeta salida/");
    }
}
