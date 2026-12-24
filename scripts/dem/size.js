const z=require('zlib'),{load}=require('./dem.js');const A=load('data/S08_00_E110.tif'),B=load('data/S09_00_E110.tif');
console.log(A.W,A.H,'comp',A.comp,'pred',A.pred,'tie',A.tie.slice(3,5));let mn=1e9,mx=-1e9;for(const v of A.a){if(v<mn)mn=v;if(v>mx)mx=v}console.log('min/max',mn,mx);
const at=(r,c)=>r<3600?A.a[r*3600+c]:B.a[(r-3600)*3600+c];
// DIY bounding box: lat -7.54..-8.21, lon 110.00..110.84
const r0=Math.round(.54*3600),r1=Math.round(1.21*3600),c0=0,c1=Math.round(.84*3600);
function pack(step,q){let tot=0;const h=Math.floor((r1-r0)/step),w=Math.floor((c1-c0)/step),T=256;const g=(i,j)=>{let s=0;for(let a=0;a<step;a++)for(let b=0;b<step;b++)s+=at(r0+i*step+a,c0+j*step+b);return Math.round(s/step/step/q)};
for(let ty=0;ty<h;ty+=T)for(let tx=0;tx<w;tx+=T){const o=Buffer.alloc(T*T*2);let k=0;const v=[];for(let y=0;y<T;y++)for(let x=0;x<T;x++)v.push(ty+y<h&&tx+x<w?g(ty+y,tx+x):0);
for(let y=0;y<T;y++)for(let x=0;x<T;x++){const p=x?v[y*T+x-1]+(y?v[(y-1)*T+x]-v[(y-1)*T+x-1]:0):y?v[(y-1)*T]:0;const d=((v[y*T+x]-p)<<16>>16);const zz=(d<<1)^(d>>31);o[k]=zz&255;o[T*T+k]=zz>>8&255;k++}tot+=z.deflateRawSync(o,{level:9}).length}return tot}
for(const s of[1,2,3])for(const q of[1,.5,.25])console.log((s*30)+' m, step '+q+' m: '+(pack(s,q)/1e6).toFixed(1)+' MB');
