// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/base/.
package bo.rutikal.atdd.base;

// IInvokedMethod = información del método que TestNG acaba de ejecutar.
import org.testng.IInvokedMethod;
// IInvokedMethodListener = interfaz para "escuchar" cada método que ejecuta TestNG.
import org.testng.IInvokedMethodListener;
// ITestResult = resultado de la prueba (pasó, falló, se omitió).
import org.testng.ITestResult;

/**
 * Escucha de TestNG: se ejecuta justo después de cada método @Test (antes de los
 * @AfterMethod de limpieza y del cierre de Chrome). Si la prueba falló, guarda una
 * captura de la pantalla tal como quedó en ese momento.
 *
 * Se activa con @Listeners(CapturaAlFallar.class) en PruebaAceptacionBase, así
 * que funciona para todas las pruebas sin tener que repetir nada en cada una.
 */
// "implements" = esta clase cumple el contrato de un listener de TestNG.
public class CapturaAlFallar implements IInvokedMethodListener {

    // TestNG llama a este método automáticamente después de ejecutar cada método.
    @Override
    public void afterInvocation(IInvokedMethod metodo, ITestResult resultado) {
        // true si el estado del resultado es FAILURE (la prueba falló).
        boolean fallo = resultado.getStatus() == ITestResult.FAILURE;
        // Solo actúa si se cumplen las 3 condiciones:
        //   1) metodo.isTestMethod() -> era un @Test (no un @BeforeMethod/@AfterMethod).
        //   2) fallo                 -> la prueba falló.
        //   3) la instancia es una PruebaAceptacionBase -> tiene un Chrome del que sacar la captura.
        //      ("instanceof ... prueba" además la guarda en la variable "prueba").
        if (metodo.isTestMethod() && fallo && resultado.getInstance() instanceof PruebaAceptacionBase prueba) {
            // Guarda la captura en target/capturas/.
            prueba.guardarCaptura();
        }
    }
}
