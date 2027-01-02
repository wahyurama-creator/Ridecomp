// node site/check.mjs <gh-pages checkout>: after site/build.py, uses the front page and the guide like a visitor, on a phone and on a laptop.
// Exit 1 with the list when something is off. Nothing is downloaded: a request for an APK is stopped and only noted.
import fs from 'node:fs';import http from 'node:http';import path from 'node:path';
import {open,sleep} from './art/cdp.mjs';
const site=path.resolve(process.argv[2]),bad=[],need=(ok,what)=>{if(!ok)bad.push(what)};
const server=http.createServer((q,r)=>{let f=path.join(site,decodeURIComponent(q.url.split('?')[0]));if(f.endsWith(path.sep))f+='index.html';if(!f.startsWith(site)||!fs.existsSync(f)){if(!q.url.includes('favicon'))bad.push('missing '+q.url);r.writeHead(404);return r.end()}
  r.writeHead(200,{'content-type':{'.html':'text/html; charset=utf-8','.svg':'image/svg+xml','.js':'text/javascript'}[path.extname(f)]||'application/octet-stream'});r.end(fs.readFileSync(f))}).listen(0,'127.0.0.1');await new Promise(r=>server.once('listening',r));
const home=`http://127.0.0.1:${server.address().port}/`;
for(const [width,height,mobile] of [[390,844,true],[1280,860,false]]){const b=await open(),at=`${width}px: `;
  await b.send('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile});await b.send('Network.enable');await b.send('Network.setBlockedURLs',{urls:['*.apk']});
  await b.send('Page.addScriptToEvaluateOnNewDocument',{source:"window.errs=[];addEventListener('error',e=>errs.push(e.message));addEventListener('unhandledrejection',e=>errs.push(String(e.reason)))"});
  const go=async u=>{await b.send('Page.navigate',{url:home+u});await sleep(1200)},text=s=>b.ev(`document.querySelector(${JSON.stringify(s)})?.innerText.replace(/\\s+/g,' ')||''`);
  const press=async s=>{const p=await b.ev(`(()=>{const e=document.querySelector(${JSON.stringify(s)});if(!e)return null;e.scrollIntoView({block:'center',behavior:'instant'});const r=e.getBoundingClientRect();return[r.x+r.width/2,r.y+r.height/2]})()`);if(!p)return bad.push(at+'no '+s);
    for(const type of ['mousePressed','mouseReleased'])await b.send('Input.dispatchMouseEvent',{type,x:p[0],y:p[1],button:'left',clickCount:1});await sleep(450)};
  const tidy=async page=>{need(!await b.ev('document.documentElement.scrollWidth>innerWidth'),at+page+' scrolls sideways');const e=await b.ev('errs.join("; ")');need(!e,at+page+': '+e)};
  // the phone: a whole ride, from the icon to the history
  await go('');const g=n=>press(`#phone [data-go=${n}]`);
  await g('open');await g('start');await sleep(2500);need(/REC/.test(await text('#ph-v'))&&!/km\/h 0[,.]0/.test(await text('#ph-v')),at+'the ride does not run: '+await text('#ph-v'));
  await g('lap');need(/Lap 1/.test(await text('#ph-t')),at+'no lap');await g('pause');const moved=await text('#ph-v .dj b');await sleep(900);await g('finish');need(moved&&(await text('#ph-v')).includes(moved),at+`moving time goes on while paused: ${moved} is now `+await text('#ph-v'));await g('save');await g('back');need(await b.ev("document.querySelectorAll('#ph-v [data-ride]').length")===4,at+'the saved ride is not in the history');
  // further down: the bar with the download button comes in, and the scenes that wait for the first scroll are drawn
  await b.send('Input.dispatchMouseEvent',{type:'mouseWheel',x:20,y:300,deltaX:0,deltaY:400});for(const s of ['#fitur','#unduh']){await b.ev(`document.querySelector('${s}').scrollIntoView({behavior:'instant'})`);await sleep(1500);if(s==='#fitur')need(await b.ev("document.getElementById('bar').className")==='bar on',at+'the bar does not come in')}
  // the 3D picture arrives as a whole bitmap (gx, set in bike.js); without WebGL a flat map is drawn and the canvas gets a size
  need(await b.ev("!!document.getElementById('m3').gx||document.getElementById('m3').width!==300"),at+'the picture behind the download section is not drawn');
  await tidy('front page');
  // the guide: six steps, pause holds, both languages
  await go('pasang/');for(let n=1;n<=6;n++){await press(`#rd button:nth-child(${n})`);const now=await text('#no');need(now===String(n),at+`step ${n} shows ${now}`)}
  await press('#go');const held=await text('#sc');await sleep(4200);need(held===await text('#sc'),at+'pause does not hold the guide');
  await press('[data-lang]');need(/^(Tap|Choose|Open|Turn)/.test(await text('#st .on b')),at+'the guide is not in English');await press('[data-lang]');await tidy('guide');
  // an Android phone that taps download lands on step 2, with the file asked for once
  await go('');await press('.hero [data-apk]');await sleep(900);const path_=await b.ev('location.pathname+location.hash');need(path_==='/pasang/#2'&&await b.ev("!document.getElementById('dlm').hidden")&&await text('#no')==='2',at+'download leads to '+path_);
  await b.close()}
server.close();console.log(bad.length?bad.map(x=>'- '+x).join('\n'):'site: all good');process.exit(bad.length?1:0);
