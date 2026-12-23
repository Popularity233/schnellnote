# 电子便签交互原型

在支持 `light-dark()` 和容器查询的现代浏览器中直接打开任意 HTML。每个文件都自带样式、脚本和矢量图，离线即可浏览，无需安装依赖。建议先看 [完整三页原型](sprint-pages.html)，通过底部图标切换搜索、便签和设置。

## 设计演进

| 顺序 | 文件 | 主要变化 |
|---|---|---|
| 1 | [checklist-styles.html](checklist-styles.html) | 在湖山手记、彩纸手帐和竞速橙之间切换 |
| 2 | [sprint-mono.html](sprint-mono.html) | 在竞速版基础上加入黑白主题、明暗切换和橙色点缀 |
| 3 | [sprint-mono-refined.html](sprint-mono-refined.html) | 字号 17 px、卡片圆角 6 px，导航只留图标 |
| 4 | [sprint-mono-clean.html](sprint-mono-clean.html) | 移除首页大标题，合并筛选栏和操作按钮 |
| 5 | [sprint-pages.html](sprint-pages.html) | 完善分类搜索、最近查看、配色、字体和隐私偏好 |

打开“自行车比赛”可体验能量胶从 4/6 勾选至 6/6、取消后回到 4/6。点击“重置便签”后可查看本轮快照。页面下方的“调整预览”只控制演示效果。

示例日期和内容均用于演示。便签及历史只存于页面内存，刷新后还原。浏览器允许时，部分外观与偏好会通过 `sessionStorage` 在当前标签页内保留。字体取决于本机环境。原型对应早期交互设计，未实现 Android 数据库、备份、桌面小组件及后续新增的小数和单位功能。

## 可选的浏览器测试

使用 Node.js 20 或更新版本。进入本目录后安装开发依赖和 Chromium，首次安装通常需要联网。

```sh
npm install
npx playwright install chromium
npm test
```

已安装兼容 Chromium 的环境可设置 `CHROMIUM_PATH` 指向浏览器可执行文件，跳过第二步。测试使用 Playwright 的离线浏览器上下文，通过本地文件运行，使用 pngjs 检查明暗主题和强调色。覆盖三种初稿、数量与快照、输入与搜索、隐私开关、样式切换及窄屏排版。原生应用仍需单独构建与测试。

运行 `npm run preview -- 320 dark` 可把五个原型的预览图写入 `screenshots/`。第二个参数也可用 `light`。
