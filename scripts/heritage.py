"""Profondeur d'héritage (DIT) des classes Java, contrôlée par le pipeline (action 27 du plan, seuil M1 du contrat).

  python scripts/heritage.py api/src/main/java [--max 7]

DIT compté comme CK (outil des mesures v0) : nombre d'ancêtres de la classe, Object compris.
Une classe sans « extends » a un DIT de 1 ; une classe du projet hérite du DIT de sa mère + 1.
Pour une mère hors du projet (classe Java ou d'une bibliothèque), on prend sa profondeur connue
(table JDK ci-dessous), sinon 1 : c'est ce que donne CK en v0 (exceptions métier : DIT 3).
Échoue (code 5) si une classe dépasse le maximum. Bibliothèque standard Python seulement.
"""
import argparse, re, sys
from pathlib import Path

# DIT des classes du JDK souvent étendues (Object = 0 ancêtre).
JDK = {"Object": 0, "Throwable": 1, "Exception": 2, "RuntimeException": 3, "Error": 2}
CLASSE = re.compile(r'\bclass\s+(\w+)(?:\s*<[^{]*?>)?\s+extends\s+([\w.]+)')
SANS_MERE = re.compile(r'\bclass\s+(\w+)')


def meres(racine):
    """{classe: mère ou None} pour toutes les classes du code source."""
    resultat = {}
    for f in Path(racine).rglob("*.java"):
        texte = re.sub(r'/\*.*?\*/|//[^\n]*', '', f.read_text(encoding="utf-8"), flags=re.S)
        for nom in SANS_MERE.findall(texte):
            resultat.setdefault(nom, None)
        for nom, mere in CLASSE.findall(texte):
            resultat[nom] = mere.split(".")[-1]
    return resultat


def dit(classe, graphe, vus=()):
    mere = graphe.get(classe)
    if mere is None:
        return 1
    if mere in graphe and mere not in vus:
        return dit(mere, graphe, vus + (classe,)) + 1
    return JDK.get(mere, 1) + 1


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("racine")
    ap.add_argument("--max", type=int, default=7)
    a = ap.parse_args()
    graphe = meres(a.racine)
    profondeurs = sorted(((dit(c, graphe), c) for c in graphe), reverse=True)
    trop = [(d, c) for d, c in profondeurs if d > a.max]
    print(f"Héritage (DIT) : {len(graphe)} classes, max {profondeurs[0][0]} ({profondeurs[0][1]}), seuil {a.max}")
    for d, c in profondeurs[:5]:
        print(f"  {d}  {c}")
    if trop:
        print(f"\n{len(trop)} classe(s) au-dessus de {a.max} niveaux : pipeline en échec.")
        for d, c in trop:
            print(f"  {d}  {c}")
        sys.exit(5)
    print(f"0 classe au-dessus de {a.max} niveaux d'héritage")


if __name__ == "__main__":
    main()
