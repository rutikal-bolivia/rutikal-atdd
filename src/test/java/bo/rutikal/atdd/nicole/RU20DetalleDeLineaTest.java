package bo.rutikal.atdd.nicole;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Requerimiento (historia de usuario): RF-P16 – En el sitio web público, consultar
//   líneas, horarios y tarifas. RF-P12 – Consultar horarios por tipo de día y tarifas
//   por tipo de pasajero.
//
// Caso de prueba (TestLink): RU-20 · Consultar el detalle de una línea en el sitio web
// Prueba de aceptación: verificar que en el sitio web público se puede buscar una línea
//   y ver su trazado, paradas, sentido, horarios por tipo de día y tarifas por tipo de pasajero.
//
// Paso 1. Abrir el navegador y entrar a rutikalbolivia.com.
//         -> Se muestra la página principal del sitio.
// Paso 2. Entrar a la sección Líneas.
//         -> Se muestra la lista de líneas, cada una con su color y el ícono de su medio.
// Paso 3. Escribir el nombre de la línea en el buscador.
//         -> La línea aparece en los resultados.
// Paso 4. Abrir la línea.
//         -> Se ven el trazado en el mapa, la lista ordenada de paradas y el sentido.
// Paso 5. Cambiar el sentido de ida a vuelta.
//         -> Se muestran el trazado y las paradas del sentido de vuelta.
// Paso 6. Abrir la sección Horarios.
//         -> Se muestran los horarios por tipo de día y coinciden con los del panel.
// Paso 7. Abrir la sección Tarifas.
//         -> Se muestran en Bs las tarifas de adulto, estudiante, tercera edad, niño y
//            persona con discapacidad, y coinciden con las del panel.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU20DetalleDeLineaTest -Dbase.url=https://rutikalbolivia.com
// Solo lee: no cambia ningún dato.

public class RU20DetalleDeLineaTest extends PruebaAceptacionBase {

    /** Línea publicada que se consulta (tiene trazado, paradas, horarios y tarifas). */
    private static final String LINEA_BUSCADA = "ACHUMANI";

    /** Buscador de la sección Líneas. */
    private static final By BUSCADOR_DE_LINEAS = By.cssSelector("input[placeholder^='Buscar línea']");

    /** Tarjetas (article) de la lista de líneas que está debajo del mapa. */
    private static final By TARJETAS_DE_LINEAS = By.cssSelector("section[aria-labelledby='line-list-title'] article");

    /** Primera parada de la lista ordenada de paradas del detalle de la línea. */
    private static final By PRIMERA_PARADA = By.xpath("//main//ol/*[1]");

    @Test
    public void seConsultaElDetalleDeUnaLineaConSusHorariosYTarifas() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: abre la página principal y espera su título (<h1>).
        abrir("/");
        boolean seVeLaPaginaPrincipal = visible(By.tagName("h1")).isDisplayed();

        /********** 2. Lógica de la prueba **********/
        // Paso 2: pulsa «Líneas» en el menú superior y espera la lista de líneas.
        clicable(By.xpath("//header//a[normalize-space()='Líneas']")).click();
        espera.until(ExpectedConditions.urlMatches(".*/lineas/?$"));
        visible(TARJETAS_DE_LINEAS);
        boolean todasTienenColorEIcono = todasLasTarjetasTienenColorEIcono();

        // Paso 3: escribe el nombre de la línea en el buscador.
        visible(BUSCADOR_DE_LINEAS).sendKeys(LINEA_BUSCADA);
        WebElement tarjetaDeLaLinea = visible(tarjetaDeLaLinea(LINEA_BUSCADA));
        boolean laLineaAparece = tarjetaDeLaLinea.isDisplayed();

        // Paso 4: abre el detalle de la línea con su enlace «Detalle».
        tarjetaDeLaLinea.findElement(By.xpath(".//a[normalize-space()='Detalle']")).click();
        espera.until(ExpectedConditions.urlMatches(".*/lineas/\\d+/?$"));
        String idDeLaLinea = driver.getCurrentUrl().replaceAll(".*/lineas/(\\d+)/?$", "$1");
        boolean seVeElMapa = visible(By.cssSelector("canvas.maplibregl-canvas")).isDisplayed();
        String primeraParadaDeIda = visible(PRIMERA_PARADA).getText();
        int paradasDeIda = cantidadDeParadasEnLaLista();

        // Paso 5: cambia al sentido de vuelta y espera a que cambie la lista de paradas.
        clicable(boton("Vuelta ·")).click();
        espera.until(d -> !d.findElement(PRIMERA_PARADA).getText().equals(primeraParadaDeIda));
        String primeraParadaDeVuelta = visible(PRIMERA_PARADA).getText();
        int paradasDeVuelta = cantidadDeParadasEnLaLista();

        // Paso 6: abre la pestaña «Horarios» y lee la tabla.
        clicable(boton("Horarios")).click();
        String tablaDeHorarios = visible(By.tagName("table")).getText();

        // Paso 7: abre la pestaña «Tarifas» y lee los precios que ve el pasajero.
        clicable(boton("Tarifas")).click();
        visible(conTexto("Tarifas vigentes"));
        String textoDeTarifas = textoSinEspaciosEspeciales(driver.findElement(By.tagName("main")).getText());
        List<String> preciosEnElSitio = buscarTodos(textoDeTarifas, "Bs (\\d+,\\d{2})");

        // Datos registrados en el panel: se leen del mismo servicio (API) donde el
        // panel los guarda, para compararlos con lo que muestra el sitio.
        List<String> horasDeInicioEnElPanel = leerDatosDelPanel(
                "/horarios?ruta_id=" + idDeLaLinea + "&activo=true", "hora_inicio");
        List<String> preciosEnElPanel = leerDatosDelPanel("/tarifas?vigente=true&per_page=100", "precio");

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 1
        Assert.assertTrue(seVeLaPaginaPrincipal, "No se mostró la página principal");
        // Paso 2
        Assert.assertTrue(todasTienenColorEIcono, "Hay líneas sin color o sin el ícono de su medio");
        // Paso 3
        Assert.assertTrue(laLineaAparece, "La línea " + LINEA_BUSCADA + " no apareció en el buscador");
        // Paso 4
        Assert.assertTrue(seVeElMapa, "No se ve el trazado de la línea en el mapa");
        Assert.assertTrue(primeraParadaDeIda.startsWith("PARADA 1"), "La lista de paradas no está ordenada");
        Assert.assertTrue(paradasDeIda > 1, "El sentido de ida casi no tiene paradas");
        // Paso 5
        Assert.assertNotEquals(primeraParadaDeVuelta, primeraParadaDeIda,
                "Al cambiar a vuelta no cambiaron las paradas");
        Assert.assertTrue(paradasDeVuelta > 1, "El sentido de vuelta casi no tiene paradas");
        // Paso 6: hay horarios por tipo de día y coinciden con los del panel.
        for (String tipoDeDia : List.of("Día hábil", "Sábado", "Domingo")) {
            Assert.assertTrue(tablaDeHorarios.contains(tipoDeDia), "Falta el horario de: " + tipoDeDia);
        }
        Assert.assertFalse(horasDeInicioEnElPanel.isEmpty(), "El panel no tiene horarios para esta línea");
        for (String horaDeInicio : horasDeInicioEnElPanel) {
            Assert.assertTrue(tablaDeHorarios.contains(horaDeInicio),
                    "El horario de las " + horaDeInicio + " del panel no aparece en el sitio");
        }
        // Paso 7: tarifas por tipo de pasajero, en Bs y con los precios del panel.
        for (String tipoDePasajero : List.of("Mayor de edad", "Estudiante", "Tercera Edad", "Niño", "Discapacidad")) {
            Assert.assertTrue(textoDeTarifas.contains(tipoDePasajero), "Falta la tarifa de: " + tipoDePasajero);
        }
        Assert.assertFalse(preciosEnElSitio.isEmpty(), "No se muestran precios en Bs");
        for (String precio : preciosEnElSitio) {
            // El sitio muestra "3,00" y el panel guarda "3.00".
            Assert.assertTrue(preciosEnElPanel.contains(precio.replace(',', '.')),
                    "El precio Bs " + precio + " del sitio no está registrado en el panel");
        }
    }

    /** Tarjeta de la lista cuyo título (h3) es exactamente el nombre de la línea. */
    private static By tarjetaDeLaLinea(String nombreDeLaLinea) {
        return By.xpath("//section[@aria-labelledby='line-list-title']//article[.//h3[normalize-space()='"
                + nombreDeLaLinea + "']]");
    }

    /** true si cada tarjeta tiene su recuadro de color con el ícono (svg) de su medio de transporte. */
    private boolean todasLasTarjetasTienenColorEIcono() {
        List<WebElement> tarjetas = driver.findElements(TARJETAS_DE_LINEAS);
        return tarjetas.stream().allMatch(tarjeta ->
                !tarjeta.findElements(By.cssSelector("span[style*='color'] svg")).isEmpty());
    }

    /** Cuántas paradas tiene la lista del sentido que se está viendo. */
    private int cantidadDeParadasEnLaLista() {
        return driver.findElements(By.xpath("//main//ol/*")).size();
    }

    /**
     * Abre en el navegador una dirección del servicio (API) que usa el panel y
     * devuelve todos los valores de un campo, por ejemplo todos los "hora_inicio".
     */
    private List<String> leerDatosDelPanel(String rutaEnElServicio, String campo) {
        driver.get(direccionDelServicio() + rutaEnElServicio);
        String respuesta = driver.findElement(By.tagName("body")).getText();
        return buscarTodos(respuesta, "\"" + campo + "\":\"([^\"]*)\"");
    }

    /** Dirección del servicio del panel: la de producción o la del entorno local. */
    private String direccionDelServicio() {
        String porDefecto = baseUrl.contains("rutikalbolivia.com")
                ? "https://api.rutikalbolivia.com/api/v1"
                : "http://localhost:8000/api/v1";
        return config("api.url", "API_URL", porDefecto).replaceAll("/+$", "");
    }

    /** Todas las coincidencias del primer grupo de la expresión regular en el texto. */
    private static List<String> buscarTodos(String texto, String expresion) {
        List<String> encontrados = new ArrayList<>();
        Matcher buscador = Pattern.compile(expresion).matcher(texto);
        while (buscador.find()) {
            encontrados.add(buscador.group(1));
        }
        return encontrados;
    }

    /** Cambia los espacios "no separables" (como el de "Bs 3,00") por espacios normales. */
    private static String textoSinEspaciosEspeciales(String texto) {
        return texto.replace(' ', ' ').replace(' ', ' ');
    }
}
