import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({
  headless: true,
  executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe',
  args: ['--disable-gpu', '--no-sandbox']
});

async function open(url) {
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
  const page = await ctx.newPage();
  await page.goto(url, { waitUntil: 'load', timeout: 45000 });
  await page.waitForTimeout(2500);
  return { ctx, page };
}

// 1) echarts: 主区/侧栏背景归属
{
  const { ctx, page } = await open('https://echarts.apache.org/examples/en/index.html');
  const out = await page.evaluate(() => {
    const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden'; };
    const rows = [];
    for (const el of Array.from(document.querySelectorAll('body *'))) {
      if (!vis(el)) continue;
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      const bg = cs.backgroundColor;
      if (!bg || bg === 'rgba(0, 0, 0, 0)' || bg === 'transparent') continue;
      if (r.width < 150 || r.height < 80) continue;
      rows.push({ tag: el.tagName, cls: String(el.className || '').slice(0, 50), id: el.id,
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], bg });
    }
    const item = document.querySelector('.example-list-item') || document.querySelector('.chart-item');
    const itemInfo = item ? (() => {
      const chain = []; let e = item;
      while (e && e !== document.body && chain.length < 6) {
        const cs = getComputedStyle(e); const r = e.getBoundingClientRect();
        chain.push({ tag: e.tagName, cls: String(e.className || '').slice(0, 50),
          rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
          bg: cs.backgroundColor, border: cs.borderTopWidth + ' ' + cs.borderTopColor, radius: cs.borderRadius });
        e = e.parentElement;
      }
      return chain;
    })() : null;
    return { htmlBg: getComputedStyle(document.documentElement).backgroundColor,
      bodyBg: getComputedStyle(document.body).backgroundColor, rows: rows.slice(0, 25), itemInfo };
  });
  console.log('=== ECHARTS');
  console.log(JSON.stringify(out, null, 1).slice(0, 5000));
  await ctx.close();
}

// 2) antd: tabs 识别与 DOM
{
  const { ctx, page } = await open('https://ant.design/components/table/');
  const out = await page.evaluate(() => {
    const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden'; };
    const det = (sel, n) => Array.from(document.querySelectorAll(sel)).filter(vis).slice(0, n).map((el) => {
      const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return { tag: el.tagName, role: el.getAttribute('role'), cls: String(el.className || '').slice(0, 60),
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
        bg: cs.backgroundColor, color: cs.color, fs: cs.fontSize,
        text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 80) };
    });
    return {
      tabs: det('.ant-tabs, .ant-tabs-nav, .ant-tabs-tab, [role="tab"]', 20),
      bodyBg: getComputedStyle(document.body).backgroundColor,
      header: det('.ant-layout-header, header', 3)
    };
  });
  console.log('=== ANTD');
  console.log(JSON.stringify(out, null, 1).slice(0, 4500));
  await ctx.close();
}

// 3) bootstrap: stats 卡片、表格斑马纹、Chart.js 数据
{
  const { ctx, page } = await open('https://getbootstrap.com/docs/5.3/examples/dashboard/');
  const out = await page.evaluate(() => {
    const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden'; };
    const det = (sel, n) => Array.from(document.querySelectorAll(sel)).filter(vis).slice(0, n).map((el) => {
      const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return { tag: el.tagName, cls: String(el.className || '').slice(0, 50), id: el.id,
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
        bg: cs.backgroundColor, color: cs.color, fs: cs.fontSize, fw: cs.fontWeight,
        text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 100) };
    });
    let chartData = null;
    try {
      const canvas = document.querySelector('canvas');
      const Chart = window.Chart;
      if (canvas && Chart && Chart.getChart) {
        const ch = Chart.getChart(canvas);
        if (ch && ch.data) {
          chartData = {
            labels: ch.data.labels,
            datasets: (ch.data.datasets || []).map((d) => ({ label: d.label, data: d.data,
              borderColor: d.borderColor, backgroundColor: d.backgroundColor, borderWidth: d.borderWidth,
              pointRadius: d.pointRadius, tension: d.tension })),
            optionsTicks: ch.options && ch.options.scales ? JSON.stringify(ch.options.scales).slice(0, 400) : null
          };
        }
      }
    } catch (e) { chartData = 'ERR ' + e.message; }
    return {
      bodyBg: getComputedStyle(document.body).backgroundColor,
      stats: det('.row > .col, .row > div[class*="col-"]', 12),
      thead: det('table thead', 3), trSample: det('table tbody tr', 6),
      table: det('table', 3), canvas: det('canvas', 3), chartData
    };
  });
  console.log('=== BOOTSTRAP');
  console.log(JSON.stringify(out, null, 1).slice(0, 6000));
  await ctx.close();
}

// 4) mui: cookie 卡片、侧栏项、代码块
{
  const { ctx, page } = await open('https://mui.com/material-ui/react-text-field/');
  const out = await page.evaluate(() => {
    const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden'; };
    const det = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
      return { tag: el.tagName, cls: String(el.className || '').slice(0, 60),
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
        bg: cs.backgroundColor, color: cs.color, fs: cs.fontSize, fw: cs.fontWeight,
        pad: cs.padding, radius: cs.borderRadius, shadow: cs.boxShadow.slice(0, 60),
        text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 60) }; };
    const cookie = Array.from(document.querySelectorAll('[role="dialog"], [class*="cookie"], [class*="Cookie"]'))
      .filter(vis).slice(0, 6).map(det);
    const navItem = Array.from(document.querySelectorAll('nav a, [class*="nav"] a')).filter(vis)
      .filter((a) => /Getting started|All components|Autocomplete|Text Field/i.test(a.textContent || ''))
      .slice(0, 6).map(det);
    const code = Array.from(document.querySelectorAll('pre, code')).filter(vis).slice(0, 4).map(det);
    const codeParent = Array.from(document.querySelectorAll('pre')).filter(vis).slice(0, 2).map((el) => {
      const chain = []; let e = el;
      while (e && e !== document.body && chain.length < 4) { chain.push(det(e)); e = e.parentElement; }
      return chain;
    });
    const sideNav = Array.from(document.querySelectorAll('nav')).filter(vis).slice(0, 4).map(det);
    return { bodyBg: getComputedStyle(document.body).backgroundColor, cookie, navItem, code, codeParent, sideNav };
  });
  console.log('=== MUI');
  console.log(JSON.stringify(out, null, 1).slice(0, 6000));
  await ctx.close();
}

await browser.close();
