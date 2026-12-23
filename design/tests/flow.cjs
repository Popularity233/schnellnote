const { test } = require('node:test');
const assert = require('node:assert/strict');
const { open } = require('./browser.cjs');

test('三种首页的清点、编辑、快照、滑动导航与新建', async t => {
  const {page, phone, click, count, input, tab, layout} = await open(t, 'checklist-styles');
  const designs = ['lake', 'paper', 'race'];
  for (const [index, name] of designs.entries()) {
    await page.locator('.variants button').nth(index).click();
    assert.equal(await phone.evaluate((el, key) => el.classList.contains(key), name), true);
    await layout();
    await click('open:0');
    await count('4/6');
    await click('mark:0:0');
    await count('6/6');
    await click('mark:0:0');
    await count('4/6');
    await click('less:0:0');
    await count('3/6');
    await click('more:0:0');
    await count('4/6');
    await click('fold:1');
    assert.equal(await phone.locator('.item').count(), 3);
    await click('fold:1');
    await click('edit');
    await input('target:0:0').fill('9');
    await click('save');
    await count('4/9');
    await click('reset');
    await click('confirm');
    await count('0/9');
    await click('history');
    await click('record:0');
    await count('4/9');
    await click('back');
    await click('record:1');
    await count('10/10');
    await click('back');
    await click('back');
    await click('back');

    const bar = await phone.locator('nav').boundingBox();
    await page.mouse.move(bar.x + bar.width * .5, bar.y + 22);
    await page.mouse.down();
    await page.mouse.move(bar.x + bar.width * .15, bar.y + 24, {steps: 9});
    await page.mouse.up();
    assert.equal(await phone.locator('nav [aria-current=page]').textContent(), '搜索');
    await input('find').fill('帐篷');
    await click('find');
    await click('open:2');
    await count('1/1');
    await click('back');

    await tab(2);
    await click('theme:2');
    await click('sort:1');
    await click('sort:0');
    await tab(1);
    await click('new');
    await input('name').fill('清点');
    await input('item:0:0').fill('水');
    await input('item:0:0').press('Enter');
    await input('item:0:1').fill('背包');
    await click('save');
    await count('0/1');
    await click('back');
    assert.equal(await phone.locator('.note').count(), 7);
  }
});
