const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { mkdirSync } = require('node:fs');

const pages = ['checklist-styles', 'sprint-mono', 'sprint-mono-refined', 'sprint-mono-clean', 'sprint-pages'];

async function open(t, name, width = 736, scheme = 'light', hasTouch = false) {
  assert.ok(pages.includes(name), 'Unknown prototype');
  const browser = await chromium.launch({
    executablePath: process.env.CHROMIUM_PATH || undefined,
    headless: true,
    args: ['--disable-background-networking', '--disable-sync']
  });
  const page = await browser.newPage({
    viewport: {width, height: 1100}, hasTouch,
    deviceScaleFactor: 1, offline: true, colorScheme: scheme
  });
  const unexpected = [];
  t.after(async () => {
    await browser.close();
    assert.deepEqual(unexpected, [], 'No script errors or network requests expected');
  });
  page.on('pageerror', error => unexpected.push(error.message));
  page.on('request', req => { if (!req.url().startsWith('file:')) unexpected.push(req.url()); });
  page.setDefaultTimeout(8000);
  await page.goto(pathToFileURL(path.resolve(__dirname, '..', name + '.html')).href);
  const phone = page.locator('.phone:visible');
  await phone.waitFor();
  await page.evaluate(() => document.fonts.ready.then(() => true));
  const active = selector => phone.locator(selector + ':not([inert] *)').first();
  const action = key => active('[data-do="' + key + '"]');
  const input = key => active('[data-f="' + key + '"]');
  const click = key => action(key).click();
  const tab = async index => {
    await click('tab:' + index);
    await page.waitForFunction(index => {
      const p = [...document.querySelectorAll('.phone')].find(el => el.offsetWidth > 0);
      const current = p.querySelectorAll('.page')[index];
      return current && !current.inert &&
        Math.abs(current.getBoundingClientRect().x - p.getBoundingClientRect().x) < 1;
    }, index);
  };
  const count = async value =>
    assert.equal(await phone.locator('.item .count').first().textContent(), value);
  const shot = async (key, save = false) => {
    await page.mouse.move(0, 0);
    const options = { animations: 'disabled' };
    if (save || process.env.SAVE_PREVIEWS === '1') {
      const dir = path.resolve(__dirname, '..', 'screenshots');
      mkdirSync(dir, {recursive: true});
      options.path = path.join(dir, [name, width, key].join('-') + '.png');
    }
    return phone.screenshot(options);
  };
  const layout = async () => {
    const errors = await phone.evaluate(p => {
      const bounds = p.getBoundingClientRect();
      const bad = [];
      if (bounds.left < -1 || bounds.right > document.documentElement.clientWidth + 1) {
        bad.push('phone');
      }
      for (const el of p.querySelectorAll('button,input,select,textarea')) {
        const r = el.getBoundingClientRect();
        if (el.closest('[hidden],[inert]') || !r.width || !r.height ||
            r.bottom < bounds.top || r.top > bounds.bottom) continue;
        if (r.left < bounds.left - 1 || r.right > bounds.right + 1 ||
            (el.tagName === 'BUTTON' && el.scrollWidth > el.clientWidth + 2)) {
          bad.push(el.dataset.do || el.dataset.f || el.tagName);
        }
      }
      return bad;
    });
    assert.deepEqual(errors, [], 'Horizontal layout overflow');
  };
  return {page, phone, active, action, input, click, tab, count, shot, layout};
}

module.exports = {open, pages};
