"""Qualité en usage (contrat qualité §5, action 25) : U1, U2 et U3 à partir des résultats des sessions v0 et v1.

  python scripts/qualite_usage.py docs/improve/qualite-usage/resultats-v0.csv docs/improve/qualite-usage/resultats-v1.csv

Fichier CSV (un par version, une ligne par participant, modèle : docs/improve/qualite-usage/resultats-modele.csv) :
  participant ; C1, C2, C3 = résultat de chaque tâche : seul | difficulte | aide | echec | non_essayee ;
  temps_C2_s = temps de la tâche C2 en secondes (chronomètre) ; sus1 … sus10 = réponses SUS de 1 à 5.

  U1 = tâches réussies sans aide (seul + difficulte) / tâches essayées, cible >= 78 % [SAURO-T] ;
  U2 = temps de C2 : test t de Welch unilatéral sur le logarithme des temps, H1 : v1 plus lent, alpha = 0,05 ;
  U3 = score SUS de Brooke (impairs : réponse - 1, pairs : 5 - réponse, somme x 2,5) : moyenne v1 >= 68 et
       test t de Welch unilatéral, H1 : v1 plus bas, alpha = 0,05.
Bibliothèque standard Python seulement.
"""
import csv, math, statistics, sys

ALPHA = 0.05
TACHES = ["C1", "C2", "C3"]


def lire(fichier):
    with open(fichier, encoding="utf-8-sig", newline="") as f:
        return [r for r in csv.DictReader(f, delimiter=";") if r.get("participant")]


def u1(lignes):
    essayees = [r[t] for r in lignes for t in TACHES if r[t] != "non_essayee"]
    reussies = [x for x in essayees if x in ("seul", "difficulte")]
    return 100 * len(reussies) / len(essayees), len(reussies), len(essayees)


def sus(r):
    rep = [int(r[f"sus{i}"]) for i in range(1, 11)]
    return 2.5 * sum((x - 1) if i % 2 == 0 else (5 - x) for i, x in enumerate(rep))


def beta_incomplete(a, b, x):
    """Fonction bêta incomplète régularisée I_x(a, b) (fraction continue de Lentz)."""
    if x <= 0 or x >= 1:
        return 0.0 if x <= 0 else 1.0
    lbeta = math.lgamma(a + b) - math.lgamma(a) - math.lgamma(b) + a * math.log(x) + b * math.log(1 - x)
    if x > (a + 1) / (a + b + 2):
        return 1 - beta_incomplete(b, a, 1 - x)
    c, d = 1.0, 1 - (a + b) * x / (a + 1)
    d = 1 / (d if abs(d) > 1e-300 else 1e-300)
    f = d
    for m in range(1, 300):
        for num in (m * (b - m) * x / ((a + 2 * m - 1) * (a + 2 * m)),
                    -(a + m) * (a + b + m) * x / ((a + 2 * m) * (a + 2 * m + 1))):
            d = 1 + num * d
            d = 1 / (d if abs(d) > 1e-300 else 1e-300)
            c = 1 + num / c
            c = c if abs(c) > 1e-300 else 1e-300
            f *= c * d
        if abs(c * d - 1) < 1e-12:
            break
    return math.exp(lbeta) * f / a


def welch_superieur(v1, v0):
    """Test t de Welch unilatéral, H1 : moyenne(v1) > moyenne(v0). Retourne t, ddl, p."""
    m1, m0 = statistics.mean(v1), statistics.mean(v0)
    s1, s0 = statistics.variance(v1) / len(v1), statistics.variance(v0) / len(v0)
    t = (m1 - m0) / math.sqrt(s1 + s0)
    ddl = (s1 + s0) ** 2 / (s1 ** 2 / (len(v1) - 1) + s0 ** 2 / (len(v0) - 1))
    p_bilateral = beta_incomplete(ddl / 2, 0.5, ddl / (ddl + t * t))
    return t, ddl, (p_bilateral / 2 if t > 0 else 1 - p_bilateral / 2)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    v0, v1 = lire(sys.argv[1]), lire(sys.argv[2])
    print(f"Participants : v0 {len(v0)}, v1 {len(v1)}\n")
    for nom, d in (("v0", v0), ("v1", v1)):
        p, r, e = u1(d)
        print(f"U1 {nom} : {p:.1f} % ({r} / {e} tâches réussies sans aide)" + ("  cible >= 78 % : " + ("atteinte" if p >= 78 else "NON atteinte") if nom == "v1" else ""))
    l0 = [math.log(float(r["temps_C2_s"])) for r in v0 if r["temps_C2_s"]]
    l1 = [math.log(float(r["temps_C2_s"])) for r in v1 if r["temps_C2_s"]]
    t, ddl, p = welch_superieur(l1, l0)
    print(f"\nU2 temps de C2 : moyenne géométrique v0 {math.exp(statistics.mean(l0)):.0f} s, v1 {math.exp(statistics.mean(l1)):.0f} s")
    print(f"   test t de Welch unilatéral (log des temps) : t = {t:.3f}, ddl = {ddl:.1f}, p = {p:.4f}  ->  "
          + ("hausse significative : cible NON atteinte" if p < ALPHA else "pas de hausse significative : cible atteinte"))
    s0, s1 = [sus(r) for r in v0], [sus(r) for r in v1]
    t, ddl, p = welch_superieur(s0, s1)
    m1 = statistics.mean(s1)
    print(f"\nU3 SUS : moyenne v0 {statistics.mean(s0):.1f}, v1 {m1:.1f} (cible >= 68 : {'atteinte' if m1 >= 68 else 'NON atteinte'})")
    print(f"   test t de Welch unilatéral (v1 plus bas que v0) : t = {t:.3f}, ddl = {ddl:.1f}, p = {p:.4f}  ->  "
          + ("baisse significative : cible NON atteinte" if p < ALPHA else "pas de baisse significative"))


if __name__ == "__main__":
    main()
