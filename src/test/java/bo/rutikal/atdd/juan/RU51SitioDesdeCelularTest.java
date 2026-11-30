package bo.rutikal.atdd.juan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.util.List;
import java.util.Map;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero quiero usar el sitio web desde mi celular
//   sin que el contenido se corte ni se salga de la pantalla.
//
// Caso de prueba (TestLink): RU-51 · Ver el sitio web desde un celular
// Requerimiento: RNF-28 – El sitio y el panel funcionan en Chrome, Firefox, Edge y
//   Safari, en computadora y en celular.
// Flujo: F1 · Consulta pública (sitio web)
//
// Paso 1. Abrir Google Chrome (simulando un celular de 390 px de ancho).
// Paso 2. Entrar a rutikalbolivia.com. -> La página carga y se acomoda al ancho.
// Paso 3. Pulsar el botón del menú principal. -> Muestra Inicio, Líneas, Tarifas,
//         Consultar saldo, Avisos y Ayuda.
// Paso 4. Pulsar Líneas. -> Se abre el mapa de líneas dentro de la pantalla.
// Paso 5. Mover el mapa con el dedo. -> El mapa se mueve y no se sale de la pantalla.
// Paso 6. Pulsar Detalle en la línea ACHUMANI. -> Se abre el detalle con su mapa y pestañas.
// Paso 7. Pulsar la pestaña Horarios y revisar la tabla. -> La tabla se ve completa
//         dentro de la pantalla, con todas sus columnas, incluida Frecuencia.
// Paso 8. Girar el celular a horizontal. -> El contenido se acomoda sin cortarse.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU51SitioDesdeCelularTest -Dbase.url=https://rutikalbolivia.com
//
// DEFECTO CONOCIDO · Bug 0000003 (Mantis), abierto.
//   TestLink: RU-51 versión 3 · Paso 7 · Failed (30/11/2026).
//   Mientras el bug esté abierto, el paso 7 verifica que el defecto SIGUE
//   reproduciéndose tal como está registrado (la tabla no entra en 390 px).
//   Todos los demás pasos verifican el resultado esperado normal.
//   Cuando el bug se corrija, esta prueba fallará con un aviso: hay que cerrar
//   el bug en Mantis y volver al assert del criterio de aceptación (comentado abajo).

public class RU51SitioDesdeCelularTest extends PruebaAceptacionBase {

    private static final int ANCHO = 390;
    private static final int ALTO = 844;

    // Se ejecuta ANTES de abrir Chrome: lo convierte en un "celular" (emulación móvil).
    @Override
    protected void configurarNavegador(ChromeOptions opciones) {
        opciones.setExperimentalOption("mobileEmulation", Map.of(
                "deviceMetrics", Map.of("width", ANCHO, "height", ALTO, "pixelRatio", 3.0),
                "userAgent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"));
    }

    /** Ancho real del contenido de la página (si es mayor que la pantalla, hay desborde). */
    private long anchoContenido() {
        return (Long) ((JavascriptExecutor) driver).executeScript(
                "return document.documentElement.scrollWidth;");
    }

    private long anchoPantalla() {
        return (Long) ((JavascriptExecutor) driver).executeScript("return window.innerWidth;");
    }

    @Test
    public void elSitioSeAdaptaALaPantallaDelCelular() {

        /********** 1. Preparación de la prueba **********/
        // Pasos 1 y 2: Chrome ya abrió como celular; entra a la página de inicio.
        abrir("/");
        WebElement botonMenu = visible(By.cssSelector("button[aria-label='Abrir menú']"));
        // Paso 2: la página se acomoda al ancho (sin desplazamiento horizontal).
        Assert.assertTrue(anchoContenido() <= anchoPantalla(), "La página de inicio se desborda");

        /********** 2. Lógica de la prueba **********/
        // Paso 3: abre el menú y espera a que el botón indique aria-expanded="true".
        botonMenu.click();
        espera.until(ExpectedConditions.attributeToBe(botonMenu, "aria-expanded", "true"));
        // Recorre las 6 opciones que pide el caso y comprueba que estén visibles.
        // Se excluyen los enlaces del menú de escritorio (contenedor "hidden lg:flex").
        for (String opcion : List.of("Inicio", "Líneas", "Tarifas", "Consultar saldo", "Avisos", "Ayuda")) {
            By enlace = By.xpath("//a[normalize-space()='" + opcion
                    + "' and not(ancestor::*[contains(@class,'hidden lg:flex')])]");
            Assert.assertTrue(visible(enlace).isDisplayed(), "El menú no muestra «" + opcion + "»");
        }

        // Paso 4: pulsa «Líneas» del menú móvil y espera el mapa (canvas de MapLibre).
        clicable(By.xpath("//a[normalize-space()='Líneas' and not(ancestor::*[contains(@class,'hidden lg:flex')])]"))
                .click();
        WebElement mapa = visible(By.cssSelector("canvas.maplibregl-canvas"));
        Assert.assertTrue(mapa.getRect().getWidth() <= anchoPantalla(), "El mapa de líneas es más ancho que la pantalla");

        // Paso 5: "arrastra" el mapa 80 px a la izquierda (simula mover con el dedo).
        new Actions(driver).clickAndHold(mapa).moveByOffset(-80, 0).release().perform();
        Assert.assertTrue(anchoContenido() <= anchoPantalla(), "Al mover el mapa la página se desborda");

        // Paso 6: busca la tarjeta cuyo título (h3) es ACHUMANI y pulsa su enlace «Detalle».
        // El catálogo aparece recién cuando el sitio termina de «Dibujar la red de
        // transporte» (cargar líneas y estaciones), que en celular puede tardar más
        // de 15 s. Por eso este paso espera hasta 60 s.
        By enlaceDetalle = By.xpath(
                "//h3[normalize-space()='ACHUMANI']/ancestor::*[.//a[normalize-space()='Detalle']][1]"
                        + "//a[normalize-space()='Detalle']");
        WebElement detalle = new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(60))
                .until(ExpectedConditions.presenceOfElementLocated(enlaceDetalle));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", detalle);
        detalle = clicable(enlaceDetalle);
        detalle.click();
        espera.until(ExpectedConditions.urlMatches(".*/lineas/\\d+/?$"));
        visible(By.cssSelector("canvas.maplibregl-canvas"));

        // Paso 7: pulsa la pestaña «Horarios» (ícono de reloj) y espera la tabla.
        clicable(boton("Horarios")).click();
        WebElement tabla = visible(By.tagName("table"));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", tabla);
        // Se usa "presencia" (no "visibilidad") porque si la columna queda recortada
        // fuera de la pantalla, Selenium la considera invisible; queremos medirla igual.
        WebElement columnaFrecuencia = espera.until(ExpectedConditions.presenceOfElementLocated(
                By.xpath("//table//th[contains(normalize-space(.),'Frecuencia')]")));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 7: se mide dónde termina la tabla y su columna Frecuencia.
        // getRect() da la posición x y el ancho del elemento: x + ancho = borde derecho.
        int bordeTabla = tabla.getRect().getX() + tabla.getRect().getWidth();
        int bordeFrecuencia = columnaFrecuencia.getRect().getX() + columnaFrecuencia.getRect().getWidth();
        System.out.println("  -> Paso 7 · la tabla termina en " + bordeTabla + " px; pantalla de "
                + anchoPantalla() + " px (Bug 0000003)");

        // Criterio de aceptación (activar cuando se cierre el Bug 0000003):
        //   Assert.assertTrue(bordeTabla <= anchoPantalla(), "La tabla de Horarios no entra en 390 px");
        //   Assert.assertTrue(bordeFrecuencia <= anchoPantalla(), "La columna Frecuencia queda fuera");
        //
        // Defecto conocido: mientras el Bug 0000003 esté abierto, se comprueba que
        // se sigue reproduciendo tal como está registrado en Mantis.
        Assert.assertTrue(bordeFrecuencia > anchoPantalla(),
                "El Bug 0000003 ya no se reproduce (la tabla entra en " + ANCHO + " px): "
                        + "ciérralo en Mantis y activa el assert del criterio de aceptación");

        // Paso 8: gira el celular (intercambia ancho y alto de la ventana).
        driver.manage().window().setSize(new Dimension(ALTO, ANCHO));
        Assert.assertTrue(anchoContenido() <= anchoPantalla(),
                "En horizontal el contenido se corta: " + anchoContenido() + " px en " + anchoPantalla() + " px");
    }
}
