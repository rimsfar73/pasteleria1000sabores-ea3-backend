import json
import urllib.request
from pathlib import Path
from datetime import datetime, timezone

arbol = json.loads(
    Path("target/dependencias-runtime.json").read_text(encoding="utf-8")
)

paquetes = set()

def recorrer(nodo):
    paquetes.add((
        nodo["groupId"] + ":" + nodo["artifactId"],
        nodo["version"]
    ))
    for hijo in nodo.get("children", []):
        recorrer(hijo)

for hijo in arbol.get("children", []):
    recorrer(hijo)

paquetes = sorted(paquetes)

if not paquetes:
    raise SystemExit("ERROR: inventario vacio.")

consultas = [
    {
        "package": {"ecosystem": "Maven", "name": nombre},
        "version": version
    }
    for nombre, version in paquetes
]

peticion = urllib.request.Request(
    "https://api.osv.dev/v1/querybatch",
    data=json.dumps({"queries": consultas}).encode(),
    headers={"Content-Type": "application/json"}
)

with urllib.request.urlopen(peticion, timeout=120) as respuesta:
    resultados = json.load(respuesta)["results"]

if len(resultados) != len(paquetes):
    raise SystemExit("ERROR: respuesta incompleta.")

if any(r.get("next_page_token") for r in resultados):
    raise SystemExit("ERROR: auditoria incompleta por paginacion.")

hallazgos = [
    {"paquete": nombre, "version": version, "aviso": v["id"]}
    for (nombre, version), resultado in zip(paquetes, resultados)
    for v in resultado.get("vulns", [])
]

informe = {
    "fecha_utc": datetime.now(timezone.utc).isoformat(),
    "dependencias_analizadas": len(paquetes),
    "total_hallazgos": len(hallazgos),
    "hallazgos": hallazgos
}

Path("target/auditoria-osv.json").write_text(
    json.dumps(informe, indent=2), encoding="utf-8"
)

print("Dependencias analizadas:", len(paquetes))
print("Hallazgos:", len(hallazgos))

for h in hallazgos:
    print(h["paquete"], h["version"], h["aviso"])
