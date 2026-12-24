// node ride.js <ride.fit> [km awal] [km akhir]; petak bujur 110 di data/S07.tif dst.
const {load}=require('./dem.js'),{read}=require('./fit.js');
const T={};
// global integer pixel grid: row from equator southwards, col from lon 110
const px=(r,c)=>{const n=Math.floor(r/3600)+1;const t=T[n]??=load(`data/S${String(n).padStart(2,'0')}.tif`);return t.a[(r%3600)*3600+c]};
const grid=s=>{const m=new Map();return(r,c)=>{const k=r*9999+c;let v=m.get(k);if(v===undefined){v=0;for(let a=0;a<s;a++)for(let b=0;b<s;b++)v+=px(r*s+a,c*s+b);v=Math.round(v/s/s*2)/2;m.set(k,v)}return v}};
const G={30:[1,grid(1)],60:[2,grid(2)]};
function h(la,lo,res){const[s,g]=G[res];const y=-la*3600/s-(s-1)/2/s,x=(lo-110)*3600/s-(s-1)/2/s,r=Math.floor(y),c=Math.floor(x),f=y-r,e=x-c;return(g(r,c)*(1-e)+g(r,c+1)*e)*(1-f)+(g(r+1,c)*(1-e)+g(r+1,c+1)*e)*f}
const R=read(process.argv[2]).filter(x=>x.num===20).map(x=>x.f).filter(f=>f[0]!==undefined&&f[1]!==undefined);
const deg=v=>v*180/2**31;let p=R.map(f=>({la:deg(f[0]),lo:deg(f[1]),al:(f[78]??f[2])/5-500,t:f[253],fd:f[5]/100}));
const D=(a,b)=>Math.hypot(a.la-b.la,(a.lo-b.lo)*Math.cos(a.la*Math.PI/180))*111195;
// skip points while standing (<3 m)
const q=[p[0]];for(const x of p)if(D(x,q.at(-1))>=3)q.push(x);p=q;
const d=[0];for(let i=1;i<p.length;i++)d.push(d[i-1]+D(p[i],p[i-1]));
const smooth=(e,win)=>e.map((_,i)=>{let a=0,n=0;for(let k=i;k>=0&&d[i]-d[k]<=win/2;k--){a+=e[k];n++}for(let k=i+1;k<e.length&&d[k]-d[i]<=win/2;k++){a+=e[k];n++}return a/n});
const asc=(s,th)=>{let lo=s[0],hi=s[0],sum=0,up=false;for(const v of s){if(up){if(v>hi){sum+=v-hi;hi=v}else if(hi-v>=th){up=false;lo=v}}else{if(v<lo)lo=v;else if(v-lo>=th){sum+=v-lo;hi=v;up=true}}}return sum};
const row=(n,s)=>console.log(n.padEnd(34),[2,3,5,10].map(t=>asc(s,t).toFixed(0)).join(' / '),' rentang',Math.min(...s).toFixed(0)+'..'+Math.max(...s).toFixed(0),' awal/akhir',s[0].toFixed(0)+'/'+s.at(-1).toFixed(0));
console.log('titik',p.length,'jarak',(d.at(-1)/1000).toFixed(2),'km; tanjakan pada ambang 2/3/5/10 m');
const al=p.map(x=>x.al);row('Altitude di file, mentah',al);row('Altitude di file, rata2 100 m',smooth(al,100));
for(const res of[30,60])for(const w of[0,100,200,300])row(`DEM ${res} m, rata2 ${w} m`,smooth(p.map(x=>h(x.la,x.lo,res)),w));
const e=smooth(p.map(x=>h(x.la,x.lo,60)),100),a=smooth(al,100),df=a.map((v,i)=>v-e[i]).sort((x,y)=>x-y),qn=x=>df[Math.floor(x*(df.length-1))].toFixed(1);
console.log('beda file - DEM: median',qn(.5),' 5%..95%',qn(.05),'..',qn(.95));
const cut=(s,a,b)=>s.filter((_,i)=>d[i]>=a*1000&&d[i]<b*1000),part=process.argv.slice(3).map(Number);
if(part.length===2){console.log(`km ${part[0]}-${part[1]}, ambang 2/3/5/10 m`);const f=(n,s)=>console.log('  '+n.padEnd(26),[2,3,5,10].map(t=>asc(cut(s,...part),t).toFixed(0)).join(' / '));f('file',al);for(const res of[30,60])for(const w of[100,200,300])f(`DEM ${res} rata2 ${w}`,smooth(p.map(x=>h(x.la,x.lo,res)),w))}
// position error sensitivity
let sd=7;const rnd=()=>{sd=(sd*16807)%2147483647;return sd/2147483647},gs=()=>Math.sqrt(-2*Math.log(rnd()))*Math.cos(6.2832*rnd());
console.log('== GPS digeser, DEM 60 rata2 200, seluruh ride (5 percobaan tiap baris)');for(const m of[5,10,20]){const o=[];for(let k=0;k<5;k++){let x=0,y=0;const e=p.map(q=>{x=.98*x+gs()*m*.2;y=.98*y+gs()*m*.2;return h(q.la+x/111195,q.lo+y/110400,60)});o.push([3,5].map(t=>asc(smooth(e,200),t).toFixed(0)).join('/'))}console.log(' ±'+m+' m, ambang 3/5:',o.join('  '))}
