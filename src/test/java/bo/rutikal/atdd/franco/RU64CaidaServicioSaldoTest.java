package bo.rutikal.atdd.franco;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero quiero un mensaje claro cuando el servicio de
//   Mi Teleférico no responde, para saber que el problema no son mis datos.
//
// Caso de prueba (TestLink): RU-64 · Manejar una caída del servicio externo al consultar el saldo
// Flujo: Consulta pública de saldo (sitio web)
//
// Paso 1. Simular la caída: el navegador no puede resolver el servicio de billetaje
// Paso 2. Ingresar a /consultar-saldo, escribir un carnet y una fecha válidos
// Paso 3. Presionar «Consultar»
//
// Resultado esperado: se muestra «No se pudo consultar el saldo en este momento.
//   Revisa tu conexión e inténtalo de nuevo.» y no se muestran tarjetas.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU64CaidaServicioSaldoTest -Dbase.url=https://rutikalbolivia.com

public class RU64CaidaServicioSaldoTest extends PruebaAceptacionBase {

    private static final String SERVICIO_EXTERNO = "cmisocket.miteleferico.bo";

    @Override
    protected void configurarNavegador(ChromeOptions opciones) {
        // Paso 1: el servicio externo "se cae" solo para este navegador.
        opciones.addArguments("--host-resolver-rules=MAP " + SERVICIO_EXTERNO + " ~NOTFOUND");
    }

    @Test
    public void avisaQueElServicioNoRespondio() {

        /********** 1. Preparación de la prueba **********/
        abrir("/consultar-saldo");
        WebElement campoCarnet = visible(By.id("ci"));
        WebElement campoFecha = driver.findElement(By.id("fn"));

        /********** 2. Lógica de la prueba **********/
        campoCarnet.sendKeys("1234567");
        escribirValor(campoFecha, "1990-01-15");
        driver.findElement(boton("Consultar")).click();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        WebElement aviso = visible(conTexto("No se pudo consultar el saldo"));
        Assert.assertEquals(aviso.getText(),
                "No se pudo consultar el saldo en este momento. Revisa tu conexión e inténtalo de nuevo.");
        Assert.assertTrue(driver.findElements(By.xpath("//h2[contains(., 'encontrada')]")).isEmpty(),
                "No debían mostrarse tarjetas si el servicio no respondió");
    }
}
