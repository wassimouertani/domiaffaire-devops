"""Analyze : Pareto des défauts v0 (par motif, score pondéré par la gravité) et points chauds par fichier.

Lit uniquement les rapports bruts de la phase Measure (docs/mesures/v0/) et écrit dans docs/analyze/ :
  pareto-v0.csv          une ligne par motif : constats agrégés, défauts uniques, score pondéré, part du score, cumul
  pareto-v0-regles.csv   le détail : chaque règle ou source, son motif, sa gravité, constats agrégés et uniques
  pareto-v0.svg          le diagramme de Pareto (barres = score pondéré des défauts uniques, ligne = cumul)
  points-chauds-v0.csv   les fichiers les plus mal notés (score pondéré des problèmes SonarQube et ESLint + CK)

Deux façons de compter (les deux sont écrites dans les CSV) :
- constat agrégé : une ligne de rapport d'outil, telle quelle ;
- défaut unique : après dédoublonnage. Trivy : une CVE = 1 défaut même si elle touche 2 paquets ;
  npm audit : une alerte (GHSA) = 1 défaut même si plusieurs paquets la remontent ; SonarQube : une issue = 1 défaut
  (une issue à plusieurs impacts n'est comptée qu'une fois, avec son impact le plus grave) ; duplication : SonarQube
  compte un bloc dans CHAQUE fichier d'une duplication, donc une duplication entre 2 endroits = 2 blocs ; le nombre
  de duplications distinctes n'est pas dans les exports : on prend la borne haute blocs / 2 (une duplication a au
  moins 2 blocs) ; tests S1 / S2 : une route = 1 défaut ; Gitleaks : un secret = 1 défaut.
- Constats d'outils différents qui décrivent le même défaut : non comptés deux fois. Les tests HTTP S3 rejouent le
  secret trouvé par Gitleaks (non comptés) ; S4 « CVSS >= 9 » est un sous-ensemble de Trivy / npm (non compté) ;
  ISO 5055 reprend des issues SonarQube (non compté) ; les règles CSS de sélecteur ou propriété en double sont
  rangées dans « CSS invalide », pas dans la duplication.

Gravité = niveau donné par l'outil : bloquant/critique 5, haute 4, moyenne 3, basse 2, info 1 (SonarQube : impact
MQR le plus grave ; Trivy, npm : sévérité de l'alerte). Sans niveau donné par l'outil : GRAVITE_SANS_NIVEAU.
Score d'un motif = somme des gravités de ses défauts uniques. Les pourcentages du Pareto sont des parts de ce score
pondéré, PAS des parts du nombre de défauts.

Usage (racine du dépôt) : python scripts/pareto_v0.py [--v docs/mesures/v0] [--sortie docs/analyze]
Bibliothèque standard uniquement. Même script et mêmes poids pour v1.
"""
import argparse
import collections
import csv
import json
import os

NIVEAU = {"BLOCKER": 5, "CRITICAL": 5, "HIGH": 4, "MEDIUM": 3, "MODERATE": 3, "LOW": 2, "INFO": 1}

# Constats sans niveau donné par l'outil : gravité retenue et raison (choix d'équipe, repris en v1).
GRAVITE_SANS_NIVEAU = {
    "S1 lecture interdite acceptée": (5, "données personnelles d'un autre utilisateur lues"),
    "S2 modification interdite acceptée": (5, "ressource d'un autre utilisateur modifiée ou supprimée"),
    "Gitleaks secret en dur": (5, "niveau des règles SonarQube de secrets en dur (bloquant)"),
    "ESLint no-console": (3, "niveau de java:S106 (System.out) dans la même analyse : moyenne"),
    "ESLint no-explicit-any": (2, "contrôle des types perdu, sans erreur à l'exécution par lui-même : basse"),
    "SonarQube duplication": (3, "niveau des règles de duplication du profil : moyenne"),
}

# Motifs récurrents. Chaque règle ou source est rangée dans un seul motif ; les règles non listées vont dans AUTRE.
MOTIFS = {
    "Dépendances obsolètes et vulnérables": ["Trivy", "npm audit"],
    "Contrôle d'accès incomplet": ["S1 lecture interdite acceptée", "S2 modification interdite acceptée",
                                   "java:S4502", "java:S5122", "typescript:S6268"],
    "Secret écrit en dur": ["Gitleaks secret en dur"],
    "Erreurs mal gérées et traces de débogage": ["ESLint no-console", "java:S106", "java:S4507", "java:S2259",
                                                 "java:S3655", "java:S2147", "typescript:S9383",
                                                 "javascript:S3699"],
    "Code copié (duplication)": ["SonarQube duplication", "java:S1192"],
    "Classe ou méthode surdimensionnée": ["java:S1200", "java:S104", "typescript:S104", "java:S3776",
                                          "typescript:S3776", "typescript:S107", "java:S1541",
                                          "typescript:S1541"],
    "Typage faible (any, joker générique)": ["ESLint no-explicit-any", "java:S1452"],
    "Accessibilité et HTML invalide": ["Web:InputWithoutLabelCheck", "Web:S7930", "Web:S6853", "Web:S6821",
                                       "Web:S6843", "Web:S5256"],
    "CSS invalide": ["css:S4662", "css:S4649", "css:S4657", "css:S8773", "css:S4656", "javascript:S1534"],
}
AUTRE = "Conventions et code mort"
REGLE_VERS_MOTIF = {r: m for m, rs in MOTIFS.items() for r in rs}


def lire(chemin):
    with open(chemin, encoding="utf-8") as f:
        return json.load(f)


def gravite_sonar(issue):
    niv = [NIVEAU[i["severity"]] for i in issue.get("impacts") or [] if i.get("severity") in NIVEAU]
    return max(niv) if niv else NIVEAU.get(issue.get("severity", "INFO"), 1)


def constats(v):
    """Rend une liste de dict : source, regle, gravite, fichier, cle (identifiant du défaut unique)."""
    c = []

    def ajouter(source, regle, gravite, fichier, cle):
        c.append({"source": source, "regle": regle, "gravite": gravite, "fichier": fichier, "cle": cle})

    vus = set()
    for partie in ("api", "web"):
        for i in lire(f"{v}/securite/sonarqube/{partie}-issues-toutes.json")["issues"]:
            f = f"{partie}:{i['component'].split(':', 1)[-1]}"
            vus.add((i["rule"], f))
            ajouter("SonarQube", i["rule"], gravite_sonar(i), f, i["key"])
    # S104 (fichier > 750 lignes) : absent de l'export complet, pris dans l'export M1 de l'analyse de référence
    for partie in ("api", "web"):
        for i in lire(f"{v}/sonarqube/m1-S104-{partie}-v0.json").get("issues", []):
            f = f"{partie}:{i['component'].split(':', 1)[-1]}"
            if (i["rule"], f) not in vus:
                ajouter("SonarQube", i["rule"], gravite_sonar(i), f, i["key"])
    g = GRAVITE_SANS_NIVEAU["SonarQube duplication"][0]
    for partie in ("api", "web"):
        k = 0
        for comp in lire(f"{v}/sonarqube/m2-duplications-fichiers-{partie}-v0.json")["components"]:
            n = int(next((m["value"] for m in comp["measures"] if m["metric"] == "duplicated_blocks"), 0))
            for _ in range(n):
                # borne haute : 2 blocs = 1 duplication distincte
                ajouter("SonarQube", "SonarQube duplication", g, f"{partie}:{comp['path']}", f"dup-{partie}-{k // 2}")
                k += 1
    for r in lire(f"{v}/securite/trivy-api-v0.json").get("Results", []):
        for x in r.get("Vulnerabilities") or []:
            ajouter("Trivy", "Trivy", NIVEAU[x["Severity"]], "api:pom.xml", x["VulnerabilityID"])
    for p in lire(f"{v}/securite/npm-audit-v0.json")["vulnerabilities"].values():
        for a in p["via"]:
            if isinstance(a, dict):
                ajouter("npm audit", "npm audit", NIVEAU[a["severity"].upper()], "web:package-lock.json", a["url"])
    for fich, nom in ((f"{v}/securite-tests/s1/s1-v0.csv", "S1 lecture interdite acceptée"),
                      (f"{v}/securite-tests/s2/s2-v0.csv", "S2 modification interdite acceptée")):
        with open(fich, encoding="utf-8") as h:
            for l in csv.DictReader(h, delimiter=";"):
                # un cas = 1 défaut ; « acceptee » ou « non respecte » = cas en échec (les sous-lignes « fuit »
                # du cas 4 de S1 détaillent un seul cas et ne sont pas recomptées)
                if l["verdict"].strip() in ("acceptee", "non respecte"):
                    ajouter("tests " + nom[:2], nom, GRAVITE_SANS_NIVEAU[nom][0], "api", nom[:2] + l["route"])
    for x in lire(f"{v}/securite/gitleaks-v0.json"):
        ajouter("Gitleaks", "Gitleaks secret en dur", GRAVITE_SANS_NIVEAU["Gitleaks secret en dur"][0],
                "api:" + x["File"].split("api/", 1)[-1], x["Fingerprint"].rsplit(":", 2)[0] + str(x["StartLine"]))
    for f in lire(f"{v}/web/eslint-v0.json"):
        chemin = "web:src/" + f["filePath"].replace("\\", "/").split("/src/", 1)[-1]
        for m in f["messages"]:
            nom = {"no-console": "ESLint no-console", "@typescript-eslint/no-explicit-any": "ESLint no-explicit-any"}[m["ruleId"]]
            ajouter("ESLint", nom, GRAVITE_SANS_NIVEAU[nom][0], chemin, f"{chemin}:{m['line']}:{m['column']}:{nom}")
    return c


def uniques(c):
    d = {}
    for x in c:
        k = (x["regle"], x["cle"])
        if k not in d or x["gravite"] > d[k]["gravite"]:
            d[k] = x
    return list(d.values())


def svg_pareto(lignes, chemin):
    W, H, g, d, h, b = 980, 470, 70, 60, 40, 100
    lw, lh = W - g - d, H - h - b
    smax = max(l["score"] for l in lignes)
    bw = lw / len(lignes)
    o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" font-family="Arial" font-size="12">',
         f'<rect width="{W}" height="{H}" fill="white"/>',
         f'<text x="{W/2}" y="22" text-anchor="middle" font-size="15" font-weight="bold" fill="#16213E">'
         'Pareto des défauts uniques v0 : score pondéré par la gravité (pas le nombre de défauts)</text>']
    y80 = h + lh * (1 - 0.8)
    o.append(f'<line x1="{g}" y1="{y80:.1f}" x2="{W-d}" y2="{y80:.1f}" stroke="#D98E04" stroke-dasharray="6,4"/>')
    o.append(f'<text x="{W-d+4}" y="{y80+4:.1f}" fill="#D98E04">80 %</text>')
    pts = []
    for k, l in enumerate(lignes):
        x = g + k * bw
        hh = lh * l["score"] / smax
        coul = "#0E7C7B" if l["cumul"] - l["part"] < 79.95 else "#9AA5B1"   # motifs avant 80 %
        o.append(f'<rect x="{x+6:.1f}" y="{h+lh-hh:.1f}" width="{bw-12:.1f}" height="{hh:.1f}" fill="{coul}"/>')
        o.append(f'<text x="{x+bw/2:.1f}" y="{h+lh-hh-5:.1f}" text-anchor="middle" fill="#1B1B1B">{l["score"]}</text>')
        rangs, t = [], ""
        for m in l["motif"].split():
            if len(t) + len(m) > 16:
                rangs.append(t.strip()); t = ""
            t += m + " "
        rangs.append(t.strip())
        for r, txt in enumerate(rangs):
            o.append(f'<text x="{x+bw/2:.1f}" y="{h+lh+16+14*r}" text-anchor="middle" fill="#5B6573">{txt}</text>')
        pts.append((x + bw / 2, h + lh * (1 - l["cumul"] / 100)))
    o.append('<polyline fill="none" stroke="#C0392B" stroke-width="2" points="'
             + " ".join(f"{a:.1f},{c:.1f}" for a, c in pts) + '"/>')
    for (a, c), l in zip(pts, lignes):
        o.append(f'<circle cx="{a:.1f}" cy="{c:.1f}" r="3.5" fill="#C0392B"/>')
        o.append(f'<text x="{a+6:.1f}" y="{c-6:.1f}" fill="#C0392B" font-size="11" font-weight="bold" '
                 f'stroke="white" stroke-width="3" paint-order="stroke">{l["cumul"]:.0f} %</text>')
    o.append(f'<line x1="{g}" y1="{h+lh}" x2="{W-d}" y2="{h+lh}" stroke="#5B6573"/>')
    o.append("</svg>")
    with open(chemin, "w", encoding="utf-8") as f:
        f.write("\n".join(o))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--v", default="docs/mesures/v0")
    ap.add_argument("--sortie", default="docs/analyze")
    a = ap.parse_args()
    os.makedirs(a.sortie, exist_ok=True)
    agr = constats(a.v)
    uni = uniques(agr)
    motif = lambda x: REGLE_VERS_MOTIF.get(x["regle"], AUTRE)

    # Détail par règle
    det = collections.defaultdict(lambda: [0, 0, 0])
    for x in agr:
        det[(motif(x), x["source"], x["regle"])][0] += 1
    for x in uni:
        det[(motif(x), x["source"], x["regle"])][1] += 1
        det[(motif(x), x["source"], x["regle"])][2] += x["gravite"]
    with open(f"{a.sortie}/pareto-v0-regles.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["motif", "source", "regle", "constats_agreges", "defauts_uniques", "score_pondere"])
        for (m, src, r), (na, nu, s) in sorted(det.items(), key=lambda x: (x[0][0], -x[1][2])):
            w.writerow([m, src, r, na, nu, s])

    # Pareto par motif (défauts uniques)
    par = collections.defaultdict(lambda: [0, 0, 0])
    for x in agr:
        par[motif(x)][0] += 1
    for x in uni:
        par[motif(x)][1] += 1
        par[motif(x)][2] += x["gravite"]
    total = sum(s for _, _, s in par.values())
    lignes, cum = [], 0.0
    for m, (na, nu, s) in sorted(par.items(), key=lambda x: -x[1][2]):
        cum += 100 * s / total
        lignes.append({"motif": m, "agreges": na, "uniques": nu, "score": s, "part": 100 * s / total, "cumul": cum})
    with open(f"{a.sortie}/pareto-v0.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["rang", "motif", "constats_agreges", "defauts_uniques", "score_pondere", "part_du_score_pct",
                    "cumul_du_score_pct", "part_des_defauts_pct"])
        for k, l in enumerate(lignes, 1):
            w.writerow([k, l["motif"], l["agreges"], l["uniques"], l["score"], f"{l['part']:.1f}",
                        f"{l['cumul']:.1f}", f"{100 * l['uniques'] / len(uni):.1f}"])
    svg_pareto(lignes, f"{a.sortie}/pareto-v0.svg")

    # Points chauds : constats SonarQube et ESLint par fichier (blocs dupliqués comptés dans leur fichier) ; CK
    fich = collections.defaultdict(lambda: [0, 0])
    for x in agr:
        if x["source"] in ("SonarQube", "ESLint") and ":" in x["fichier"]:
            fich[x["fichier"]][0] += 1
            fich[x["fichier"]][1] += x["gravite"]
    ck = {}
    with open(f"{a.v}/oo/class.csv", encoding="utf-8") as h:
        for l in csv.DictReader(h):
            p = l["file"].replace("\\", "/")
            if "/src/main/java/" in p:
                ck["api:src/main/java/" + p.split("/src/main/java/", 1)[1]] = l
    with open(f"{a.sortie}/points-chauds-v0.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["rang", "fichier", "constats", "score_pondere", "cbo", "wmc", "loc"])
        for k, (p, (n, s)) in enumerate(sorted(fich.items(), key=lambda x: -x[1][1])[:15], 1):
            c = ck.get(p, {})
            w.writerow([k, p, n, s, c.get("cbo", ""), c.get("wmc", ""), c.get("loc", "")])

    print(f"{len(agr)} constats agrégés, {len(uni)} défauts uniques, score pondéré total {total}")
    for k, l in enumerate(lignes, 1):
        print(f"  {k:2}. {l['motif']:42} agrégés {l['agreges']:4}  uniques {l['uniques']:4}  "
              f"score {l['score']:5}  part {l['part']:4.1f} %  cumul {l['cumul']:5.1f} %")
    freq = [m for m, _ in sorted(par.items(), key=lambda x: -x[1][1])]
    print("  Classement par nombre de défauts uniques (sans gravité) :", " > ".join(freq[:5]))


if __name__ == "__main__":
    main()
