// Prints the JSON draw operations dumped by DocSampleMain.kt to PDF (and PNG) with Chromium.
// Usage: node render_ops_to_pdf.js <dir with *.json>   (JVM reference renderer, not the Android one)
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const FONT_INTER = { Regular: '/usr/share/fonts/opentype/inter/Inter-Regular.otf', Medium: '/usr/share/fonts/opentype/inter/Inter-Medium.otf', Bold: '/usr/share/fonts/opentype/inter/Inter-Bold.otf' };
const FREE = { Regular: '/usr/share/fonts/truetype/freefont/FreeSerif.ttf', Bold: '/usr/share/fonts/truetype/freefont/FreeSerifBold.ttf' };
const argb = c => `rgba(${(c >> 16) & 255},${(c >> 8) & 255},${c & 255},${((c >>> 24) & 255) / 255})`;
const hasArabic = s => /[\u0600-\u06FF]/.test(s);

function html(doc) {
  const faces = [
    ...Object.entries(FONT_INTER).map(([w, f]) => `@font-face{font-family:Inter;font-weight:${w === 'Bold' ? 700 : w === 'Medium' ? 500 : 400};src:url(file://${f})}`),
    `@font-face{font-family:UrduRef;font-weight:400;src:url(file://${FREE.Regular})}`,
    `@font-face{font-family:UrduRef;font-weight:700;src:url(file://${FREE.Bold})}`
  ].join('\n');
  const pages = doc.pages.map(p => {
    const ops = p.ops.map(o => {
      if (o.t === 'line') {
        const dx = o.x2 - o.x1, dy = o.y2 - o.y1;
        return `<div style="position:absolute;left:${o.x1}pt;top:${o.y1 - o.w / 2}pt;width:${dx}pt;height:${o.w}pt;background:${argb(o.c)}"></div>`;
      }
      if (o.t === 'rect') {
        const f = o.fill != null ? `background:${argb(o.fill)};` : '';
        const s = o.stroke != null ? `border:${o.sw}pt solid ${argb(o.stroke)};box-sizing:border-box;` : '';
        return `<div style="position:absolute;left:${o.x}pt;top:${o.y}pt;width:${o.w}pt;height:${o.h}pt;${f}${s}"></div>`;
      }
      const align = o.a === 'Left' ? 'left' : o.a === 'Right' ? 'right' : 'center';
      const fam = hasArabic(o.s) ? 'UrduRef, Inter' : 'Inter, UrduRef';
      const wt = o.wt === 'Bold' ? 700 : o.wt === 'Medium' ? 500 : 400;
      const txt = o.s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
      return `<div style="position:absolute;left:${o.x}pt;top:${o.y}pt;width:${o.w}pt;text-align:${align};direction:${o.rtl ? 'rtl' : 'ltr'};unicode-bidi:plaintext;white-space:nowrap;font-family:${fam};font-size:${o.size}pt;font-weight:${wt};line-height:1.2;color:${argb(o.c)}">${txt}</div>`;
    }).join('');
    return `<div class="page" style="width:${p.w}pt;height:${p.h}pt">${ops}</div>`;
  }).join('');
  return `<!doctype html><meta charset="utf-8"><style>${faces}
@page{size:595.28pt 841.89pt;margin:0}html,body{margin:0;background:#fff}
.page{position:relative;overflow:hidden;page-break-after:always;break-after:page}</style><body>${pages}</body>`;
}

(async () => {
  const dir = path.resolve(process.argv[2]);
  const browser = await chromium.launch();
  for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.json'))) {
    const doc = JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8'));
    const page = await browser.newPage();
    const file = path.join(dir, f.replace('.json', '.html'));
    fs.writeFileSync(file, html(doc));
    await page.goto('file://' + file);
    await page.evaluate(() => document.fonts.ready);
    await page.pdf({ path: path.join(dir, f.replace('.json', '.pdf')), width: '8.2678in', height: '11.6929in', printBackground: true, preferCSSPageSize: true });
    await page.close();
    console.log('pdf', f.replace('.json', '.pdf'), doc.pages.length);
  }
  await browser.close();
})();
