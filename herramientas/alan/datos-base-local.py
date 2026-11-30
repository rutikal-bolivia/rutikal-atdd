"""Datos base de las pruebas ATDD de Alan en el entorno LOCAL (http://localhost:8000).

Crea, solo si no existen (se puede ejecutar varias veces):
  - Organizaciones «ATDD Org A» y «ATDD Org B», con 2 líneas de minibús y 1 línea.
  - Un horario «ATDD Horario Org A» vinculado solo a las líneas de Org A.
  - Cuenta de administrador de organización de Org A, con alcance sobre su organización.
  - Cuenta de operador.
  - La línea ACHUMANI de PumaKatari como ruta piloto, con indicadores de los últimos
    45 días (franjas de 15 minutos de 06:00 a 22:00, hora de La Paz).
Lee el super administrador de .env (RUTIKAL_ADMIN_*) y guarda ahí las cuentas que crea.
.env está en .gitignore: nunca se sube.

NUNCA ejecutar contra producción: el script se niega si la API no es localhost.
Uso, desde la carpeta rutikal-atdd:  python herramientas/alan/datos-base-local.py
"""
import json
import math
import secrets
import subprocess
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

API = "http://localhost:8000/api/v1"
ENV = Path(__file__).resolve().parents[2] / ".env"  # .env junto al pom.xml
DB = ["docker", "exec", "-i", "rutikal-qa-db-1", "mysql", "-urutikal", "-prutikal", "rutikal", "-N"]

ROL_OPERADOR, ROL_ADMORG = 2, 4
RUTAS_ORG_A, RUTAS_ORG_B = [109, 110], [111]  # líneas de minibús del catálogo local
RUTA_PILOTO = 1  # ACHUMANI (PumaKatari)

assert API.startswith("http://localhost"), "Solo entorno local"


def llamar(metodo, ruta, cuerpo=None, token=None):
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    peticion = urllib.request.Request(API + ruta, data=datos, method=metodo)
    peticion.add_header("Accept", "application/json")
    peticion.add_header("Content-Type", "application/json")
    if token:
        peticion.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(peticion) as respuesta:
            texto = respuesta.read().decode()
            return json.loads(texto) if texto else {}
    except urllib.error.HTTPError as error:
        sys.exit(f"{metodo} {ruta} -> {error.code}: {error.read().decode()[:400]}")


def sql(consulta):
    salida = subprocess.run(DB + ["-e", consulta], capture_output=True, text=True, check=True)
    return salida.stdout.strip()


def leer_env():
    valores = {}
    if ENV.exists():
        for linea in ENV.read_text(encoding="utf-8").splitlines():
            if "=" in linea and not linea.lstrip().startswith("#"):
                clave, valor = linea.split("=", 1)
                valores[clave.strip()] = valor.strip()
    return valores


def todos(ruta, token):
    respuesta = llamar("GET", f"{ruta}{'&' if '?' in ruta else '?'}per_page=100", token=token)
    return respuesta.get("data", respuesta)


def main():
    env = leer_env()
    if not env.get("RUTIKAL_ADMIN_CORREO") or not env.get("RUTIKAL_ADMIN_CLAVE"):
        sys.exit("Falta RUTIKAL_ADMIN_CORREO / RUTIKAL_ADMIN_CLAVE en .env (el super administrador "
                 "de TU entorno local: ver backend/database/seeders/UsuarioSeeder.php)")
    token = llamar("POST", "/auth/login", {"correo": env["RUTIKAL_ADMIN_CORREO"],
                                           "password": env["RUTIKAL_ADMIN_CLAVE"]})["access_token"]

    # Organizaciones y sus líneas
    orgs = {o["nombre"]: o["id"] for o in todos("/organizaciones", token)}
    for nombre in ("ATDD Org A", "ATDD Org B"):
        if nombre not in orgs:
            orgs[nombre] = llamar("POST", "/organizaciones", {"nombre": nombre, "tipo": "empresa"}, token)["data"]["id"]
    for ruta_id in RUTAS_ORG_A:
        llamar("PUT", f"/rutas/{ruta_id}", {"organizacion_id": orgs["ATDD Org A"]}, token)
    for ruta_id in RUTAS_ORG_B:
        llamar("PUT", f"/rutas/{ruta_id}", {"organizacion_id": orgs["ATDD Org B"]}, token)

    # Horario de las líneas de Org A (RU-12 lo edita)
    horarios = todos("/horarios", token)
    if not any(h.get("etiqueta") == "ATDD Horario Org A" for h in horarios):
        llamar("POST", "/horarios", {
            "tipo_dia": "habil", "etiqueta": "ATDD Horario Org A", "hora_inicio": "06:00",
            "hora_fin": "21:00", "frecuencia_minutos": 10, "activo": True, "ruta_ids": RUTAS_ORG_A,
        }, token)

    # Cuentas de prueba
    usuarios = {u["correo"]: u["id"] for u in todos("/usuarios", token)}
    cuentas = {
        "ADMORG": ("atdd.admorg@rutikal.test", ROL_ADMORG, orgs["ATDD Org A"], "Admin Org A"),
        "OPERADOR": ("atdd.operador@rutikal.test", ROL_OPERADOR, None, "Operador"),
    }
    for perfil, (correo, rol, org, apellido) in cuentas.items():
        clave = env.get(f"RUTIKAL_{perfil}_CLAVE") or f"Atdd{secrets.token_hex(6)}9"
        cuerpo = {"nombre": "ATDD", "apellido": apellido, "correo": correo, "rol_id": rol,
                  "organizacion_id": org, "password": clave, "password_confirmation": clave, "active": True}
        if correo in usuarios:
            llamar("PUT", f"/usuarios/{usuarios[correo]}", cuerpo | {"correo": correo}, token)
        else:
            usuarios[correo] = llamar("POST", "/usuarios", cuerpo, token)["data"]["id"]
        env[f"RUTIKAL_{perfil}_CORREO"] = correo
        env[f"RUTIKAL_{perfil}_CLAVE"] = clave

    llamar("PUT", f"/usuarios/{usuarios[cuentas['ADMORG'][0]]}/alcances", {
        "organizacion_id": orgs["ATDD Org A"], "ver_otras_organizaciones": False,
        "alcances": [{"tipo": "organizacion", "referencia_id": orgs["ATDD Org A"],
                      "ver": True, "crear": True, "editar": True, "eliminar": True}],
    }, token)

    # Ruta piloto con indicadores calculados (franjas de 15 min, 06:00-22:00 La Paz = 10:00-02:00 UTC)
    sql(f"update rutas set piloto=1 where id={RUTA_PILOTO}")
    sql(f"delete from indicadores_franja where ruta_id={RUTA_PILOTO}")
    hoy = datetime.now(timezone(timedelta(hours=-4))).date()
    filas = []
    for dias in range(1, 46):
        dia = hoy - timedelta(days=dias)
        inicio = datetime(dia.year, dia.month, dia.day, 10, 0, tzinfo=timezone.utc)
        for franja in range(64):
            momento = inicio + timedelta(minutes=15 * franja)
            # Curva del día con dos horas pico (07:00 y 18:00) y valores distintos por franja,
            # para que haya franjas por encima del percentil 75 (franjas críticas).
            hora = 6 + franja / 4
            pico = 1.0 + 0.9 * math.exp(-((hora - 7.5) ** 2) / 1.5) + 0.8 * math.exp(-((hora - 18) ** 2) / 2) + franja / 640
            filas.append(
                f"({RUTA_PILOTO},1,'{momento:%Y-%m-%d %H:%M:%S}',{int(420 * pico)},"
                f"{round(6 * pico, 2)},{round(min(95, 45 * pico), 2)},{int(10 * pico)},now(),now())"
            )
    for i in range(0, len(filas), 500):
        sql("insert into indicadores_franja (ruta_id,sentido,franja_inicio,tiempo_viaje_s,demanda,"
            "ocupacion_pct,muestras,created_at,updated_at) values " + ",".join(filas[i:i + 500]))

    env["RUTIKAL_RUTA_ORG_A"] = sql(f"select nombre from rutas where id={RUTAS_ORG_A[0]}")
    env["RUTIKAL_RUTA_OTRA_ORG"] = str(RUTAS_ORG_B[0])
    env["RUTIKAL_HORARIO_ORG_A"] = "ATDD Horario Org A"
    env.setdefault("RUTIKAL_PARADA_PUMA", "KELLUMANI")
    env.setdefault("API_URL", API)
    env.setdefault("BASE_URL", "http://localhost:3000")
    env.setdefault("PAUSA_MS", "0")
    ENV.write_text(
        "# Credenciales del entorno LOCAL para las pruebas ATDD. No se sube (.gitignore).\n"
        + "".join(f"{clave}={valor}\n" for clave, valor in env.items()),
        encoding="utf-8",
    )
    print("Organizaciones:", {k: v for k, v in orgs.items() if k.startswith("ATDD")})
    print("Cuentas:", ", ".join(c[0] for c in cuentas.values()))
    print("Indicadores:", sql(f"select count(*) from indicadores_franja where ruta_id={RUTA_PILOTO}"), "filas")
    print("Credenciales guardadas en", ENV)


if __name__ == "__main__":
    main()
