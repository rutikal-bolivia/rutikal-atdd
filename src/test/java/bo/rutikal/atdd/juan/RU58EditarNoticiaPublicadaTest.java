package bo.rutikal.atdd.juan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como operador quiero corregir una noticia ya publicada
//   para que los pasajeros vean siempre la información correcta.
//
// Caso de prueba (TestLink): RU-58 · Editar una noticia ya publicada
// Requerimiento: RF-OP02 – Publicar, editar y retirar noticias con imagen.
// Flujo: F3 · Catálogo y comunicación (panel web)
//
// Pre-condición: tener una noticia publicada y vigente (la prueba la crea).
// Paso 1. Iniciar sesión con la cuenta de operador. -> Menú con Panel admin.
// Paso 2. Entrar a Noticias oficiales. -> Se muestran las noticias publicadas.
// Paso 3. Abrir la noticia publicada para editarla. -> Formulario con título y texto actuales.
// Paso 4. Cambiar el título y parte del texto, y Guardar. -> Mensaje de guardado correcto.
// Paso 5. Borrar el título y Guardar. -> No guarda y marca el título como obligatorio.
// Paso 6. Volver a escribir el título y Guardar. -> Mensaje de guardado correcto.
// Paso 7. Entrar a las noticias del sitio público. -> La noticia aparece con el título
//         y el texto corregidos.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU58EditarNoticiaPublicadaTest
// Requiere RUTIKAL_OPERADOR_CORREO y RUTIKAL_OPERADOR_CLAVE.
// Publica una noticia de prueba y la elimina al terminar (borrarNoticiaDePrueba).

public class RU58EditarNoticiaPublicadaTest extends PruebaAceptacionBase {

    /** Inicio del título de la noticia que crea la prueba (sirve para el original y el corregido). */
    private String prefijoNoticia;

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y ANTES de que la
     * clase base cierre Chrome. Elimina la noticia de prueba para que los
     * pasajeros no la vean en producción.
     */
    @AfterMethod(alwaysRun = true)
    public void borrarNoticiaDePrueba() {
        if (driver == null || prefijoNoticia == null) {
            return;
        }
        try {
            eliminarNoticia();
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            System.err.println("AVISO: no se pudo borrar la noticia «" + prefijoNoticia
                    + "». Elimínala a mano en /admin/noticias. Motivo: " + e.getMessage());
        }
    }

    private void eliminarNoticia() {
        abrir("/admin/noticias");
        // Filtra con el buscador del panel para que solo quede la noticia de prueba.
        visible(By.cssSelector("input[aria-label='Buscar noticias']")).sendKeys(prefijoNoticia);
        // Papelera (title="Eliminar") de la tarjeta cuyo título empieza con el prefijo.
        By eliminar = By.xpath("//article[.//*[starts-with(normalize-space(text()),'" + prefijoNoticia
                + "')]]//button[@title='Eliminar']");
        try {
            clicable(eliminar).click();
        } catch (org.openqa.selenium.TimeoutException noSeCreo) {
            return; // la noticia nunca llegó a crearse
        }
        // Confirma en el diálogo y espera el aviso «Noticia eliminada».
        clicable(boton("Eliminar noticia")).click();
        visible(conTexto("Noticia eliminada"));
    }

    private static final By TITULO = By.id("noticia-titulo");
    private static final By CONTENIDO = By.id("noticia-contenido");
    private static final By GUARDAR = By.cssSelector("button[type='submit'][form='noticia-editor-form']");

    /** Tarjeta (article) de la galería de noticias que contiene el título indicado. */
    private static By tarjetaDe(String titulo) {
        return By.xpath("//article[.//*[normalize-space(text())='" + titulo + "']]");
    }

    /** Borra todo el texto de un campo (Ctrl+A y Suprimir funciona bien con React). */
    private static void vaciar(WebElement campo) {
        campo.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.DELETE);
    }

    @Test
    public void laNoticiaCorregidaSeVeEnElSitioPublico() {

        /********** 1. Preparación de la prueba **********/
        String tituloOriginal = unico("ATDD noticia");
        String tituloCorregido = tituloOriginal + " corregida";
        String textoCorregido = "Texto corregido por la prueba de aceptación RU-58.";
        // Paso 1 y 2: inicia sesión como operador y entra a Noticias oficiales.
        iniciarSesionComo("operador");
        // Con la sesión iniciada se anota el título para la limpieza (el título
        // corregido empieza con este mismo texto).
        prefijoNoticia = tituloOriginal;
        abrir("/admin/noticias");
        // Pre-condición: publica una noticia nueva con «Publicar ahora».
        clicable(boton("Nueva noticia")).click();
        visible(TITULO).sendKeys(tituloOriginal);
        driver.findElement(CONTENIDO).sendKeys("Noticia original creada por la prueba de aceptación RU-58.");
        clicable(boton("Visible de inmediato")).click();
        clicable(GUARDAR).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));

        /********** 2. Lógica de la prueba **********/
        // Paso 3: filtra «Publicadas» y abre el editor de la noticia con «Editar».
        // Observación de TestLink (RU-58 v2): con «Publicar ahora» la noticia queda
        // como Programada cerca de un minuto. Se recarga el panel cada 10 s (hasta
        // 90 s) hasta que la noticia aparezca entre las Publicadas.
        new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(90),
                java.time.Duration.ofSeconds(10))
                .until(d -> {
                    d.navigate().refresh();
                    clicable(boton("Publicadas")).click();
                    return !d.findElements(tarjetaDe(tituloOriginal)).isEmpty();
                });
        visible(tarjetaDe(tituloOriginal))
                .findElement(By.xpath(".//button[contains(normalize-space(.),'Editar')]")).click();
        String tituloEnFormulario = visible(TITULO).getAttribute("value");

        // Paso 4: cambia el título y el texto, y guarda.
        WebElement titulo = visible(TITULO);
        vaciar(titulo);
        titulo.sendKeys(tituloCorregido);
        WebElement contenido = driver.findElement(CONTENIDO);
        vaciar(contenido);
        contenido.sendKeys(textoCorregido);
        clicable(GUARDAR).click();
        // Mensaje de guardado (toast) y el editor se cierra.
        boolean guardado1 = visible(conTexto("Noticia publicada")).isDisplayed();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));

        // Paso 5: vuelve a abrir el editor, borra el título y trata de guardar.
        // Al guardar, la noticia vuelve a quedar Programada un minuto (observación de
        // TestLink), así que ya no sale en el filtro «Publicadas». Se recarga el panel
        // (sin filtros) y se busca la noticia por su título con el buscador.
        abrir("/admin/noticias");
        visible(By.cssSelector("input[aria-label='Buscar noticias']")).sendKeys(tituloCorregido);
        visible(tarjetaDe(tituloCorregido))
                .findElement(By.xpath(".//button[contains(normalize-space(.),'Editar')]")).click();
        titulo = visible(TITULO);
        vaciar(titulo);
        clicable(GUARDAR).click();
        // El campo queda marcado como inválido y aparece el mensaje del titular.
        espera.until(ExpectedConditions.attributeToBe(TITULO, "aria-invalid", "true"));
        String errorTitulo = visible(conTexto("Escribe el titular")).getText();

        // Paso 6: vuelve a escribir el título y guarda.
        titulo.sendKeys(tituloCorregido);
        clicable(GUARDAR).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));
        boolean guardado2 = visible(conTexto("Noticia publicada")).isDisplayed();

        // Paso 7: abre la pestaña de noticias del sitio público.
        // Observación de TestLink (RU-58 v2): con «Publicar ahora» la noticia puede
        // quedar como Programada cerca de un minuto. Por eso se recarga la página
        // cada 10 s durante 90 s como máximo antes de dar el paso por fallido.
        abrir("/avisos/?tab=noticias");
        new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(90),
                java.time.Duration.ofSeconds(10))
                .until(d -> {
                    if (!d.findElements(conTexto(tituloCorregido)).isEmpty()) {
                        return true;
                    }
                    d.navigate().refresh();
                    return false;
                });
        WebElement tituloPublico = visible(conTexto(tituloCorregido));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertEquals(tituloEnFormulario, tituloOriginal, "El formulario no trajo el título actual");
        Assert.assertTrue(guardado1, "No hubo mensaje de guardado al corregir la noticia");
        Assert.assertTrue(errorTitulo.contains("titular"), "No se marcó el título como obligatorio");
        Assert.assertTrue(guardado2, "No hubo mensaje de guardado al reescribir el título");
        Assert.assertTrue(tituloPublico.isDisplayed(), "El sitio público no muestra el título corregido");
        Assert.assertTrue(driver.getPageSource().contains(textoCorregido),
                "El sitio público no muestra el texto corregido");
    }
}
