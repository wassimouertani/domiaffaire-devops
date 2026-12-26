"""Contrôle ESLint du nouveau code du client, bloquant dans le pipeline (action 2 du plan, M4 Modifiabilité).

  python scripts/eslint_nouveau_code.py <base> [--client web-client-07-06-2024] [--outil outils/eslint-mesure]

Même outil que la mesure v0 (outils/eslint-mesure : mêmes versions, même .eslintrc.json, mêmes options
que scripts/analyse-firas.sh, plus --no-inline-config) ; il faut d'abord « npm ci --prefix outils/eslint-mesure ».
ESLint passe sur tout <client>/src, puis le script ne garde que les problèmes situés sur une ligne ajoutée ou
modifiée entre <base> et HEAD (git diff -U0) : c'est la logique du « nouveau code » de SonarQube, toucher un
fichier n'oblige pas à nettoyer tout l'existant. Le total sur tout le client est affiché pour information.
Règles contrôlées : celles de .eslintrc.json (no-console, @typescript-eslint/no-explicit-any).
Exception (action 5) : les règles de REGLES_TOUT_LE_CLIENT (no-console) comptent sur tout le client, nouveau code
ou non, comme le demande docs/contrat-qualite.md (M3 : 0 console dans le client).
Liste « fichier:ligne:colonne règle » et résumé dans $GITHUB_STEP_SUMMARY.
Codes de sortie : 0 aucun problème (nouveau code, et REGLES_TOUT_LE_CLIENT partout), 1 au moins un problème,
2 erreur de l'outil.
Bibliothèque standard Python seulement.
"""
import argparse, json, os, re, subprocess, sys
from collections import Counter
from pathlib import Path

# En-tête de bloc du diff unifié : « @@ -a,b +c,d @@ » (d absent = 1 ligne, d = 0 = aucune ligne ajoutée).
# Format : https://www.gnu.org/software/diffutils/manual/html_node/Detailed-Unified.html
BLOC = re.compile(r'^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@')

# Règles bloquantes sur tout le client et non plus seulement sur le nouveau code (action 5 : 152 console.* à 0).
# Le contrat qualité (docs/contrat-qualite.md, M3) fixe déjà 0 console pour tout le client.
REGLES_TOUT_LE_CLIENT = {"no-console"}


def git(racine, *args):
    return subprocess.run(["git", "-c", "core.quotepath=false", *args], cwd=racine, check=True,
                          capture_output=True, text=True, encoding="utf-8").stdout


def lignes_ajoutees(racine, base, dossier):
    """{fichier .ts relatif à la racine: {numéros des lignes ajoutées ou modifiées dans HEAD}}."""
    diff = git(racine, "diff", "--no-color", "--no-ext-diff", "-U0", "-M", "--diff-filter=AMR",
               base, "HEAD", "--", dossier)
    resultat, fichier = {}, None
    for ligne in diff.splitlines():
        if ligne.startswith("+++ "):
            chemin = ligne[4:].rstrip("\t")
            fichier = chemin[2:] if chemin.startswith("b/") and chemin.endswith(".ts") else None
        elif fichier and (m := BLOC.match(ligne)):
            debut, nombre = int(m.group(1)), int(m.group(2) if m.group(2) is not None else 1)
            resultat.setdefault(fichier, set()).update(range(debut, debut + nombre))
    return resultat


def eslint(racine, outil, client):
    """Rapport JSON d'ESLint sur tout <client>/src (mêmes options que la mesure v0, plus --no-inline-config)."""
    binaire = outil / "node_modules" / "eslint" / "bin" / "eslint.js"
    if not binaire.is_file():
        sys.exit(f"ESLint absent : lancer d'abord « npm ci --prefix {outil.relative_to(racine).as_posix()} »")
    # --no-inline-config : les commentaires « // eslint-disable… » du code sont ignorés, sinon ils contournent
    # le contrôle (trouvé en relecture). Sans effet sur les totaux : aucun dans le client, en v0 comme aujourd'hui.
    # https://eslint.org/docs/v8.x/use/command-line-interface#--no-inline-config
    p = subprocess.run(["node", str(binaire), "--no-eslintrc", "-c", str(outil / ".eslintrc.json"),
                        "--resolve-plugins-relative-to", str(outil), "--no-inline-config", "-f", "json",
                        f"{client.relative_to(racine).as_posix()}/src/**/*.ts"],
                       cwd=racine, capture_output=True, text=True, encoding="utf-8")
    if p.returncode not in (0, 1):   # 1 = problèmes trouvés, 2 = configuration ou exécution en échec
        print(p.stderr, file=sys.stderr)
        sys.exit(2)
    return json.loads(p.stdout)


def main():
    a = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    a.add_argument("base", help="commit de base (scripts/ci-base.sh en CI, origin/develop en local)")
    a.add_argument("--client", default="web-client-07-06-2024")
    a.add_argument("--outil", default="outils/eslint-mesure")
    args = a.parse_args()

    racine = Path(git(Path.cwd(), "rev-parse", "--show-toplevel").strip())
    client, outil = racine / args.client, racine / args.outil
    regles = set(json.loads((outil / ".eslintrc.json").read_text(encoding="utf-8"))["rules"])
    nouveau = lignes_ajoutees(racine, args.base, f"{args.client}/src")
    base = git(racine, "rev-parse", "--short=12", args.base).strip()

    total, problemes = Counter(), []
    for f in eslint(racine, outil, client):
        chemin = Path(f["filePath"]).resolve().relative_to(racine.resolve()).as_posix()
        for m in f["messages"]:
            regle = m.get("ruleId") or "analyse impossible"   # erreur de syntaxe : fatal, sans ruleId
            if regle in regles or m.get("fatal"):
                total[regle] += 1
                if (regle in REGLES_TOUT_LE_CLIENT or (m.get("fatal") and chemin in nouveau)
                        or m.get("line") in nouveau.get(chemin, ())):
                    problemes.append((chemin, m.get("line", 0), m.get("column", 0), regle, m["message"]))

    problemes.sort()
    for p in problemes:
        print("{}:{}:{} {} {}".format(*p))
    etat = "aucun problème" if not problemes else f"{len(problemes)} problème(s)"
    partout = ", ".join(sorted(REGLES_TOUT_LE_CLIENT))
    print(f"Nouveau code ({len(nouveau)} fichier(s) .ts modifié(s) depuis {base}) et {partout} sur tout le client : {etat}")
    print("Tout le client, pour information : "
          + (", ".join(f"{r} {n}" for r, n in sorted(total.items())) or "0"))

    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as s:
            s.write(f"### ESLint du client (actions 2 et 5) : {etat}\n\n")
            s.write(f"{len(nouveau)} fichier(s) .ts modifié(s) depuis `{base}`. "
                    f"Règles : {', '.join(f'`{r}`' for r in sorted(regles))} ; "
                    f"{', '.join(f'`{r}`' for r in sorted(REGLES_TOUT_LE_CLIENT))} sur tout le client, "
                    "les autres sur le nouveau code.\n\n")
            if problemes:
                s.write("| Fichier | Ligne | Règle | Message |\n|---|---|---|---|\n")
                s.writelines(f"| `{p[0]}` | {p[1]} | `{p[3]}` | {p[4]} |\n" for p in problemes)
                s.write("\n")
            s.write("Tout le client, toutes règles : "
                    + (", ".join(f"`{r}` {n}" for r, n in sorted(total.items())) or "0") + "\n")
    return 1 if problemes else 0


if __name__ == "__main__":
    sys.exit(main())
