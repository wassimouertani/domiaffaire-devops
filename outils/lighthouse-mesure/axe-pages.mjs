// axe-core (via @axe-core/puppeteer) sur les pages de v0, dans le même Chrome que Lighthouse.
// axe CLI exige un ChromeDriver de la version exacte de Chrome ; puppeteer n'en a pas besoin.
// Variables : CHROME_PATH ; LH_EMAIL, LH_PASSWORD (pages /client) ; LH_BASE_URL, LH_API_URL (optionnelles).
// Usage : node axe-pages.mjs <dossier-sortie> nom:/chemin [nom:/chemin ...]
import fs from 'node:fs';
import path from 'node:path';
import puppeteer from 'puppeteer-core';
import { AxePuppeteer } from '@axe-core/puppeteer';
import { BASE, seConnecter, lirePages, masquer } from './connexion.mjs';

const [outDir, ...specs] = process.argv.slice(2);
if (!outDir || specs.length === 0 || !process.env.CHROME_PATH) {
  console.error('Usage : CHROME_PATH=... node axe-pages.mjs <dossier-sortie> nom:/chemin ...');
  process.exit(2);
}
const pages = lirePages(specs);

const browser = await puppeteer.launch({
  executablePath: process.env.CHROME_PATH,
  headless: true,
  defaultViewport: { width: 1350, height: 940 },
  args: ['--no-first-run', '--no-default-browser-check', ...(process.env.LH_CHROME_ARGS || '').split(' ').filter(Boolean)],
});
try {
  const page = await browser.newPage();
  fs.mkdirSync(outDir, { recursive: true });
  // Pages publiques d'abord (connecté, /register redirige), puis connexion, puis pages /client.
  let connecte = false;
  for (const { nom, chemin, prive } of [...pages.filter((p) => !p.prive), ...pages.filter((p) => p.prive)]) {
    if (prive && !connecte) {
      await seConnecter(page);
      connecte = true;
    }
    await page.goto(BASE + chemin, { waitUntil: 'networkidle0', timeout: 120000 });
    const res = await new AxePuppeteer(page).analyze();
    fs.writeFileSync(path.join(outDir, `axe-${nom}.json`), masquer(JSON.stringify(res, null, 2)));
    const parImpact = {};
    let noeuds = 0;
    for (const v of res.violations) {
      parImpact[v.impact] = (parImpact[v.impact] || 0) + 1;
      noeuds += v.nodes.length;
    }
    console.log(
      `${nom} : ${page.url()} | axe-core ${res.testEngine.version} | ${res.violations.length} règles violées, ${noeuds} éléments | ${JSON.stringify(parImpact)}`,
    );
  }
} finally {
  await browser.close();
}
