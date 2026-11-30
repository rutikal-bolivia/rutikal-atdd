package bo.rutikal.atdd.franco;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como operador quiero que una parada siga cerrada mientras
//   quede alguna alerta vigente sobre ella, para que finalizar un aviso no reabra
//   una parada que otro aviso mantiene cerrada.
//
// Caso de prueba (TestLink): RU-71 · Mantener una parada cerrada mientras quede otra alerta vigente
// Flujo: F3 · Catálogo y comunicación (panel web)
//
// Paso 1. Iniciar sesión como operador y abrir /admin/alertas
// Paso 2. Publicar dos alertas de tipo cierre que afecten la misma parada
// Paso 3. Finalizar solo la primera alerta
// Paso 4. Revisar el tablero y la vista «Elementos inhabilitados»
//
// Resultado esperado: tras «Alerta finalizada», la segunda alerta sigue en «Activas ahora»
//   y la parada sigue inhabilitada, ahora solo por la segunda alerta.
/****************************************/
// Ejecutar (entorno local): mvn clean test -Dtest=RU71ParadaSigueCerradaTest
//   Necesita RUTIKAL_OPERADOR_CORREO / RUTIKAL_OPERADOR_CLAVE.

public class RU71ParadaSigueCerradaTest extends PruebaAceptacionBase {

    private static final By TITULO_ALERTA = By.id("alerta-titulo");

    /** Bloque «Paradas afectadas (N)» del editor de alertas. */
    private static final String BLOQUE_PARADAS =
            "//h3[starts-with(normalize-space(), 'Paradas afectadas')]/ancestor::section[1]";

    /** Opciones (casillas) de la lista de paradas del editor. */
    private static final By PARADAS_DEL_EDITOR = By.xpath(BLOQUE_PARADAS + "//label[input[@type='checkbox']]");

    /** Una alerta recién creada puede tardar hasta 30 s en pasar a «Activas ahora» (reloj del panel). */
    private static final Duration ESPERA_ACTIVA = Duration.ofSeconds(45);

    /** Parada del catálogo, identificada por su nombre y su dirección. */
    private record Parada(String nombre, String direccion) {
    }

    @Test
    public void laParadaSigueCerradaPorLaAlertaQueQuedaVigente() {

        /********** 1. Preparación de la prueba **********/
        exigirEntornoLocal();
        String primera = unico("ATDD cierre 1");
        String segunda = unico("ATDD cierre 2");
        iniciarSesionComo("operador");
        abrir("/admin/alertas");
        Parada parada = publicarAlertaDeCierre(primera, null);
        publicarAlertaDeCierre(segunda, parada);
        esperarActiva(primera);
        esperarActiva(segunda);

        /********** 2. Lógica de la prueba **********/
        tarjetaDeAlerta(primera).findElement(By.xpath(".//button[normalize-space()='Finalizar']")).click();
        clicable(By.xpath("//div[@role='dialog']//button[normalize-space()='Finalizar ahora']")).click();
        visible(conTexto("Alerta finalizada"));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Se recarga el panel para leer el estado guardado en el servidor.
        driver.navigate().refresh();
        Assert.assertTrue(visible(alertaEnGrupo("Activas ahora", segunda)).isDisplayed(),
                "La segunda alerta debía seguir en «Activas ahora»");
        Assert.assertFalse(driver.findElements(alertaEnGrupo("Finalizadas", primera)).isEmpty(),
                "La primera alerta debía pasar a «Finalizadas»");

        clicable(By.xpath("//button[.//span[normalize-space()='Elementos inhabilitados']]")).click();
        By paradaCerradaPorSegunda = By.xpath("//li[.//span[normalize-space()=" + literal(parada.nombre()) + "]"
                + " and .//button[@title=" + literal("Editar «" + segunda + "»") + "]]");
        Assert.assertTrue(visible(paradaCerradaPorSegunda).isDisplayed(),
                "La parada «" + parada.nombre() + "» debía seguir inhabilitada por la segunda alerta");
        Assert.assertTrue(driver.findElements(By.xpath(
                        "//button[@title=" + literal("Editar «" + primera + "»") + "]")).isEmpty(),
                "La alerta finalizada no debía seguir inhabilitando la parada");
    }

    /**
     * «Nueva alerta» de tipo cierre, severidad alta y una hora de vigencia sobre una
     * parada. Si no se indica la parada, usa la primera del catálogo. Devuelve la parada.
     */
    private Parada publicarAlertaDeCierre(String titulo, Parada parada) {
        clicable(boton("Nueva alerta")).click();
        visible(TITULO_ALERTA).sendKeys(titulo);
        driver.findElement(By.id("alerta-descripcion"))
                .sendKeys("Prueba de aceptación RU-71: cierre temporal de la parada.");
        elegirOpcion("Cierre");
        elegirOpcion("Alta");
        elegirOpcion("1 hora");

        WebElement opcion = parada == null ? primeraParada() : buscarParada(parada);
        Parada elegida = new Parada(
                opcion.findElement(By.xpath("./span/span[1]")).getText().trim(),
                opcion.findElement(By.xpath("./span/span[2]")).getText().trim());
        opcion.click();
        espera.until(ExpectedConditions.elementSelectionStateToBe(
                opcion.findElement(By.tagName("input")), true));

        driver.findElement(By.cssSelector("button[type='submit'][form='alerta-editor-form']")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO_ALERTA));
        tarjetaDeAlerta(titulo);
        return elegida;
    }

    /** Botón de opción del editor (tipo, severidad o duración) por su texto; queda marcado. */
    private void elegirOpcion(String texto) {
        WebElement opcion = clicable(By.xpath(
                "//div[@role='dialog']//button[@aria-pressed and normalize-space()=" + literal(texto) + "]"));
        opcion.click();
        espera.until(ExpectedConditions.attributeToBe(opcion, "aria-pressed", "true"));
    }

    private WebElement primeraParada() {
        return visible(PARADAS_DEL_EDITOR);
    }

    /** Busca la parada por nombre y elige la opción con ese nombre y esa dirección. */
    private WebElement buscarParada(Parada parada) {
        visible(PARADAS_DEL_EDITOR);
        driver.findElement(By.cssSelector("input[aria-label='Buscar parada por nombre o dirección…']"))
                .sendKeys(parada.nombre());
        By opcion = By.xpath(BLOQUE_PARADAS + "//label[input[@type='checkbox']"
                + " and span/span[1][normalize-space()=" + literal(parada.nombre()) + "]"
                + " and span/span[2][normalize-space()=" + literal(parada.direccion()) + "]]");
        return visible(opcion);
    }

    private WebElement tarjetaDeAlerta(String titulo) {
        return visible(By.xpath("//article[.//h3[normalize-space()=" + literal(titulo) + "]]"));
    }

    private void esperarActiva(String titulo) {
        new WebDriverWait(driver, ESPERA_ACTIVA)
                .withMessage("La alerta «" + titulo + "» no llegó a «Activas ahora»")
                .until(ExpectedConditions.visibilityOfElementLocated(alertaEnGrupo("Activas ahora", titulo)));
    }

    private static By alertaEnGrupo(String grupo, String titulo) {
        return By.xpath("//section[header/h2[normalize-space()=" + literal(grupo) + "]]"
                + "//article//h3[normalize-space()=" + literal(titulo) + "]");
    }

    /** Literal XPath seguro aunque el texto tenga comillas (nombres de paradas). */
    private static String literal(String texto) {
        if (!texto.contains("'")) {
            return "'" + texto + "'";
        }
        return "concat('" + texto.replace("'", "', \"'\", '") + "')";
    }

    /** Esta prueba crea y finaliza alertas: nunca contra producción. */
    private void exigirEntornoLocal() {
        if (baseUrl.contains("rutikalbolivia.com")) {
            throw new SkipException("RU-71 crea datos: solo se ejecuta en el entorno local");
        }
    }
}
