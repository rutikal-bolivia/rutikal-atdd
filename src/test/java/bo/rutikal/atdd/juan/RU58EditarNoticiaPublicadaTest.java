// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/juan/.
package bo.rutikal.atdd.juan;

// Clase base: abre/cierra Chrome, inicia sesión y da ayudas (abrir, visible, clicable, boton, unico...).
import bo.rutikal.atdd.base.PruebaAceptacionBase;
// By = forma de encontrar un elemento en la página.
import org.openqa.selenium.By;
// Keys = teclas especiales del teclado (Ctrl, Suprimir...).
import org.openqa.selenium.Keys;
// WebElement = un elemento ya encontrado (campo, botón, tarjeta...).
import org.openqa.selenium.WebElement;
// ExpectedConditions = condiciones listas para esperar.
import org.openqa.selenium.support.ui.ExpectedConditions;
// Assert = verificaciones de TestNG.
import org.testng.Assert;
// @AfterMethod = método que se ejecuta DESPUÉS de cada prueba (aquí, para borrar la noticia).
import org.testng.annotations.AfterMethod;
// @Test = marca el método como prueba.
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

// Hereda de la base: Chrome se abre antes y se cierra después de la prueba.
public class RU58EditarNoticiaPublicadaTest extends PruebaAceptacionBase {

    /** Inicio del título de la noticia que crea la prueba (sirve para el original y el corregido). */
    // Empieza en null (= "todavía no se creó nada"). Se llena durante la prueba.
    private String prefijoNoticia;

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y ANTES de que la
     * clase base cierre Chrome. Elimina la noticia de prueba para que los
     * pasajeros no la vean en producción.
     */
    // alwaysRun = true -> se ejecuta incluso si la prueba falló.
    @AfterMethod(alwaysRun = true)
    public void borrarNoticiaDePrueba() {
        // Si no hay navegador o no se llegó a crear la noticia, no hay nada que borrar.
        if (driver == null || prefijoNoticia == null) {
            return;
        }
        // Intenta borrar; si falla, solo avisa.
        try {
            eliminarNoticia();
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            System.err.println("AVISO: no se pudo borrar la noticia «" + prefijoNoticia
                    + "». Elimínala a mano en /admin/noticias. Motivo: " + e.getMessage());
        }
    }

    // Pasos para borrar la noticia de prueba desde el panel.
    private void eliminarNoticia() {
        // Abre la lista de noticias del panel.
        abrir("/admin/noticias");
        // Escribe el título en el buscador del panel para que solo quede la noticia de prueba.
        visible(By.cssSelector("input[aria-label='Buscar noticias']")).sendKeys(prefijoNoticia);
        // Papelera (title="Eliminar") de la tarjeta <article> cuyo título empieza con el prefijo.
        // starts-with sirve para encontrar tanto el título original como el "... corregida".
        By eliminar = By.xpath("//article[.//*[starts-with(normalize-space(text()),'" + prefijoNoticia
                + "')]]//button[@title='Eliminar']");
        try {
            // Pulsa la papelera (espera hasta 30 s a que aparezca).
            clicable(eliminar).click();
        } catch (org.openqa.selenium.TimeoutException noSeCreo) {
            // Si en 30 s no apareció, la noticia nunca llegó a crearse: no hay nada que borrar.
            return;
        }
        // Confirma en el diálogo pulsando «Eliminar noticia».
        clicable(boton("Eliminar noticia")).click();
        // Espera el aviso «Noticia eliminada».
        visible(conTexto("Noticia eliminada"));
    }

    // Localizadores fijos del formulario de noticias (se usan muchas veces, por eso son constantes).
    // Campo del título (id="noticia-titulo").
    private static final By TITULO = By.id("noticia-titulo");
    // Campo del texto/contenido (id="noticia-contenido").
    private static final By CONTENIDO = By.id("noticia-contenido");
    // Botón Guardar: es el botón submit asociado al formulario "noticia-editor-form".
    private static final By GUARDAR = By.cssSelector("button[type='submit'][form='noticia-editor-form']");

    /** Tarjeta (article) de la galería de noticias que contiene el título indicado. */
    private static By tarjetaDe(String titulo) {
        // Un <article> que tenga dentro un elemento cuyo texto sea EXACTAMENTE ese título.
        return By.xpath("//article[.//*[normalize-space(text())='" + titulo + "']]");
    }

    /** Borra todo el texto de un campo (Ctrl+A y Suprimir funciona bien con React). */
    private static void vaciar(WebElement campo) {
        // Keys.chord(CONTROL, "a") = Ctrl+A (seleccionar todo), y luego Suprimir.
        // Se usa en vez de clear() porque en formularios de React clear() a veces
        // no avisa a la página de que el campo cambió.
        campo.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.DELETE);
    }

    // Método de prueba que TestNG ejecuta.
    @Test
    public void laNoticiaCorregidaSeVeEnElSitioPublico() {

        /********** 1. Preparación de la prueba **********/
        // Título único, ej. "ATDD noticia 1732912345678" (unico() le agrega la hora en ms).
        String tituloOriginal = unico("ATDD noticia");
        // Título corregido: el original + " corregida".
        String tituloCorregido = tituloOriginal + " corregida";
        // Texto nuevo que se pondrá al corregir la noticia.
        String textoCorregido = "Texto corregido por la prueba de aceptación RU-58.";
        // Paso 1 y 2: inicia sesión como operador (credenciales del .env).
        iniciarSesionComo("operador");
        // Con la sesión iniciada se anota el título para la limpieza (el título
        // corregido empieza con este mismo texto).
        prefijoNoticia = tituloOriginal;
        // Entra a Noticias oficiales del panel.
        abrir("/admin/noticias");
        // Pre-condición: publica una noticia nueva con «Publicar ahora».
        // Pulsa «Nueva noticia» para abrir el editor.
        clicable(boton("Nueva noticia")).click();
        // Escribe el título original.
        visible(TITULO).sendKeys(tituloOriginal);
        // Escribe un texto original.
        driver.findElement(CONTENIDO).sendKeys("Noticia original creada por la prueba de aceptación RU-58.");
        // Elige la opción «Visible de inmediato» (publicar ya).
        clicable(boton("Visible de inmediato")).click();
        // Guarda.
        clicable(GUARDAR).click();
        // Espera a que el editor se cierre (el campo título desaparece).
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));

        /********** 2. Lógica de la prueba **********/
        // Paso 3: filtra «Publicadas» y abre el editor de la noticia con «Editar».
        // Observación de TestLink (RU-58 v2): con «Publicar ahora» la noticia queda
        // como Programada cerca de un minuto. Se recarga el panel cada 10 s (hasta
        // 90 s) hasta que la noticia aparezca entre las Publicadas.
        // WebDriverWait(driver, 90 s máximo, revisar cada 10 s):
        new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(90),
                java.time.Duration.ofSeconds(10))
                // .until(d -> {...}) repite este bloque hasta que devuelva true:
                .until(d -> {
                    // Recarga la página (F5).
                    d.navigate().refresh();
                    // Pulsa el filtro «Publicadas».
                    clicable(boton("Publicadas")).click();
                    // true si ya aparece la tarjeta de la noticia; false para volver a intentar.
                    return !d.findElements(tarjetaDe(tituloOriginal)).isEmpty();
                });
        // Dentro de la tarjeta de la noticia, busca el botón «Editar» y lo pulsa.
        // El ".//" del XPath significa "buscar DENTRO de esta tarjeta", no en toda la página.
        visible(tarjetaDe(tituloOriginal))
                .findElement(By.xpath(".//button[contains(normalize-space(.),'Editar')]")).click();
        // Lee el título que trae el formulario (atributo "value" del campo) para verificarlo al final.
        String tituloEnFormulario = visible(TITULO).getAttribute("value");

        // Paso 4: toma el campo título...
        WebElement titulo = visible(TITULO);
        // ...lo vacía...
        vaciar(titulo);
        // ...y escribe el título corregido.
        titulo.sendKeys(tituloCorregido);
        // Toma el campo contenido...
        WebElement contenido = driver.findElement(CONTENIDO);
        // ...lo vacía...
        vaciar(contenido);
        // ...y escribe el texto corregido.
        contenido.sendKeys(textoCorregido);
        // Guarda.
        clicable(GUARDAR).click();
        // Mensaje de guardado (toast = aviso flotante «Noticia publicada»): guarda si se vio.
        boolean guardado1 = visible(conTexto("Noticia publicada")).isDisplayed();
        // Espera a que el editor se cierre.
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));

        // Paso 5: vuelve a abrir el editor, borra el título y trata de guardar.
        // Al guardar, la noticia vuelve a quedar Programada un minuto (observación de
        // TestLink), así que ya no sale en el filtro «Publicadas». Se recarga el panel
        // (sin filtros) y se busca la noticia por su título con el buscador.
        abrir("/admin/noticias");
        // Escribe el título corregido en el buscador.
        visible(By.cssSelector("input[aria-label='Buscar noticias']")).sendKeys(tituloCorregido);
        // Abre el editor de esa noticia con «Editar».
        visible(tarjetaDe(tituloCorregido))
                .findElement(By.xpath(".//button[contains(normalize-space(.),'Editar')]")).click();
        // Toma el campo título...
        titulo = visible(TITULO);
        // ...y lo deja vacío (dato inválido a propósito).
        vaciar(titulo);
        // Intenta guardar sin título.
        clicable(GUARDAR).click();
        // El campo queda marcado como inválido (aria-invalid="true")...
        espera.until(ExpectedConditions.attributeToBe(TITULO, "aria-invalid", "true"));
        // ...y aparece el mensaje «Escribe el titular...». Se guarda su texto.
        String errorTitulo = visible(conTexto("Escribe el titular")).getText();

        // Paso 6: vuelve a escribir el título...
        titulo.sendKeys(tituloCorregido);
        // ...guarda...
        clicable(GUARDAR).click();
        // ...espera a que el editor se cierre...
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO));
        // ...y comprueba que salió el aviso «Noticia publicada».
        boolean guardado2 = visible(conTexto("Noticia publicada")).isDisplayed();

        // Paso 7: abre la pestaña de noticias del sitio PÚBLICO (lo que ven los pasajeros).
        // Observación de TestLink (RU-58 v2): con «Publicar ahora» la noticia puede
        // quedar como Programada cerca de un minuto. Por eso se recarga la página
        // cada 10 s durante 90 s como máximo antes de dar el paso por fallido.
        abrir("/avisos/?tab=noticias");
        // Espera de hasta 90 s revisando cada 10 s.
        new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(90),
                java.time.Duration.ofSeconds(10))
                .until(d -> {
                    // Si el título corregido ya aparece, termina la espera.
                    if (!d.findElements(conTexto(tituloCorregido)).isEmpty()) {
                        return true;
                    }
                    // Si no, recarga la página y vuelve a intentar en 10 s.
                    d.navigate().refresh();
                    return false;
                });
        // Toma el elemento con el título corregido en el sitio público.
        WebElement tituloPublico = visible(conTexto(tituloCorregido));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 3: el formulario de edición trajo el título actual de la noticia.
        Assert.assertEquals(tituloEnFormulario, tituloOriginal, "El formulario no trajo el título actual");
        // Paso 4: hubo mensaje de guardado al corregir.
        Assert.assertTrue(guardado1, "No hubo mensaje de guardado al corregir la noticia");
        // Paso 5: con el título vacío se mostró el error que menciona el "titular".
        Assert.assertTrue(errorTitulo.contains("titular"), "No se marcó el título como obligatorio");
        // Paso 6: hubo mensaje de guardado al reescribir el título.
        Assert.assertTrue(guardado2, "No hubo mensaje de guardado al reescribir el título");
        // Paso 7: el sitio público muestra el título corregido...
        Assert.assertTrue(tituloPublico.isDisplayed(), "El sitio público no muestra el título corregido");
        // ...y también el texto corregido (getPageSource = todo el HTML de la página).
        Assert.assertTrue(driver.getPageSource().contains(textoCorregido),
                "El sitio público no muestra el texto corregido");
    }
}
