# Decisiones técnicas

Registro de las decisiones importantes del proyecto y **por qué** se tomaron. Si alguien cambia algo de esto, que agregue una entrada nueva en lugar de borrar la anterior.

---

## D1. Maven Wrapper en lugar de pedir Maven instalado
**Contexto:** no todos en el equipo tienen Maven instalado (en la máquina de Diego no estaba en el PATH).
**Decisión:** se incluye el *Maven Wrapper* (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/`), fijado a Maven 3.9.16.
**Motivo:** con solo tener el JDK, `./mvnw clean package` descarga la versión exacta de Maven la primera vez. Todos compilamos con la misma versión.

## D2. Compilar para Java 17
**Decisión:** `maven.compiler.release = 17`, aunque se desarrolle con un JDK más nuevo.
**Motivo:** es el mínimo que pide el proyecto y garantiza que el código funcione en las máquinas de todos. El compilador además avisa si alguien usa una función de Java más nueva por accidente.

## D3. JUnit 5.14.5 (no JUnit 6)
**Decisión:** se usa la última versión 5.x de JUnit Jupiter.
**Motivo:** el proyecto pide JUnit 5 y es lo que se ve en el curso. JUnit 6 ya existe, pero no aporta nada que necesitemos aquí.

## D4. Excepciones propias *checked*
**Decisión:** `AudioFlexException` hereda de `Exception` (checked), no de `RuntimeException`.
**Motivo:** los errores que representa (archivo con formato raro, tarjeta de sonido ocupada) son situaciones esperables que quien usa la librería debe atender. El compilador obliga a atraparlas o declararlas.
Los errores de programación (índice fuera de rango, parámetro inválido) usan las excepciones estándar no-checked (`IllegalArgumentException`, `IndexOutOfBoundsException`), como hace la propia librería de Java.

## D5. Lectores y escritores lanzan `IOException` además de las propias
**Decisión:** `AudioReader.read()` declara `throws IOException, UnsupportedFormatException`.
**Motivo:** un problema de disco (archivo inexistente, sin permisos) es distinto de un problema de formato, y Java ya tiene `IOException` para lo primero. No tiene sentido envolverla.

## D6. `AudioBuffer` implementa `Cloneable` con copia profunda, y además tiene constructor copia
**Decisión:** se ofrecen las dos formas de copiar.
**Motivo:** el proyecto pide `clone`/constructor copia, y tener ambas permite explicar la diferencia entre **copia superficial** (lo que hace `super.clone()`) y **copia profunda** (copiar también los arreglos). En código nuevo preferimos el constructor copia, que es más simple. `AudioInfo` no necesita copiarse porque es inmutable.

## D7. Las operaciones no modifican el buffer que reciben
**Decisión:** efectos, edición, mezcla y compresión devuelven un `AudioBuffer` nuevo.
**Motivo:** evita efectos secundarios sorpresa y simplifica deshacer/rehacer (el original sigue intacto). El costo de memoria es aceptable para audios de unos minutos.

## D8. El reproductor siempre usa 16 bits y aplica el volumen "por software"
**Decisión:** `AudioPlayer` convierte a 16 bits al reproducir y multiplica las muestras por el volumen, en lugar de usar el control de ganancia (`FloatControl`) de la tarjeta.
**Motivo:** 16 bits lo soportan todas las tarjetas de sonido, y no todas exponen `FloatControl.Type.MASTER_GAIN`. Así funciona igual en Windows, macOS y Linux.

## D9. Buffer pequeño en la línea de reproducción y corrección de posición
**Decisión:** la `SourceDataLine` se abre con un buffer de ~190 ms y `getPositionSeconds()` resta lo que todavía está en ese buffer.
**Motivo:** en una prueba real, con el buffer por defecto (~0.5 s) la posición reportada iba casi medio segundo adelantada respecto a lo que se escuchaba. Para la interfaz (cursor sobre la onda) importa que coincidan.

## D10. `SignalGenerator` en `core` y audios de prueba sintéticos
**Decisión:** los archivos de `samples/` se generan con `SampleGenerator` a partir de `SignalGenerator`.
**Motivo:** evita problemas de derechos de autor, cualquiera puede regenerarlos, y las pruebas unitarias pueden crear audio sin depender de archivos externos.
