package bo.rutikal.atdd.nicole;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Requerimiento (historia de usuario): RF-P16 – En el sitio web público, consultar
//   líneas. RF-P02 – Ver las líneas diferenciadas por color y por ícono de medio.
//
// Caso de prueba (TestLink): RU-21 · Filtrar el mapa del sitio web por tipo de transporte
// Prueba de aceptación: verificar que el mapa del sitio web diferencia los medios de
//   transporte por color e ícono y permite mostrar solo el medio elegido.
//
// Paso 1. Abrir el navegador y entrar a rutikalbolivia.com.
//         -> Se muestra la página principal del sitio.
// Paso 2. Abrir el mapa del sitio.
//         -> Se muestran las líneas de todos los medios, cada una con su color, y un
//            filtro por cada medio con su ícono.
// Paso 3. Elegir el filtro Teleférico.
//         -> Solo se ven las líneas y estaciones de Mi Teleférico.
// Paso 4. Elegir el filtro PumaKatari.
//         -> Solo se ven las líneas y paradas de PumaKatari; los demás medios quedan ocultos.
// Paso 5. Elegir Toda la red.
//         -> Vuelven a verse las líneas de todos los medios.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU21FiltroPorTransporteTest -Dbase.url=https://rutikalbolivia.com
// Solo lee: no cambia ningún dato.

public class RU21FiltroPorTransporteTest extends PruebaAceptacionBase {

    /** Filtros de medio de transporte que el sitio muestra sobre el mapa. */
    private static final List<String> FILTROS_DE_MEDIOS = List.of("Pumakatari", "Teleférico", "Minibus", "Micro", "Trufi");

    /** Frase bajo el mapa con la cantidad de líneas, p. ej. "592 líneas disponibles con los filtros actuales." */
    private static final By RESUMEN_DE_LINEAS = By.xpath("//p[contains(normalize-space(.), 'con los filtros actuales')]");

    @Test
    public void elMapaMuestraSoloElMedioDeTransporteElegido() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: abre la página principal y espera su título (<h1>).
        abrir("/");
        boolean seVeLaPaginaPrincipal = visible(By.tagName("h1")).isDisplayed();

        /********** 2. Lógica de la prueba **********/
        // Paso 2: abre el mapa (sección «Líneas» del menú superior).
        clicable(By.xpath("//header//a[normalize-space()='Líneas']")).click();
        espera.until(ExpectedConditions.urlMatches(".*/lineas/?$"));
        boolean seVeElMapa = visible(By.cssSelector("canvas.maplibregl-canvas")).isDisplayed();
        visible(RESUMEN_DE_LINEAS);
        int lineasDeTodaLaRed = cantidadDeLineasVisibles();
        Set<String> mediosDeTodaLaRed = mediosDeLasLineasVisibles();
        boolean cadaFiltroTieneIcono = FILTROS_DE_MEDIOS.stream()
                .allMatch(medio -> !filtro(medio).findElements(By.tagName("svg")).isEmpty());

        // Paso 3: elige el filtro «Teleférico».
        elegirFiltro("Teleférico");
        Set<String> mediosConTeleferico = mediosDeLasLineasVisibles();

        // Paso 4: elige el filtro «Pumakatari».
        elegirFiltro("Pumakatari");
        Set<String> mediosConPumakatari = mediosDeLasLineasVisibles();

        // Paso 5: elige «Toda la red».
        elegirFiltro("Toda la red");
        int lineasAlVolverATodaLaRed = cantidadDeLineasVisibles();
        Set<String> mediosAlVolverATodaLaRed = mediosDeLasLineasVisibles();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 1
        Assert.assertTrue(seVeLaPaginaPrincipal, "No se mostró la página principal");
        // Paso 2: mapa con líneas de varios medios y un filtro con ícono por medio.
        Assert.assertTrue(seVeElMapa, "No se mostró el mapa");
        Assert.assertTrue(mediosDeTodaLaRed.size() > 1, "El mapa no muestra varios medios: " + mediosDeTodaLaRed);
        Assert.assertTrue(cadaFiltroTieneIcono, "Algún filtro de medio no tiene su ícono");
        // Paso 3: solo Mi Teleférico.
        Assert.assertEquals(mediosConTeleferico, Set.of("MI TELEFÉRICO"),
                "Con el filtro Teleférico se ven otros medios");
        // Paso 4: solo PumaKatari.
        Assert.assertEquals(mediosConPumakatari, Set.of("PUMAKATARI"),
                "Con el filtro Pumakatari se ven otros medios");
        // Paso 5: vuelve toda la red.
        Assert.assertEquals(lineasAlVolverATodaLaRed, lineasDeTodaLaRed,
                "Al elegir Toda la red no volvieron todas las líneas");
        Assert.assertEquals(mediosAlVolverATodaLaRed, mediosDeTodaLaRed,
                "Al elegir Toda la red no volvieron todos los medios");
    }

    /** Botón de filtro cuyo texto es el indicado (por ejemplo "Teleférico"). */
    private WebElement filtro(String nombre) {
        return visible(By.xpath("//button[@aria-pressed and normalize-space()='" + nombre + "']"));
    }

    /**
     * Pulsa un filtro y espera a que quede marcado (aria-pressed="true"). El sitio
     * marca el filtro y actualiza la lista de líneas al mismo tiempo.
     */
    private void elegirFiltro(String nombre) {
        WebElement boton = filtro(nombre);
        boton.click();
        espera.until(ExpectedConditions.attributeToBe(boton, "aria-pressed", "true"));
    }

    /** Número con el que empieza la frase "N líneas disponibles con los filtros actuales." */
    private int cantidadDeLineasVisibles() {
        String resumen = driver.findElement(RESUMEN_DE_LINEAS).getText();
        return Integer.parseInt(resumen.replaceAll("^(\\d+).*", "$1"));
    }

    /**
     * Medios de transporte de las tarjetas de líneas que se ven (el texto pequeño
     * sobre el nombre de cada línea, por ejemplo "PUMAKATARI" o "MI TELEFÉRICO").
     */
    private Set<String> mediosDeLasLineasVisibles() {
        return driver.findElements(By.xpath(
                        "//section[@aria-labelledby='line-list-title']//article//h3/preceding-sibling::div[1]"))
                .stream()
                .map(WebElement::getText)
                .collect(Collectors.toSet());
    }
}
