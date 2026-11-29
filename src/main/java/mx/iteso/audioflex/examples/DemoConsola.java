/*
 * =============================================================================
 *  DemoConsola.java  -  paquete mx.iteso.audioflex.examples
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Muestra cómo usar la librería SIN interfaz gráfica, en pocas líneas por
 *    tarea: leer, analizar, aplicar efectos, editar con deshacer, mezclar,
 *    comprimir, convertir a MP3 y reproducir. Los resultados se guardan en la
 *    carpeta salida/.
 *
 *  Cómo correrlo:
 *    ./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola
 *    (agrega -Dexec.args="--sin-audio" para no reproducir sonido)
 *
 *  Relación con otras clases:
 *    Usa casi todos los paquetes de la librería; es la mejor "guía rápida".
 *
 *  Conceptos de POO aplicados:
 *    - Uso de la API pública de todos los paquetes (encapsulamiento: solo se
 *      usan métodos públicos).
 *    - Polimorfismo: AudioEffect, EditCommand y AudioReader/Writer.
 *    - Manejo de excepciones con try/catch y try-with-resources.
 * =============================================================================
 */
package mx.iteso.audioflex.examples;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.compression.AudioCompressor;
import mx.iteso.audioflex.compression.CompressionPreset;
import mx.iteso.audioflex.compression.CompressionReport;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.edit.AudioDocument;
import mx.iteso.audioflex.edit.Clipboard;
import mx.iteso.audioflex.edit.CommandHistory;
import mx.iteso.audioflex.edit.CutCommand;
import mx.iteso.audioflex.edit.PasteCommand;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.effects.EchoEffect;
import mx.iteso.audioflex.effects.EffectChain;
import mx.iteso.audioflex.effects.FadeOutEffect;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.exceptions.AudioFlexException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.mix.Mixer;
import mx.iteso.audioflex.mix.Track;
import mx.iteso.audioflex.playback.AudioPlayer;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Demostración de la librería por consola.
 */
public final class DemoConsola {

    private DemoConsola() {
    }

    /**
     * Punto de entrada.
     *
     * @param args {@code --sin-audio} para no reproducir sonido
     */
    public static void main(String[] args) {
        boolean playSound = !(args.length > 0 && args[0].equals("--sin-audio"));
        Path out = Path.of("salida");
        try {
            // 1. Leer un archivo (la fábrica elige WavReader o Mp3Reader según la extensión).
            AudioBuffer pulses = AudioIOFactory.read(Path.of("samples/pulsos.wav"));
            AudioBuffer chord = AudioIOFactory.read(Path.of("samples/acorde_estereo.mp3"));
            System.out.println("1) Leídos:\n   " + pulses + "\n   " + chord);

            // 2. Analizar niveles.
            System.out.printf("2) Pulsos: pico %.1f dB, RMS %.1f dB%n",
                    AudioAnalyzer.toDecibels(AudioAnalyzer.peak(pulses)),
                    AudioAnalyzer.toDecibels(AudioAnalyzer.rms(pulses)));

            // 3. Encadenar efectos (patrón Composite) y guardar.
            AudioEffect chain = new EffectChain("Eco y salida")
                    .add(new EchoEffect(0.2, 0.5f))
                    .add(new NormalizeEffect())
                    .add(new FadeOutEffect(1.0));
            AudioBuffer withEcho = chain.apply(pulses);
            AudioIOFactory.write(withEcho, out.resolve("pulsos_con_eco.wav"));
            System.out.println("3) Aplicado " + chain);

            // 4. Editar con deshacer (patrón Command): cortar el primer segundo y pegarlo al final.
            AudioDocument doc = new AudioDocument("pulsos", pulses);
            CommandHistory history = new CommandHistory();
            Clipboard clipboard = new Clipboard();
            int oneSecond = pulses.getInfo().secondsToFrames(1.0);
            history.execute(new CutCommand(doc, clipboard, 0, oneSecond));
            history.execute(new PasteCommand(doc, clipboard, doc.getBuffer().getFrameCount()));
            System.out.printf("4) Editado: %.2f s. Se puede deshacer: \"%s\"%n",
                    doc.getBuffer().getDurationSeconds(), history.peekUndoDescription().orElse(""));
            history.undo();
            history.undo();
            System.out.println("   Tras deshacer dos veces vuelve al original: " + doc.getBuffer().equals(pulses));

            // 5. Mezclar dos pistas con volumen, paneo y desfase.
            Mixer mixer = new Mixer();
            mixer.addTrack(new Track("Acorde", chord, 0.8f, -0.6f, 0.0));
            mixer.addTrack(new Track("Pulsos", pulses, 1.0f, 0.6f, 0.5));
            AudioBuffer mix = mixer.mix();
            AudioIOFactory.write(mix, out.resolve("mezcla.wav"));
            System.out.println("5) Mezcla: " + mix + " (muestras saturadas antes de normalizar: "
                    + mixer.getLastClippedSamples() + ")");

            // 6. Comprimir con cada preset y ver el ahorro.
            AudioCompressor compressor = new AudioCompressor();
            for (CompressionPreset preset : CompressionPreset.values()) {
                CompressionReport report = compressor.compress(out.resolve("mezcla.wav"),
                        out.resolve("mezcla_" + preset.name().toLowerCase() + ".mp3"), preset);
                System.out.printf("6) %-20s %s -> %s (%.0f%% menos)%n", preset,
                        CompressionReport.formatBytes(report.getOriginalBytes()),
                        CompressionReport.formatBytes(report.getCompressedBytes()), report.getSavedPercent());
            }

            // 7. Convertir de formato en una línea.
            AudioIOFactory.convert(Path.of("samples/tono_440hz.wav"), out.resolve("tono_440hz.mp3"));
            System.out.println("7) Convertido tono_440hz.wav a MP3");

            // 8. Reproducir (en un hilo aparte) durante 3 segundos.
            if (playSound) {
                try (AudioPlayer player = new AudioPlayer()) {
                    player.load(mix);
                    player.setVolume(0.5f);
                    player.play();
                    System.out.println("8) Reproduciendo la mezcla…");
                    Thread.sleep(3000);
                }
            }
            System.out.println("Listo. Revisa la carpeta " + out.toAbsolutePath());
        } catch (IOException | AudioFlexException e) {
            System.err.println("Error: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
