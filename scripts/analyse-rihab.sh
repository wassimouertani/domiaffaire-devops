#!/usr/bin/env bash
# =============================================================================
# Mesures de Rihab : M1 Modularité (S1200, S104, DIT), M2 Réutilisabilité
# (duplications) et famille orientée objet (CK).
# Rapports et valeurs officielles : docs/mesures/v0/{sonarqube,oo}/.
# À la fin, le script compare chaque résultat avec ces fichiers et écrit
# « identique » ou « DIFFÉRENT » ; il sort en erreur s'il y a une différence.
# Il ne modifie jamais le code mesuré et n'écrit rien dans docs/.
#
# À lancer depuis la racine du dépôt (Linux, Git Bash, ou le service `analyse`) :
#   export SONAR_TOKEN=...            # jeton SonarQube (jamais dans un fichier du dépôt)
#   bash scripts/analyse-rihab.sh
#   docker compose run --rm analyse scripts/analyse-rihab.sh
#
# Il faut : git, Java 17 ou plus, curl, awk, et un SonarQube 26.10.0.133078 où les
# projets domiaffaire-api-v0 et domiaffaire-web-v0 ont déjà été analysés avec le
# profil DomiAffaire (fichier d'équipe, étape 5.5).
#
# Variables (toutes facultatives sauf SONAR_TOKEN) :
#   SONAR_HOST_URL    défaut http://localhost:9000
#   SONAR_READ_TOKEN  jeton utilisateur pour lire les mesures (défaut : SONAR_TOKEN)
#   MESURE_VERSION    v0 (défaut) ou v1 : suffixe des projets SonarQube
#   REF               tag mesuré (défaut v0-baseline ; v1-final pour v1)
#   SORTIE            défaut ./analyse-sortie/rihab (hors docs/, à ne pas commiter)
#   ANALYSER          1 = relancer aussi les deux analyses SonarQube (défaut 0 : lire
#                     les analyses déjà faites, comme les autres scripts de l'équipe)
#   CK_JAR            jar de CK déjà construit (sinon il est construit, commit fixé)
# =============================================================================
set -euo pipefail

# --- Versions fixées (celles des mesures v0) ---------------------------------
SONAR_VERSION=26.10.0.133078
SONAR_MAVEN_PLUGIN="org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382"
SCANNER_IMAGE="sonarsource/sonar-scanner-cli@sha256:8bb84373f00346f9a579adb7ccb2999f8cd050ab7167fa9ae08a16069de03c84"
CK_REPO=https://github.com/mauricioaniche/ck.git
CK_COMMIT=8a1ef91
MAVEN_VERSION=3.9.9
MAVEN_URL="https://archive.apache.org/dist/maven/maven-3/$MAVEN_VERSION/binaries/apache-maven-$MAVEN_VERSION-bin.tar.gz"

# --- Paramètres --------------------------------------------------------------
: "${SONAR_TOKEN:?Définir SONAR_TOKEN (jeton SonarQube) avant de lancer le script}"
SONAR_READ_TOKEN="${SONAR_READ_TOKEN:-$SONAR_TOKEN}"
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
MESURE_VERSION="${MESURE_VERSION:-v0}"
if [ "$MESURE_VERSION" = "v0" ]; then REF="${REF:-v0-baseline}"; else REF="${REF:-v1-final}"; fi
ANALYSER="${ANALYSER:-0}"
DOCS="$PWD/docs/mesures/$MESURE_VERSION"
SORTIE="${SORTIE:-$PWD/analyse-sortie/rihab}"
API_KEY="domiaffaire-api-$MESURE_VERSION"
WEB_KEY="domiaffaire-web-$MESURE_VERSION"
SQ="$SORTIE/sonarqube"; OO="$SORTIE/oo"
mkdir -p "$SQ" "$OO"
TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL"' EXIT

# Chemin utilisable par Java/Docker sous Windows (Git Bash), inchangé ailleurs
dpath() { if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else echo "$1"; fi; }
# Lecture de l'API Web ; 5 essais, car SonarQube peut répondre 500/503 pendant qu'il indexe (juste après un démarrage)
api() {
  local i
  for i in 1 2 3 4 5; do
    if curl -fsS -m 60 -u "$SONAR_READ_TOKEN:" "$SONAR_HOST_URL/api/$1"; then return 0; fi
    echo "  (SonarQube n'a pas répondu à api/${1%%\?*}, nouvel essai dans 15 s)" >&2; sleep 15
  done
  echo "ERREUR : api/${1%%\?*} ne répond pas" >&2; return 1
}

# --- 0. Vérifications --------------------------------------------------------
echo "== Vérifications"
java -version 2>&1 | head -1 | tee "$SORTIE/versions.txt"
v="$(curl -fsS "$SONAR_HOST_URL/api/server/version")" || { echo "SonarQube injoignable sur $SONAR_HOST_URL"; exit 1; }
echo "SonarQube $v" | tee -a "$SORTIE/versions.txt"
[ "$v" = "$SONAR_VERSION" ] || { echo "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }
for lang in java ts; do
  p="$(api "qualityprofiles/search?language=$lang&defaults=true" | grep -o '"name":"[^"]*"' | head -1 | cut -d'"' -f4)"
  echo "Profil par défaut $lang : $p" | tee -a "$SORTIE/versions.txt"
  [ "$p" = "DomiAffaire" ] || { echo "Le profil $lang par défaut doit être DomiAffaire"; exit 1; }
done
api "qualityprofiles/backup?language=java&qualityProfile=DomiAffaire" > "$SQ/profil-java-DomiAffaire.xml"
api "qualityprofiles/backup?language=ts&qualityProfile=DomiAffaire"   > "$SQ/profil-ts-DomiAffaire.xml"
for p in "$API_KEY" "$WEB_KEY"; do
  n="$(api "project_analyses/search?project=$p&ps=1" | grep -c '"date"' || true)"
  [ "$n" -ge 1 ] || [ "$ANALYSER" = "1" ] || { echo "Projet $p sans analyse : faire l'étape 5.5 ou lancer avec ANALYSER=1"; exit 1; }
done

# --- 1. Code mesuré, pris au tag sans toucher au dépôt ----------------------
echo "== Code de $REF (git archive)"
mkdir -p "$TRAVAIL/code"
git archive "$REF" | tar -x -C "$TRAVAIL/code"
CODE="$TRAVAIL/code"

# --- 2. (facultatif) Relancer les analyses SonarQube -------------------------
attendre_analyse() {
  local f="$1" id st
  [ -f "$f" ] || { echo "Fichier $f absent : analyse non envoyée"; exit 1; }
  id="$(grep '^ceTaskId=' "$f" | cut -d= -f2)"
  for _ in $(seq 1 60); do
    st="$(api "ce/task?id=$id" | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)"
    case "$st" in SUCCESS) echo "  analyse $id traitée"; return 0 ;; FAILED|CANCELED) echo "Analyse $id : $st"; exit 1 ;; esac
    sleep 5
  done
  echo "Analyse $id non traitée après 5 minutes"; exit 1
}
if [ "$ANALYSER" = "1" ]; then
  echo "== Analyse de l'API ($API_KEY), $SONAR_MAVEN_PLUGIN"
  ( cd "$CODE/api" && bash ./mvnw -B -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
      -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" -Dsonar.projectKey="$API_KEY" \
      -Dsonar.scanner.metadataFilePath="$(dpath "$SQ/report-task-api.txt")" ) > "$SQ/analyse-api.log" 2>&1
  grep -E "Quality profile for java|ANALYSIS SUCCESSFUL" "$SQ/analyse-api.log" || true
  attendre_analyse "$SQ/report-task-api.txt"

  echo "== Analyse du client ($WEB_KEY)"
  if command -v sonar-scanner >/dev/null 2>&1; then
    ( cd "$CODE/web-client-07-06-2024" && sonar-scanner -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" \
        -Dsonar.projectKey="$WEB_KEY" -Dsonar.sources=src -Dsonar.scanner.metadataFilePath="$SQ/report-task-web.txt" ) \
      > "$SQ/analyse-web.log" 2>&1
  elif command -v docker >/dev/null 2>&1 && [ ! -f /.dockerenv ]; then
    MSYS_NO_PATHCONV=1 docker run --rm -v "$(dpath "$CODE/web-client-07-06-2024"):/usr/src" -v "$(dpath "$SQ"):/sortie" \
      "$SCANNER_IMAGE" -Dsonar.host.url="${SONAR_HOST_URL/localhost/host.docker.internal}" -Dsonar.token="$SONAR_TOKEN" \
      -Dsonar.projectKey="$WEB_KEY" -Dsonar.sources=src -Dsonar.scanner.metadataFilePath=/sortie/report-task-web.txt \
      > "$SQ/analyse-web.log" 2>&1
  else
    echo "Pas de sonar-scanner ni de Docker utilisable ici : relancer l'analyse du client sur le poste (ANALYSER=1)"; exit 1
  fi
  grep -E "SonarScanner CLI|Quality profile for ts|ANALYSIS SUCCESSFUL" "$SQ/analyse-web.log" || true
  attendre_analyse "$SQ/report-task-web.txt"
fi

# --- 3. M1 et M2 : exports SonarQube -----------------------------------------
echo "== M1 : S1200, S104"
api "issues/search?componentKeys=$API_KEY&rules=java:S1200&resolved=false&ps=500"       > "$SQ/m1-S1200-api-$MESURE_VERSION.json"
api "issues/search?componentKeys=$API_KEY&rules=java:S104&resolved=false&ps=500"        > "$SQ/m1-S104-api-$MESURE_VERSION.json"
api "issues/search?componentKeys=$WEB_KEY&rules=typescript:S104&resolved=false&ps=500"  > "$SQ/m1-S104-web-$MESURE_VERSION.json"
api "measures/component_tree?component=$API_KEY&qualifiers=FIL&q=DomiAffaireServiceImpl&metricKeys=lines,ncloc,complexity" \
  > "$SQ/m1-DomiAffaireServiceImpl-api-$MESURE_VERSION.json"

echo "== M2 : duplications"
for p in api web; do
  k="domiaffaire-$p-$MESURE_VERSION"
  api "measures/component?component=$k&metricKeys=duplicated_lines_density,duplicated_lines,duplicated_blocks,duplicated_files,lines" \
    > "$SQ/m2-duplications-$p-$MESURE_VERSION.json"
  api "measures/component_tree?component=$k&qualifiers=FIL&metricKeys=duplicated_lines,duplicated_lines_density,duplicated_blocks&s=metric&metricSort=duplicated_lines&asc=false&metricSortFilter=withMeasuresOnly&ps=500" \
    > "$SQ/m2-duplications-fichiers-$p-$MESURE_VERSION.json"
done
for c in AccountantController ClientController AdminController UserController; do
  api "duplications/show?key=$API_KEY:src/main/java/com/domiaffaire/api/controllers/$c.java" \
    > "$SQ/m2-blocs-$c-api-$MESURE_VERSION.json" 2>/dev/null || rm -f "$SQ/m2-blocs-$c-api-$MESURE_VERSION.json"
done

# --- 4. CK -------------------------------------------------------------------
echo "== CK (commit $CK_COMMIT)"
if [ -z "${CK_JAR:-}" ]; then
  for j in "$HOME"/outils/ck/target/ck-*-jar-with-dependencies.jar "$HOME"/.m2/ck-$CK_COMMIT/ck-*-jar-with-dependencies.jar; do
    if [ -f "$j" ]; then CK_JAR="$j"; break; fi
  done
fi
if [ -z "${CK_JAR:-}" ]; then
  echo "  construction de CK (une seule fois, gardé dans ~/.m2/ck-$CK_COMMIT)"
  git clone -q "$CK_REPO" "$TRAVAIL/ck" && git -C "$TRAVAIL/ck" checkout -q "$CK_COMMIT"
  if command -v mvn >/dev/null 2>&1; then MVN=mvn; else
    curl -fsSL "$MAVEN_URL" | tar -xz -C "$TRAVAIL"; MVN="$TRAVAIL/apache-maven-$MAVEN_VERSION/bin/mvn"; fi
  ( cd "$TRAVAIL/ck" && "$MVN" -B -q -DskipTests clean package ) > "$SORTIE/ck-build.log" 2>&1
  mkdir -p "$HOME/.m2/ck-$CK_COMMIT"
  cp "$TRAVAIL"/ck/target/ck-*-jar-with-dependencies.jar "$HOME/.m2/ck-$CK_COMMIT/"
  CK_JAR="$(ls "$HOME"/.m2/ck-$CK_COMMIT/ck-*-jar-with-dependencies.jar | head -1)"
fi
echo "  $CK_JAR" | tee -a "$SORTIE/versions.txt"
# 5000 fichiers par lot (et non 0 = « selon la mémoire ») : tout le code est lu en une fois, comme lors de la mesure
# de docs/mesures/v0/oo. Avec 0, une machine qui a moins de mémoire découpe en lots et CK résout moins de types
# (cboModified, fanin, rfc, signatures de méthodes changent ; CBO, WMC, DIT, LOC ne changent pas).
java -jar "$(dpath "$CK_JAR")" "$(dpath "$CODE/api/src/main/java")" false 5000 false "$(dpath "$OO")/" > "$SORTIE/ck.log" 2>&1

# Statistiques de class.csv (moyenne, max, classe du max ; DIT > 7)
awk -F',' '
  NR==1 { for (i=1;i<=NF;i++) col[$i]=i; next }
  {
    n++; split($2, parts, "."); name=parts[length(parts)]
    split("cbo lcom dit noc wmc rfc loc", m, " ")
    for (k in m) { v=$(col[m[k]])+0; sum[m[k]]+=v; if (v>max[m[k]] || n==1) { max[m[k]]=v; who[m[k]]=name } }
    if ($(col["dit"])+0 > 7) dit7++
  }
  END {
    printf "Classes (class.csv) : %d\n", n
    split("cbo lcom dit noc wmc rfc loc", m, " ")
    for (k=1;k<=7;k++) printf "%-5s moyenne %.2f  max %d (%s)\n", toupper(m[k]), sum[m[k]]/n, max[m[k]], who[m[k]]
    printf "Classes avec DIT > 7 (M1) : %d\n", dit7+0
  }' "$OO/class.csv" | tee "$OO/ck-stats-$MESURE_VERSION.txt"

# --- 5. Résumé ---------------------------------------------------------------
total()  { grep -o '"total":[0-9]*' "$1" | head -1 | cut -d: -f2; }
valeur() { grep -o "\"metric\":\"$2\",\"value\":\"[^\"]*\"" "$1" | cut -d'"' -f8; }
{
  echo "=== Résumé $MESURE_VERSION (SonarQube $v) ==="
  echo "M1 S1200 (classes > 20 dépendances, API) : $(total "$SQ/m1-S1200-api-$MESURE_VERSION.json")"
  echo "M1 S104 (fichiers Java > 750 lignes)     : $(total "$SQ/m1-S104-api-$MESURE_VERSION.json")"
  echo "M1 S104 (fichiers TS > 1000 lignes)      : $(total "$SQ/m1-S104-web-$MESURE_VERSION.json")"
  echo "M1 DIT > 7 (CK)                          : $(grep -o 'DIT > 7 (M1) : [0-9]*' "$OO/ck-stats-$MESURE_VERSION.txt" | grep -o '[0-9]*$')"
  echo "M2 duplications API (%)                  : $(valeur "$SQ/m2-duplications-api-$MESURE_VERSION.json" duplicated_lines_density)"
  echo "M2 duplications client (%)               : $(valeur "$SQ/m2-duplications-web-$MESURE_VERSION.json" duplicated_lines_density)"
} | tee "$SQ/resume-rihab-$MESURE_VERSION.txt"

# --- 6. Comparaison avec les valeurs officielles -----------------------------
if [ ! -d "$DOCS/sonarqube" ]; then
  echo "== Pas de valeurs officielles dans $DOCS : pas de comparaison. Sorties dans $SORTIE"; exit 0
fi
echo "== Comparaison avec docs/mesures/$MESURE_VERSION/"
ECARTS=0
verifier() {
  local nom="$1"; shift
  if "$@" >/dev/null 2>&1; then echo "  identique  $nom"; else echo "  DIFFÉRENT  $nom"; ECARTS=$((ECARTS + 1)); fi
}
# Contenu stable d'un export : on garde les champs qui portent la mesure (pas les dates ni les identifiants)
# Séparateur des milliers retiré des messages : il dépend de la langue du serveur (« 1.396 », « 1 396 »).
issues()     { tr -d '\r' < "$1" | grep -o '"component":"[^"]*"\|"message":"[^"]*"\|"total":[0-9]*' \
               | sed -E 's/([0-9])(\.|,| |\xc2\xa0|\xe2\x80\xaf)([0-9]{3})/\1\3/g' | sort; }
mesures()    { tr -d '\r' < "$1" | grep -o '"path":"[^"]*"\|"metric":"[^"]*","value":"[^"]*"' | sort; }
blocs()      { tr -d '\r' < "$1" | grep -o '"from":[0-9]*,"size":[0-9]*\|"name":"[^"]*"' | sort; }
regles()     { tr -d '\r' < "$1" | grep -o '<repositoryKey>[^<]*</repositoryKey><key>[^<]*</key>\|<key>[^<]*</key><value>[^<]*</value>' | sort; }
sanschemin() { tr -d '\r' < "$1" | cut -d, -f2- | sort; }
V="$MESURE_VERSION"
verifier "Profil Java DomiAffaire (règles et seuils)" diff -q <(regles "$SQ/profil-java-DomiAffaire.xml") <(regles "$DOCS/sonarqube/profil-java-DomiAffaire.xml")
verifier "Profil TS DomiAffaire (règles et seuils)"   diff -q <(regles "$SQ/profil-ts-DomiAffaire.xml")   <(regles "$DOCS/sonarqube/profil-ts-DomiAffaire.xml")
verifier "M1 S1200 (m1-S1200-api-$V.json)"            diff -q <(issues "$SQ/m1-S1200-api-$V.json") <(issues "$DOCS/sonarqube/m1-S1200-api-$V.json")
verifier "M1 S104 Java (m1-S104-api-$V.json)"         diff -q <(issues "$SQ/m1-S104-api-$V.json")  <(issues "$DOCS/sonarqube/m1-S104-api-$V.json")
verifier "M1 S104 TS (m1-S104-web-$V.json)"           diff -q <(issues "$SQ/m1-S104-web-$V.json")  <(issues "$DOCS/sonarqube/m1-S104-web-$V.json")
verifier "M1 DomiAffaireServiceImpl (lines, ncloc, complexity)" \
  diff -q <(mesures "$SQ/m1-DomiAffaireServiceImpl-api-$V.json") <(mesures "$DOCS/sonarqube/m1-DomiAffaireServiceImpl-api-$V.json")
for p in api web; do
  verifier "M2 duplications $p (global)"      diff -q <(mesures "$SQ/m2-duplications-$p-$V.json")          <(mesures "$DOCS/sonarqube/m2-duplications-$p-$V.json")
  verifier "M2 duplications $p (par fichier)" diff -q <(mesures "$SQ/m2-duplications-fichiers-$p-$V.json") <(mesures "$DOCS/sonarqube/m2-duplications-fichiers-$p-$V.json")
done
for c in AccountantController ClientController AdminController UserController; do
  [ -f "$DOCS/sonarqube/m2-blocs-$c-api-$V.json" ] || continue
  verifier "M2 blocs copiés $c" diff -q <(blocs "$SQ/m2-blocs-$c-api-$V.json") <(blocs "$DOCS/sonarqube/m2-blocs-$c-api-$V.json")
done
verifier "CK class.csv (hors colonne du chemin local)"  diff -q <(sanschemin "$OO/class.csv")  <(sanschemin "$DOCS/oo/class.csv")
verifier "CK method.csv (hors colonne du chemin local)" diff -q <(sanschemin "$OO/method.csv") <(sanschemin "$DOCS/oo/method.csv")

if [ "$ECARTS" -eq 0 ]; then
  echo "== Terminé : tout est identique. Sorties dans $SORTIE"
else
  echo "== Terminé avec $ECARTS différence(s). Sorties dans $SORTIE"; exit 1
fi
