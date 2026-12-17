"""S4 Résistance : registre des vulnérabilités de dépendances restantes, chacune avec son délai de correction écrit.

Lit le rapport Trivy (API) et le rapport npm audit (client), applique les délais de qualite/delais-correction.json
et écrit un CSV : une ligne par vulnérabilité (alerte unique, compté comme à v0), avec son score, son délai, son
échéance et la raison pour laquelle elle reste (contrat qualité, S4 ; OWASP ASVS 15.1.1 et 15.2.1).

Règles :
- score = CVSS v3 le plus haut donné par l'outil ; sans score, la vulnérabilité prend le délai du niveau le plus bas ;
- le délai compte à partir de la première détection : si le registre existe déjà, la date « detectee_le » d'une
  vulnérabilité déjà connue est gardée, sinon c'est la date de la mesure (--date) ;
- sortie en erreur (code 1) si une vulnérabilité n'a pas de délai (politique incomplète) ;
- avec --bloquant (pipeline, action 17) : sortie en erreur aussi si une échéance écrite est dépassée
  (OWASP ASVS 15.2.1 : aucun composant au-delà de son délai de correction documenté).

Usage : python scripts/s4_registre.py --trivy T.json --npm N.json --lock package-lock.json --date 2026-12-15
          --csv docs/mesures/v1/securite/registre-vulnerabilites.csv [--delais qualite/delais-correction.json]
Bibliothèque standard uniquement, sans réseau.
"""
import argparse
import csv
import datetime as dt
import json
import os
import sys

COLONNES = ["partie", "id", "paquet", "version_installee", "cvss", "niveau", "delai_mois", "detectee_le", "echeance",
            "depassee", "raison"]


def plus_mois(d, n):
    mois = d.month - 1 + n
    annee, mois = d.year + mois // 12, mois % 12 + 1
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
            corrige = v.get("FixedVersion") or ""
            raison = (f"version corrigée publiée ({corrige}) : mise à jour à faire avant l'échéance" if corrige
                      else "aucune version corrigée publiée : à surveiller")
            yield ["API", v["VulnerabilityID"], v["PkgName"].split(":")[-1], v.get("InstalledVersion", ""),
                   score_trivy(v), raison]


def lignes_client(fichier, lock):
    n = json.load(open(fichier, encoding="utf-8"))
    paquets = json.load(open(lock, encoding="utf-8")).get("packages", {}) if lock else {}
    vulns = n.get("vulnerabilities", {})
    alertes = {}
    for p in vulns.values():
        for a in p.get("via", []):
            if isinstance(a, dict):
                alertes[a["url"].rsplit("/", 1)[-1]] = a  # alerte unique, comme à v0
    for ghsa, a in sorted(alertes.items()):
        p = vulns.get(a["name"], {})
        noeuds = p.get("nodes", [])
        versions = sorted({paquets.get(x, {}).get("version", "") for x in noeuds} - {""})
        fix = p.get("fixAvailable")
        if isinstance(fix, dict) and fix.get("isSemVerMajor"):
            raison = (f"correctif seulement avec une mise à jour majeure de {fix['name']} ({fix['version']}), "
                      "hors du périmètre de l'action 3")
        elif fix:
            raison = "correctif compatible publié (npm audit fix) : mise à jour à faire avant l'échéance"
        else:
            raison = "aucune version corrigée publiée : à surveiller"
        if noeuds and paquets and all(paquets.get(x, {}).get("dev") for x in noeuds):
            raison = "outil de développement, non livré dans l'application ; " + raison
        yield ["client", ghsa, a["name"], " ".join(versions), (a.get("cvss") or {}).get("score", 0), raison]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--trivy", required=True)
    ap.add_argument("--npm", required=True)
    ap.add_argument("--lock", help="package-lock.json du client (pour reconnaître les outils de développement)")
    ap.add_argument("--date", required=True, help="date de la mesure, AAAA-MM-JJ")
    ap.add_argument("--csv", required=True)
    ap.add_argument("--delais", default="qualite/delais-correction.json")
    ap.add_argument("--bloquant", action="store_true", help="code 1 aussi si une échéance est dépassée")
    a = ap.parse_args()
    jour = dt.date.fromisoformat(a.date)
    delais = sorted(json.load(open(a.delais, encoding="utf-8"))["delais"], key=lambda x: -x["cvss_min"])

    deja = {}
    if os.path.exists(a.csv):
        for r in csv.DictReader(open(a.csv, encoding="utf-8")):
            deja[(r["partie"], r["id"], r["paquet"])] = dt.date.fromisoformat(r["detectee_le"])

    lignes, sans_delai = [], []
    for partie, ident, paquet, version, score, raison in list(lignes_api(a.trivy)) + list(
            lignes_client(a.npm, a.lock)):
        niveau = next((d for d in delais if score >= d["cvss_min"]), None)
        if niveau is None:
            sans_delai.append(ident)
            continue
        detectee = deja.get((partie, ident, paquet), jour)
        echeance = plus_mois(detectee, niveau["mois"])
        lignes.append([partie, ident, paquet, version, score, niveau["niveau"], niveau["mois"], detectee.isoformat(),
                       echeance.isoformat(), "oui" if echeance < jour else "non", raison])

    os.makedirs(os.path.dirname(a.csv) or ".", exist_ok=True)
    with open(a.csv, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(COLONNES)
        w.writerows(lignes)

    for partie in ("API", "client"):
        r = [x for x in lignes if x[0] == partie]
        par_niveau = ", ".join(f"{d['niveau']} {sum(x[5] == d['niveau'] for x in r)}" for d in delais)
        print(f"  {partie:6} {len(r):4} vulnérabilités ({par_niveau})")
    print(f"  Avec un délai écrit : {len(lignes)}   sans délai : {len(sans_delai)}   "
          f"échéance dépassée : {sum(x[9] == 'oui' for x in lignes)}")
    if sans_delai:
        print("  Sans délai :", " ".join(sans_delai))
        sys.exit(1)
    depassees = [x for x in lignes if x[9] == "oui"]
    if a.bloquant and depassees:
        for x in depassees:
            print(f"  BLOQUANT {x[0]} {x[1]} {x[2]} CVSS {x[4]} : échéance {x[8]} dépassée ({x[10]})")
        sys.exit(1)


if __name__ == "__main__":
    main()
