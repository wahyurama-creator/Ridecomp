
/* the guide: a small phone plays the six steps, over and over. It rests while it is off screen */
{const L=(id,e)=>en()?e:id,sc=$('sc'),rd=$('rd'),steps=all('#st button'),G=(d,s)=>`<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.400" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${d}"/></svg>`;
const logo=s=>`<img src="../icon.svg" alt="" width="${s}" height="${s}" style="border-radius:${s*.27}px">`,DOWN='M12 4v11M7 10.500l5 5 5-5M5 20h14',size=()=>all('[data-size]')[0].textContent;
const web=()=>`<div class="web"><div class="url"><p>${G('M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 0 1 7 0v3',12)}ridecomp.ai.id</p></div><h4>${L('HP Android kamu jadi bike computer','Your Android phone is now a bike computer')}</h4><span class="dl"><i>${G(DOWN,18)}</i>${L('Unduh APK gratis','Download free APK')}</span><div class="ph2">10.24<div style="margin-top:20px">${logo(52).replace('style="','style="margin:auto;')}</div></div></div>`;
const dlg=(y,t,p,a,b,pic='')=>`${web()}<div class="dim"></div><div><div class="dlg" style="top:${y}px"><h5>${pic}${t}</h5>${p?`<p>${p}</p>`:''}<div><b>${a}</b><b>${b}</b></div></div></div>`;
/* [step, screen, where the finger taps, seconds] */
const SC=[[0,web,()=>en()?[105,232]:[105,202],3.6],
 [1,()=>dlg(168,L('File mungkin berbahaya','File might be harmful'),L('Ingin tetap mendownload RideComp?','Do you want to download RideComp anyway?'),L('Batal','Cancel'),L('Tetap download','Download anyway')),0,3.6],
 [2,()=>`${web()}<div><div class="ban">${G('M5 12l4 4L18 7M5 20h14',22)}<span>${L('1 download selesai','1 download complete')}<small>RideComp, ${size()} MB</small></span><b>${L('Buka','Open')}</b></div></div>`,0,3.4],
 [3,()=>dlg(150,'Chrome',L('Demi keamanan, ponsel Anda saat ini tidak diizinkan menginstal aplikasi yang tidak dikenal dari sumber ini.','For your security, your phone currently isn’t allowed to install unknown apps from this source.'),L('Batal','Cancel'),L('Setelan','Settings')),0,3.8],
 [3,()=>`<div class="set">${G('M15 5l-7 7 7 7',22)}<h5>${L('Instal aplikasi yang tidak dikenal','Install unknown apps')}</h5><p><b>C</b>Chrome</p><div><span>${L('Izinkan dari sumber ini','Allow from this source')}</span><i></i></div></div>`,0,3.8],
 [4,()=>dlg(182,L('Instal aplikasi ini?','Install this app?'),'',L('Batal','Cancel'),L('Instal','Install'),logo(34)),0,3.2],
 [4,()=>`${web()}<div class="dim"></div><div><div class="dlg" style="top:196px"><h5>${logo(34)}${L('Menginstal','Installing')}</h5><span class="pr"><i></i></span></div></div>`,null,1.8],
 [5,()=>dlg(182,L('Aplikasi diinstal','App installed'),'',L('Selesai','Done'),L('Buka','Open'),logo(34)),0,3.2],
 [5,()=>`<div class="ride2"><p>${L('Kecepatan','Speed')}<b>${L('24,6','24.6')}</b></p><p>${L('Jarak','Distance')}<b>${L('18,4','18.4')}</b></p><p>${L('Waktu bergerak','Moving time')}<b>46:12</b></p><p>${L('Tanjakan','Ascent')}<b>212</b></p><p>${L('Rata-rata','Average')}<b>${L('23,9','23.9')}</b></p><u>PAUSE</u><u>LAP</u></div>`,null,3.6]];
rd.innerHTML=steps.map((b,i)=>`<button type="button" aria-label="${i+1}: ${b.querySelector('b').textContent}"><i></i></button>`).join('');
const dashes=all('#rd i');let now=0,play=!still,seen=true,jobs=[];
const later=(s,f)=>jobs.push(setTimeout(f,s*1000)),from=n=>SC.findIndex(x=>x[0]===n);
/* the finger finds its button by itself, in either language, once the dialog stands still */
const target=([,,at])=>{if(at)return at();const e=sc.querySelector('.set i,.ban b,.dlg div b:last-child'),r=e.getBoundingClientRect(),o=sc.getBoundingClientRect(),k=o.width/250;return[(r.x+r.width/2-o.x)/k,(r.y+r.height/2-o.y)/k]};
function show(i){jobs.forEach(clearTimeout);jobs=[];now=i;const x=SC[i],[n,html,at,d]=x,first=from(n),old=$('fg'),begin=old?.style.left?[old.style.left,old.style.top]:['125px','440px'];
  sc.innerHTML=html()+'<span id="fg"></span><i class="cam2"></i>';const f=$('fg'),sw=sc.querySelector('.set i');
  steps.forEach((b,j)=>{b.classList.toggle('on',j===n);b.setAttribute('aria-pressed',j===n)});$('no').textContent=n+1;
  const mine=SC.filter(s=>s[0]===n),all_=mine.reduce((a,s)=>a+s[3],0),gone=SC.slice(first,i).reduce((a,s)=>a+s[3],0);
  dashes.forEach((e,j)=>{e.style.setProperty('--t','0s');e.style.setProperty('--w',(j<n?100:j>n?0:play?gone/all_*100:100)+'%')});
  const aim=()=>{const t=target(x);f.style.left=t[0]+'px';f.style.top=t[1]+'px'};
  [f.style.left,f.style.top]=begin;if(at===null)f.style.opacity=0;
  if(!play){if(at!==null)later(.35,aim);sw?.classList.add('yes');return}
  if(!seen||document.hidden)return;
  later(.05,()=>{const e=dashes[n];e.style.setProperty('--t',d+'s');e.style.setProperty('--w',(gone+d)/all_*100+'%')});
  if(at!==null){later(.9,aim);later(d-1.1,()=>f.classList.add('dn'));later(d-.9,()=>{f.classList.remove('dn');sw?.classList.add('yes')})}
  later(d,()=>show((i+1)%SC.length))}
const step=n=>show(from((n+6)%6)),setPlay=p=>{play=p;B.classList.toggle('stop',!p);show(p?now:from(SC[now][0]))};
steps.forEach((b,i)=>b.onclick=()=>step(i));all('button',rd).forEach((b,i)=>b.onclick=()=>step(i));$('pv').onclick=()=>step(SC[now][0]-1);$('nx').onclick=()=>step(SC[now][0]+1);$('go').onclick=()=>setPlay(!play);
new IntersectionObserver(([e])=>{if(seen===e.isIntersecting)return;seen=e.isIntersecting;show(now)}).observe($('sc'));document.addEventListener('visibilitychange',()=>show(now));onLang.push(()=>show(now));B.classList.toggle('stop',!play);
/* #2: came here by a download button */
step(Math.max(0,(+location.hash.slice(1)||1)-1));
all('[data-apk],[data-apk64],[data-apk32]').forEach(x=>x.addEventListener('click',()=>{step(1);scrollTo({top:0,behavior:still?'auto':'smooth'})}));
let apk=null;try{apk=sessionStorage.getItem('apk');sessionStorage.removeItem('apk')}catch{}
if(apk?.startsWith(REPO)&&apk.endsWith('.apk')){$('dlm').hidden=false;$('dlm').querySelector('a').href=apk;location.href=apk}
}
