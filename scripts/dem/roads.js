const {load}=require('./dem.js');const A=load('data/S08_00_E110.tif'),B=load('data/S09_00_E110.tif');
const at=(r,c)=>r<3600?A.a[r*3600+c]:B.a[(r-3600)*3600+c];
const grid=s=>{const m=new Map();return(r,c)=>{const k=r*9999+c;let v=m.get(k);if(v===undefined){v=0;for(let a=0;a<s;a++)for(let b=0;b<s;b++)v+=at(r*s+a,c*s+b);v=Math.round(v/s/s*2)/2;m.set(k,v)}return v}};
const G={30:[1,grid(1)],60:[2,grid(2)]};
function h(la,lo,res){const[s,g]=G[res];const y=(-7-la)*3600/s-(s-1)/2/s,x=(lo-110)*3600/s-(s-1)/2/s,r=Math.floor(y),c=Math.floor(x),f=y-r,e=x-c;return(g(r,c)*(1-e)+g(r,c+1)*e)*(1-f)+(g(r+1,c)*(1-e)+g(r+1,c+1)*e)*f}
console.log('Merapi',h(-7.5407,110.4457,30).toFixed(0),'(±2900)  Tugu Jogja',h(-7.7829,110.3671,30).toFixed(0),'(±113)');
const roads=JSON.parse(require('fs').readFileSync('data/roads.json')).elements;
for(const name of['Parangtritis','Kaliurang']){const pts=roads.filter(w=>w.tags.name==='Jalan '+name&&/^(trunk|primary|secondary|tertiary)$/.test(w.tags.highway)).flatMap(w=>w.geometry.flatMap((p,i,a)=>{if(!i)return[p];const q=a[i-1],n=Math.ceil(Math.hypot((p.lat-q.lat),(p.lon-q.lon))*111000/10);return Array.from({length:n},(_,k)=>({lat:q.lat+(p.lat-q.lat)*(k+1)/n,lon:q.lon+(p.lon-q.lon)*(k+1)/n}))}));
const m=new Map();for(const p of pts){const k=Math.round(p.lat*1e4);(m.get(k)||m.set(k,[]).get(k)).push(p.lon)}
const ks=[...m.keys()].sort((a,b)=>a-b);let last=null;const t=[];for(const k of ks){const l=m.get(k);const o=last===null?l.sort((a,b)=>a-b)[l.length>>1]:l.reduce((b,x)=>Math.abs(x-last)<Math.abs(b-last)?x:b);if(last!==null&&Math.abs(o-last)>.0015)continue;t.push({lat:k/1e4,lon:o});last=o}
let d=[0];for(let i=1;i<t.length;i++)d.push(d[i-1]+Math.hypot(t[i].lat-t[i-1].lat,(t[i].lon-t[i-1].lon)*.99)*111195);
console.log('\n'+name,t.length,'titik',(d.at(-1)/1000).toFixed(1),'km, lat',t[0].lat,'->',t.at(-1).lat);
for(const res of[30,60]){const e=t.map(p=>h(p.lat,p.lon,res));for(const win of[0,100,200]){const s=e.map((_,i)=>{let a=0,n=0;for(let k=i;k>=0&&d[i]-d[k]<=win/2;k--){a+=e[k];n++}for(let k=i+1;k<e.length&&d[k]-d[i]<=win/2;k++){a+=e[k];n++}return a/n});
if(win===100&&res===60)console.log('   profil tiap km: '+t.map((_,i)=>i).filter(i=>i&&Math.floor(d[i]/1000)>Math.floor(d[i-1]/1000)).map(i=>s[i].toFixed(0)).join(' '));const asc=th=>{let lo=s[0],hi=s[0],sum=0,up=false;for(const v of s){if(up){if(v>hi){sum+=v-hi;hi=v}else if(hi-v>=th){up=false;lo=v}}else{if(v<lo)lo=v;else if(v-lo>=th){sum+=v-lo;hi=v;up=true}}}return sum};
console.log(' '+res+' m, rata-rata '+win+' m: selisih ujung '+(s.at(-1)-s[0]).toFixed(0)+' | tanjakan ambang 2/3/5/10 m: '+[2,3,5,10].map(x=>asc(x).toFixed(0)).join(' / '))}}}
