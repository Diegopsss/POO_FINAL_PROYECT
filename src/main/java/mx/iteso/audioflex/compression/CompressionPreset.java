package mx.iteso.audioflex.compression;

/** Niveles de calidad para exportar. Bajar la calidad hace el archivo más pequeño. */
public enum CompressionPreset {

    HIGH("Alta calidad", 44100, false, 16, 192),
    MEDIUM("Calidad media", 32000, false, 16, 128),
    LOW("Calidad baja (voz)", 22050, true, 8, 64);

    private final String displayName;
    private final int sampleRate;
    private final boolean mono;
    private final int bitsPerSample;  // solo aplica a WAV; el MP3 siempre usa 16
    private final int mp3BitrateKbps;

    CompressionPreset(String displayName, int sampleRate, boolean mono, int bitsPerSample, int mp3BitrateKbps) {
        this.displayName = displayName;
        this.sampleRate = sampleRate;
        this.mono = mono;
        this.bitsPerSample = bitsPerSample;
        this.mp3BitrateKbps = mp3BitrateKbps;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public boolean isMono() {
        return mono;
    }

    public int getBitsPerSample() {
        return bitsPerSample;
    }

    public int getMp3BitrateKbps() {
        return mp3BitrateKbps;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
