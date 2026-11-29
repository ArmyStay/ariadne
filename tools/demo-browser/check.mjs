// Real shared-UI smoke/screenshot gate. No HTML recreation of application screens.
import { chromium } from 'playwright';
import fs from 'node:fs/promises';
import path from 'node:path';
const base = process.env.DEMO_URL || 'http://127.0.0.1:8123/ariadne/';
const output = process.env.DEMO_SHOTS || 'build/demo-browser';
await fs.mkdir(output, { recursive: true });
const browser = await chromium.launch({headless: true, args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
const routes = ['onboarding','home','timeline','stats','more','trips','manual','settings','privacy','terms','export','record','search','new-trip','join-trip','capture','trip-card','detail','close-day'];
async function clickOnboardingPrimary(page) {
  await page.waitForFunction(() => !!document.documentElement.dataset.ariadnePrimary);
  const bounds = await page.evaluate(() => JSON.parse(document.documentElement.dataset.ariadnePrimary));
  const viewport = page.viewportSize();
  if (bounds.y < 0 || bounds.y + bounds.height > viewport.height + 1 || bounds.width < 40)
    throw Error(`Primary action clipped: ${JSON.stringify(bounds)}`);
  await page.mouse.click(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
}
const failures = [];
try {
  for (const [label,width,height] of [['small',320,740],['phone',393,852],['fold',820,900],['desktop',1280,900]]) {
    const page = await browser.newPage({ viewport:{width,height}, deviceScaleFactor:1, locale:'en-IN' });
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('response', response => { if (response.status() >= 400 && response.url().startsWith(base)) errors.push(`${response.status()} ${response.url()}`); });
    for (const route of routes) {
      errors.length = 0;
      try {
        await page.goto(`${base}?${route === 'onboarding' ? '' : 'seed=demo&'}page=${route}`, {waitUntil:'domcontentloaded'});
        await page.waitForFunction(expected => document.documentElement.dataset.ariadneReady === 'true' && document.documentElement.dataset.ariadneRoute === expected, route, {timeout:90000});
        await page.locator('canvas').first().waitFor({state:'visible'});
        await page.waitForTimeout(700); // allow the shared page transition to finish
        const box = await page.locator('#ariadne-root').boundingBox();
        if (!box || Math.abs(box.width-width)>2 || box.height>height+2 || box.height<height-3) throw Error(`Viewport mismatch: ${JSON.stringify(box)}`);
        if (await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth+1)) throw Error('Horizontal document overflow');
        if (errors.length) throw Error(errors.join('\n'));
        await page.screenshot({path:path.join(output,`${label}-${route}.png`)});
        if (route === 'onboarding') {
          // Real pointer actions on the shared canvas; never mutate the app's model from JS.
          await page.waitForFunction(() => document.documentElement.dataset.ariadnePreferencesConfirmed === 'false');
          await clickOnboardingPrimary(page);
          await page.waitForFunction(() => document.documentElement.dataset.ariadneOnboardingStep === '1');
          await page.waitForTimeout(700);
          await page.screenshot({path:path.join(output,`${label}-intro-expenses.png`)});
          await clickOnboardingPrimary(page);
          await page.waitForFunction(() => document.documentElement.dataset.ariadneOnboardingStep === '2');
          await page.waitForTimeout(700);
          await page.screenshot({path:path.join(output,`${label}-preferences.png`)});
          await clickOnboardingPrimary(page);
          await page.waitForFunction(() => document.documentElement.dataset.ariadneRoute === 'new-trip');
          await page.waitForTimeout(700);
          await page.screenshot({path:path.join(output,`${label}-first-trip.png`)});
          await page.goto(base, {waitUntil:'domcontentloaded'});
          await page.waitForFunction(() => document.documentElement.dataset.ariadneRoute === 'new-trip');
          if (errors.length) throw Error(errors.join('\n'));
        }
        console.log(`PASS ${label} ${route}`);
      } catch (error) {
        failures.push(`${label} ${route}: ${error.message}`); console.error(failures.at(-1));
        if (route === 'onboarding') throw Error(`Shared app failed to boot: ${error.message}; ${errors.join('; ')}`);
      }
    }
    // Resize without recreating the app: catches fixed phone/desktop overrides.
    await page.setViewportSize({width:600,height:800});
    await page.waitForTimeout(300);
    const resized = await page.locator('#ariadne-root').boundingBox();
    if (!resized || Math.abs(resized.width-600)>2) failures.push(`${label}: live resize failed`);
    await page.close();
  }
} finally { await browser.close(); }
await fs.writeFile(path.join(output,'results.json'),JSON.stringify({failures,viewports:4,routes},null,2));
if (failures.length) throw Error(failures.join('\n'));
