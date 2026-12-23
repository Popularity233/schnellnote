// Called by posters.py. All share data arrives on stdin; no private HTML on disk.
const path = require("node:path")
const fs = require("node:fs")
const {chromium} = require("playwright")
const L = require("lucide")
const {destination, names, share} = JSON.parse(fs.readFileSync(0, "utf8"))
const escapeText = s => s.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;")
const content = share && share.lines.map(escapeText)
const pageCount = share ? 6 : 5

function icon(k,size=42,w=1.8,col="currentColor"){
 if(!L[k])throw Error(k);return '<svg width="'+size+'" height="'+size+'" viewBox="0 0 24 24" fill="none" stroke="'+col+'" stroke-width="'+w+'" stroke-linecap="round" stroke-linejoin="round">'+L[k].map(([t,props])=>'<'+t+' '+Object.entries(props).map(([k,v])=>k+'="'+v+'"').join(' ')+'/>').join('')+'</svg>'}
const logo='<div class="appicon"><svg viewBox="22 21 68 68" width="66" height="66" fill="currentColor"><path d="M35 30H64L58 37H39V70H70V57L77 49V74Q77 77 74 77H35Q32 77 32 74V33Q32 30 35 30Z"/><path d="M42 51L48 46L55 53L74 31L80 36L55 65Z"/></svg></div>'
const slash='<span class="slash"><i></i><i></i><i></i></span>'
function page(n,cl,title,body,foot){
return `<section class="sheet ${cl}" id="p${n}"><header><div class="brand">${logo}随记清单</div><div class="chapter">${slash}${title}</div></header>${body}
<footer><div class="footnote">${foot}<i>v0.2.0</i></div><div class="pagen"><span class="ticks">${Array.from({length:pageCount},(_,i)=>'<i class="'+(i===n-1?'active':'')+'"></i>').join('')}</span>0${n} <small>/ 0${pageCount}</small></div></footer></section>`}
const step=(i,s)=>`<div class="step"><span class="bullet">${i}</span>${s}</div>`
const ck=(on)=>`<span class="checkbox ${on?'y':''}">${on?icon('Check',31,3):''}</span>`
const amount=(a,b,u)=>`<span class="amount"><b>${a}</b><small> / ${b} ${u}</small></span>`
const meter=p=>`<div class="meter"><i style="width:${p}%"></i></div>`
const minirow=(t,a,b,u)=>`<div class="minirow">${ck(a==b)}${t}${amount(a,b,u)}</div>`
const cards=[['ShoppingBag','周末备餐',1,3,'12/06','12/20'],['Bike','自行车比赛',3,6,'10/13','12/19'],['Tent','湖畔露营',6,6,'09/21','12/18'],['Camera','摄影背包',1,4,'11/02','12/16'],['BriefcaseBusiness','短途出差',3,5,'08/16','12/11'],['Sprout','阳台养护',4,4,'09/10','12/08']]
const phone=`<div class="device"><div class="screen"><div class="status spread"><b>9:41</b><i class="cam"></i><div class="flex">${icon('Wifi',21,2.4)}${icon('Signal',21,2.4)}${icon('BatteryFull',27,2.3)}</div></div>
<div class="tabs"><span class="sel">全部 <small>6</small></span><span>进行中 <small>4</small></span><span>已完成 <small>2</small></span><div class="light">${icon('Moon',27)}</div><div class="add flex">${icon('Plus',24)}新建</div></div>
<div class="homegrid">${cards.map(([i,s,n,m,c,e],x)=>`<div class="mini mi${x}"><div class="spread">${icon(i,34)}${icon('ArrowUpRight',29)}</div><b>${s}</b><div class="spread"><div class="n">${n}<span> / ${m}</span></div><div class="ring" style="--p:${100*n/m}%"><div>${n===m?icon('Check',27,3.8):''}</div></div></div><div class="spread dates"><span>创建 ${c}</span><span>编辑 ${e}</span></div></div>`).join('')}</div><div class="nav spread">${icon('Search',31)}<div>${icon('NotebookText',32)}</div>${icon('Settings',31)}</div><div class="gesture"></div></div></div>`
function tracks(x,y,r,ink){
return `<svg class="rings" width="1200" height="1600" viewBox="0 0 1200 1600"><defs><linearGradient id="grad${r}" x1="0" x2="1" y1="0" y2="1"><stop offset="0" stop-color="#ff7d42"/><stop offset=".64" stop-color="#ff511c"/><stop offset="1" stop-color="#b72e05"/></linearGradient></defs>
<g transform="rotate(-38 ${x} ${y})">
${Array.from({length:25},(_,i)=>`<ellipse cx="${x}" cy="${y}" rx="${r+25+15*i}" ry="${(r+25+15*i)*.72}" fill="none" stroke="${ink}" stroke-width="1.4" opacity="${.35-i*.012}"/>`).join('')}
<ellipse cx="${x}" cy="${y}" rx="${r-50}" ry="${(r-50)*.72}" fill="none" stroke="url(#grad${r})" stroke-width="117"/></g></svg>`}
let panels=[]
panels.push(page(1,'dark cover','ANDROID  10+',`
${tracks(877,877,568,'#777')}
<h1>一张清单<br>反复用<span class="o">。</span></h1>
<div class="lead">按数量清点，按次保存。<br>下次用，重置进度就好。</div>
<div class="motto">${icon('WifiOff',35,2)}离线可用　无需登录</div>
${phone}
<div class="float"><div class="spread"><h3>周末备餐</h3><span class="n" style="font-size:36px">1 / 3 <b style="font:700 27px ya">项</b></span></div>${meter(33.333)}${minirow('鸡胸肉',150,400,'g')}${minirow('牛奶',500,500,'ml')}${minirow('鸡蛋',4,6,'个')}</div>
`,'功能介绍与使用须知'))

const counter=(a,b,u)=>`<div class="meterbox">${icon('Minus',36,2)}${amount(a,b,u)}${icon('Plus',36,2)}</div>`
const row=(t,a)=>`<div class="oprow"><span class="actiontag">${t}</span><div class="sep"></div>${ck(a===400)}鸡胸肉${counter(a,400,'g')}</div>`
panels.push(page(2,'p2','新建与清点',`
<h1>数量和单位，一起记<span class="o">。</span></h1>
<div class="lede">鸡胸肉按克买，牛奶按毫升买，同一张清单就能记。</div>
${step("1","点首页「＋」新建便签，填好标题和物品。")}
<div class="panel editor">
<div class="labels"><span style="text-align:left">物品名称</span><span>目标数量</span><span>单位</span></div>
<div class="editrow"><div class="field">鸡胸肉</div><div>400</div><div class="unit">g ${icon('ChevronDown',35,2.5)}</div>${icon('EllipsisVertical',38)}</div>
<div class="unitbar"><span class="tag">g</span><span>kg</span><span>ml</span><span>L</span><span>m</span><span>个</span><em>也能自定义单位</em></div>
</div>
<div class="caption">目标最多可填三位小数，也能粘贴 400g。更换单位不会自动换算。</div>
${step("2","点「保存」，再点数字填入已买的数量。")}
<div class="panel demo">${row("输入 150",150)}${row("勾选，补满",400)}${row("取消，恢复",150)}</div>
<div class="note">${icon("MousePointerClick",39,2)}少量调整可以点加减号，长按可连续增减。</div>
`,'数量与单位'))
panels.push(page(3,'p3 dark','保存与重置',`
<h1>先留记录，再清零<span class="o">。</span></h1>
<div class="lede">日常进度会自动保存，退出再打开也能接着清点。</div>
<div class="mock">
<div class="topbar">${icon('ArrowLeft',43)}<span style="flex:1"></span>${icon('Moon',37)}<div>${icon('History',33)}使用历史</div><div>${icon('Pencil',31)}编辑</div></div>
<div class="item">${ck(false)}鸡胸肉${counter(150,400,'g')}</div>
<div class="controls"><span><i class="num">2</i>${icon('RotateCcw',37)}重置进度</span><span><i class="num">1</i>${icon('Save',37)}保存本轮</span></div>
</div>
<div class="case"><span class="num">1</span><div><h2>保存本轮</h2>
<div class="copy">点一下，当前进度保持不变。<br>打开顶部的「使用历史」，就能看到这次的 150/400 g。</div></div></div>
<div class="line"></div>
<div class="case"><span class="num">2</span><div><h2>重置进度</h2>
<div class="copy">确认后，所有已办数量归零。分组、目标和单位都保留。<br>新一轮从 0/400 g 开始，历史里仍是 150/400 g。</div></div></div>
<div class="alert">${icon('Info',42)}只想清零？直接点「重置进度」，不会新增历史。</div>
`,'进度与历史'))

panels.push(page(4,'p4','搜索与个性化',`
<h1>已完成的也能搜到<span class="o">。</span></h1>
<div class="lede">点底栏的放大镜，按标题、简介或子项找回整张便签。</div>
<div class="panel search">
<div class="flex sbar"><div class="input">${icon('Search',39,2)}露营灯<span style="flex:1"></span>${icon('X',31)}</div><div class="submit">搜索</div></div>
<div class="hit"><b>子项　1</b><span>共找到 1 处匹配</span></div>
<div class="srow"><div class="iconbox">${icon('Tent',46)}</div><div style="flex:1"><span class="found">露营灯</span><label>湖畔露营</label></div>${icon('Check',38,2.6)}${amount(1,1,'个')}${icon('ArrowUpRight',39)}</div>
</div>
<div class="two">
<div><h2>在桌面上看进度</h2><div class="copy">在小组件中选「便签清单」，<br>选一张便签放到桌面。<br>点卡片就能回到应用清点。</div></div>
<div class="widget">
<div class="spread"><h3 class="flex">${icon("SquareCheckBig",34)}湖畔露营</h3><div class="flex"><span class="n" style="font-size:32px">6/6</span><span class="switch">切换</span></div></div>
${meter(100)}${minirow('露营灯',1,1,'个')}${minirow('帐篷',1,1,'顶')}${minirow('地钉',8,8,'根')}
</div>
</div>
<div class="line"></div>
<div class="two last">
<div><h2>调成喜欢的样子</h2><div class="copy">在「设置 → 外观」切换明暗模式，<br>调整配色、圆角、字体和字号。</div></div>
<div class="panel appearance"><div class="modes"><span class="on">${icon('Sun',32)}浅色</span><span>${icon('Moon',30)}暗色</span></div><div class="colors">${['#111','#f56626','#3874ee','#138563','#8855d8','conic-gradient(#ea5466,#eba644,#42baa2,#6477f2,#ea5466)'].map(c=>'<div style="background:'+c+'"></div>').join('')}</div></div>
</div>
<div class="note">${icon("Eye",41)}桌面会显示标题和物品。锁屏能否添加小组件取决于手机系统。</div>
`,'查找与显示'))
const warning=(ic,t,body)=>`<div class="warn"><div class="iconbox">${icon(ic,40)}</div><div><h3>${t}</h3><div class="copy">${body}</div></div></div>`
panels.push(page(5,'p5','使用须知',`
<h1>换手机前，先备份<span class="o">。</span></h1>
<div class="lede">便签保存在这台手机上。卸载或清除数据会移除本地内容。</div>
<div class="security">
${tracks(730,800,219,'#777')}
<div><b>离线运行，手动备份</b><p>应用无需联网，已关闭系统自动备份。<br>导出文件有密码保护，本地数据库未单独加密。</p></div>
<div class="shield">${icon('ShieldCheck',181,1.5,'white')}</div>
</div>
<div class="backup">
<h2 class="section">导出一份加密备份</h2>
<div class="route"><span>${icon('Settings',37)}设置</span>${icon("ChevronRight",33)}偏好${icon("ChevronRight",33)}本地备份${icon("ChevronRight",33)}<span>${icon("FileDown",37)}导出备份</span></div>
${warning('KeyRound','设置至少 8 位密码','将 .sprint 文件存到本地，和密码分开保管。<br>忘记密码无法找回，换机前请将文件传到新手机。')}
<div class="line"></div>
${warning('Files','恢复时会添加副本','在新手机上选「从备份恢复」，导入便签和使用历史。<br>原有内容会保留，重复导入会产生重复便签。')}
<div class="line"></div>
${warning('Trash2','删除前再检查一次','删除整张便签也会删除它的使用历史。若只想重新清点，<br>请使用「重置进度」。')}
</div>
`,'本地数据与备份'))
if (share) panels.push(page(6,'dark p6','下载与安装',`
${tracks(1000,805,566,'#606060')}
<h1>下载随记清单<span class="o">。</span></h1>
<div class="lede">适用于 Android 10 及以上版本</div>
<div class="block">
<div class="topqr"><img class="qr" src="data:image/png;base64,${share.png}" alt="下载二维码"/><div><div class="scan"><div class="scanicon">${icon('ScanLine',67,1.9)}</div>扫码或识别图片<br>打开下载页面</div>${share.pin ? '<div class="k">提取码 <b>'+escapeText(share.pin)+'</b></div>' : ''}</div></div>
<div class="share">
<p>${content[0]}</p><p class="url">${content[1]}</p><p>${content[2]}</p>
</div></div>
<div class="how">${step("1","下载 APK 安装包，用手机的文件管理器打开。")}${step("2","按系统提示安装。已有旧版请先备份，再直接更新。")}</div>
<div class="tip">${icon('Info',42)}不要卸载旧版或清除数据。正常更新后无需导入备份。</div>
`,'安卓安装包'))

async function main() {
  const css = fs.readFileSync(path.join(__dirname, "layout.css"), "utf8")
  const html = '<!doctype html><html lang="zh-CN"><meta charset="utf-8"><style>'+css+
    '</style><body>'+panels.join("")+'</body></html>'
  const browser = await chromium.launch({
    executablePath: process.env.POSTER_BROWSER || undefined,
    headless: true,
    args: ["--disable-background-networking", "--disable-sync"]
  })
  try {
    const pg = await browser.newPage({
      viewport: {width:1200, height:1600}, deviceScaleFactor:1.5,
      offline:true, locale:"zh-CN", javaScriptEnabled:false
    })
    await pg.setContent(html)
    await pg.evaluate(async () => {
      await document.fonts.ready
      for (const image of document.images) await image.decode()
      for (const line of document.querySelectorAll(".share p")) {
        const max = line.parentElement.clientWidth - 80
        line.style.width = "max-content"
        const factor = Math.min(1, max / line.offsetWidth)
        if (factor < 0.72) throw Error("分享文案过长，请缩短标题、网址或说明。")
        line.style.transformOrigin = "left"
        line.style.transform = "scaleX("+factor+")"
      }
      for (const sheet of document.querySelectorAll(".sheet")) {
        const footer = sheet.querySelector("footer").getBoundingClientRect().top
        const last = sheet.querySelector("footer").previousElementSibling
        if (last.getBoundingClientRect().bottom > footer) {
          throw Error(sheet.id+" 内容超过页脚。请检查中文字体或缩短文案。")
        }
      }
    })
    for (const [i,name] of names.entries()) {
      await pg.locator("#p"+(i+1)).screenshot({
        path:path.join(destination,name+".png"), animations:"disabled", timeout:12000
      })
      console.log(name)
    }
  } finally { await browser.close() }
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
