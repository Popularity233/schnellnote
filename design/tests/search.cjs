const {test} = require('node:test');
const assert = require('node:assert/strict');
const {open} = require('./browser.cjs');

for (const width of [320, 736]) {
  test('搜索、列表与设置布局，视口 ' + width + ' px', async t => {
    const {phone, click, action, input, tab, count, layout, shot} = await open(t, 'sprint-pages', width);
    const find = async text => {
      await input('find').fill(text);
      await click('find');
      await layout();
    };
    const adjust = async key => {
      const el = input(key);
      const before = Number(await el.inputValue());
      await el.press('ArrowRight');
      assert.equal(Number(await el.inputValue()), before + 1);
    };
    await layout();
    await find('骑行');
    assert.equal(await phone.locator('.match').count(), 4);
    await find('xyz123');
    assert.equal(await phone.locator('.zero').count(), 3);
    await find('帐篷');
    await click('open:2');
    await count('1/1');
    await layout();
    await click('back');
    await click('erase');
    await click('clear');
    assert.equal(await phone.locator('.token').count(), 0);
    await find('骑行');
    await tab(1);
    await layout();
    await click('open:0');
    await count('4/6');
    await click('mark:0:0');
    await count('6/6');
    await click('mark:0:0');
    await count('4/6');
    await click('back');
    await tab(2);
    await layout();
    await click('theme:2');
    await layout();
    await click('theme:1');
    await click('tone:1');
    await click('font:1');
    await adjust('radius');
    await adjust('size');
    assert.equal(await action('font:1').getAttribute('aria-pressed'), 'true');
    await layout();
    await shot('custom');
    await tab(1);
    await layout();
    await tab(0);
    await layout();
    assert.equal(await input('find').inputValue(), '骑行');
  });
}
