# Guía de revisión

Cómo revisar el proyecto en equipo. Cada quien revisa **su parte a fondo**, y los paquetes base (`core`, `analysis`, `exceptions`) los revisamos **los tres**, porque todo depende de ellos.

| Quién | Paquetes |
|---|---|
| **Los tres** | `core`, `analysis`, `exceptions` (+ `examples`) |
| **Eric** | `io`, `compression` |
| **Diego** | `effects`, `mix` |
| **Alejandro** | `edit`, `playback`, `app` |

---

## 0. Antes de empezar (todos, ~15 min)

1. Clonar y compilar:
   ```bash
   git clone https://github.com/Diegopsss/POO_FINAL_PROYECT.git
   cd POO_FINAL_PROYECT
   git checkout feature/audioflex
   ./mvnw clean package        # en Windows: mvnw.cmd clean package
   ```
   Debe terminar con `BUILD SUCCESS` y `Tests run: 127, Failures: 0`.
2. Abrir la app (`./mvnw javafx:run`), abrir `samples/pulsos.wav` y darle *Reproducir*. Si se escucha, el entorno está listo.
3. Correr la demo sin interfaz:
   ```bash
   ./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.DemoConsola
   ```
4. Leer en este orden: [README](../README.md) → [ARQUITECTURA.md](ARQUITECTURA.md) → [DECISIONES.md](DECISIONES.md).

### Cómo leer cada archivo
1. **El encabezado**: qué hace, con qué se relaciona y qué conceptos de POO usa.
2. **El Javadoc de la clase**, que casi siempre trae la idea general y un ejemplo.
3. **Los métodos públicos** y después los privados.
4. **Su prueba** en `src/test/java/...`: es la mejor "especificación" de lo que la clase debe hacer.
5. **El documento del paquete** en `docs/`, para la explicación más larga.

### Qué buscar al revisar
- [ ] ¿Entiendo qué hace cada método sin ayuda? Si no, el comentario hay que mejorarlo: anotarlo.
- [ ] ¿Se validan los parámetros (null, rangos) y los errores tienen mensajes claros en español?
- [ ] ¿Algún método modifica el `AudioBuffer` que recibe? **No debería** ([D7](DECISIONES.md)).
- [ ] ¿Hay código repetido que debería estar en la clase base o en `core`?
- [ ] ¿Puedo explicar en voz alta qué concepto de POO usa la clase? (Lo pueden preguntar en la presentación.)

---

## 1. Base compartida: `core`, `exceptions`, `analysis` (los tres)

**Orden de lectura** ([core.md](core.md), [exceptions.md](exceptions.md), [analysis.md](analysis.md)):

1. `core/AudioInfo.java`: el formato; clase inmutable.
2. `core/AudioBuffer.java`: **la clase más importante**. Pongan atención en `clone()` (copia profunda), `slice()` y `replaceRange()`.
3. `core/SampleConverter.java`: bytes ↔ float. Lean el comentario sobre little-endian y `& 0xFF`.
4. `core/SignalGenerator.java` y `core/Resampler.java`.
5. `exceptions/AudioFlexException.java` y sus tres subclases (son cortas).
6. `analysis/AudioAnalyzer.java` (pico, RMS, dB) y `analysis/WaveformData.java`.

**Qué probar:**
- [ ] `./mvnw test -Dtest='AudioBufferTest,AudioInfoTest,SampleConverterTest,ResamplerTest,AudioAnalyzerTest,WaveformDataTest'`
- [ ] En `AudioBufferTest`, quitar temporalmente la línea `copy.samples = getSamplesCopy();` de `clone()` y ver que `constructorCopiaYCloneSonProfundos` falla. Así se entiende por qué hace falta la copia profunda. **Después regresarla.**
- [ ] En la app, revisar que la barra de estado muestre el pico y el RMS en dB, y que cambien al aplicar *Ganancia*.

**Preguntas para discutir:** ¿por qué `AudioInfo` es inmutable y `Track` no? ¿Por qué `AudioFlexException` es *checked*?

---

## 2. Eric: `io` + `compression`

**Orden de lectura** ([io.md](io.md), [compression.md](compression.md)):

1. `io/AudioReader.java` y `io/AudioWriter.java`: el patrón **Template Method** (`read()` es `final` y llama a `readFile()`).
2. `io/WavReader.java` y `io/WavWriter.java`.
3. `io/Mp3Reader.java` (mp3spi/JLayer) y `io/Mp3Writer.java` (jump3r: codificación por bloques).
4. `io/AudioIOFactory.java`: el patrón **Factory** y el registro con `Supplier`.
5. `compression/CompressionSettings.java`: el patrón **Builder** (clase interna `static`).
6. `compression/CompressionPreset.java`, `compression/AudioCompressor.java` y `compression/CompressionReport.java`.

**Qué probar:**
- [ ] `./mvnw test -Dtest='WavReaderWriterTest,Mp3ReaderWriterTest,AudioIOFactoryTest,CompressionTest'`
- [ ] Convertir a mano: en la app, abrir `acorde_estereo.wav` → *Exportar* como `.mp3` con cada preset. Comparar los tamaños del diálogo y escuchar la diferencia, sobre todo con *Calidad baja*.
- [ ] Intentar abrir un archivo que no sea audio, renombrado a `.wav` y a `.mp3`. Debe salir un error claro, no una excepción en la consola.
- [ ] Revisar en el `pom.xml` las dependencias de MP3 y la exclusión de `junit:3.8.2` ([D11](DECISIONES.md)).

**Preguntas para discutir:** ¿qué tendríamos que cambiar para soportar `.ogg`? (Respuesta: una clase `OggReader` y una línea en el bloque `static` de la fábrica.) ¿Por qué se aplica un `LowPassFilter` antes de bajar el sample rate?

---

## 3. Diego: `effects` + `mix`

**Orden de lectura** ([effects.md](effects.md), [mix.md](mix.md)):

1. `effects/AudioEffect.java`: la interfaz y el método `default applyToRange`.
2. `effects/AbstractEffect.java`: **Template Method**; `apply()` copia y llama a `process()`.
3. Efectos simples: `GainEffect`, `FadeInEffect`, `FadeOutEffect`, `ReverseEffect`, `NormalizeEffect`.
4. Efectos con más "matemática": `EchoEffect` (retroalimentación), `LowPassFilter`, `HighPassFilter`, `SpeedEffect`.
5. `effects/EffectChain.java`: el patrón **Composite**.
6. `mix/Track.java`, `mix/ClippingStrategy.java` y `mix/Mixer.java`.

**Qué probar:**
- [ ] `./mvnw test -Dtest='EffectsTest,AdvancedEffectsTest,EffectChainTest,MixerTest'`
- [ ] En la app, con `pulsos.wav`: *Eco* con 0.25 s, *Reversa* y *Velocidad* con 2. Escuchar cada uno y deshacer.
- [ ] Con `barrido_100_8000hz.wav`: *Filtro paso-bajas* a 800 Hz (el final se apaga) y *paso-altas* a 2000 Hz (el inicio se apaga).
- [ ] Probar *Preset: radio vieja*, que es una `EffectChain` de 3 efectos.
- [ ] Pestaña *Mezcla*: pista 1 = `acorde_estereo.wav` y pista 2 = `pulsos.wav` con paneo a la derecha y empezando en 0.5 s. Probar las 3 estrategias de saturación subiendo ambos volúmenes a 2.
- [ ] Ejercicio: crear un efecto nuevo siguiendo el ejemplo del Javadoc de `AbstractEffect` (por ejemplo "invertir fase") y agregarlo a `EffectOption`.

**Preguntas para discutir:** ¿qué pasaría con el eco si `decay` fuera 1? ¿Por qué `EffectChain` implementa `AudioEffect` en lugar de solo tener una lista?

---

## 4. Alejandro: `edit` + `playback` + `app`

**Orden de lectura** ([edit.md](edit.md), [playback.md](playback.md), [app.md](app.md)):

1. `edit/AudioEditor.java`: las operaciones sin deshacer.
2. `edit/EditCommand.java`, `edit/AbstractEditCommand.java` y `edit/CommandHistory.java`: el patrón **Command** y las pilas.
3. `edit/AudioDocument.java` (por qué `setBuffer` no es público) y `edit/Clipboard.java`.
4. Los comandos concretos: `TrimCommand`, `DeleteCommand`, `CutCommand`, `PasteCommand`, `ApplyEffectCommand`, `AppendCommand` y `ReplaceAudioCommand`.
5. `playback/PlaybackState.java`, `playback/PlaybackListener.java` y **`playback/AudioPlayer.java`**. Este último es el más delicado por los hilos; leer con calma `runPlayback()` y `stop()`.
6. `playback/Playable.java`, `FilePlayable.java`, `BufferPlayable.java` y `Playlist.java` (genéricos).
7. `app/Launcher.java`, `app/EffectOption.java`, `app/WaveformView.java`, `app/MixPanel.java` y `app/AudioFlexApp.java`.

**Qué probar:**
- [ ] `./mvnw test -Dtest='AudioEditorTest,CommandHistoryTest,AudioPlayerTest,PlaylistTest,EffectOptionTest'`
- [ ] **Lista de pruebas manuales de la app** (con `pulsos.wav`):
  - [ ] Arrastrar sobre la onda selecciona; un clic coloca el cursor amarillo.
  - [ ] *Cortar* (Ctrl/Cmd+X), hacer clic en otro lugar y *Pegar* (Ctrl/Cmd+V): el fragmento se mueve.
  - [ ] *Deshacer* (Ctrl/Cmd+Z) varias veces regresa al original; *Rehacer* (Ctrl/Cmd+Shift+Z) vuelve a aplicar.
  - [ ] Hacer un cambio nuevo después de deshacer: *Rehacer* se desactiva.
  - [ ] *Recortar a la selección* deja solo el fragmento.
  - [ ] *Reproducir*, *Pausa* y *Reproducir* continúan desde donde iba; *Detener* regresa al cursor. La línea roja sigue al sonido.
  - [ ] El volumen de la barra cambia el volumen al escuchar, pero no el archivo exportado.
  - [ ] Aplicar un efecto con un valor inválido (por ejemplo velocidad 10): debe salir un diálogo de error.
  - [ ] Exportar a WAV y a MP3; el título de la ventana pierde el `*` al exportar.
- [ ] En `AudioPlayer`, comentar temporalmente `lock.notifyAll()` en `play()` y ver que, tras pausar, *Reproducir* ya no reanuda: el hilo se queda dormido. **Después regresarlo.**

**Preguntas para discutir:** ¿por qué `stop()` hace `join()` fuera del `synchronized`? ¿Por qué deshacer guarda el audio anterior en lugar de "aplicar la operación inversa"? ([D16](DECISIONES.md)) ¿Para qué sirve `Platform.runLater`?

---

## 5. Cierre (todos juntos, ~30 min)

- [ ] Repasar juntos [CONCEPTOS_POO.md](CONCEPTOS_POO.md): cada quien explica los conceptos de su parte.
- [ ] Juntar las notas de "comentario poco claro" y corregirlas.
- [ ] Ensayar la demo: `DemoConsola` y luego la app (abrir → editar → efecto → mezcla → exportar con preset).
- [ ] Cuando los tres estén de acuerdo, fusionar la rama `feature/audioflex` en `main`.
