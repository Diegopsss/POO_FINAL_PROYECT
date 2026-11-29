/*
 * =============================================================================
 *  EffectOption.java  -  paquete mx.iteso.audioflex.app
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Catálogo de los efectos que ofrece la interfaz: para cada uno guarda su
 *    nombre, qué parámetro pide (si pide alguno), un valor sugerido y cómo
 *    crear el objeto efecto con ese parámetro.
 *
 *  Relación con otras clases:
 *    Crea objetos de todas las clases del paquete effects. AudioFlexApp lo usa
 *    para llenar la lista desplegable de efectos.
 *
 *  Conceptos de POO aplicados:
 *    - Enum con atributos, constructor y métodos.
 *    - Interfaz funcional (DoubleFunction) y lambdas / referencias a
 *      constructor (FadeInEffect::new): cada constante "sabe" fabricar su efecto
 *      (una especie de patrón Factory dentro del enum).
 *    - Polimorfismo: create() siempre devuelve un AudioEffect.
 *    - Composite: la opción RADIO crea una EffectChain.
 * =============================================================================
 */
package mx.iteso.audioflex.app;

import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.effects.EchoEffect;
import mx.iteso.audioflex.effects.EffectChain;
import mx.iteso.audioflex.effects.FadeInEffect;
import mx.iteso.audioflex.effects.FadeOutEffect;
import mx.iteso.audioflex.effects.GainEffect;
import mx.iteso.audioflex.effects.HighPassFilter;
import mx.iteso.audioflex.effects.LowPassFilter;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.effects.ReverseEffect;
import mx.iteso.audioflex.effects.SpeedEffect;

import java.util.function.DoubleFunction;

/**
 * Efectos disponibles en la interfaz.
 */
public enum EffectOption {

    /** Sube o baja el volumen ({@code GainEffect}); el parámetro va en decibeles. */
    GAIN("Ganancia", "Cambio en dB (+6 ≈ doble, -6 ≈ mitad)", 3, GainEffect::fromDecibels),
    /** Entrada gradual ({@code FadeInEffect}). */
    FADE_IN("Fade in", "Duración en segundos", 1, FadeInEffect::new),
    /** Salida gradual ({@code FadeOutEffect}). */
    FADE_OUT("Fade out", "Duración en segundos", 1, FadeOutEffect::new),
    /** Lleva el pico a casi el máximo ({@code NormalizeEffect}). */
    NORMALIZE("Normalizar", null, 0, value -> new NormalizeEffect()),
    /** Invierte el audio en el tiempo ({@code ReverseEffect}). */
    REVERSE("Reversa", null, 0, value -> new ReverseEffect()),
    /** Eco con repeticiones al 50% ({@code EchoEffect}). */
    ECHO("Eco", "Retardo en segundos (cada repetición al 50%)", 0.25, value -> new EchoEffect(value, 0.5f)),
    /** Atenúa los agudos ({@code LowPassFilter}). */
    LOW_PASS("Filtro paso-bajas", "Frecuencia de corte en Hz", 800, LowPassFilter::new),
    /** Atenúa los graves ({@code HighPassFilter}). */
    HIGH_PASS("Filtro paso-altas", "Frecuencia de corte en Hz", 1000, HighPassFilter::new),
    /** Cambia velocidad y tono ({@code SpeedEffect}). */
    SPEED("Velocidad", "Factor entre 0.25 y 4 (2 = doble de rápido)", 1.5, SpeedEffect::new),
    /** Cadena de 3 efectos que simula una radio vieja ({@code EffectChain}, patrón Composite). */
    RADIO("Preset: radio vieja (cadena de 3 efectos)", null, 0, value -> new EffectChain("Radio vieja")
            .add(new HighPassFilter(500))
            .add(new LowPassFilter(3000))
            .add(new NormalizeEffect(0.8f)));

    private final String displayName;
    private final String parameterLabel;
    private final double defaultValue;
    private final DoubleFunction<AudioEffect> factory;

    EffectOption(String displayName, String parameterLabel, double defaultValue,
                 DoubleFunction<AudioEffect> factory) {
        this.displayName = displayName;
        this.parameterLabel = parameterLabel;
        this.defaultValue = defaultValue;
        this.factory = factory;
    }

    /** @return {@code true} si el efecto necesita que el usuario escriba un valor */
    public boolean hasParameter() {
        return parameterLabel != null;
    }

    /** @return descripción del parámetro, o cadena vacía si no tiene */
    public String getParameterLabel() {
        return hasParameter() ? parameterLabel : "";
    }

    /** @return valor sugerido para el parámetro */
    public double getDefaultValue() {
        return defaultValue;
    }

    /**
     * Crea el efecto.
     *
     * @param parameter valor del parámetro (se ignora si el efecto no tiene)
     * @return el efecto listo para aplicarse
     * @throws IllegalArgumentException si el valor está fuera de rango (lo valida el efecto)
     */
    public AudioEffect create(double parameter) {
        return factory.apply(parameter);
    }

    @Override
    public String toString() {
        return displayName;
    }
}
