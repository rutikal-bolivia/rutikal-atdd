[CmdletBinding()]
param(
    [ValidateSet('http://localhost:3100', 'http://localhost:3101')]
    [string]$UrlWeb = 'http://localhost:3101',

    [ValidateSet('**/diego/*Test', 'RU34CarnetInvalidoTest', 'RU35AvisosVigentesTest',
        'RU38AlcanceOrganizacionTest', 'RU39PlacaDuplicadaTest', 'RU42DesactivarRutaTest')]
    [string]$Tests = '**/diego/*Test',

    [string]$Contenedor = 'rutikal-fase0-backend-1',
    [string]$Maven = 'mvn',
    [string]$ChromeDriver
)

$ErrorActionPreference = 'Stop'
$mvn = (Get-Command $Maven -CommandType Application).Source
$pom = Join-Path $PSScriptRoot '../../pom.xml'
$api = if ($UrlWeb.EndsWith(':3101')) { 'http://localhost:8001' } else { 'http://localhost:8000' }

$dockerHost = $env:DOCKER_HOST
if ($env:DOCKER_CONTEXT -or !$dockerHost) {
    $dockerHost = docker context inspect --format '{{.Endpoints.docker.Host}}'
    if ($LASTEXITCODE) { throw 'No se pudo comprobar el contexto de Docker.' }
}
if ($dockerHost -notmatch '^(npipe|unix)://') {
    throw 'Usa un motor Docker local con socket Unix o named pipe.'
}

$project = docker inspect $Contenedor --format '{{index .Config.Labels "com.docker.compose.project"}}'
if ($LASTEXITCODE -or $project -ne 'rutikal-fase0') {
    throw 'Selecciona el backend del proyecto Docker local rutikal-fase0.'
}

foreach ($uri in @("$UrlWeb/", "$api/up")) {
    Invoke-WebRequest -UseBasicParsing -Uri $uri -MaximumRedirection 0 -TimeoutSec 10 | Out-Null
}

$mavenArgs = @('-B', '-ntp', '-f', $pom, "-Drutikal.qa.web=$UrlWeb", "-Dtest=$Tests")
if ($ChromeDriver) {
    $resolvedDriver = (Resolve-Path -LiteralPath $ChromeDriver).Path
    $mavenArgs += "-Dwebdriver.chrome.driver=$resolvedDriver"
}

$fixtureJson = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'datos-locales.php') -Raw |
    docker exec -i $Contenedor php
if ($LASTEXITCODE) { throw 'La preparación de datos locales falló.' }
$fixture = $fixtureJson | ConvertFrom-Json
$original = @{}

try {
    foreach ($field in $fixture.PSObject.Properties) {
        $name = 'RUTIKAL_QA_' + $field.Name.ToUpperInvariant()
        $original[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        [Environment]::SetEnvironmentVariable($name, [string]$field.Value, 'Process')
    }

    & $mvn @mavenArgs test
    exit $LASTEXITCODE
} finally {
    foreach ($name in $original.Keys) {
        [Environment]::SetEnvironmentVariable($name, $original[$name], 'Process')
    }
}
