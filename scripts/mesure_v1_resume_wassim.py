"""Tableau v0 -> v1 -> seuil des mesures de Wassim (S3, S4), lu dans les fichiers bruts (bibliothèque standard).

  python scripts/mesure_v1_resume_wassim.py --sortie analyse-sortie/wassim-v1 --version v1 --ref v1-final \
      --commit <sha> --date 2026-12-26

Chaque valeur v0 est relue dans docs/mesures/v0 (rien n'est recopié à la main), chaque valeur v1 dans les sorties de
scripts/mesure-v1-wassim.sh. Les seuils sont ceux du contrat (docs/contrat-qualite.md, S3 et S4).
Écrit un tableau Markdown sur la sortie standard.
"""
import argparse
import csv
import json
import re
import subprocess
import sys
from pathlib import Path

from s4_registre import lignes_api, lignes_client

V0 = Path("docs/mesures/v0")
CLIENT = "web-client-07-06-2024"


def lire_json(f):
    return json.loads(Path(f).read_text(encoding="utf-8"))


def cas_s3(f, separateur):
    """(refusés, total) pour l'inscription comptable, puis pour les jetons : seulement les cas comptés dans S3."""
    texte = Path(f).read_text(encoding="utf-8-sig").splitlines()
    rows = [r for r in csv.DictReader(texte, delimiter=separateur) if r["compte_dans_S3"].strip() == "oui"]
    resultat = "resultat_v0" if "resultat_v0" in rows[0] else "resultat"
    groupes = ([r for r in rows if r["cas"].startswith("Inscription")],
               [r for r in rows if not r["cas"].startswith("Inscription")])
    return [(sum(r[resultat].lower().startswith("refus") for r in g), len(g)) for g in groupes]


def cvss9(f):
    rows = list(csv.DictReader(Path(f).read_text(encoding="utf-8").splitlines()))
    return [sum(r["plus_d_un_mois"] == "oui" for r in rows if r["partie"] == p) for p in ("API", "client")]


def critiques_hors_v3(f):
    """Alertes npm de niveau critique pour GitHub (CVSS v4) dont le score v3 est absent ou < 9 : la règle S4, fixée à v0
    sur le score v3 (contrat : CVSS v3.1), ne les compte pas. Information, pour ne pas les cacher."""
    alertes = {a["url"]: a for p in lire_json(f)["vulnerabilities"].values() for a in p["via"] if isinstance(a, dict)}
    return sum(a["severity"] == "critical" and (a.get("cvss") or {}).get("score", 0) < 9 for a in alertes.values())


def contournements(ref):
    """Appels actifs à bypassSecurityTrustHtml et appels en commentaire, dans les sources du client (comme à v0)."""
    r = subprocess.run(["git", "grep", "-h", "bypassSecurityTrustHtml", ref, "--", f"{CLIENT}/src"],
                       capture_output=True, text=True, encoding="utf-8")
    if r.returncode not in (0, 1):  # 1 = rien trouvé
        raise SystemExit(r.stderr)
    lignes = r.stdout.splitlines()
    commentes = sum(bool(re.match(r"\s*//", x)) for x in lignes)
    return len(lignes) - commentes, commentes


def main():
    sys.stdout.reconfigure(encoding="utf-8")   # console Windows
    ap = argparse.ArgumentParser()
    for x in ("sortie", "version", "ref", "commit", "date"):
        ap.add_argument("--" + x, required=True)
    a = ap.parse_args()
    s, v = Path(a.sortie), a.version
    sec = s / "securite"

    lignes = []

    def ligne(mesure, v0, v1, seuil, atteint):
        lignes.append(f"| {mesure} | {v0} | {v1} | {seuil} | {atteint} |")

    oui = lambda ok: "oui" if ok else "**non**"

    fichiers, commits, historique = (len(lire_json(sec / f"gitleaks-{x}-{v}.json"))
                                     for x in ("fichiers", "commits", "historique"))
    ligne("S3 secrets en dur : fichiers et commits depuis `v0-baseline` (Gitleaks)",
          len(lire_json(V0 / "securite/gitleaks-v0.json")), f"{fichiers} ; {commits}", "0",
          oui(fichiers + commits == 0))
    ligne("S3 secrets en dur : historique complet, code de v0 compris (information)",
          len(lire_json(V0 / "securite/gitleaks-v0.json")), historique, "-", "-")

    cwe0 = [lire_json(V0 / f"securite/sonarqube/{p}-cwe798.json")["total"] for p in ("api", "web")]
    f1 = [sec / f"cwe798-{p}-{v}.json" for p in ("api", "web")]
    if all(f.exists() for f in f1):
        cwe1 = [lire_json(f)["total"] for f in f1]
        ligne("S3 CWE-798 dans SonarQube (API ; client)", "{} ; {}".format(*cwe0), "{} ; {}".format(*cwe1), "0",
              oui(sum(cwe1) == 0))
    else:
        ligne("S3 CWE-798 dans SonarQube (API ; client)", "{} ; {}".format(*cwe0), "non mesuré", "0", "non mesuré")

    for nom, (r0, t0), (r1, t1) in zip(
            ("S3 inscriptions comptables sans code valide refusées", "S3 jetons JWT mal signés ou expirés refusés"),
            cas_s3(V0 / "securite-tests/s3/resultats-s3-v0.csv", ","), cas_s3(s / f"s3/s3-{v}.csv", ";")):
        ligne(nom, f"{r0} / {t0}", f"{r1} / {t1}", "100 %", oui(t1 >= t0 and r1 == t1))

    c0, c1 = cvss9(V0 / "securite/s4-cvss9-v0.csv"), cvss9(sec / f"s4-cvss9-{v}.csv")
    ligne("S4 CVSS ≥ 9 avec correctif depuis plus d'un mois (API ; client)", "{} ; {}".format(*c0),
          "{} ; {}".format(*c1), "0", oui(sum(c1) == 0))

    ligne("S4 alertes du client critiques en CVSS v4, score v3 absent ou < 9 (information, hors règle)",
          critiques_hors_v3(V0 / "securite/npm-audit-v0.json"), critiques_hors_v3(sec / f"npm-audit-{v}.json"), "-", "-")

    trivy, npm = sec / f"trivy-api-{v}.json", sec / f"npm-audit-{v}.json"
    total0 = [len(list(lignes_api(V0 / "securite/trivy-api-v0.json"))),
              len(list(lignes_client(V0 / "securite/npm-audit-v0.json", None)))]
    total1 = [len(list(lignes_api(trivy))), len(list(lignes_client(npm, None)))]
    registre = list(csv.DictReader((sec / "registre-vulnerabilites.csv").read_text(encoding="utf-8").splitlines()))
    sans_delai = sum(total1) - len(registre)
    depassees = sum(r["depassee"] == "oui" for r in registre)
    ligne("S4 vulnérabilités sans délai de correction écrit", sum(total0), sans_delai, "0", oui(sans_delai == 0))
    ligne("S4 vulnérabilités restantes (API ; client), information", "{} ; {}".format(*total0),
          "{} ; {}".format(*total1), "-", f"{depassees} échéance dépassée")

    b0, b1 = contournements("v0-baseline"), contournements(a.commit)
    ligne("S4 appels actifs à `bypassSecurityTrustHtml` (en commentaire)", "{} ({})".format(*b0),
          "{} ({})".format(*b1), "0", oui(b1[0] == 0))

    print(f"## Mesure {v} de S3 et S4 : `{a.ref}` = `{a.commit[:7]}`, le {a.date}\n")
    print(f"| Mesure | v0 | {v} | Seuil du contrat | Atteint ? |\n|---|---|---|---|---|")
    print("\n".join(lignes))


if __name__ == "__main__":
    main()
