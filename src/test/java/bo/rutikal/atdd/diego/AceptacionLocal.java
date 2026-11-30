package bo.rutikal.atdd.diego;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

abstract class AceptacionLocal {
    static final String WEB = System.getProperty("rutikal.qa.web", "");
    static final String API = WEB.endsWith(":3101") ? "http://localhost:8001/api/v1" : "http://localhost:8000/api/v1";
    ChromeDriver driver;
    WebDriverWait espera;

    @BeforeMethod
    public void abrirNavegador() {
        if (WEB.isBlank()) {
            throw new SkipException("Indica rutikal.qa.web para ejecutar las pruebas locales de Diego.");
        }
        if (!WEB.equals("http://localhost:3100") && !WEB.equals("http://localhost:3101")) {
            throw new IllegalArgumentException("Las pruebas de aceptación modifican solo el entorno QA local.");
        }
        driver = nuevoNavegador();
        espera = new WebDriverWait(driver, Duration.ofSeconds(15));
    }

    ChromeDriver nuevoNavegador() {
        ChromeOptions opciones = new ChromeOptions();
        opciones.addArguments("--headless=new", "--window-size=1366,900");
        opciones.setCapability("goog:loggingPrefs", Map.of("performance", "ALL"));
        ChromeDriver navegador = new ChromeDriver(opciones);
        navegador.executeCdpCommand("Network.enable", Map.of());
        navegador.executeCdpCommand("Network.setBlockedURLs",
                Map.of("urls", List.of("*://cmisocket.miteleferico.bo/*")));
        return navegador;
    }

    @AfterMethod(alwaysRun = true)
    public void cerrarNavegador() {
        if (driver != null) driver.quit();
    }

    void abrir(String ruta) {
        driver.get(WEB + ruta);
    }

    String dato(String nombre) {
        String value = System.getenv("RUTIKAL_QA_" + nombre);
        if (value == null || value.isBlank()) {
            throw new SkipException("Falta el dato QA " + nombre);
        }
        return value;
    }

    WebElement visible(By locator) {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    boolean estaVisible(By selector) {
        return estaVisible(driver, selector);
    }

    boolean estaVisible(WebDriver navegador, By selector) {
        return navegador.findElements(selector).stream().anyMatch(WebElement::isDisplayed);
    }

    By boton(String texto) {
        return By.xpath("//button[normalize-space(.)='" + texto + "']");
    }

    void ingresar(String cuenta) {
        abrir("/login/?redirect=/admin");
        visible(By.id("login-email")).sendKeys(dato(cuenta));
        visible(By.id("login-password")).sendKeys(dato("PASSWORD"));
        visible(By.cssSelector("form button[type=submit]")).click();
        espera.until(ExpectedConditions.urlMatches(Pattern.quote(WEB) + "/(?:admin|perfil)/?(?:[?#].*)?$"));
    }

    void fecha(String valor) {
        ((JavascriptExecutor) driver).executeScript("""
            const input = document.getElementById('fn');
            Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, arguments[0]);
            input.dispatchEvent(new Event('input', {bubbles: true}));
            input.dispatchEvent(new Event('change', {bubbles: true}));
            """, valor);
    }
}
