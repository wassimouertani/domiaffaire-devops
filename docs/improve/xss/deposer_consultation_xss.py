"""Preuve de l'action 10 (S4, CWE-79) : dépose une demande de consultation qui contient du HTML piégé.

Crée un compte client de test, se connecte, puis envoie directement à l'API (sans passer par l'éditeur du client web)
une demande dont le champ « details » contient :
  - du texte mis en forme (gras, italique), qui doit toujours s'afficher ;
  - <img src=x onerror=alert(...)>, qui ne doit JAMAIS s'exécuter.

Ensuite : se connecter au client web avec l'e-mail et le mot de passe affichés, page « Consultations »,
ouvrir les détails de la demande.
  - v0 (bypassSecurityTrustHtml) : une fenêtre d'alerte s'ouvre, le script s'exécute.
  - après l'action 10 : aucune alerte, le texte en gras et en italique reste affiché.

Prérequis : MongoDB + API lancées (http://localhost:8080, ou variable API_URL).
Lancement : python deposer_consultation_xss.py      Bibliothèque standard Python uniquement.
"""
import base64
import json
import os
import urllib.error
import urllib.request
import uuid

BASE = os.environ.get("API_URL", "http://localhost:8080")
MDP = "Mesure1234a!"  # compte de test local : règle de l'API v0 et du formulaire de connexion (symbole)
TEL = "21234567"
PNG_1PX = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=")
DETAILS = ("<p><b>Texte en gras</b> et <i>texte en italique</i> : la mise en forme doit rester.</p>"
           "<img src=x onerror=\"alert('XSS : script execute (CWE-79)')\">")


def requete(methode, chemin, corps=None, entetes=None):
    req = urllib.request.Request(BASE + chemin, data=corps, method=methode, headers=entetes or {})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def inscription(email):
    donnees = {"email": email, "pwd": MDP, "firstName": "Preuve", "lastName": "XSS",
               "phoneNumber": TEL, "role": "CLIENT"}
    limite = "----preuve" + uuid.uuid4().hex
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


def main():
    email = f"xss.{uuid.uuid4().hex[:8]}@preuve.test"
    s_ins, _ = inscription(email)
    s_log, corps = requete("POST", "/api/auth/login", json.dumps({"email": email, "pwd": MDP}).encode(),
                           {"Content-Type": "application/json"})
    if s_log != 200:
        raise SystemExit(f"Connexion impossible (inscription HTTP {s_ins}, connexion HTTP {s_log}).")
    jwt = json.loads(corps)["jwt"]
    demande = {"subject": "Preuve action 10", "details": DETAILS, "budget": 100,
               "draftStatus": "SARL", "proposedDate": "2027-01-15T10:00:00"}
    s_dem, reponse = requete("POST", "/api/clients/consultion-request", json.dumps(demande).encode(),
                             {"Content-Type": "application/json", "Authorization": f"Bearer {jwt}"})
    print(f"Demande de consultation : HTTP {s_dem}")
    if s_dem != 200:
        raise SystemExit(reponse)
    print(f"Se connecter au client web avec : {email} / {MDP}")


if __name__ == "__main__":
    main()
