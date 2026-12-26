// Conversion d'une date reçue de l'API (action 5). L'API écrit un LocalDateTime en tableau
// [année, mois, jour, heure, minute, seconde, nanosecondes] (WRITE_DATES_AS_TIMESTAMPS et réglages de Jackson 2 :
// api/src/main/java/com/domiaffaire/api/config/WebMvcConfig.java). Jackson n'écrit la seconde que si la seconde ou
// les nanosecondes ne valent pas 0, et les nanosecondes que si elles ne valent pas 0 : 0 par défaut. Le mois de
// l'API va de 1 à 12, celui de Date de 0 à 11.
// Source : https://github.com/FasterXML/jackson-databind/blob/3.0/src/main/java/tools/jackson/databind/ext/javatime/ser/LocalDateTimeSerializer.java
// (méthode _serializeAsArrayContents)

export type DateApi = readonly number[];

export function dateDeLApi(date: DateApi): Date {
  const [annee, mois, jour, heure = 0, minute = 0, seconde = 0, nanosecondes = 0] = date;
  return new Date(annee, mois - 1, jour, heure, minute, seconde, Math.floor(nanosecondes / 1_000_000));
}
