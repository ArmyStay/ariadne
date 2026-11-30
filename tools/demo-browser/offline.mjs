import fs from 'node:fs/promises';
import path from 'node:path';

// Offline launch + persistent browser state (IndexedDB) smoke gate.
export async function checkOfflineLaunch(browser, base, output) {
  const context = await browser.newContext({viewport:{width:393,height:852}, locale:'en-IN'});
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  const result = {scope:'Cached application launch and IndexedDB trip persistence across offline reload'};
  try {
    await page.goto(base, {waitUntil:'domcontentloaded'});
    await page.waitForFunction(() => document.documentElement.dataset.ariadneReady === 'true', null, {timeout:90000});
    const manifest = await page.evaluate(async () => {
      const link = document.querySelector('link[rel=manifest]');
      if (!link) throw Error('No web manifest');
      return (await fetch(link.href)).json();
    });
    if (manifest.display !== 'standalone' || manifest.start_url !== './' || manifest.scope !== './')
      throw Error('Manifest must be installable under the project subpath');
    for (const size of ['192x192','512x512'])
      if (!manifest.icons.some(icon => icon.sizes === size)) throw Error('Missing install icon ' + size);
    await page.waitForFunction(() => !!navigator.serviceWorker.controller, null, {timeout:180000});
    await context.setOffline(true);
    await page.reload({waitUntil:'domcontentloaded'});
    await page.waitForFunction(() => document.documentElement.dataset.ariadneReady === 'true' &&
      document.documentElement.dataset.ariadneRoute === 'onboarding', null, {timeout:90000});
    await page.locator('canvas').first().waitFor({state:'visible'});
    if (await page.evaluate(() => navigator.onLine)) throw Error('Offline test was not actually offline');
    // Seed the demo trip while offline, then reload without ?seed=demo and verify IndexedDB kept it.
    await page.goto(`${base}?seed=demo`, {waitUntil:'domcontentloaded'});
    await page.waitForFunction(() => document.documentElement.dataset.ariadneReady === 'true' &&
      document.documentElement.dataset.ariadneRoute === 'home' &&
      document.documentElement.dataset.ariadneTripPresent === 'true', null, {timeout:90000});
    await page.goto(base, {waitUntil:'domcontentloaded'});
    await page.waitForFunction(() => document.documentElement.dataset.ariadneReady === 'true' &&
      document.documentElement.dataset.ariadneRoute === 'home' &&
      document.documentElement.dataset.ariadneTripPresent === 'true', null, {timeout:90000});
    if (errors.length) throw Error(errors.join('; '));
    await fs.mkdir(output, {recursive:true});
    await page.screenshot({path:path.join(output,'offline-launch.png')});
    result.status = 'passed';
    console.log('PASS offline second launch and IndexedDB trip persistence');
  } catch (error) {
    result.status = 'failed'; result.error = error.message;
    throw error;
  } finally {
    await fs.mkdir(output, {recursive:true});
    await fs.writeFile(path.join(output,'offline-results.json'), JSON.stringify(result,null,2));
    await context.close();
  }
}
