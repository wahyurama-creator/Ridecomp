// node site/preview.mjs <gh-pages checkout>: photographs the opening of the built page for
//   og.jpg in that checkout (link preview; raise the number in og.jpg?v= in page.html when it changes),
//   docs/brand/RideComp-social-preview.png (GitHub, Settings, Social preview; uploaded by hand) and docs/brand/RideComp-banner.webp (README, English).
// No version or download numbers in the pictures, so a release does not date them.
import fs from 'node:fs';import http from 'node:http';import path from 'node:path';
import {open,sleep} from './art/cdp.mjs';
const site=path.resolve(process.argv[2]),brand=path.join(import.meta.dirname,'../docs/brand');
const css=`nav .l,nav .lang,.cta,.facts,.tip,.bar{display:none!important}
.hero{height:100vh;min-height:0!important;max-height:none}nav{padding:44px 60px 0!important}.logo{font-size:38px!important;gap:16px!important}.logo img{width:62px;height:62px}
.hero .g{padding:0 60px!important;display:block!important}.copy{display:grid!important;gap:26px!important;padding:62px 0 0!important}.copy>*{margin:0!important}
h1{font-size:88px!important;line-height:.98!important;max-width:none!important;white-space:pre-line}.lead{font-size:32px!important;line-height:1.25!important;font-weight:600!important;max-width:none!important;white-space:pre-line}
.try{--k:.95!important;position:absolute!important;right:76px;top:58px}#ph-h,#ph-c,.osm{display:none!important}`;
const words={id:['HP Android\nkamu jadi\nbike computer','Gratis, tanpa iklan, tanpa akun'],en:['Your Android\nphone is now a\nbike computer','Free, no ads, no account']};
const server=http.createServer((q,r)=>{const f=path.join(site,q.url==='/'?'index.html':decodeURIComponent(q.url.split('?')[0]));if(!f.startsWith(site)||!fs.existsSync(f)){r.writeHead(404);return r.end()}
  r.writeHead(200,{'content-type':{'.html':'text/html; charset=utf-8','.svg':'image/svg+xml','.js':'text/javascript'}[path.extname(f)]||'application/octet-stream'});r.end(fs.readFileSync(f))}).listen(0,'127.0.0.1');await new Promise(r=>server.once('listening',r));
const b=await open(['--window-size=1500,1000']);
for(const [file,width,height,scale,lang,format,quality] of [[path.join(site,'og.jpg'),1200,630,1,'id','jpeg',88],[path.join(brand,'RideComp-social-preview.png'),1280,640,1,'id','png'],[path.join(brand,'RideComp-banner.webp'),1280,640,1.5,'en','webp',88]]){
  await b.send('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:scale,mobile:false});await b.send('Page.navigate',{url:`http://127.0.0.1:${server.address().port}/`});await sleep(1200);
  await b.ev(`if(document.body.classList.contains('en')!==${lang==='en'})document.querySelector('[data-lang]').click();document.head.append(Object.assign(document.createElement('style'),{textContent:${JSON.stringify(css)}}));for(const [q,t] of [['h1',0],['.hero .lead',1]])document.querySelector(q+' [lang=${lang}]').textContent=${JSON.stringify(words[lang])}[t];dispatchEvent(new Event('resize'))`);
  /* the phone shows a ride that has gone on for a while. Another moment? Give the time in ms as the second argument */
  await b.ev(`for(const g of ['open','start'])document.querySelector('[data-go='+g+']').dispatchEvent(new MouseEvent('click',{bubbles:true,detail:1}))`);await sleep(+process.argv[3]||24000);fs.writeFileSync(file,Buffer.from((await b.send('Page.captureScreenshot',{format,quality})).data,'base64'));console.log(path.basename(file),Math.round(fs.statSync(file).size/1024)+' KB')}
await b.close();server.close();process.exit(0);
