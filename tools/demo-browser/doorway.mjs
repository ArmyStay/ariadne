// The README URL, not a test-only ?page=home route, in a fresh private context.
import { chromium } from 'playwright';
import fs from 'node:fs/promises';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

export async function checkDoorways(browser, {base, output, requireTripEvidence = false} = {}) {
  const readme = await fs.readFile('README.md', 'utf8');
  const match = readme.match(/\[\*\*Open the app in your browser\*\*\]\((https:\/\/[^)]+)\)/)
    ?? readme.match(/<a href="(https:\/\/[^"]+)"\s*><strong>Try the browser demo<\/strong><\/a>/);
  if (!match) throw Error('README headline URL is missing');
  const headline = new URL(match[1]);
  if (headline.searchParams.get('seed') !== 'demo' || headline.searchParams.has('page'))
    throw Error('README must open the sample without a test-only page override');
  const root = new URL(headline); root.search = '';
  const cases = [['readme-headline', headline, 'home'], ['unseeded-first-use', root, 'onboarding']];
  const results = [];
  await fs.mkdir(output, {recursive:true});
  for (const [name, publicURL, expected] of cases) {
    const url = base ? new URL(publicURL.search, base).href : publicURL.href;
    const context = await browser.newContext({viewport:{width:393,height:852}, locale:'en-IN'});
    const page = await context.newPage();
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    const result = {name, url, expected, freshContext:true};
    try {
      const initial = await context.storageState();
      if (initial.cookies.length || initial.origins.length) throw Error('Context was not empty');
      const response = await page.goto(url, {waitUntil:'domcontentloaded', timeout:60000});
      result.http = response?.status();
      if (!response?.ok()) throw Error(`HTTP ${result.http}`);
      await page.waitForFunction(expected => document.documentElement.dataset.ariadneReady === 'true' &&
        document.documentElement.dataset.ariadneRoute === expected, expected, {timeout:90000});
      await page.locator('canvas').first().waitFor({state:'visible'});
      await page.waitForTimeout(1000);
      const data = await page.evaluate(() => ({...document.documentElement.dataset}));
      if (requireTripEvidence && expected === 'home' &&
          (data.ariadneTripPresent !== 'true' || Number(data.ariadneSampleCount) < 1 || data.ariadneReminderOpen !== 'false'))
        throw Error(`Sample was empty or covered: ${JSON.stringify(data)}`);
      if (errors.length) throw Error(errors.join('; '));
      result.status = 'passed';
    } catch (error) {
      result.status = 'failed'; result.error = error.message;
    } finally {
      result.dataset = await page.evaluate(() => ({...document.documentElement.dataset})).catch(() => ({}));
      result.pageErrors = errors;
      await page.screenshot({path:path.join(output, `${name}.png`)}).catch(() => {});
      results.push(result);
      console.log(JSON.stringify(result));
      await context.close();
    }
  }
  await fs.writeFile(path.join(output,'doorway-results.json'), JSON.stringify(results,null,2));
  if (results.some(r => r.status !== 'passed')) throw Error('Fresh-context doorway check failed; see doorway-results.json');
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const browser = await chromium.launch({headless:true, args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    await checkDoorways(browser, {base:process.env.DEMO_URL, output:process.env.DEMO_SHOTS || 'build/doorway',
      requireTripEvidence:!!process.env.DEMO_URL});
  } finally { await browser.close(); }
}
