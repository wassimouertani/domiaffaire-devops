"""DORA v1 : les 4 indicateurs calculés sur des traces, avec les définitions de docs/mesures/v0/dora.md (section 5).

  python scripts/dora.py --sortie docs/mesures/v1/dora [--date 2026-12-26]

Sources (lecture seule) : déploiements de l'environnement GitHub « staging », exécutions du workflow ci sur develop,
pull requests fusionnées, historique Git local (à jour : git fetch).

- Fréquence : déploiements staging réussis / période. Période = de v0-baseline à la date de mesure : comme à v0, toute
  la durée du travail sur la version.
- Délai (médiane) : du premier commit d'une PR à la fin du premier déploiement staging réussi qui la contient. Les PR
  de livraison (vers main) ne comptent pas, ni celles fusionnées dans une branche qui n'est jamais arrivée sur develop
  (leur contenu est reparti dans une autre PR). Les PR fusionnées mais pas encore déployées sont listées à part : la
  médiane ne les voit pas.
- Taux d'échec : déploiements en échec, ou suivis d'un retour arrière (redéploiement d'un commit déjà dépassé) ou d'un
  correctif envoyé directement vers main / déploiements. Un défaut corrigé par une PR ordinaire n'est pas reconnu.
- Rétablissement : d'un déploiement en échec au déploiement réussi suivant ; et, pour develop, de la fin du pipeline
  rouge à la fin du pipeline vert suivant (plusieurs rouges de suite = 1 incident ; exécutions annulées ignorées).

Écrit deploiements.csv, delais.csv, incidents.csv et resume-dora.md dans --sortie.
Il faut : git, gh connecté (ou GH_TOKEN), Python 3.8. Bibliothèque standard uniquement.
"""
import argparse
import csv
import datetime as dt
import json
import statistics
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

CODE = ("api/", "web-client-07-06-2024/")


def sortie_de(*cmd):
    r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8")
    if r.returncode:
        raise SystemExit(f"{' '.join(cmd)} : {r.stderr.strip()}")
    return r.stdout


def api(chemin, champ=None):
    """Toutes les pages d'une adresse de l'API GitHub, en une seule liste."""
    pages = json.loads(sortie_de("gh", "api", "--paginate", "--slurp", chemin))
    return [x for p in pages for x in (p[champ] if champ else p)]


def date(texte):
    return dt.datetime.fromisoformat(texte.replace("Z", "+00:00"))


def contient(descendant, ancetre):
    r = subprocess.run(["git", "merge-base", "--is-ancestor", ancetre, descendant], capture_output=True, text=True)
    if r.returncode not in (0, 1):
        raise SystemExit(f"Commit absent du dépôt local (git fetch) : {ancetre} ou {descendant}")
    return r.returncode == 0


def duree(secondes):
    if secondes < 3600:
        return f"{secondes / 60:.0f} min"
    return f"{secondes / 3600:.1f} h" if secondes < 86400 else f"{secondes / 86400:.1f} jours"


def ecrire(fichier, entete, lignes):
    with open(fichier, "w", newline="", encoding="utf-8") as f:
        csv.writer(f).writerows([entete] + lignes)


def lire_deploiements(depot, fin):
    res = []
    for d in sorted(api(f"repos/{depot}/deployments?environment=staging&per_page=100"), key=lambda x: x["created_at"]):
        if date(d["created_at"]) > fin:
            continue
        etats = sorted(api(f"repos/{depot}/deployments/{d['id']}/statuses?per_page=100"), key=lambda x: x["created_at"])
        # « inactive » arrive après un succès, quand une version plus récente remplace celle-ci : on garde le verdict.
        verdict = next((e for e in etats if e["state"] in ("success", "failure", "error")), None)
        if verdict:   # sinon : déploiement encore en cours
            res.append({"id": d["id"], "sha": d["sha"], "debut": date(d["created_at"]),
                        "fin": date(verdict["created_at"]), "reussi": verdict["state"] == "success", "cause": ""})
    return res


def marquer_echecs(deploiements, prs):
    """Une cause d'échec par déploiement, sinon une chaîne vide."""
    for i, d in enumerate(deploiements):
        suivant = deploiements[i + 1] if i + 1 < len(deploiements) else None
        if not d["reussi"]:
            d["cause"] = "déploiement en échec"
        elif suivant and suivant["sha"] != d["sha"] and contient(d["sha"], suivant["sha"]):
            d["cause"] = "retour arrière"
        elif suivant and any(p["base"]["ref"] == "main" and p["head"]["ref"] != "develop"
                             and contient(suivant["sha"], p["merge_commit_sha"])
                             and not contient(d["sha"], p["merge_commit_sha"]) for p in prs):
            d["cause"] = "correctif direct vers main"


def lire_incidents(depot, fin):
    """Pipelines rouges sur develop, chacun avec le vert suivant."""
    runs = [r for r in api(f"repos/{depot}/actions/workflows/ci.yml/runs?branch=develop&event=push&per_page=100",
                           "workflow_runs")
            if r["conclusion"] in ("success", "failure") and date(r["updated_at"]) <= fin]
    incidents, ouvert = [], None
    for r in sorted(runs, key=lambda x: x["run_number"]):
        if r["conclusion"] == "failure":
            ouvert = ouvert or r
        elif ouvert:
            incidents.append((ouvert, r))
            ouvert = None
    return incidents + ([(ouvert, None)] if ouvert else []), len(runs)


def main():
    sys.stdout.reconfigure(encoding="utf-8")   # console Windows
    ap = argparse.ArgumentParser()
    ap.add_argument("--sortie", required=True)
    ap.add_argument("--date", help="fin de la période, AAAA-MM-JJ (incluse), défaut : maintenant")
    ap.add_argument("--depot", default="wassimouertani/domiaffaire-devops")
    a = ap.parse_args()
    maintenant = dt.datetime.now(dt.timezone.utc)
    fin = min(maintenant, date(a.date + "T23:59:59Z")) if a.date else maintenant
    debut = date(sortie_de("git", "log", "-1", "--format=%cI", "v0-baseline").strip())
    jours = (fin - debut).total_seconds() / 86400
    dossier = Path(a.sortie)
    dossier.mkdir(parents=True, exist_ok=True)

    prs = [p for p in api(f"repos/{a.depot}/pulls?state=closed&per_page=100")
           if p["merged_at"] and date(p["merged_at"]) <= fin]
    deploiements = lire_deploiements(a.depot, fin)
    marquer_echecs(deploiements, prs)
    reussis = [d for d in deploiements if d["reussi"]]
    echecs = [d for d in deploiements if d["cause"]]

    changements = sorted((p for p in prs if p["base"]["ref"] != "main"
                          and contient("origin/develop", p["merge_commit_sha"])), key=lambda p: p["number"])
    with ThreadPoolExecutor(8) as ex:
        commits = list(ex.map(lambda p: api(f"repos/{a.depot}/pulls/{p['number']}/commits?per_page=100"), changements))
    delais, attente = [], []
    for p, cs in zip(changements, commits):
        premier = min(date(c["commit"]["author"]["date"]) for c in cs)
        fusion = p["merge_commit_sha"]
        fichiers = sortie_de("git", "diff", "--name-only", f"{fusion}^1", fusion).splitlines()
        code = any(f.startswith(CODE) for f in fichiers)
        dep = next((d for d in reussis if contient(d["sha"], fusion)), None)
        s = (dep["fin"] - premier).total_seconds() if dep else None
        (delais if dep else attente).append(
            [p["number"], p["head"]["ref"], "oui" if code else "non", premier.isoformat(), p["merged_at"],
             dep["id"] if dep else "", dep["fin"].isoformat() if dep else "", f"{s / 86400:.2f}" if dep else ""])
    incidents, n_runs = lire_incidents(a.depot, fin)

    ecrire(dossier / "deploiements.csv", ["id", "commit", "debut", "fin", "reussi", "cause_echec"],
           [[d["id"], d["sha"], d["debut"].isoformat(), d["fin"].isoformat(), "oui" if d["reussi"] else "non",
             d["cause"]] for d in deploiements])
    ecrire(dossier / "delais.csv", ["pr", "branche", "code_application", "premier_commit", "fusion", "deploiement",
                                    "deploye_le", "delai_jours"], delais + attente)
    lignes_inc, durees = [], []
    for i, d in enumerate(deploiements):
        if not d["reussi"]:
            repare = next((x for x in deploiements[i + 1:] if x["reussi"]), None)
            s = (repare["fin"] - d["fin"]).total_seconds() if repare else None
            lignes_inc.append(["déploiement staging", d["id"], d["fin"].isoformat(), repare["id"] if repare else "",
                               repare["fin"].isoformat() if repare else "", f"{s / 60:.0f}" if repare else ""])
            durees += [s] if repare else []
    for rouge, vert in incidents:
        s = (date(vert["updated_at"]) - date(rouge["updated_at"])).total_seconds() if vert else None
        lignes_inc.append(["pipeline develop", f"ci {rouge['run_number']}", rouge["updated_at"],
                           f"ci {vert['run_number']}" if vert else "", vert["updated_at"] if vert else "",
                           f"{s / 60:.0f}" if vert else ""])
        durees += [s] if vert else []
    ecrire(dossier / "incidents.csv", ["type", "echec", "constate_le", "retabli_par", "retabli_le", "duree_min"],
           lignes_inc)

    def mediane(lignes):
        return f"{statistics.median(float(x[7]) for x in lignes):.1f} jours ({len(lignes)} PR)" if lignes else "aucune"

    n = len(deploiements)
    texte = [
        f"## DORA v1, du {debut.date()} au {fin.date()} ({jours:.1f} jours)\n",
        "| Indicateur | Valeur | Calcul |", "|---|---|---|",
        f"| Fréquence de déploiement | {len(reussis) / jours * 30:.1f} par mois (30 jours) | {len(reussis)} déploiement(s) "
        f"staging réussi(s) / {jours:.1f} jours |",
        f"| Délai de mise en production, médiane | {mediane(delais)} | premier commit de la PR → fin du déploiement |",
        f"| - dont PR qui changent le code de l'application | {mediane([x for x in delais if x[2] == 'oui'])} | idem |",
        f"| - PR fusionnées, pas encore déployées | {len(attente)} | "
        f"{', '.join('#' + str(x[0]) for x in attente) or '-'} |",
        f"| Taux d'échec des changements | {f'{100 * len(echecs) / n:.0f} %' if n else 'aucun déploiement'} | "
        f"{len(echecs)} / {n} |",
        f"| Temps de rétablissement, médiane | {duree(statistics.median(durees)) if durees else 'aucun incident'} | "
        f"{len(durees)} incident(s) rétabli(s) : {', '.join(duree(x) for x in durees) or '-'} |",
        f"| - pipelines terminés sur `develop` (information) | {n_runs} | exécutions annulées non comptées |",
    ]
    (dossier / "resume-dora.md").write_text("\n".join(texte) + "\n", encoding="utf-8", newline="\n")
    print("\n".join(texte))


if __name__ == "__main__":
    main()
