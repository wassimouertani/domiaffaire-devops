// Observe une page de v0 apres connexion : capture apres 20 s, appels API, requetes en attente, erreurs console.
// Sert a reproduire le defaut du blog (8.7). Usage : MSYS_NO_PATHCONV=1 node observe-page.mjs /chemin capture.png
import puppeteer from 'puppeteer-core';
import { BASE, seConnecter } from './connexion.mjs';
const [chemin, png] = process.argv.slice(2);
const b = await puppeteer.launch({ executablePath: process.env.CHROME_PATH, headless: true, defaultViewport: { width: 1366, height: 768 } });
const p = await b.newPage();
const erreurs = [], enCours = new Map(), api = [];
p.on('console', m => { if (m.type() === 'error') erreurs.push(m.text().split('\n')[0].slice(0, 160)); });
p.on('pageerror', e => erreurs.push('pageerror: ' + e.message.slice(0, 160)));
p.on('request', r => enCours.set(r, r.url()));
p.on('requestfinished', r => { enCours.delete(r); if (r.url().includes(':8080')) api.push(`${r.response()?.status()} ${r.method()} ${r.url().replace('http://localhost:8080', '')}`); });
p.on('requestfailed', r => { enCours.delete(r); api.push(`ECHEC ${r.url()} ${r.failure()?.errorText}`); });
await seConnecter(p);
const t0 = Date.now();
await p.goto(BASE + chemin, { waitUntil: 'domcontentloaded' });
await new Promise(r => setTimeout(r, 20000));
await p.screenshot({ path: png });
const etat = await p.evaluate(() => ({ url: location.href, texte: document.body.innerText.trim().length, cartes: document.querySelectorAll('app-root *').length, spinner: !!document.querySelector('.spinner, .loader, .loading, mat-spinner, [class*=spinner], [class*=loader]') }));
console.log(JSON.stringify(etat));
console.log('API :', api.join(' | '));
console.log('Requetes encore en attente apres 20 s :', [...enCours.values()].join(', ') || 'aucune');
console.log('Erreurs console (' + erreurs.length + ') :'); [...new Set(erreurs)].forEach(e => console.log('  ' + e));
await b.close();
