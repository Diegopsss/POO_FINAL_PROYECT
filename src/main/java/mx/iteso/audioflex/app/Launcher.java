/*
 * =============================================================================
 *  Launcher.java  -  paquete mx.iteso.audioflex.app
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Clase con main() que arranca la aplicación JavaFX. Existe solo para poder
 *    ejecutar la app con el botón "Run" de IntelliJ o con "java -cp".
 *
 *  Relación con otras clases:
 *    Llama a AudioFlexApp.main().
 *
 *  Conceptos de POO aplicados:
 *    - Método static main como punto de entrada.
 *    - Delegación: no hace nada por sí misma, delega en AudioFlexApp.
 * =============================================================================
 */
package mx.iteso.audioflex.app;

/**
 * Lanzador de la aplicación.
 *
 * <p><b>¿Por qué existe?</b> Cuando la clase con {@code main} hereda de
 * {@code javafx.application.Application} y JavaFX está en el classpath (no en el
 * module-path), Java muestra el error "JavaFX runtime components are missing". Si el
 * {@code main} está en una clase que NO hereda de Application, ese chequeo no se hace y
 * la app arranca normalmente. Con {@code ./mvnw javafx:run} no hace falta, porque el
 * plugin ya configura los módulos.</p>
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * @param args se pasan tal cual a la aplicación (opcional: archivo a abrir)
     */
    public static void main(String[] args) {
        AudioFlexApp.main(args);
    }
}
