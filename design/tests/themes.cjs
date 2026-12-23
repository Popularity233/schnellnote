const { test } = require('node:test');
const assert = require('node:assert/strict');
const { PNG } = require('pngjs');
const { open } = require('./browser.cjs');

function measure(buffer) {
  const {data, width, height} = PNG.sync.read(buffer);
  let lightness = 0, orange = 0;
  for (let i = 0; i < data.length; i += 4) {
    const r = data[i], g = data[i + 1], b = data[i + 2];
    lightness += r * .213 + g * .715 + b * .072;
    if (r > 145 && r - g > 30 && g - b > 12 && r - b > 70) ++orange;
  }
  return {lightness: lightness / (width * height), orange};
}

for (const name of ['sprint-mono', 'sprint-mono-refined', 'sprint-mono-clean']) {
  test(name + ' 的明暗、强调色与排版', async t => {
    const {phone, shot, tab, click, layout, count} = await open(t, name, 390);
    await layout();
    const [font, radius, labels] = await phone.evaluate(p => [
      getComputedStyle(p.querySelector('.note .nt')).fontSize,
      getComputedStyle(p.querySelector('.note')).borderRadius,
      p.querySelector('nav button span').offsetWidth > 0
    ]);
    assert.deepEqual([font, radius, labels],
      name === 'sprint-mono' ? ['16px', '12px', true] : ['17px', '6px', false]);
    assert.equal(await phone.locator('.hero h1').count(), name === 'sprint-mono-clean' ? 0 : 1);
    const light = measure(await shot('light'));
    await click('quick');
    const dark = measure(await shot('dark'));
    assert.ok(dark.lightness + 30 < light.lightness);
    await click('open:0');
    await click('mark:0:0');
    await count('6/6');
    await click('mark:0:0');
    await count('4/6');
    await click('back');
    await tab(2);
    await click('theme:1');
    await click('tone:1');
    await tab(1);
    const accent = measure(await shot('orange'));
    assert.ok(accent.lightness > dark.lightness + 30);
    assert.ok(accent.orange > light.orange + 20);
    await tab(2);
    await click('tone:0');
    await tab(1);
    assert.ok(measure(await shot('mono')).orange <= light.orange + 20);
  });
}

test('跟随系统切换，手动覆盖并保留进度', async t => {
  const {phone, page, click, layout, count, tab} = await open(t, 'sprint-mono-clean', 320, 'dark', true);
  async function check(dark) {
    const name = dark ? '切换到浅色模式' : '切换到暗色模式';
    await phone.locator('[data-do=quick][aria-label="' + name + '"]').waitFor();
    assert.equal(await phone.evaluate(el => getComputedStyle(el).backgroundColor),
      dark ? 'rgb(0, 0, 0)' : 'rgb(242, 242, 242)');
    await layout();
  }
  await check(true);
  await click('open:0');
  await click('more:0:0');
  await page.emulateMedia({colorScheme: 'light'});
  await check(false);
  await click('quick');
  await check(true);
  await count('5/6');
  await click('back');
  await tab(2);
  await click('theme:0');
  await tab(1);
  await check(false);
  await page.emulateMedia({colorScheme: 'dark'});
  await check(true);
});
