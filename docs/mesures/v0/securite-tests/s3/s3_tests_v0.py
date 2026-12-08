"""Tests de mesure S3 (Authenticité) sur l'API v0 lancée en local.

But : CONSTATER le comportement de v0 (accepté / refusé), sans rien corriger.
Prérequis : MongoDB + API v0 lancées (http://localhost:8080), variable d'environnement JWT_SECRET
(la même que celle de l'API). Le secret n'est jamais affiché ni écrit.

Lancement :  python s3_tests_v0.py   (résultats dans resultats-s3-v0.csv, à côté du script)
Bibliothèque standard Python uniquement.
"""
import base64
import csv
import hashlib
import hmac
import json
import os
import secrets
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

BASE = os.environ.get("API_URL", "http://localhost:8080")
ROUTE_PROTEGEE = "/api/users/blogs"  # réservée aux rôles CLIENT et ACCOUNTANT
MDP = "Mesure1234a"                  # respecte la règle de mot de passe de v0
TEL = "21234567"                     # respecte le format de téléphone de v0
PNG_1PX = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=")


def requete(methode, chemin, corps=None, entetes=None):
    req = urllib.request.Request(BASE + chemin, data=corps, method=methode, headers=entetes or {})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def inscription(email, role, code=None):
    donnees = {"email": email, "pwd": MDP, "firstName": "Mesure", "lastName": "V0",
               "phoneNumber": TEL, "role": role}
    if code is not None:
        donnees["code"] = code
    limite = "----mesure" + uuid.uuid4().hex
    corps = b"".join([
        f"--{limite}\r\n".encode(),
        b'Content-Disposition: form-data; name="image"; filename="a.png"\r\nContent-Type: image/png\r\n\r\n',
        PNG_1PX, b"\r\n",
        f"--{limite}\r\n".encode(),
        b'Content-Disposition: form-data; name="signupRequest"\r\nContent-Type: application/json\r\n\r\n',
        json.dumps(donnees).encode(), b"\r\n",
        f"--{limite}--\r\n".encode(),
    ])
    return requete("POST", "/api/auth/signup", corps,
                   {"Content-Type": f"multipart/form-data; boundary={limite}"})


def b64url(octets):
    return base64.urlsafe_b64encode(octets).rstrip(b"=").decode()


def jeton(cle, revendications):
    entete = b64url(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
    charge = b64url(json.dumps(revendications).encode())
    signature = hmac.new(cle, f"{entete}.{charge}".encode(), hashlib.sha256).digest()
    return f"{entete}.{charge}.{b64url(signature)}"


def appel_protege(jwt=None):
    entetes = {"Authorization": f"Bearer {jwt}"} if jwt else {}
    return requete("GET", ROUTE_PROTEGEE, entetes=entetes)[0]


def verdict(statut):
    if 200 <= statut < 300:
        return "ACCEPTÉ"
    if statut >= 500:
        return "refusé (erreur serveur)"
    return "refusé"


def main():
    secret_api = os.environ.get("JWT_SECRET")
    if not secret_api:
        raise SystemExit("JWT_SECRET n'est pas défini : impossible de fabriquer les jetons de test.")
    cle_api = base64.b64decode(secret_api)
    autre_cle = secrets.token_bytes(32)
    suffixe = str(int(time.time()))
    lignes = []

    def noter(cas, attendu_v1, statut, contrat=True):
        lignes.append({"cas": cas, "attendu_v1": attendu_v1, "http": statut, "resultat_v0": verdict(statut),
                       "compte_dans_S3": "oui" if contrat else "non (contrôle)"})

    # --- Inscription comptable ---
    s, _ = inscription(f"compta.faux.{suffixe}@mesure.test", "ACCOUNTANT", "zzzz")
    noter("Inscription comptable, mauvais code", "refusé", s)
    s, _ = inscription(f"compta.sans.{suffixe}@mesure.test", "ACCOUNTANT")
    noter("Inscription comptable, sans code", "refusé", s)
    s, _ = inscription(f"compta.connu.{suffixe}@mesure.test", "ACCOUNTANT", "abcd")
    noter("Inscription comptable avec le code écrit en dur dans le code source", "refusé (code non public)", s, False)

    # --- JWT : un vrai compte client pour avoir un jeton valide ---
    email = f"client.{suffixe}@mesure.test"
    s_ins, _ = inscription(email, "CLIENT")
    s_log, corps = requete("POST", "/api/auth/login", json.dumps({"email": email, "pwd": MDP}).encode(),
                           {"Content-Type": "application/json"})
    if s_log != 200:
        raise SystemExit(f"Connexion impossible (inscription HTTP {s_ins}, connexion HTTP {s_log}) : arrêt.")
    jwt_valide = json.loads(corps)["jwt"]
    maintenant = int(time.time())

    noter("Contrôle : sans jeton", "refusé", appel_protege(), False)
    noter("Contrôle : jeton valide", "accepté", appel_protege(jwt_valide), False)
    noter("Jeton signé avec une autre clé", "refusé",
          appel_protege(jeton(autre_cle, {"sub": email, "iat": maintenant, "exp": maintenant + 3600})))
    noter("Jeton expiré (signé avec la bonne clé)", "refusé",
          appel_protege(jeton(cle_api, {"sub": email, "iat": maintenant - 7200, "exp": maintenant - 3600})))
    noter("Jeton sans exp (signé avec la bonne clé)", "refusé",
          appel_protege(jeton(cle_api, {"sub": email, "iat": maintenant})))

    sortie = Path(__file__).with_name("resultats-s3-v0.csv")
    with sortie.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(lignes[0].keys()))
        w.writeheader()
        w.writerows(lignes)

    for l in lignes:
        print(f"{l['http']:>4}  {l['resultat_v0']:<24} {l['cas']}")
    comptes = [l for l in lignes if l["compte_dans_S3"] == "oui"]
    refus = sum(1 for l in comptes if l["resultat_v0"] != "ACCEPTÉ")
    print(f"\nS3 (cas comptés) : {refus}/{len(comptes)} refusés. Résultats : {sortie}")


if __name__ == "__main__":
    main()
