// "package" indica en qué carpeta lógica vive la clase: src/test/java/bo/rutikal/atdd/juan/.
package bo.rutikal.atdd.juan;

// Clase base del proyecto: abre/cierra Chrome y trae ayudas como abrir(), visible(), clicable().
import bo.rutikal.atdd.base.PruebaAceptacionBase;
// By = "cómo encontrar un elemento" en la página (por id, por etiqueta, por XPath, por CSS...).
import org.openqa.selenium.By;
// ExpectedConditions = condiciones listas para esperar (ej. "que la URL sea tal", "que se vea tal").
import org.openqa.selenium.support.ui.ExpectedConditions;
// Assert = las verificaciones de TestNG (assertTrue, assertEquals...). Si una no se cumple, la prueba falla.
import org.testng.Assert;
// @Test = anotación que marca un método como "prueba" para que TestNG lo ejecute.
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero quiero consultar la ayuda y la política de
//   privacidad en el sitio web para resolver mis dudas y saber cómo se usan mis datos.
//
// Caso de prueba (TestLink): RU-50 · Consultar la ayuda y la política de privacidad en el sitio web
// Requerimiento: RF-P16 – En el sitio web público, consultar la ayuda y la política de privacidad.
// Flujo: F1 · Consulta pública (sitio web)
//
// Paso 1. Abrir el navegador y entrar a rutikalbolivia.com.
//         -> Se muestra la página de inicio de Rutikal.
// Paso 2. Pulsar Ayuda en el menú superior.
//         -> Se abre la página de ayuda con su contenido.
// Paso 3. Bajar hasta el pie de la página y pulsar el enlace Política de privacidad.
//         -> Se abre la página con el texto de la política de privacidad.
// Paso 4. Pulsar el logo de Rutikal.
//         -> Se vuelve a la página de inicio.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU50AyudaYPrivacidadTest -Dbase.url=https://rutikalbolivia.com
//
// ¿QUÉ ES ATDD? Pruebas de ACEPTACIÓN: en vez de probar una función suelta
// (como en TDD), se abre un navegador de verdad y se repiten los pasos que haría
// un usuario, tal como están escritos en el caso de TestLink. Selenium es la
// librería que "maneja" Chrome (hace clic, escribe, lee la pantalla).
//
// Esta prueba SOLO LEE el sitio: no crea ni borra datos.

// "extends PruebaAceptacionBase" = esta clase hereda todo lo de la base:
// antes de la prueba se abre Chrome y después se cierra solo.
public class RU50AyudaYPrivacidadTest extends PruebaAceptacionBase {

    // @Test le dice a TestNG: "este método es una prueba, ejecútalo".
    // El nombre del método describe el resultado esperado de la historia.
    @Test
    public void seConsultanLaAyudaYLaPoliticaDePrivacidad() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: abre la página de inicio (baseUrl + "/", ej. https://rutikalbolivia.com/).
        abrir("/");
        // Espera a que aparezca el título principal <h1> y verifica que se vea.
        // Si no aparece en 30 s, la prueba falla con el mensaje "No cargó la página de inicio".
        Assert.assertTrue(visible(By.tagName("h1")).isDisplayed(), "No cargó la página de inicio");

        /********** 2. Lógica de la prueba **********/
        // Paso 2: busca el enlace <a> con texto exacto «Ayuda» que esté dentro del <header>
        // (menú superior), espera a que se pueda pulsar y le hace clic.
        // XPath: //header//a[normalize-space()='Ayuda']
        //   //header        -> cualquier <header> de la página
        //   //a             -> cualquier enlace dentro de él
        //   normalize-space() -> el texto del enlace sin espacios sobrantes
        clicable(By.xpath("//header//a[normalize-space()='Ayuda']")).click();
        // Espera a que la URL termine en /ayuda (con o sin "/" final).
        // ".*/ayuda/?$" es una expresión regular: ".*" = cualquier cosa antes, "/?" = barra opcional, "$" = fin.
        espera.until(ExpectedConditions.urlMatches(".*/ayuda/?$"));
        // Lee el texto del título <h1> de la página de ayuda; se verifica al final.
        String tituloAyuda = visible(By.tagName("h1")).getText();

        // Paso 3: busca en el pie de página (<footer>) el enlace «Política de privacidad» y lo pulsa.
        // Selenium hace scroll automáticamente hasta el enlace antes de pulsarlo.
        clicable(By.xpath("//footer//a[normalize-space()='Política de privacidad']")).click();
        // Espera a que la URL termine en /privacidad.
        espera.until(ExpectedConditions.urlMatches(".*/privacidad/?$"));
        // Lee el título <h1> de la página de privacidad.
        String tituloPrivacidad = visible(By.tagName("h1")).getText();
        // Cuenta cuántos caracteres de texto tiene el contenido principal <main>.
        // Sirve para comprobar que la página trae el texto real y no está vacía.
        int largoPrivacidad = driver.findElement(By.tagName("main")).getText().length();

        // Paso 4: pulsa el logo de Rutikal del encabezado.
        // Selector CSS: un <a> dentro de <header> que lleva a "/" y cuyo aria-label contiene "Rutikal".
        // (aria-label es el texto accesible del logo, ya que el logo es una imagen sin texto visible).
        clicable(By.cssSelector("header a[href='/'][aria-label*='Rutikal']")).click();
        // Espera a que la URL sea solo el dominio, ej. "https://rutikalbolivia.com/" (página de inicio).
        // ^https?://  -> empieza con http:// o https://
        // [^/]+       -> el dominio (todo lo que no sea "/")
        // /?$         -> barra final opcional y nada más
        espera.until(ExpectedConditions.urlMatches("^https?://[^/]+/?$"));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 2: el título de la página de ayuda contiene "ayudarte" (ej. "¿Cómo podemos ayudarte?").
        // toLowerCase() pasa todo a minúsculas para que no importe si dice "Ayudarte" o "ayudarte".
        Assert.assertTrue(tituloAyuda.toLowerCase().contains("ayudarte"),
                "La página de ayuda no muestra su contenido. Título: " + tituloAyuda);
        // Paso 3: el título de la página de privacidad contiene "política de privacidad".
        Assert.assertTrue(tituloPrivacidad.toLowerCase().contains("política de privacidad"),
                "No se abrió la política de privacidad. Título: " + tituloPrivacidad);
        // Paso 3: la política tiene más de 500 caracteres (un texto legal real es largo;
        // si fuera menos, la página probablemente cargó vacía o con error).
        Assert.assertTrue(largoPrivacidad > 500,
                "La política de privacidad casi no tiene texto (" + largoPrivacidad + " caracteres)");
        // Paso 4: se volvió a la página de inicio (su <h1> está visible).
        Assert.assertTrue(visible(By.tagName("h1")).isDisplayed(), "No se volvió a la página de inicio");
    }
}
