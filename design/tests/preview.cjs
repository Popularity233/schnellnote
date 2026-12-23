const {test} = require('node:test');
const {open, pages} = require('./browser.cjs');
const width = Number(process.argv[2] || 736);
const scheme = process.argv[3] || 'light';
if (!Number.isInteger(width) || width < 320 || width > 2400 || !['light', 'dark'].includes(scheme)) {
  throw Error('Usage: npm run preview -- 736 light');
}

for (const name of pages) {
  test('截图 ' + name, async t => {
    const {page, layout, shot} = await open(t, name, width, scheme);
    if (name === 'checklist-styles') {
      const buttons = page.locator('.variants button');
      for (const [i, key] of ['lake', 'paper', 'race'].entries()) {
        await buttons.nth(i).click();
        await layout();
        await shot(scheme + '-' + key, true);
      }
    } else {
      await layout();
      await shot(scheme, true);
    }
  });
}
