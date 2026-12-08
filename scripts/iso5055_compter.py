"""Valeur ISO 5055 retenue : chaque problème SonarQube compté une seule fois par caractéristique.

Ce script ne change pas l'outil sonarqube-iso5055 (commit eeeb61f). Il relit sa sortie JSON et corrige ses deux
erreurs de comptage, expliquées dans docs/mesures/v0/iso5055/iso5055-v0.md :
1. l'outil fusionne deux problèmes différents s'ils ont la même règle sur la même ligne (clé fichier + ligne + règle) ;
2. l'outil compte deux fois un problème dont la règle est reliée à deux CWE de la même caractéristique
   (java:S2589 -> CWE-570 et CWE-571, même motif de détection ISO 8.2.79).
Ici, un problème = une occurrence (clause 9), identifié par sa clé SonarQube.

Étapes :
1. lire dans le JSON de l'outil le projet, ncloc et la table règle -> CWE ISO (« rule_to_iso_cwe ») ;
2. lire dans iso5055-cwes.json (fichier de l'outil) les caractéristiques de chaque CWE ;
3. demander à SonarQube (api/issues/search) les problèmes ouverts de ces règles, avec leur clé ;
4. pour chaque caractéristique, compter les clés distinctes.

    export SONAR_TOKEN=...      (jamais écrit dans un fichier)
    python scripts/iso5055_compter.py --outil iso5055-api.json --cwes <outil>/iso5055-cwes.json \
        [--url http://localhost:9000] [--json retenu.json] [--comparer docs/.../iso5055-api-v0-retenu.json]

Bibliothèque standard Python seulement (comme l'outil).
"""
import argparse, base64, json, os, sys, urllib.parse, urllib.request
from pathlib import Path

CARACS = ["Security", "Reliability", "Performance Efficiency", "Maintainability"]
STATUTS = "OPEN,CONFIRMED"  # mêmes statuts que l'outil


def api(base, token, path, **params):
    req = urllib.request.Request(f"{base}/api/{path}?{urllib.parse.urlencode(params)}")
    req.add_header("Authorization", "Basic " + base64.b64encode(f"{token}:".encode()).decode())
    with urllib.request.urlopen(req) as r:
        return json.load(r)


def problemes(base, token, projet, regles):
    """Tous les problèmes ouverts des règles données, avec leur clé (pages de 500)."""
    out, p = [], 1
    while regles:
        d = api(base, token, "issues/search", componentKeys=projet, rules=",".join(sorted(regles)),
                issueStatuses=STATUTS, ps=500, p=p)
        out += [{"key": i["key"], "rule": i["rule"], "file": i["component"].split(":", 1)[-1],
                 "line": i.get("line"), "message": i["message"]} for i in d["issues"]]
        if p * 500 >= d["paging"]["total"]:
            break
        p += 1
    return out


def compter(issues, regle_cwes, cwe_caracs):
    """Clés distinctes par caractéristique ; CWE vus pour chaque caractéristique."""
    cles = {c: set() for c in CARACS}
    cwes_vus = {c: set() for c in CARACS}
    for i in issues:
        for cwe in regle_cwes.get(i["rule"], []):
            for c in cwe_caracs[cwe]:
                cles[c].add(i["key"])
                cwes_vus[c].add(cwe)
    return cles, cwes_vus


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--outil", required=True, help="JSON écrit par iso5055_report.py --json")
    ap.add_argument("--cwes", required=True, help="iso5055-cwes.json de l'outil (même commit)")
    ap.add_argument("--url", default="http://localhost:9000")
    ap.add_argument("--json", help="écrire aussi le résultat dans ce fichier")
    ap.add_argument("--comparer", help="JSON de référence (valeur retenue publiée) : dire si les nombres sont égaux")
    a = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    token = os.environ.get("SONAR_TOKEN") or sys.exit("Définir SONAR_TOKEN d'abord.")

    outil = json.loads(Path(a.outil).read_text(encoding="utf-8"))
    cwe_caracs = {k: v["characteristics"] for k, v in
                  json.loads(Path(a.cwes).read_text(encoding="utf-8"))["cwes"].items()}
    projet, ncloc, regle_cwes = outil["project"], outil["ncloc"], outil["rule_to_iso_cwe"]
    brut = {r["characteristic"]: r["occurrences"] for r in outil["characteristics"]}

    issues = problemes(a.url, token, projet, set(regle_cwes))
    cles, cwes_vus = compter(issues, regle_cwes, cwe_caracs)

    lignes = [{"characteristic": c, "occurrences": len(cles[c]), "outil_brut": brut.get(c),
               "per_kloc": round(len(cles[c]) / (ncloc / 1000), 2) if ncloc else None,
               "cwes": sorted(cwes_vus[c], key=int)} for c in CARACS]
    iso_total = len({i["key"] for i in issues})

    print(f"\nValeur ISO 5055 retenue pour '{projet}' ({ncloc} lignes de code)")
    print(f"Problèmes ouverts avec un CWE ISO 5055 (clés distinctes) : {iso_total} "
          f"(l'outil affiche {outil['iso_issues']})\n")
    print(f"{'Caractéristique':24}{'Retenu':>8}{'/KLOC':>7}{'Outil brut':>12}  CWE")
    for r in lignes:
        print(f"{r['characteristic']:24}{r['occurrences']:>8}{r['per_kloc'] if r['per_kloc'] is not None else '-':>7}"
              f"{r['outil_brut']:>12}  {', '.join('CWE-' + k for k in r['cwes'])}")
    print("\nUn problème = une occurrence, compté une fois par caractéristique (il peut compter dans deux"
          " caractéristiques, clause 6.3).")

    resultat = {"project": projet, "ncloc": ncloc, "iso_issues": iso_total, "characteristics": lignes,
                "issues": sorted(issues, key=lambda i: (i["rule"], i["file"], i["line"] or 0, i["key"]))}
    if a.json:
        Path(a.json).write_text(json.dumps(resultat, indent=1, ensure_ascii=False), encoding="utf-8")

    if a.comparer:
        ref = json.loads(Path(a.comparer).read_text(encoding="utf-8"))
        def cle(d):
            return (d["ncloc"], d["iso_issues"], [(r["characteristic"], r["occurrences"]) for r in d["characteristics"]])
        if cle(ref) == cle(resultat):
            print(f"\nCOMPARAISON : identique à {a.comparer}")
        else:
            print(f"\nCOMPARAISON : DIFFÉRENT de {a.comparer}\n  référence : {cle(ref)}\n  obtenu    : {cle(resultat)}")
            sys.exit(2)


if __name__ == "__main__":
    main()
