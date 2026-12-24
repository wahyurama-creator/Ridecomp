const {load}=require('./dem.js');const A=load('data/S08_00_E110.tif'),B=load('data/S09_00_E110.tif');
const at=(r,c)=>r<3600?A.a[r*3600+c]:B.a[(r-3600)*3600+c];
const grid=s=>{const m=new Map();return(r,c)=>{const k=r*9999+c;let v=m.get(k);if(v===undefined){v=0;for(let a=0;a<s;a++)for(let b=0;b<s;b++)v+=at(r*s+a,c*s+b);v=Math.round(v/s/s*2)/2;m.set(k,v)}return v}};
const G={30:[1,grid(1)],60:[2,grid(2)]};
function h(la,lo,res){const[s,g]=G[res];const y=(-7-la)*3600/s-(s-1)/2/s,x=(lo-110)*3600/s-(s-1)/2/s,r=Math.floor(y),c=Math.floor(x),f=y-r,e=x-c;return(g(r,c)*(1-e)+g(r,c+1)*e)*(1-f)+(g(r+1,c)*(1-e)+g(r+1,c+1)*e)*f}

const el=JSON.parse(require('fs').readFileSync('data/ew.json')).elements;console.log([...new Set(el.map(w=>w.tags.name))].join(', '),'| jembatan:',el.filter(w=>w.tags.bridge).length);
const m=new Map();for(const w of el)w.geometry.forEach((p,i,a)=>{if(!i)return;const q=a[i-1],n=Math.ceil(Math.hypot(p.lat-q.lat,p.lon-q.lon)*11100);for(let k=1;k<=n;k++){const lo=q.lon+(p.lon-q.lon)*k/n,la=q.lat+(p.lat-q.lat)*k/n,key=Math.round(lo*1e4);(m.get(key)||m.set(key,[]).get(key)).push(la)}});
let last=null;const base=[];for(const k of[...m.keys()].sort((a,b)=>a-b)){const l=m.get(k),o=last===null?l[0]:l.reduce((b,x)=>Math.abs(x-last)<Math.abs(b-last)?x:b);if(last!==null&&Math.abs(o-last)>.0015)continue;base.push({lat:o,lon:k/1e4});last=o}
let seed=7;const rnd=()=>{seed=(seed*16807)%2147483647;return seed/2147483647};const gs=()=>Math.sqrt(-2*Math.log(rnd()))*Math.cos(6.2832*rnd());
function run(t,res,win){const d=[0];for(let i=1;i<t.length;i++)d.push(d[i-1]+Math.hypot(base[i].lat-base[i-1].lat,(base[i].lon-base[i-1].lon)*.99)*111195);const e=t.map(p=>h(p.lat,p.lon,res));const s=e.map((_,i)=>{let a=0,n=0;for(let k=i;k>=0&&d[i]-d[k]<=win/2;k--){a+=e[k];n++}for(let k=i+1;k<e.length&&d[k]-d[i]<=win/2;k++){a+=e[k];n++}return a/n});
const asc=th=>{let lo=s[0],hi=s[0],sum=0,up=false;for(const v of s){if(up){if(v>hi){sum+=v-hi;hi=v}else if(hi-v>=th){up=false;lo=v}}else{if(v<lo)lo=v;else if(v-lo>=th){sum+=v-lo;hi=v;up=true}}}return sum};return{s,d,a:[2,3,5].map(x=>asc(x).toFixed(0)).join(' / ')}}
const r=run(base,60,100);console.log((r.d.at(-1)/1000).toFixed(1)+' km, ketinggian '+r.s[0].toFixed(0)+' -> '+r.s.at(-1).toFixed(0)+', tiap 250 m: '+r.s.filter((_,i)=>i&&Math.floor(r.d[i]/250)>Math.floor(r.d[i-1]/250)).map(v=>v.toFixed(0)).join(' '));
for(const res of[30,60])for(const win of[100,200,300])console.log(res+' m, rata-rata '+win+': ambang 2/3/5 = '+run(base,res,win).a);
for(const sd of[5,10]){let x=0,y=0;const j=base.map(p=>{x=.9*x+gs()*sd*.436;y=.9*y+gs()*sd*.436;return{lat:p.lat+x/111195,lon:p.lon+y/111195}});console.log('GPS meleset ±'+sd+' m, 60 m, rata-rata 100: '+run(j,60,100).a)}