package bo.rutikal.atdd.alan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero de Mi Teleférico quiero consultar el saldo de mis
//   tarjetas, incluida la tarjeta virtual YALA, desde el sitio web para saber si puedo
//   pagar mi viaje.
//
// Caso de prueba (TestLink): RU-7 · Consultar el saldo de una tarjeta de Mi Teleférico (v3)
// Requerimiento: RF-P17 – En el sitio web, consultar el saldo de las tarjetas de
//   Mi Teleférico, incluida la tarjeta virtual YALA, con el número de carnet y la
//   fecha de nacimiento.
// Flujo: F1 · Consulta pública (sitio web)
//
// Pre-condiciones:
//   - Tener conexión a internet.
//   - Tener el carnet y la fecha de nacimiento de una persona de prueba con tarjeta
//     de Mi Teleférico y tarjeta virtual YALA.
//
// Paso 1. Abrir el navegador y entrar a rutikalbolivia.com. -> Se muestra la página principal.
// Paso 2. Pulsar Consultar saldo en el menú. -> Se muestra el formulario con los campos
//         Carnet de identidad y Fecha de nacimiento.
// Paso 3. Pulsar Consultar sin llenar nada. -> Aparecen mensajes claros en los campos obligatorios.
// Paso 4. Escribir el carnet de la persona de prueba y una fecha de nacimiento equivocada.
//         -> Los dos campos quedan llenos.
// Paso 5. Pulsar Consultar. -> Sale un mensaje de que no se encontró la tarjeta y no se
//         muestra ningún dato.
// Paso 6. Cambiar la fecha de nacimiento por la correcta. -> El campo muestra la fecha correcta.
// Paso 7. Pulsar Consultar. -> Se muestran en bolivianos el saldo de la tarjeta de
//         Mi Teleférico y el de la tarjeta YALA.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU07ConsultarSaldoTest -Dbase.url=https://rutikalbolivia.com
//   -Dsaldo.ci=TU_CARNET -Dsaldo.fecha=AAAA-MM-DD
// Los datos de la persona de prueba son personales: nunca van en el código. Se pasan con -D
// o con SALDO_CI y SALDO_FECHA en el .env. Sin ellos la prueba queda omitida (skipped).
// Solo lee: se puede ejecutar contra producción.

public class RU07ConsultarSaldoTest extends PruebaAceptacionBase {

    /** Mensaje de error de la consulta (el recuadro que aparece debajo del formulario). */
    private static final By MENSAJE_ERROR = By.cssSelector("form + div span");
    private static final By SIN_TARJETAS = conTexto("No hay tarjetas registradas");
    private static final By RESUMEN = By.xpath("//h2[contains(., 'encontrada')]");

    /** El servicio de Mi Teleférico puede tardar: hasta 45 s por consulta. */
    private WebDriverWait esperaServicio() {
        return new WebDriverWait(driver, Duration.ofSeconds(45));
    }

    private void consultar() {
        clicable(boton("Consultar")).click();
    }

    @Test
    public void muestraElSaldoDeMiTelefericoYDeYala() {

        /********** 1. Preparación de la prueba **********/
        String carnet = requerido("saldo.ci", "SALDO_CI");
        String nacimiento = requerido("saldo.fecha", "SALDO_FECHA");
        String nacimientoEquivocado = LocalDate.parse(nacimiento).minusDays(1).toString();

        /********** 2. Lógica de la prueba **********/
        // Paso 1: página principal.
        abrir("/");
        // Paso 2: «Consultar saldo» en el menú superior.
        clicable(By.xpath("//nav//a[contains(@href,'/consultar-saldo')]")).click();
        WebElement campoCarnet = visible(By.id("ci"));
        WebElement campoFecha = visible(By.id("fn"));

        // Paso 3: consultar sin llenar nada.
        consultar();
        String errorCarnet = visible(By.id("ci-error")).getText();
        String errorFecha = visible(By.id("fn-error")).getText();

        // Paso 4 y 5: carnet correcto con fecha equivocada.
        campoCarnet.sendKeys(carnet);
        escribirValor(campoFecha, nacimientoEquivocado);
        String fechaEquivocadaEscrita = campoFecha.getAttribute("value");
        consultar();
        esperaServicio().until(ExpectedConditions.or(
                ExpectedConditions.visibilityOfElementLocated(MENSAJE_ERROR),
                ExpectedConditions.visibilityOfElementLocated(SIN_TARJETAS)));
        String mensajeNoEncontrada = driver.findElements(MENSAJE_ERROR).isEmpty()
                ? driver.findElement(SIN_TARJETAS).getText()
                : driver.findElement(MENSAJE_ERROR).getText();
        boolean datosConFechaEquivocada = driver.getPageSource().contains("Bs. ");

        // Paso 6 y 7: fecha correcta.
        escribirValor(campoFecha, nacimiento);
        String fechaCorrectaEscrita = campoFecha.getAttribute("value");
        consultar();
        String resumen = esperaServicio()
                .until(ExpectedConditions.visibilityOfElementLocated(RESUMEN)).getText();
        List<WebElement> tarjetas = driver.findElements(By.xpath("//h2[contains(., 'encontrada')]/following-sibling::div/div"));
        long tarjetasYala = tarjetas.stream().filter(t -> t.getText().toUpperCase().contains("YALA")).count();
        long tarjetasTeleferico = tarjetas.size() - tarjetasYala;
        boolean todasEnBolivianos = tarjetas.stream().allMatch(t -> t.getText().contains("Bs. "));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertFalse(errorCarnet.isBlank(), "Paso 3: no hay mensaje en el campo Carnet de identidad");
        Assert.assertFalse(errorFecha.isBlank(), "Paso 3: no hay mensaje en el campo Fecha de nacimiento");
        Assert.assertEquals(fechaEquivocadaEscrita, nacimientoEquivocado, "Paso 4: la fecha no quedó escrita");
        Assert.assertFalse(mensajeNoEncontrada.isBlank(), "Paso 5: no se mostró que no se encontró la tarjeta");
        Assert.assertFalse(datosConFechaEquivocada, "Paso 5: se mostraron saldos con la fecha equivocada");
        Assert.assertEquals(fechaCorrectaEscrita, nacimiento, "Paso 6: la fecha correcta no quedó escrita");
        Assert.assertTrue(resumen.matches("\\d+ tarjetas? encontradas?"), "Paso 7: resumen inesperado: " + resumen);
        Assert.assertTrue(tarjetasTeleferico >= 1, "Paso 7: no se muestra la tarjeta de Mi Teleférico");
        Assert.assertTrue(tarjetasYala >= 1, "Paso 7: no se muestra la tarjeta YALA");
        Assert.assertTrue(todasEnBolivianos, "Paso 7: algún saldo no se muestra en bolivianos (Bs.)");
    }
}
