// node site/art/still.mjs <address of the built page> <work folder>: photographs the rider of the opening on a clear background.
// That rider left the opening in T10.31; to take rider-s.webp again, build the page from commit 0cc691a5.
// Run pack.py again afterwards: it makes rider-s.webp (the small rider on the roadmap) from it.
import fs from 'node:fs';import path from 'node:path';import {open,sleep} from './cdp.mjs';
const [url,out]=process.argv.slice(2),b=await open(['--window-size=1500,1000']);
await b.send('Emulation.setDeviceMetricsOverride',{width:1440,height:900,deviceScaleFactor:2,mobile:false});await b.send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'reduce'}]});
await b.send('Page.navigate',{url});await sleep(3500);
await b.ev("for(const e of [document.documentElement,document.body,document.getElementById('hero')])e.style.background='none';document.querySelectorAll('#hero nav,#hero .g,#gr,#fx,#air,.o-cap,.o-big').forEach(e=>e.style.visibility='hidden')");
await b.send('Emulation.setDefaultBackgroundColorOverride',{color:{r:0,g:0,b:0,a:0}});await sleep(400);
fs.writeFileSync(path.join(out,'still.png'),Buffer.from((await b.send('Page.captureScreenshot',{format:'png'})).data,'base64'));await b.close();process.exit(0);
