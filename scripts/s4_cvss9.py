"""S4 Résistance : vulnérabilités CVSS >= 9 dont le correctif existe depuis plus d'un mois.

Lit le rapport Trivy (API) et le rapport npm audit (client), cherche la date de sortie de chaque version corrigée,
et écrit un CSV (une ligne par vulnérabilité CVSS >= 9) + le total.

Règle (la même en v0 et en v1) :
- score = CVSS v3 le plus haut donné par l'outil ; on garde score >= 9,0 ;
- date du correctif = date de sortie de la PREMIÈRE version corrigée publique, toutes branches confondues
  (API : versions de « FixedVersion » de Trivy, date de dépôt du .pom sur Maven Central ;
   client : « first_patched_version » de l'alerte GitHub, date de la version dans le registre npm) ;
- compté si date du correctif <= date de mesure moins un mois (calendaire).

Usage : python scripts/s4_cvss9.py --trivy T.json --npm N.json --date 2026-12-07 --csv sortie.csv [--comparer ref.csv]
        [--bloquant]
--bloquant (pipeline, action 17) : code 1 si le total S4 dépasse 0, code 2 si une date de correctif n'a pas pu être
lue (erreur réseau) : sans cette date, une vulnérabilité ne serait pas comptée et le contrôle passerait à tort.
Sans --bloquant, le comportement de la mesure v0 ne change pas.
Variable GITHUB_TOKEN facultative : envoyée seulement à api.github.com (limite de 60 appels par heure sans jeton).
Bibliothèque standard uniquement. Réseau nécessaire (Maven Central, api.github.com, registry.npmjs.org).
"""
import argparse
import csv
import datetime as dt
import email.utils
import json
import os
import sys
import time
import urllib.error
import urllib.request

UA = {"User-Agent": "domiaffaire-mesure"}
ERREURS = []  # adresses qui n'ont répondu ni 200 ni 404 (réseau, limite d'appels) : la date est alors inconnue


def http(url, methode="GET"):
    entetes = dict(UA)
    if url.startswith("https://api.github.com/") and os.environ.get("GITHUB_TOKEN"):
        entetes["Authorization"] = "Bearer " + os.environ["GITHUB_TOKEN"]
    req = urllib.request.Request(url, headers=entetes, method=methode)
    code, reponse = 0, ({}, b"")
    for essai in range(3):
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                return r.status, r.headers, (r.read() if methode == "GET" else b"")
        except urllib.error.HTTPError as e:
            code, reponse = e.code, (e.headers, b"")
            if e.code in (403, 429, 503) and essai < 2:
                time.sleep(5 * (essai + 1))
                continue
            break
        except (urllib.error.URLError, TimeoutError):
            if essai < 2:
                time.sleep(5 * (essai + 1))
    if code != 404:
        ERREURS.append(f"{code or 'réseau'} {url}")
    return (code,) + reponse


def date_maven(paquet, version):
    groupe, artefact = paquet.split(":")
    url = f"https://repo1.maven.org/maven2/{groupe.replace('.', '/')}/{artefact}/{version}/{artefact}-{version}.pom"
    code, entetes, _ = http(url, "HEAD")
    time.sleep(0.3)
    if code != 200:
        return None  # version absente de Maven Central (par exemple version commerciale) : pas publique
    return email.utils.parsedate_to_datetime(entetes["Last-Modified"]).date()


_npm = {}


def date_npm(paquet, version):
    if paquet not in _npm:
        code, _, corps = http(f"https://registry.npmjs.org/{paquet}")
        _npm[paquet] = json.loads(corps).get("time", {}) if code == 200 else {}
    t = _npm[paquet].get(version)
    return dt.date.fromisoformat(t[:10]) if t else None


def moins_un_mois(d):
    annee, mois = (d.year, d.month - 1) if d.month > 1 else (d.year - 1, 12)
    for jour in (d.day, 30, 29, 28):
        try:
            return dt.date(annee, mois, jour)
        except ValueError:
            pass


def score_trivy(v):
    return max([c.get("V3Score", 0) for c in v.get("CVSS", {}).values()] or [0])


def lignes_api(fichier):
    t = json.load(open(fichier, encoding="utf-8"))
    for r in t.get("Results", []):
        for v in r.get("Vulnerabilities") or []:
            s = score_trivy(v)
            if s < 9:
                continue
            versions = [x.strip() for x in (v.get("FixedVersion") or "").split(",") if x.strip()]
            dates = [(d, x) for x in versions if (d := date_maven(v["PkgName"], x))]
            d, x = min(dates) if dates else (None, "")
            yield ["API", v["VulnerabilityID"], v["PkgName"].split(":")[1], s, x, d]


def lignes_client(fichier):
    n = json.load(open(fichier, encoding="utf-8"))
    alertes = {}
    for p in n.get("vulnerabilities", {}).values():
        for a in p.get("via", []):
            if isinstance(a, dict) and (a.get("cvss") or {}).get("score", 0) >= 9:
                alertes[a["url"].rsplit("/", 1)[-1]] = a
    for ghsa, a in sorted(alertes.items()):
        code, _, corps = http(f"https://api.github.com/advisories/{ghsa}")
        info = json.loads(corps) if code == 200 else {}
        versions = [v["first_patched_version"] for v in info.get("vulnerabilities", [])
                    if v.get("package", {}).get("name") == a["name"] and v.get("first_patched_version")]
        dates = [(d, x) for x in versions if (d := date_npm(a["name"], x))]
        d, x = min(dates) if dates else (None, "")
        yield ["client", ghsa, a["name"], a["cvss"]["score"], x, d]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--trivy", required=True)
    ap.add_argument("--npm", required=True)
    ap.add_argument("--date", required=True, help="date de la mesure, AAAA-MM-JJ")
    ap.add_argument("--csv", required=True)
    ap.add_argument("--comparer")
    ap.add_argument("--bloquant", action="store_true", help="code de sortie non nul si le seuil S4 est dépassé")
    a = ap.parse_args()
    limite = moins_un_mois(dt.date.fromisoformat(a.date))
    lignes = list(lignes_api(a.trivy)) + list(lignes_client(a.npm))
    with open(a.csv, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["partie", "id", "paquet", "cvss", "premiere_version_corrigee", "date_correctif",
                    "plus_d_un_mois"])
        for l in lignes:
            compte = "oui" if l[5] and l[5] <= limite else "non"
            w.writerow(l[:5] + [l[5].isoformat() if l[5] else "", compte])
    rows = list(csv.DictReader(open(a.csv, encoding="utf-8")))
    for partie in ("API", "client"):
        r = [x for x in rows if x["partie"] == partie]
        print(f"  {partie:6} CVSS >= 9 : {len(r):3}   correctif depuis plus d'un mois : "
              f"{sum(x['plus_d_un_mois'] == 'oui' for x in r)}")
    print(f"  Total S4 (correctif sorti au plus tard le {limite}) : {sum(x['plus_d_un_mois'] == 'oui' for x in rows)}")
    if ERREURS and not a.bloquant:
        print("  Attention, date de correctif illisible :", *ERREURS, sep="\n    ", file=sys.stderr)
    if a.bloquant:
        if ERREURS:
            print("  Date de correctif illisible (le contrôle ne peut pas conclure) :", *ERREURS, sep="\n    ")
            sys.exit(2)
        comptees = [x for x in rows if x["plus_d_un_mois"] == "oui"]
        for x in comptees:
            print(f"  BLOQUANT {x['partie']} {x['id']} {x['paquet']} CVSS {x['cvss']} : corrigé en "
                  f"{x['premiere_version_corrigee']} le {x['date_correctif']}, mise à jour attendue depuis un mois")
        sys.exit(1 if comptees else 0)
    if a.comparer:
        ref = list(csv.DictReader(open(a.comparer, encoding="utf-8")))
        cle = lambda x: (x["partie"], x["id"], x["date_correctif"], x["plus_d_un_mois"])
        sys.exit(sorted(map(cle, rows)) != sorted(map(cle, ref)))


if __name__ == "__main__":
    main()
