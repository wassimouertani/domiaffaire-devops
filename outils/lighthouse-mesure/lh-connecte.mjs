// Lighthouse (preset desktop, 1 passage) sur les pages de v0.
// Les pages /client/... demandent une session : on se connecte dans l'onglet (connexion.mjs),
// puis Lighthouse mesure dans ce même onglet (disableStorageReset).
// Variables : CHROME_PATH ; LH_EMAIL, LH_PASSWORD (pages /client) ; LH_BASE_URL, LH_API_URL (optionnelles).
// Usage : node lh-connecte.mjs <dossier-sortie> nom:/chemin [nom:/chemin ...]
import fs from 'node:fs';
import path from 'node:path';
import puppeteer from 'puppeteer-core';
import lighthouse from 'lighthouse';
import desktopConfig from 'lighthouse/core/config/desktop-config.js';
import { BASE, seConnecter, lirePages, masquer } from './connexion.mjs';

const [outDir, ...specs] = process.argv.slice(2);
if (!outDir || specs.length === 0 || !process.env.CHROME_PATH) {
  console.error('Usage : CHROME_PATH=... node lh-connecte.mjs <dossier-sortie> nom:/chemin ...');
  process.exit(2);
}
const pages = lirePages(specs);

const browser = await puppeteer.launch({
  executablePath: process.env.CHROME_PATH,
  headless: true,
  defaultViewport: null,
  args: ['--no-first-run', '--no-default-browser-check', ...(process.env.LH_CHROME_ARGS || '').split(' ').filter(Boolean)],
});
try {
  const page = await browser.newPage();
  fs.mkdirSync(outDir, { recursive: true });
  // Même condition pour toutes les pages : bundles déjà en cache (préchauffage sur /login).
  // Pages publiques d'abord (connecté, /register redirige), puis connexion, puis pages /client.
  await page.goto(`${BASE}/login`, { waitUntil: 'networkidle0' });
  let connecte = false;
  for (const { nom, chemin, prive } of [...pages.filter((p) => !p.prive), ...pages.filter((p) => p.prive)]) {
    if (prive && !connecte) {
      await seConnecter(page);
      connecte = true;
    }
    const result = await lighthouse(
      BASE + chemin,
      { output: ['json', 'html'], disableStorageReset: true, logLevel: 'error' },
      desktopConfig,
      page,
    );
    const [json, html] = result.report;
    fs.writeFileSync(path.join(outDir, `lh-${nom}.report.json`), masquer(json));
    fs.writeFileSync(path.join(outDir, `lh-${nom}.report.html`), masquer(html));
    const finale = result.lhr.finalDisplayedUrl;
    console.log(`${nom} : ${result.lhr.requestedUrl} -> ${finale}${finale.includes('/login') && !chemin.includes('/login') ? '  (REDIRIGÉE : mesure invalide)' : ''}`);
  }
} finally {
  await browser.close();
}
