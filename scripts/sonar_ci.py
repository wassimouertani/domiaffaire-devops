"""Outils du pipeline pour SonarQube (bibliothèque standard Python seulement).

  python scripts/sonar_ci.py porte qualite/quality-gate.json [--partie api|web]
      crée le Quality Gate décrit dans le fichier (nom + conditions) et le met par défaut ; avec --partie,
      seules les conditions de cette partie sont gardées (une condition sans « parties » vaut pour les deux) ;
  python scripts/sonar_ci.py regles qualite/quality-gate.json --projet <clé> [--partie api|web]
      seuils du contrat portés par des règles (S1200, S104, S1541) : compte les problèmes ouverts de chaque règle
      sur tout le code analysé. Échoue (code 4) si une règle dépasse son maximum (actions 18 et 27 du plan) ;
  python scripts/sonar_ci.py iso-ecart base.json tete.json --caracteristiques Maintainability,Security
      compare deux valeurs ISO 5055 retenues (sorties de iso5055_compter.py) : base de la PR et code de la PR.
      Échoue (code 3) si une caractéristique a plus d'occurrences qu'à la base (clause 9 : une mesure = un nombre
      d'occurrences ; cible du plan d'action 19 : 0 nouvelle occurrence en Maintenabilité et en Sécurité) ;
  python scripts/sonar_ci.py revues qualite/revues-securite.json --projet <clé>
      applique les revues de sécurité écrites dans le dépôt : chaque alerte listée (règle + fichier) est
      acceptée dans SonarQube avec sa justification en commentaire. Même fichier pour le pipeline et la re-mesure v1 ;
  python scripts/sonar_ci.py statut --projet <clé>
      verdict final du Quality Gate, lu après les revues : chaque condition (respectée, en échec ou sans valeur),
      mesures du nouveau code (lignes, lignes à couvrir, couverture, duplication) et problèmes ouverts du nouveau code.
      Échoue (code 2) si le Quality Gate n'est pas vert.

Variables : SONAR_HOST_URL (défaut http://localhost:9000), SONAR_TOKEN (obligatoire pour « porte »).
"""
import argparse, base64, json, os, sys, urllib.parse, urllib.request
from pathlib import Path


def api(methode, chemin, **params):
    url = os.environ.get("SONAR_HOST_URL", "http://localhost:9000") + "/api/" + chemin
    donnees = urllib.parse.urlencode(params).encode()
    req = urllib.request.Request(url if methode == "POST" else url + "?" + donnees.decode(),
                                 data=donnees if methode == "POST" else None, method=methode)
    jeton = os.environ.get("SONAR_TOKEN") or sys.exit("Définir SONAR_TOKEN d'abord.")
    req.add_header("Authorization", "Basic " + base64.b64encode(f"{jeton}:".encode()).decode())
    with urllib.request.urlopen(req) as r:
        corps = r.read()
    return json.loads(corps) if corps else {}


def pour_partie(element, partie):
    """Un élément sans « parties » s'applique à l'API et au client."""
    return partie is None or partie in element.get("parties", ["api", "web"])


def porte(fichier, partie=None):
    gate = json.loads(Path(fichier).read_text(encoding="utf-8"))
    nom = gate["nom"]
    existants = {g["name"] for g in api("GET", "qualitygates/list")["qualitygates"]}
    if nom not in existants:
        api("POST", "qualitygates/create", name=nom)
    # SonarQube ajoute ses conditions par défaut à un Quality Gate neuf : on les retire,
    # pour que le Quality Gate soit exactement celui du fichier (et du contrat qualité).
    for c in api("GET", "qualitygates/show", name=nom).get("conditions", []):
        api("POST", "qualitygates/delete_condition", id=c["id"])
        print(f"  condition par défaut retirée : {c['metric']} {c['op']} {c['error']}")
    for c in (c for c in gate["conditions"] if pour_partie(c, partie)):
        api("POST", "qualitygates/create_condition", gateName=nom, metric=c["metric"], op=c["op"], error=c["error"])
        print(f"  condition {c['metric']} {c['op']} {c['error']}  ({c['contrat']})")
    api("POST", "qualitygates/set_as_default", name=nom)
    print(f"Quality Gate « {nom} » créé depuis {fichier} et mis par défaut")


def regles(fichier, projet, partie=None):
    """Problèmes ouverts par règle sur tout le code analysé, comparés au maximum du contrat."""
    liste = json.loads(Path(fichier).read_text(encoding="utf-8"))["regles"]["liste"]
    echec = False
    print(f"{'Règle':18}{'Ouverts':>8}{'Max':>5}  Seuil du contrat")
    for r in (r for r in liste if pour_partie(r, partie)):
        reponse = api("GET", "issues/search", componentKeys=projet, rules=r["regle"],
                      issueStatuses="OPEN,CONFIRMED", ps=100)
        ouverts = reponse["paging"]["total"] if "paging" in reponse else reponse.get("total", 0)
        depasse = ouverts > r["max"]
        echec |= depasse
        print(f"{r['regle']:18}{ouverts:>8}{r['max']:>5}  {r['contrat']}{'  <- DÉPASSÉ' if depasse else ''}")
        for i in reponse["issues"] if depasse else []:
            print(f"    {i['component'].split(':', 1)[-1]}:{i.get('line', '-')}  {i['message']}")
    if echec:
        print("\nUn seuil du contrat porté par une règle est dépassé : pipeline en échec.")
        sys.exit(4)
    print("\nRègles du contrat : tous les seuils sont respectés")


def iso_ecart(base, tete, caracteristiques):
    lire = lambda f: {r["characteristic"]: r["occurrences"]
                      for r in json.loads(Path(f).read_text(encoding="utf-8"))["characteristics"]}
    b, t = lire(base), lire(tete)
    echec = False
    print(f"{'Caractéristique':24}{'Base':>6}{'PR':>6}{'Écart':>7}")
    for c in t:
        ecart = t[c] - b.get(c, 0)
        controle = c in caracteristiques
        marque = ("  <- NOUVELLES OCCURRENCES" if ecart > 0 else "  ok") if controle else "  (information)"
        print(f"{c:24}{b.get(c, 0):>6}{t[c]:>6}{ecart:>+7}{marque}")
        echec |= controle and ecart > 0
    if echec:
        print("\nISO 5055 : la PR ajoute des occurrences en " + " / ".join(caracteristiques) + " : pipeline en échec.")
        sys.exit(3)
    print("\nISO 5055 : 0 nouvelle occurrence en " + " / ".join(caracteristiques))


def revues(fichier, projet):
    for r in json.loads(Path(fichier).read_text(encoding="utf-8"))["revues"]:
        issues = api("GET", "issues/search", componentKeys=projet, rules=r["regle"],
                     issueStatuses="OPEN,CONFIRMED", ps=500)["issues"]
        # SonarQube donne le chemin depuis le dossier analysé (api/ ou web-client-07-06-2024/), sans ce dossier :
        # « cle:src/main/... ». Le fichier de revue donne le chemin depuis la racine du dépôt : on compare la fin.
        trouvees = [i for i in issues if ("/" + r["fichier"]).endswith("/" + i["component"].split(":", 1)[-1])]
        for i in trouvees:
            api("POST", "issues/add_comment", issue=i["key"], text="Revue de sécurité : " + r["justification"])
            api("POST", "issues/do_transition", issue=i["key"], transition="accept")
            print(f"  {r['regle']} {r['fichier']} ligne {i.get('line')} : acceptée ({r['revue_par']})")
        if not trouvees:
            print(f"  {r['regle']} {r['fichier']} : aucune alerte ouverte dans {projet}")


def statut(projet):
    """Verdict final du Quality Gate (après les revues) : conditions en échec et problèmes du nouveau code."""
    s = api("GET", "qualitygates/project_status", projectKey=projet)["projectStatus"]
    print(f"Quality Gate : {s['status']}")
    evaluees = set()
    for c in s.get("conditions", []):
        evaluees.add(c["metricKey"])
        etat = "condition en échec" if c["status"] == "ERROR" else "condition respectée"
        print(f"  {etat} : {c['metricKey']} = {c.get('actualValue')} (seuil {c['comparator']} {c['errorThreshold']})")
    # Une condition sans valeur n'est pas évaluée par SonarQube (par exemple pas de ligne à couvrir dans le
    # nouveau code) : on l'affiche pour que personne ne la croie respectée.
    porte = api("GET", "qualitygates/get_by_project", project=projet)["qualityGate"]["name"]
    for c in api("GET", "qualitygates/show", name=porte).get("conditions", []):
        if c["metric"] not in evaluees:
            print(f"  condition sans valeur (non évaluée) : {c['metric']} (seuil {c['op']} {c['error']})")
    mesures = api("GET", "measures/component", component=projet,
                  metricKeys="new_lines,new_lines_to_cover,new_uncovered_lines,new_coverage,"
                             "new_duplicated_lines")["component"].get("measures", [])
    valeurs = {m["metric"]: m.get("period", m).get("value", m.get("value")) for m in mesures}
    print("  nouveau code : " + ", ".join(f"{k} = {valeurs.get(k, '-')}" for k in
          ("new_lines", "new_lines_to_cover", "new_uncovered_lines", "new_coverage", "new_duplicated_lines")))
    if s["status"] != "OK":
        nouveaux = api("GET", "issues/search", componentKeys=projet, inNewCodePeriod="true",
                       issueStatuses="OPEN,CONFIRMED", types="VULNERABILITY,BUG", ps=100)["issues"]
        print(f"  problèmes ouverts du nouveau code (vulnérabilités, bugs) : {len(nouveaux)}")
        for i in nouveaux:
            print(f"    {i['type']:13} {i['rule']:18} {i['component'].split(':', 1)[-1]}:{i.get('line', '-')}  {i['message']}")
        sys.exit(2)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    sous = ap.add_subparsers(dest="commande", required=True)
    p = sous.add_parser("porte"); p.add_argument("fichier"); p.add_argument("--partie", choices=["api", "web"])
    g = sous.add_parser("regles"); g.add_argument("fichier"); g.add_argument("--projet", required=True)
    g.add_argument("--partie", choices=["api", "web"])
    i = sous.add_parser("iso-ecart"); i.add_argument("base"); i.add_argument("tete")
    i.add_argument("--caracteristiques", default="Maintainability,Security")
    r = sous.add_parser("revues"); r.add_argument("fichier"); r.add_argument("--projet", required=True)
    s = sous.add_parser("statut"); s.add_argument("--projet", required=True)
    a = ap.parse_args()
    if a.commande == "porte":
        porte(a.fichier, a.partie)
    elif a.commande == "regles":
        regles(a.fichier, a.projet, a.partie)
    elif a.commande == "statut":
        statut(a.projet)
    elif a.commande == "revues":
        revues(a.fichier, a.projet)
    else:
        iso_ecart(a.base, a.tete, a.caracteristiques.split(","))


if __name__ == "__main__":
    main()
