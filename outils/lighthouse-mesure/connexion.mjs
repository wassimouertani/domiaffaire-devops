// Connexion du compte client de test dans un onglet, comme le fait le client v0 :
// POST <API>/api/auth/login, puis token et userRole dans sessionStorage (propre à l'onglet).
// Le mot de passe vient de LH_PASSWORD et n'est jamais écrit.
export const BASE = process.env.LH_BASE_URL || 'http://localhost:4200';
export const API = process.env.LH_API_URL || 'http://localhost:8080/';

export async function seConnecter(page) {
  const { LH_EMAIL, LH_PASSWORD } = process.env;
  if (!LH_EMAIL || !LH_PASSWORD) {
    throw new Error('Définir LH_EMAIL et LH_PASSWORD pour les pages de l\'espace client.');
  }
  await page.goto(`${BASE}/login`, { waitUntil: 'networkidle0' });
  const login = await page.evaluate(
    async (api, email, pwd) => {
      const r = await fetch(`${api}api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, pwd }),
      });
      const body = await r.json().catch(() => ({}));
      if (r.ok && body.jwt && body.userRole) {
        sessionStorage.setItem('token', body.jwt);
        sessionStorage.setItem('userRole', body.userRole);
      }
      return { status: r.status, role: body.userRole || null, message: body.message || null };
    },
    API,
    LH_EMAIL,
    LH_PASSWORD,
  );
  console.log(`Connexion : HTTP ${login.status} | rôle : ${login.role}${login.message ? ' | ' + login.message : ''}`);
  if (login.status !== 200 || login.role !== 'CLIENT') {
    throw new Error('Connexion du compte client de test impossible.');
  }
}

// Le client v0 appelle /api/clients/<email> et affiche l'e-mail du compte :
// on le remplace dans les rapports avant de les écrire.
export function masquer(texte) {
  const email = process.env.LH_EMAIL;
  return email ? texte.split(email).join('compte-client-test') : texte;
}

export function lirePages(specs) {
  return specs.map((spec) => {
    const i = spec.indexOf(':');
    const chemin = spec.slice(i + 1);
    return { nom: spec.slice(0, i), chemin, prive: chemin.startsWith('/client') };
  });
}
