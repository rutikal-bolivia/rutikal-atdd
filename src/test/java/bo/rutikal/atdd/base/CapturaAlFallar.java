package bo.rutikal.atdd.base;

import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestResult;

/**
 * Escucha de TestNG: se ejecuta justo después de cada método @Test (antes de los
 * @AfterMethod de limpieza y del cierre de Chrome). Si la prueba falló, guarda una
 * captura de la pantalla tal como quedó en ese momento.
 */
public class CapturaAlFallar implements IInvokedMethodListener {

    @Override
    public void afterInvocation(IInvokedMethod metodo, ITestResult resultado) {
        boolean fallo = resultado.getStatus() == ITestResult.FAILURE;
        if (metodo.isTestMethod() && fallo && resultado.getInstance() instanceof PruebaAceptacionBase prueba) {
            prueba.guardarCaptura();
        }
    }
}
