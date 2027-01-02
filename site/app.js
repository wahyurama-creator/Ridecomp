const $=i=>document.getElementById(i), all=(s,r=document)=>[...r.querySelectorAll(s)], B=document.body;
const still=matchMedia('(prefers-reduced-motion:reduce)').matches;
const en=()=>B.classList.contains('en'), nf=(n,d=0)=>n.toLocaleString(en()?'en':'id',{minimumFractionDigits:d,maximumFractionDigits:d});
const ms=s=>Math.floor(s/60)+':'+String(Math.floor(s%60)).padStart(2,'0');

/* language: follows the phone, remembered after a tap */
let date='2026-12-30'; const onLang=[];
function setLang(e){
  B.classList.toggle('en',e); document.documentElement.lang=e?'en':'id';
  all('[data-lang]').forEach(x=>{x.setAttribute('aria-label',e?'Ganti ke bahasa Indonesia':'Switch to English')});
  showDate(); onLang.forEach(f=>f());
}
function showDate(){const [y,m,d]=date.split('-').map(Number);all('[data-date]').forEach(x=>x.textContent=new Date(y,m-1,d).toLocaleDateString(en()?'en':'id',{day:'numeric',month:'long',year:'numeric'}))}
let saved=null; try{saved=localStorage.getItem('lang')}catch{}
setLang(saved?saved==='en':!/^(id|ms|jv|su)\b/i.test(navigator.language||'id'));
all('[data-lang]').forEach(x=>x.onclick=()=>{setLang(!en());try{localStorage.setItem('lang',en()?'en':'id')}catch{};tip()});
/* phones: the share sheet; otherwise the WhatsApp link */
all('[data-share]').forEach(x=>x.onclick=e=>{if(!navigator.share||!matchMedia('(pointer:coarse)').matches)return;e.preventDefault();navigator.share({title:'RideComp',text:x.lang==='en'?'Turn an Android phone into a bike computer. Free, no ads, no account.':'Ubah HP Android jadi bike computer. Gratis, tanpa iklan, tanpa akun.',url:'https://ridecomp.ai.id'}).catch(q=>{if(q.name!=='AbortError')location.href=x.href})});

/* links from posts open inside other apps, which often block APK downloads */
const ua=navigator.userAgent, ios=/iPhone|iPad|iPod/.test(ua), inapp=/Instagram|FBAN|FBAV|FB_IAB|Threads|musical_ly|TikTok|BytedanceWebview|Line\//i.test(ua);
function tip(){
  const t=ios?(en()?'RideComp is for Android phones only. Open this page on an Android phone to install it.':'RideComp hanya untuk HP Android. Buka halaman ini di HP Android untuk memasangnya.')
   :inapp?(en()?'Download not starting? Tap the ⋮ menu and open this page in Chrome.':'Unduhan tidak mulai? Ketuk menu ⋮, lalu buka halaman ini di Chrome.'):'';
  all('[data-tip]').forEach(x=>{x.textContent=t;x.classList.toggle('on',!!t)});
}
tip();
/* on a phone the download starts on the guide, which stays open behind it (install.js). In-app browsers have the tip instead */
const GUIDE=!!$('guide');
all('[data-apk],[data-apk64],[data-apk32]').forEach(x=>x.addEventListener('click',e=>{if(GUIDE||inapp||!/Android/i.test(ua))return;try{sessionStorage.setItem('apk',x.href)}catch{return}e.preventDefault();location.href='pasang/#2'}));

/* Releases: the buttons, the figures and the changelog all come from here.
   releases.js is rewritten after every release (scripts/update-site-releases.sh); GitHub itself is asked as well, for the minutes in between. */
let logSig='';
const REPO='https://github.com/wahyurama-creator/Ridecomp/';
function notes(md){
  const out={new:{id:[],en:[]},fix:{id:[],en:[]}}; let into=null;
  const clean=s=>s.replace(/\[([^\]]+)\]\([^)]*\)/g,'$1').replace(/\*\*|`/g,'').trim();
  for(const l of (md||'').split(/\r?\n/)){
    if(l.startsWith('#')){const h=l.replace(/^#+\s*/,'');into=!l.startsWith('## ')?null:/^what.s new/i.test(h)?out.new.en:/^fixes/i.test(h)?out.fix.en:/^perbaikan/i.test(h)?out.fix.id:/^(yang baru|baru|perubahan|isi)\b/i.test(h)?out.new.id:null;continue}
    if(!into)continue;
    if(/^[-*] /.test(l)){const m=/^\*\*(.+?)\*\*\s*:?\s*(.*)$/.exec(l.slice(2).trim());into.push(m?[clean(m[1]).replace(/[.:]$/,''),clean(m[2])]:['',clean(l.slice(2))])}
    else if(/^\s+[-*] /.test(l)&&into.length){const x=into[into.length-1];x[1]=(x[1]+' '+clean(l.replace(/^\s+[-*] /,''))).trim()}
  }
  return out;
}
const el=(tag,cls,...kids)=>{const e=document.createElement(tag);if(cls)e.className=cls;e.append(...kids);return e},
 two=(id,eng)=>[['id',id],['en',eng]].map(([l,t])=>{const s=el('span','',t);s.lang=l;return s}),
 day=(iso,loc)=>new Date(iso).toLocaleDateString(loc,{day:'numeric',month:'long',year:'numeric',timeZone:'Asia/Jakarta'});
function version(r,first){
  const n=notes(r.body), d=el('details','ver-log'), v=r.tag_name.slice(1), hint=[...n.new.id,...n.fix.id].slice(0,2).map(x=>x[0]||x[1]).join(', '), hintEn=[...n.new.en,...n.fix.en].slice(0,2).map(x=>x[0]||x[1]).join(', ');
  d.open=first;
  const h=el('span','h',el('b','',v),el('span','d',...two(day(r.published_at,'id'),day(r.published_at,'en'))));
  if(first)h.append(el('span','tag',...two('Terbaru','Newest')));
  d.append(el('summary','',el('span','s',h,el('span','hint',...two(hint,hintEn||hint)))));
  for(const [k,a,b] of [['new','Baru','New'],['fix','Perbaikan','Fixed']]){
    if(!n[k].id.length&&!n[k].en.length)continue;
    const g=el('details','grp',el('summary','',el('span','',...two(a,b))));g.open=k==='new'||!n.new.id.length;d.append(g);
    for(const l of ['id','en']){
      const own=n[k][l], ul=el('ul','',...(own.length?own:n[k].id).map(([t,x])=>el('li','',...(t?[el('b','',t)]:[]),...(x?[el('span','',x)]:[]))));
      ul.lang=l; if(l==='en'&&!own.length){const p=el('p','only','These notes are in Indonesian only.');p.lang='en';g.append(p)} g.append(ul);
    }
  }
  return d;
}
function releases(list){
  const key=t=>{const m=/^v(\d+)\.(\d+)\.(\d+)$/.exec(t);return m?m[1]*1e6+m[2]*1e3+ +m[3]:0},
   apk=(r,s)=>(r.assets||[]).find(a=>a.name.endsWith(s)&&a.browser_download_url.startsWith(REPO)),
   ok=(Array.isArray(list)?list:[]).filter(r=>!r.draft&&key(r.tag_name)&&apk(r,'arm64-v8a.apk')&&apk(r,'armeabi-v7a.apk')).sort((a,b)=>key(b.tag_name)-key(a.tag_name)), r=ok[0];
  if(!r)return;
  const set=(mark,a)=>all(mark).forEach(x=>x.href=a.browser_download_url), b=apk(r,'arm64-v8a.apk'),
   a=apk(r,`RideComp-${r.tag_name.slice(1)}.apk`)||b, /* 0.14.0 and older have no file for all phones */
   total=Math.floor(ok.reduce((n,r)=>n+r.assets.reduce((m,x)=>m+(x.name.endsWith('.apk')?x.download_count||0:0),0),0)/100)*100;
  set('[data-apk]',a); set('[data-apk64]',b); set('[data-apk32]',apk(r,'armeabi-v7a.apk'));
  all('[data-ver]').forEach(x=>x.textContent=r.tag_name.slice(1)); all('[data-size]').forEach(x=>x.textContent=Math.round(a.size/1e6));
  if(total>=1000)all('[data-dl]').forEach(x=>x.textContent=total.toLocaleString(x.lang)+'+');
  date=r.published_at.slice(0,10); showDate();
  const sig=JSON.stringify(ok.map(r=>[r.tag_name,r.body])); if(sig===logSig)return; logSig=sig;
  const log=$('log'); if(!log)return;
  const old=ok.slice(4), rows=ok.slice(0,4).map((r,i)=>version(r,!i));
  if(old.length)rows.push(el('details','older',el('summary','',el('span','',...two(`Versi sebelumnya (${old.length})`,`Earlier versions (${old.length})`))),el('div','',...old.map(r=>version(r,false)))));
  log.replaceChildren(...rows); $('baru').hidden=false;
}
releases(window.RELEASES);
fetch('https://api.github.com/repos/wahyurama-creator/Ridecomp/releases?per_page=100').then(r=>r.ok?r.json():Promise.reject()).then(releases).catch(()=>{});


