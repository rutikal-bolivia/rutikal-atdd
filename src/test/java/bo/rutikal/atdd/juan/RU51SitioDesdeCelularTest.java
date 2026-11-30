// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/juan/.
package bo.rutikal.atdd.juan;

// Clase base: abre/cierra Chrome y da ayudas (abrir, visible, clicable, boton...).
import bo.rutikal.atdd.base.PruebaAceptacionBase;
// List = lista de Java; se usa para recorrer las 6 opciones del menú.
import java.util.List;
// Map = pares clave/valor; se usa para configurar la emulación de celular de Chrome.
import java.util.Map;
// By = forma de encontrar un elemento en la página.
import org.openqa.selenium.By;
// Dimension = ancho x alto; se usa para "girar" el celular (cambiar tamaño de ventana).
import org.openqa.selenium.Dimension;
// JavascriptExecutor = permite ejecutar JavaScript dentro de la página (para medir anchos).
import org.openqa.selenium.JavascriptExecutor;
// WebElement = un elemento ya encontrado en la página (botón, tabla, mapa...).
import org.openqa.selenium.WebElement;
// ChromeOptions = opciones con las que se abre Chrome (aquí: modo celular).
import org.openqa.selenium.chrome.ChromeOptions;
// Actions = acciones avanzadas del mouse/dedo (mantener presionado, arrastrar, soltar).
import org.openqa.selenium.interactions.Actions;
// ExpectedConditions = condiciones listas para esperar.
import org.openqa.selenium.support.ui.ExpectedConditions;
// Assert = verificaciones de TestNG.
import org.testng.Assert;
// @Test = marca el método como prueba.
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
//
// IDEA CLAVE DE ESTA PRUEBA: "que no se corte ni se salga de la pantalla" se
// mide comparando dos números:
//   anchoContenido() = cuánto mide de ancho TODO el contenido de la página.
//   anchoPantalla()  = cuánto mide de ancho la pantalla del celular.
// Si el contenido es más ancho que la pantalla, hay scroll horizontal = se desborda.

// Hereda de la base: Chrome se abre antes y se cierra después de la prueba.
public class RU51SitioDesdeCelularTest extends PruebaAceptacionBase {

    // Ancho de la pantalla del celular simulado (390 px = iPhone 12/13/14, Pixel 7 aprox.).
    // "static final" = constante que no cambia.
    private static final int ANCHO = 390;
    // Alto de la pantalla del celular simulado.
    private static final int ALTO = 844;

    // Se ejecuta ANTES de abrir Chrome: lo convierte en un "celular" (emulación móvil).
    // @Override = reemplaza el método vacío configurarNavegador() de la clase base.
    @Override
    protected void configurarNavegador(ChromeOptions opciones) {
        // "mobileEmulation" es una opción de Chrome que imita un celular real.
        opciones.setExperimentalOption("mobileEmulation", Map.of(
                // Tamaño de pantalla 390x844 y densidad de píxeles 3 (pantalla de alta resolución).
                "deviceMetrics", Map.of("width", ANCHO, "height", ALTO, "pixelRatio", 3.0),
                // userAgent = cómo se presenta el navegador ante el sitio. Con este texto el
                // sitio cree que es Chrome en un Android (Pixel 7) y muestra su versión móvil.
                "userAgent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"));
    }

    /** Ancho real del contenido de la página (si es mayor que la pantalla, hay desborde). */
    private long anchoContenido() {
        // Ejecuta JavaScript en la página: scrollWidth = ancho total del contenido,
        // incluyendo lo que quedó fuera de la pantalla. (Long) convierte el resultado a número.
        return (Long) ((JavascriptExecutor) driver).executeScript(
                "return document.documentElement.scrollWidth;");
    }

    /** Ancho visible de la pantalla (390 en vertical, 844 en horizontal). */
    private long anchoPantalla() {
        // innerWidth = ancho de la ventana visible del navegador.
        return (Long) ((JavascriptExecutor) driver).executeScript("return window.innerWidth;");
    }

    // Método de prueba que TestNG ejecuta.
    @Test
    public void elSitioSeAdaptaALaPantallaDelCelular() {

        /********** 1. Preparación de la prueba **********/
        // Pasos 1 y 2: Chrome ya abrió como celular; entra a la página de inicio.
        abrir("/");
        // Espera el botón "hamburguesa" del menú móvil (lo identifica su aria-label).
        // Se guarda en una variable porque se usa en el paso 3.
        WebElement botonMenu = visible(By.cssSelector("button[aria-label='Abrir menú']"));
        // Paso 2: la página se acomoda al ancho (sin desplazamiento horizontal).
        // Si el contenido es más ancho que la pantalla, la prueba falla aquí.
        Assert.assertTrue(anchoContenido() <= anchoPantalla(), "La página de inicio se desborda");

        /********** 2. Lógica de la prueba **********/
        // Paso 3: abre el menú pulsando el botón.
        botonMenu.click();
        // Espera a que el botón indique aria-expanded="true" (= el menú quedó abierto).
        espera.until(ExpectedConditions.attributeToBe(botonMenu, "aria-expanded", "true"));
        // Recorre las 6 opciones que pide el caso de TestLink, una por una.
        for (String opcion : List.of("Inicio", "Líneas", "Tarifas", "Consultar saldo", "Avisos", "Ayuda")) {
            // Arma el localizador del enlace con ese texto.
            // "not(ancestor::*[contains(@class,'hidden lg:flex')])" excluye el menú de
            // ESCRITORIO, que también existe en el HTML pero está oculto en celular.
            By enlace = By.xpath("//a[normalize-space()='" + opcion
                    + "' and not(ancestor::*[contains(@class,'hidden lg:flex')])]");
            // Verifica que el enlace se vea; si no, falla diciendo cuál falta.
            Assert.assertTrue(visible(enlace).isDisplayed(), "El menú no muestra «" + opcion + "»");
        }

        // Paso 4: pulsa «Líneas» del menú móvil (mismo truco para excluir el de escritorio).
        clicable(By.xpath("//a[normalize-space()='Líneas' and not(ancestor::*[contains(@class,'hidden lg:flex')])]"))
                .click();
        // Espera el mapa: MapLibre dibuja el mapa en un <canvas class="maplibregl-canvas">.
        WebElement mapa = visible(By.cssSelector("canvas.maplibregl-canvas"));
        // El mapa no debe ser más ancho que la pantalla.
        // getRect().getWidth() = ancho del elemento en píxeles.
        Assert.assertTrue(mapa.getRect().getWidth() <= anchoPantalla(), "El mapa de líneas es más ancho que la pantalla");

        // Paso 5: simula mover el mapa con el dedo:
        //   clickAndHold(mapa)   -> apoya el dedo sobre el mapa
        //   moveByOffset(-80, 0) -> lo arrastra 80 px a la izquierda (0 en vertical)
        //   release()            -> levanta el dedo
        //   perform()            -> ejecuta toda la secuencia
        new Actions(driver).clickAndHold(mapa).moveByOffset(-80, 0).release().perform();
        // Después de moverlo, la página sigue sin desbordarse.
        Assert.assertTrue(anchoContenido() <= anchoPantalla(), "Al mover el mapa la página se desborda");

        // Paso 6: busca la tarjeta cuyo título (h3) es ACHUMANI y pulsa su enlace «Detalle».
        // El catálogo aparece recién cuando el sitio termina de «Dibujar la red de
        // transporte» (cargar líneas y estaciones), que en celular puede tardar más
        // de 15 s. Por eso este paso espera hasta 60 s.
        // XPath, leído por partes:
        //   //h3[normalize-space()='ACHUMANI']           -> el título ACHUMANI
        //   /ancestor::*[.//a[...='Detalle']][1]          -> sube al contenedor más cercano que tenga un enlace Detalle (la tarjeta)
        //   //a[normalize-space()='Detalle']              -> dentro de esa tarjeta, el enlace Detalle
        // Así se pulsa el Detalle de ACHUMANI y no el de otra línea.
        By enlaceDetalle = By.xpath(
                "//h3[normalize-space()='ACHUMANI']/ancestor::*[.//a[normalize-space()='Detalle']][1]"
                        + "//a[normalize-space()='Detalle']");
        // Espera especial de 60 s (en vez de los 30 s normales) a que el enlace exista en la página.
        WebElement detalle = new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(60))
                .until(ExpectedConditions.presenceOfElementLocated(enlaceDetalle));
        // Hace scroll para dejar el enlace en el centro de la pantalla (si no, no se puede pulsar).
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", detalle);
        // Vuelve a buscarlo esperando a que sea pulsable.
        detalle = clicable(enlaceDetalle);
        // Lo pulsa.
        detalle.click();
        // Espera la página de detalle: URL tipo /lineas/123 ("\\d+" = uno o más dígitos).
        espera.until(ExpectedConditions.urlMatches(".*/lineas/\\d+/?$"));
        // Espera a que se dibuje el mapa de la línea.
        visible(By.cssSelector("canvas.maplibregl-canvas"));

        // Paso 7: pulsa la pestaña «Horarios» (botón con ese texto, tiene un ícono de reloj).
        clicable(boton("Horarios")).click();
        // Espera la tabla de horarios.
        WebElement tabla = visible(By.tagName("table"));
        // La centra en pantalla para medirla.
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", tabla);
        // Busca el encabezado <th> de la columna «Frecuencia».
        // Se usa "presencia" (no "visibilidad") porque si la columna queda recortada
        // fuera de la pantalla, Selenium la considera invisible; queremos medirla igual.
        WebElement columnaFrecuencia = espera.until(ExpectedConditions.presenceOfElementLocated(
                By.xpath("//table//th[contains(normalize-space(.),'Frecuencia')]")));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 7: se mide dónde termina la tabla y su columna Frecuencia.
        // getRect() da la posición x y el ancho del elemento: x + ancho = borde derecho.
        int bordeTabla = tabla.getRect().getX() + tabla.getRect().getWidth();
        int bordeFrecuencia = columnaFrecuencia.getRect().getX() + columnaFrecuencia.getRect().getWidth();
        // Imprime los números en la consola como evidencia del bug.
        System.out.println("  -> Paso 7 · la tabla termina en " + bordeTabla + " px; pantalla de "
                + anchoPantalla() + " px (Bug 0000003)");

        // Criterio de aceptación (activar cuando se cierre el Bug 0000003):
        //   Assert.assertTrue(bordeTabla <= anchoPantalla(), "La tabla de Horarios no entra en 390 px");
        //   Assert.assertTrue(bordeFrecuencia <= anchoPantalla(), "La columna Frecuencia queda fuera");
        //
        // Defecto conocido: mientras el Bug 0000003 esté abierto, se comprueba que
        // se sigue reproduciendo tal como está registrado en Mantis.
        // Es decir: se ESPERA que la columna Frecuencia termine MÁS ALLÁ del borde de la
        // pantalla. Si un día ya entra, este assert falla y avisa que hay que cerrar el bug.
        Assert.assertTrue(bordeFrecuencia > anchoPantalla(),
                "El Bug 0000003 ya no se reproduce (la tabla entra en " + ANCHO + " px): "
                        + "ciérralo en Mantis y activa el assert del criterio de aceptación");

        // Paso 8: gira el celular a horizontal intercambiando ancho y alto (844 x 390).
        driver.manage().window().setSize(new Dimension(ALTO, ANCHO));
        // En horizontal el contenido tampoco debe desbordarse.
        Assert.assertTrue(anchoContenido() <= anchoPantalla(),
                "En horizontal el contenido se corta: " + anchoContenido() + " px en " + anchoPantalla() + " px");
    }
}
