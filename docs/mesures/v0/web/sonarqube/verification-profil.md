# Verification du profil DomiAffaire - SonarQube 26.10.0.133078 - 2026-12-08 14:32 +0100
Commandes : GET /api/qualityprofiles/search, /api/rules/search?activation=true&qprofile=<cle>, /api/rules/show?key=<regle>&actives=true

Profils integres en 26.10 (Java) : Sonar way core (274 regles), Sonar way extended (337), Sonar way comprehensive (618), Sonar agentic AI (464).
Il n'existe plus de profil nomme simplement 'Sonar way'. DomiAffaire (Java) = copie de 'Sonar way comprehensive' (618) + 3 regles = 621.
Choix : 'comprehensive' est le seul profil 26.10 qui contient S106 ET S3776, comme le 'Sonar way' cite par le contrat [SQ-RULES].

| Regle Java | core | extended | comprehensive | DomiAffaire | Parametre DomiAffaire |
|---|---|---|---|---|---|
| S106 System.out/err | non | non | oui | oui | - |
| S1148 printStackTrace | n'existe pas en 26.10 | | | | |
| S4507 (detecte printStackTrace) | non | non | oui | oui | - |
| S1200 couplage | non | non | non | oui | max = 20 |
| S104 fichiers longs | non | non | non | oui | Max = 750 |
| S1541 cyclomatique | non | non | non | oui | Threshold = 20 |
| S3776 cognitive | non | oui | oui | oui | Threshold = 15 |

TypeScript : DomiAffaire = 'Sonar way comprehensive' (439) + 2 = 441 regles, profil par defaut.
| Regle TS | Active | Parametre |
|---|---|---|
| S1541 | oui | Threshold = 20 |
| S104 | oui | maximum = 1000 (valeur par defaut, non modifiee) |
| S3776 | oui | threshold = 15 |
| S1148, S1200 | n'existent pas en TypeScript | |

Ecart au document d'etapes : S1148 n'existe pas dans SonarJava livre avec 26.10 (api/rules/search?rule_key=java:S1148 -> total 0, tous statuts).
printStackTrace est couvert par java:S4507 ('Debugging features should not be enabled in production'), dont la description cite e.printStackTrace() comme Noncompliant.
