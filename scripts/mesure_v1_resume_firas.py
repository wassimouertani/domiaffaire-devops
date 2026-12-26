"""Tableau v0 -> v1 des mesures de Firas (M3, M4, build de production, Lighthouse, axe), lu dans les fichiers bruts.

  python scripts/mesure_v1_resume_firas.py --v0 docs/mesures/v0/web --sortie analyse-sortie/firas-v1 \
      --version v1 --ref <ref> --commit <sha> --officiel avant-tag

Chaque valeur v0 est relue dans docs/mesures/v0/web (rien n'est recopié à la main), chaque valeur v1 dans les sorties
de scripts/mesure-v1-firas.sh. Une partie non lancée donne « non mesuré ». Les seuils sont ceux du contrat
(docs/contrat-qualite.md, M3 et M4) et des cibles du plan d'action (docs/analyze/chapitre-analyze.md §5, action 8) ;
le contrat ne fixe pas de seuil web. Écrit un tableau Markdown sur la sortie standard. Bibliothèque standard seulement.
"""
import argparse, json, re, sys
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")  # console Windows (cp1252) : flèches et accents du tableau

NOTES = {"1.0": "A", "2.0": "B", "3.0": "C", "4.0": "D", "5.0": "E"}
PAGES = ["accueil", "inscription", "domiciliation", "blog", "espace-client"]
CLIENT = "web-client-07-06-2024/"
# En-tête de bloc du diff unifié « @@ -a,b +c,d @@ », comme scripts/eslint_nouveau_code.py
BLOC = re.compile(r'^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@')
NM = "non mesuré"


def lire_json(f):
    return json.loads(Path(f).read_text(encoding="utf-8"))


def existe(*fichiers):
    return all(Path(f).is_file() for f in fichiers)


def fr(x, d=1):
    return f"{x:.{d}f}".replace(".", ",")


# --- SonarQube ---------------------------------------------------------------
def issues(f, regle=None):
    """Issues non fermées (status != CLOSED) : une issue corrigée reste listée « CLOSED » si le projet a déjà
    été analysé ; sur un serveur neuf (v0, workflow), c'est le même nombre que « total »."""
    return [i for i in lire_json(f)["issues"]
            if i.get("status") != "CLOSED" and (regle is None or i["rule"] == regle)]


def lieux(liste):
    return ", ".join(f"`{i['component'].split('/')[-1]}` l. {i.get('line', '?')}" for i in liste)


def dette(f):
    m = {x["metric"]: x.get("value") for x in lire_json(f)["component"]["measures"]}
    return float(m["sqale_debt_ratio"]), NOTES.get(m.get("sqale_rating"), "?"), int(m["ncloc"])


# --- ESLint ------------------------------------------------------------------
def eslint_compte(f, regle):
    return sum(1 for x in lire_json(f) for m in x["messages"] if m.get("ruleId") == regle)


def eslint_fatal(f):
    return sum(x.get("fatalErrorCount", 0) for x in lire_json(f))


def lignes_ajoutees(diff):
    """{chemin depuis web-client-07-06-2024/ : {lignes ajoutées ou modifiées}} lu dans git diff -U0."""
    res, fichier = {}, None
    for ligne in Path(diff).read_text(encoding="utf-8").splitlines():
        if ligne.startswith("+++ "):
            c = ligne[4:].rstrip("\t")
            fichier = c[2:].split(CLIENT, 1)[-1] if c.startswith("b/") and c.endswith(".ts") else None
        elif fichier and (m := BLOC.match(ligne)):
            debut, n = int(m.group(1)), int(m.group(2) if m.group(2) is not None else 1)
            res.setdefault(fichier, set()).update(range(debut, debut + n))
    return res


def any_nouveau_code(rapport, diff):
    """no-explicit-any sur les lignes ajoutées ou modifiées depuis v0-baseline : (nombre, liste fichier:ligne)."""
    ajout, trouves = lignes_ajoutees(diff), []
    for x in lire_json(rapport):
        rel = x["filePath"].replace("\\", "/").split(CLIENT, 1)[-1]
        for m in x["messages"]:
            if m.get("ruleId") == "@typescript-eslint/no-explicit-any" and m["line"] in ajout.get(rel, ()):
                trouves.append(f"{rel}:{m['line']}:{m['column']}")
    return len(trouves), trouves, sum(len(v) for v in ajout.values()), len(ajout)


# --- Build -------------------------------------------------------------------
def build(log, code=None):
    """(réussi, budgets en erreur, taille initiale) ; v0 n'a pas de fichier .code : échec si une ligne « Error: »."""
    t = Path(log).read_text(encoding="utf-8", errors="replace")
    budgets = sorted({m.group(1).replace("\\", "/").split("/src/", 1)[-1]
                      for m in re.finditer(r"^Error: (.+?) exceeded maximum budget", t, re.M)})
    ok = (Path(code).read_text().strip() == "0") if code and existe(code) else not re.search(r"^Error", t, re.M)
    taille = re.search(r"Initial Total\s*\|\s*([\d.]+ \w+)", t)
    return ok, budgets, taille.group(1) if taille else None


# --- Lighthouse / axe --------------------------------------------------------
def lighthouse(f):
    r = lire_json(f)
    s = {k: round(r["categories"][k]["score"] * 100) for k in ["performance", "accessibility", "best-practices", "seo"]}
    a = r["audits"]
    ua = re.search(r"HeadlessChrome/([\d]+)", r["environment"].get("hostUserAgent", ""))
    return {**s, "cls": a["cumulative-layout-shift"]["numericValue"], "tbt": a["total-blocking-time"]["numericValue"],
            "lcp": a["largest-contentful-paint"]["numericValue"], "url": r["finalDisplayedUrl"],
            "chrome": ua.group(1) if ua else "?", "version": r["lighthouseVersion"]}


def axe(f):
    d = lire_json(f)
    v = d["violations"]
    ids = sorted(x["id"] for x in v)
    return {"regles": len(v), "critiques": sum(1 for x in v if x["impact"] == "critical"), "ids": ids,
            "h1": "page-has-heading-one" not in ids, "main": "landmark-one-main" not in ids,
            "moteur": d["testEngine"]["version"]}


def oui_non(b):
    return "oui" if b else "**non**"


def main():
    p = argparse.ArgumentParser()
    for a in ["--v0", "--sortie", "--version", "--ref", "--commit", "--officiel"]:
        p.add_argument(a, required=True)
    a = p.parse_args()
    v0, s, V = Path(a.v0), Path(a.sortie), a.version
    sq0, sq1 = v0 / "sonarqube", s / "sonarqube"
    statut = {"oui": "officielle (tag v1-final)", "avant-tag": "officielle, partie de Firas avant le tag v1-final",
              "non": "**essai, chiffres NON officiels**"}[a.officiel]
    print(f"# Mesure {V} de Firas : M3, M4, build de production, famille web\n")
    print(f"Commit mesuré : `{a.commit[:7]}` ({a.ref}) ; mesure {statut}.\n")

    # Commit de chaque partie : les parties peuvent venir de lancements différents (runner, poste).
    parties = {}
    for f in sorted(s.glob("versions-*.txt")):
        t = f.read_text(encoding="utf-8")
        c = re.search(r"^commit: (\w+)", t, re.M)
        parties[f.stem.split("-", 1)[1]] = c.group(1) if c else "?"
    if parties:
        print("Parties trouvées : " + ", ".join(f"{k} (`{c[:7]}`)" for k, c in parties.items()) + ".")
        autres = [k for k, c in parties.items() if c != a.commit]
        if autres:
            print(f"\n**ATTENTION : parties mesurées sur un autre commit que `{a.commit[:7]}` : {', '.join(autres)}. "
                  "Le tableau mélange deux versions.**")
        print()

    lignes = []  # (mesure, v0, v1, seuil, atteint)
    # M3 API
    f0, f1 = sq0 / "m3-api-s106-s4507.json", sq1 / "m3-api-s106-s4507.json"
    for regle, nom in [("java:S106", "`System.out` / `System.err` dans l'API (S106)"),
                       ("java:S4507", "`printStackTrace` dans l'API (S4507, à la place de S1148)")]:
        n0 = len(issues(f0, regle))
        if existe(f1):
            l1 = issues(f1, regle)
            lignes.append(("M3 " + nom, n0, f"{len(l1)}" + (f" ({lieux(l1)})" if l1 else ""), "0", oui_non(not l1)))
        else:
            lignes.append(("M3 " + nom, n0, NM, "0", "-"))
    # M3 ESLint no-console
    e0, e1 = v0 / "eslint-v0.json", s / "eslint" / f"eslint-{V}.json"
    c0 = eslint_compte(e0, "no-console")
    if existe(e1):
        c1 = eslint_compte(e1, "no-console")
        det = s / "eslint" / f"console-{V}.txt"
        appels = {}
        if existe(det):
            for l in det.read_text(encoding="utf-8").splitlines():
                appels[l.rsplit(" ", 1)[-1]] = appels.get(l.rsplit(" ", 1)[-1], 0) + 1
        d = " (" + ", ".join(f"{n} `{k}`" for k, n in sorted(appels.items())) + ")" if appels else ""
        lignes.append(("M3 Appels `console.*` dans le client (ESLint `no-console`)",
                       f"{c0} (142 `console.log` + 10 `console.error`, `eslint-v0-resume.txt`)", f"{c1}{d}", "0",
                       oui_non(c1 == 0)))
    else:
        lignes.append(("M3 Appels `console.*` dans le client (ESLint `no-console`)", c0, NM, "0", "-"))
    # M3 complexité
    for regle, nom in [("s3776", "Méthodes de complexité cognitive > 15 (S3776)"),
                       ("s1541", "Méthodes de complexité cyclomatique > 20 (S1541)")]:
        for partie, libelle in [("api", "API"), ("web", "client")]:
            f0, f1 = sq0 / f"m3-{partie}-{regle}.json", sq1 / f"m3-{partie}-{regle}.json"
            n0 = len(issues(f0))
            if existe(f1):
                l1 = issues(f1)
                lignes.append((f"M3 {nom}, {libelle}", n0, f"{len(l1)}" + (f" ({lieux(l1)})" if l1 else ""), "0",
                               oui_non(not l1)))
            else:
                lignes.append((f"M3 {nom}, {libelle}", n0, NM, "0", "-"))
    # M4 dette
    for partie, libelle in [("api", "API"), ("web", "client")]:
        r0, n0, l0 = dette(sq0 / f"m4-{partie}.json")
        f1 = sq1 / f"m4-{partie}.json"
        v0t = f"{fr(r0)} % ({n0}, {l0} lignes)"
        if existe(f1):
            r1, n1, l1 = dette(f1)
            lignes.append((f"M4 Ratio de dette technique, {libelle}", v0t, f"{fr(r1)} % ({n1}, {l1} lignes)",
                           "< 5 % (note A)", oui_non(r1 < 5)))
        else:
            lignes.append((f"M4 Ratio de dette technique, {libelle}", v0t, NM, "< 5 % (note A)", "-"))
    # M4 any
    a0 = eslint_compte(e0, "@typescript-eslint/no-explicit-any")
    g0 = (v0 / "grep-any-v0.txt").read_text().strip()
    diff = s / "eslint" / f"diff-client-v0-{V}.txt"
    if existe(e1, diff):
        n, liste, nl, nf = any_nouveau_code(e1, diff)
        ex = f" : {', '.join(f'`{x}`' for x in liste[:10])}{' …' if len(liste) > 10 else ''}" if liste else ""
        lignes.append(("M4 `any` dans le code nouveau ou modifié depuis v0 (ESLint `no-explicit-any`)",
                       "- (pas de nouveau code à v0)", f"{n} sur {nl} lignes de {nf} fichiers{ex}", "0",
                       oui_non(n == 0)))
        g1 = (s / "eslint" / f"grep-any-{V}.txt").read_text().strip()
        lignes.append(("M4 `any` dans tout le client, ESLint (information)", a0,
                       eslint_compte(e1, "@typescript-eslint/no-explicit-any"), "-", "-"))
        lignes.append(("M4 `any` dans tout le client, `grep` du contrat (information)", g0, g1, "-", "-"))
        dis = s / "eslint" / f"eslint-disable-{V}.txt"
        nd = len(dis.read_text(encoding="utf-8").splitlines()) if existe(dis) else "?"
        lignes.append(("Commentaires `eslint-disable` dans le client (information, comptés car ESLint "
                       "n'a pas `--no-inline-config`, comme v0)", "-", nd, "-", "-"))
        if eslint_fatal(e1):
            lignes.append(("**Fichiers que ESLint n'a pas pu lire (erreur fatale)**", eslint_fatal(e0),
                           eslint_fatal(e1), "0", "**à vérifier**"))
    else:
        lignes.append(("M4 `any` dans le code nouveau ou modifié depuis v0", "-", NM, "0", "-"))
        lignes.append(("M4 `any` dans tout le client (information)", f"{a0} (ESLint) ; {g0} (`grep`)", NM, "-", "-"))
    # Build
    ok0, b0, _ = build(v0 / "ng-build-v0.txt")
    t0 = ("réussi" if ok0 else "échec") + (f", {len(b0)} budgets de style dépassés" if b0 else "")
    log1, code1 = s / "build" / f"ng-build-{V}.txt", s / "build" / f"ng-build-{V}.code"
    if existe(log1, code1):
        ok1, b1, taille = build(log1, code1)
        t1 = ("réussi" if ok1 else "échec") + (f", {len(b1)} budgets dépassés : {', '.join(b1)}" if b1 else "") \
            + (f" ; total initial {taille}" if taille else "")
        lignes.append(("Build de production Angular", t0, t1, "build réussi (cible de l'action 8)", oui_non(ok1)))
    else:
        lignes.append(("Build de production Angular", t0, NM, "build réussi (cible de l'action 8)", "-"))

    print(f"## M3, M4 et build de production\n")
    print(f"| Mesure | v0 | {V} | Seuil | Atteint ? |")
    print("|---|---|---|---|---|")
    for l in lignes:
        print("| " + " | ".join(str(x) for x in l) + " |")

    # Web
    print(f"\n## Famille web (pas de seuil dans le contrat : comparaison seulement)\n")
    if not all(existe(s / "lighthouse" / f"lh-{n}.report.json", s / "axe" / f"axe-{n}.json") for n in PAGES):
        print(f"Lighthouse et axe : {NM} (partie `web`, sur le poste).")
        return
    print(f"| Page | Performance v0 → {V} | Accessibilité | Bonnes pratiques | SEO | CLS | TBT (ms) | "
          f"Règles axe violées (critiques) | `<h1>` / `<main>` |")
    print("|---|---|---|---|---|---|---|---|---|")
    remarques, versions = [], set()
    for n in PAGES:
        h0, h1 = lighthouse(v0 / "lighthouse" / f"lh-{n}.report.json"), lighthouse(s / "lighthouse" / f"lh-{n}.report.json")
        x0, x1 = axe(v0 / "axe" / f"axe-{n}.json"), axe(s / "axe" / f"axe-{n}.json")
        versions.add((h0["version"], h0["chrome"], h1["version"], h1["chrome"], x0["moteur"], x1["moteur"]))
        if "/login" in h1["url"]:
            remarques.append(f"**{n} : redirigée vers `/login`, mesure invalide.**")
        disparues = sorted(set(x0["ids"]) - set(x1["ids"]))
        nouvelles = sorted(set(x1["ids"]) - set(x0["ids"]))
        if disparues or nouvelles:
            remarques.append(f"{n} : règles axe disparues {disparues or '-'} ; nouvelles {nouvelles or '-'}")
        hm = lambda x: f"{'oui' if x['h1'] else 'non'} / {'oui' if x['main'] else 'non'}"
        print(f"| {n} | {h0['performance']} → {h1['performance']} | {h0['accessibility']} → {h1['accessibility']} | "
              f"{h0['best-practices']} → {h1['best-practices']} | {h0['seo']} → {h1['seo']} | "
              f"{fr(h0['cls'], 3)} → {fr(h1['cls'], 3)} | {round(h0['tbt'])} → {round(h1['tbt'])} | "
              f"{x0['regles']} ({x0['critiques']}) → {x1['regles']} ({x1['critiques']}) | {hm(x0)} → {hm(x1)} |")
    for v in sorted(versions):
        print(f"\nVersions : Lighthouse {v[0]} / Chrome {v[1]} (v0) → Lighthouse {v[2]} / Chrome {v[3]} ({V}) ; "
              f"axe-core {v[4]} → {v[5]}.")
    print("\n1 passage Lighthouse par page, comme v0 : les scores peuvent varier de quelques points d'un passage à l'autre.")
    for r in remarques:
        print(f"\n- {r}")


if __name__ == "__main__":
    main()
