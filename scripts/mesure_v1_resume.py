"""Tableau v0 -> v1 des mesures d'Ines (M5, S1, S2, ISO 5055), lu dans les fichiers bruts (bibliothèque standard).

  python scripts/mesure_v1_resume.py --v0 docs/mesures/v0 --sortie analyse-sortie/ines-v1 --version v1 \
      --ref v1-final --commit <sha> --officiel oui

Chaque valeur v0 est relue dans docs/mesures/v0 (rien n'est recopié à la main), chaque valeur v1 dans les sorties de
scripts/mesure-v1-ines.sh. Les seuils sont ceux du contrat (docs/contrat-qualite.md) et du plan d'action
(docs/analyze/chapitre-analyze.md §7, actions 11, 12, 19, 24). Écrit un tableau Markdown sur la sortie standard.
"""
import argparse, csv, json, xml.etree.ElementTree as ET
from pathlib import Path

NOTES = {"1.0": "A", "2.0": "B", "3.0": "C", "4.0": "D", "5.0": "E"}


def lignes_csv(f):
    return list(csv.DictReader(Path(f).read_text(encoding="utf-8").splitlines(), delimiter=";"))


def s1_tests(f):
    """Cas 1 à 3 : verdict « refusee » ; cas 4 : aucune réponse ne fuit le mot de passe. Résultat : n / 4."""
    rows = lignes_csv(f)
    refus = sum(1 for r in rows if r["cas"] in ("1", "2", "3") and r["verdict"] == "refusee")
    cas4 = [r for r in rows if r["cas"].startswith("4")]
    cas4_ok = bool(cas4) and not any(r["verdict"] in ("fuit", "non respecte") for r in cas4)
    return refus + cas4_ok


def s2_tests(f):
    rows = lignes_csv(f)
    return sum(1 for r in rows if r["verdict"] == "refusee"), len(rows)


def couverture(f, paquet=None):
    rows = [r for r in csv.DictReader(Path(f).read_text(encoding="utf-8").splitlines())
            if paquet is None or r["PACKAGE"].endswith(paquet)]
    c = sum(int(r["LINE_COVERED"]) for r in rows)
    m = sum(int(r["LINE_MISSED"]) for r in rows)
    return (100 * c / (c + m) if c + m else 0.0), c, c + m


def tests_junit(dossier, filtre=lambda nom: True):
    total = echecs = 0
    for x in sorted(Path(dossier).glob("TEST-*.xml")):
        s = ET.parse(x).getroot()
        if filtre(s.get("name", "")):
            total += int(s.get("tests", 0))
            echecs += int(s.get("failures", 0)) + int(s.get("errors", 0))
    return total, echecs


def sonar_mesures(f):
    return {m["metric"]: m.get("value") for m in json.loads(Path(f).read_text(encoding="utf-8"))["component"]["measures"]}


def vulns(f):
    """(hors thème, dans le thème src/assets) : les fichiers du thème sont comptés à part (action 24)."""
    issues = json.loads(Path(f).read_text(encoding="utf-8"))["issues"]
    theme = sum(1 for i in issues if "src/assets/" in i["component"])
    return len(issues) - theme, theme


def iso(f):
    return {c["characteristic"]: c["occurrences"] for c in json.loads(Path(f).read_text(encoding="utf-8"))["characteristics"]}


def main():
    ap = argparse.ArgumentParser()
    for a in ("--v0", "--sortie", "--version", "--ref", "--commit", "--officiel"):
        ap.add_argument(a, required=True)
    a = ap.parse_args()
    v0, s, v = Path(a.v0), Path(a.sortie), a.version
    lignes = []

    def ligne(mesure, val0, val1, seuil, ok):
        lignes.append(f"| {mesure} | {val0} | {val1} | {seuil} | {'atteint' if ok else '**non atteint**'} |")

    # M5 : tests et couverture (v0 : aucun test, rapport JaCoCo de l'outillage seul)
    unit, unit_ko = tests_junit(s / "tests/surefire-reports")
    integ, integ_ko = tests_junit(s / "tests/failsafe-reports", lambda n: ".integration." in n)
    tout_it, tout_it_ko = tests_junit(s / "tests/failsafe-reports")
    ligne("M5 tests unitaires", 0, unit, "≥ 5", unit >= 5)
    ligne("M5 tests d'intégration (parcours)", 0, integ, "≥ 2", integ >= 2)
    ligne("M5 tests en échec (unitaires + intégration + S1/S2)", "-", unit_ko + tout_it_ko, "0", unit_ko + tout_it_ko == 0)
    p0 = couverture(v0 / "tests/jacoco-v0/jacoco.csv", ".services")
    p1 = couverture(s / f"tests/jacoco-{v}/jacoco.csv", ".services")
    ligne("M5 couverture des lignes, package `services`", f"{p0[0]:.1f} % ({p0[1]} / {p0[2]})",
          f"{p1[0]:.1f} % ({p1[1]} / {p1[2]})", "≥ 60 %", p1[0] >= 60)
    t0, t1 = couverture(v0 / "tests/jacoco-v0/jacoco.csv"), couverture(s / f"tests/jacoco-{v}/jacoco.csv")
    lignes.append(f"| M5 couverture des lignes, API entière (information) | {t0[0]:.1f} % ({t0[1]} / {t0[2]}) | "
                  f"{t1[0]:.1f} % ({t1[1]} / {t1[2]}) | - | - |")

    # S1 et S2 : tests de caractérisation (v0) devenus tests de la cible (v1)
    s1_0, s1_1 = s1_tests(v0 / "securite-tests/s1/s1-v0.csv"), s1_tests(s / f"s1/s1-{v}.csv")
    ligne("S1 lectures interdites refusées (4 cas)", f"{s1_0} / 4", f"{s1_1} / 4", "4 / 4", s1_1 == 4)
    (r0, n0), (r1, n1) = s2_tests(v0 / "securite-tests/s2/s2-v0.csv"), s2_tests(s / f"s2/s2-{v}.csv")
    ligne("S2 modifications interdites refusées (13 routes)", f"{r0} / {n0}", f"{r1} / {n1}", "13 / 13", r1 == 13 and n1 == 13)

    # S1 SonarQube : vulnérabilités ouvertes, note de sécurité
    for partie in ("api", "web"):
        k0, k1 = f"domiaffaire-{partie}-v0", f"domiaffaire-{partie}-{v}"
        (h0, th0), (h1, th1) = (vulns(v0 / f"securite-tests/s1/sonar-vulns-{k0}.json"),
                                vulns(s / f"s1/sonar-vulns-{k1}.json"))
        ligne(f"S1 vulnérabilités SonarQube {partie}, hors thème `src/assets`", h0, h1, "0", h1 == 0)
        if partie == "web":
            lignes.append(f"| S1 vulnérabilités SonarQube web, thème `src/assets` (compté à part) | {th0} | {th1} | - | - |")
        n0 = NOTES.get(sonar_mesures(v0 / f"securite-tests/s1/sonar-measures-{k0}.json").get("security_rating"), "?")
        n1 = NOTES.get(sonar_mesures(s / f"s1/sonar-measures-{k1}.json").get("security_rating"), "?")
        lignes.append(f"| S1 note de sécurité SonarQube {partie} (information, thème compris) | {n0} | {n1} | - | - |")

    # ISO 5055 : occurrences retenues (clause 9), 0 nouvelle occurrence en Maintenabilité et en Sécurité
    for partie in ("api", "web"):
        i0 = iso(v0 / f"iso5055/iso5055-{partie}-v0-retenu.json")
        i1 = iso(s / f"iso5055/iso5055-{partie}-{v}-retenu.json")
        for c, nom in (("Security", "Sécurité"), ("Maintainability", "Maintenabilité")):
            ligne(f"ISO 5055 {partie}, {nom} (occurrences)", i0.get(c, 0), i1.get(c, 0),
                  f"≤ {i0.get(c, 0)} (0 nouvelle)", i1.get(c, 0) <= i0.get(c, 0))
        lignes.append(f"| ISO 5055 {partie}, Fiabilité (information) | {i0.get('Reliability', 0)} | "
                      f"{i1.get('Reliability', 0)} | - | - |")

    print(f"## Mesures {v} d'Ines : {a.ref} ({a.commit[:7]})\n")
    if a.officiel == "avant-tag":
        print(f"> Mesure v1 de la partie d'Ines sur {a.ref} ({a.commit[:7]}), avant le tag v1-final, avec l'accord de "
              "l'enseignante : toutes les actions d'Ines sont fusionnées dans ce commit, celles des autres membres pas "
              "encore. Mêmes outils et réglages que v0.\n")
    elif a.officiel != "oui":
        print(f"> **Essai** : {a.ref} n'est pas le tag v1-final, ces chiffres ne sont pas la mesure officielle.\n")
    print(f"| Mesure | v0 | {v} | Seuil | Verdict |\n|---|---|---|---|---|")
    print("\n".join(lignes))
    print(f"\nTests S1/S2 et témoin dans Failsafe : {tout_it - integ} (en échec : {tout_it_ko - integ_ko}). "
          "Sources : docs/mesures/v0 (v0) et sorties de scripts/mesure-v1-ines.sh.")


if __name__ == "__main__":
    main()
