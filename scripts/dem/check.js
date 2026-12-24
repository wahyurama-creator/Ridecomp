// node check.js [id]...: checks packs/<id>.rcel (default: all) against the source, value by value, and the tiles in data/ against the server.
// Only tiles these packs use are checked. Exit code 1 when anything differs. Run it before deleting data/.
const fs=require('fs'),z=require('zlib'),path=require('path'),crypto=require('crypto'),{load}=require('./dem.js');
const provinces=JSON.parse(fs.readFileSync(path.join(__dirname,'../maps/provinces.json'))).provinces;
const HOST='https://copernicus-dem-30m.s3.amazonaws.com/',N=1800,BLOCK=256;
const name=(d,e)=>{const s=89-d,w=e-180;return`${s<0?'S':'N'}${String(Math.abs(s)).padStart(2,'0')}_00_${w<0?'W':'E'}${String(Math.abs(w)).padStart(3,'0')}`};
const id=n=>`Copernicus_DSM_COG_10_${n}_00_DEM`,used=new Set();let bad=0;const fail=m=>{bad++;console.log('SALAH '+m)};
const get=async(u,o)=>{for(let i=0;;i++)try{const r=await fetch(u,o);if(r.status>=500)throw Error('HTTP '+r.status);return r}catch(e){if(i===5)throw e;await new Promise(r=>setTimeout(r,3000))}};
function tile(n){used.add(n);if(fs.existsSync(`data/${n}.sea`))return null;return load(`data/${n}.tif`).a}
function pack(file){const b=fs.readFileSync(`packs/${file}.rcel`),[r0,rows,c0,cols]=[8,12,16,20].map(i=>b.readInt32BE(i));
if(b.toString('latin1',0,4)!=='RCEL'||b.readUInt16BE(4)!==1||b.readUInt16BE(6)!==BLOCK)return fail(file+': header');
const p=provinces.find(x=>x.id===file).bbox;if(90-r0/N<p[3]||90-(r0+rows)/N>p[1]||c0/N-180>p[0]||(c0+cols)/N-180<p[2])return fail(file+': does not cover the province');
const bc=Math.ceil(cols/BLOCK),br=Math.ceil(rows/BLOCK),grid=new Int16Array(rows*cols);let end=24+br*bc*8;
for(let i=0;i<br*bc;i++){const off=b.readUInt32BE(24+i*8),len=b.readUInt32BE(28+i*8);if(off!==end)return fail(`${file}: block ${i} offset`);end+=len;if(!len)continue;
const raw=z.inflateRawSync(b.subarray(off,off+len));if(raw.length!==BLOCK*BLOCK*2)return fail(`${file}: block ${i} size`);
const v=new Int16Array(BLOCK*BLOCK);for(let k=0;k<v.length;k++){const q=raw[k]|raw[v.length+k]<<8,l=k%BLOCK?v[k-1]:0,u=k>=BLOCK?v[k-BLOCK]:0;v[k]=(q>>>1^-(q&1))+l+u-(k%BLOCK&&k>=BLOCK?v[k-BLOCK-1]:0)}
const top=(i/bc|0)*BLOCK,left=i%bc*BLOCK;for(let y=0;y<BLOCK&&top+y<rows;y++)for(let x=0;x<BLOCK&&left+x<cols;x++)grid[(top+y)*cols+left+x]=v[y*BLOCK+x]}
if(end!==b.length)return fail(`${file}: ${b.length} bytes, expected ${end}`);
let wrong=0,max=-1e9;for(let d=Math.floor(r0/N);d*N<r0+rows;d++)for(let e=Math.floor(c0/N);e*N<c0+cols;e++){const a=tile(name(d,e));
for(let r=Math.max(r0,d*N);r<Math.min(r0+rows,(d+1)*N);r++)for(let c=Math.max(c0,e*N);c<Math.min(c0+cols,(e+1)*N);c++){const g=grid[(r-r0)*cols+c-c0]/2;if(g>max)max=g;
const i=(r-d*N)*2*3600+(c-e*N)*2,m=a?(a[i]+a[i+1]+a[i+3600]+a[i+3601])/4:0;if(!(Math.abs(g-m)<=.2501))wrong++}}
if(wrong)fail(`${file}: ${wrong} values`);else console.log(`ok ${file}: ${rows*cols} values, highest ${max} m, sha256 ${crypto.createHash('sha256').update(b).digest('hex')}`)}
(async()=>{const ids=process.argv.slice(2);for(const f of ids.length?ids:fs.readdirSync('packs').filter(f=>f.endsWith('.rcel')).map(f=>f.slice(0,-5)))try{pack(f)}catch(e){fail(`${f}: ${e.message}`)}
const r=await get(HOST+'tileList.txt');if(!r.ok)throw Error('tileList.txt: HTTP '+r.status);const known=new Set((await r.text()).split(/\s+/));let md5=0,size=0,sea=0;
for(const n of used){if(fs.existsSync(`data/${n}.sea`)){if(known.has(id(n)))fail(n+': marked as sea, but the server has it');else sea++;continue}
const h=await get(`${HOST}${id(n)}/${id(n)}.tif`,{method:'HEAD'}),tag=(h.headers.get('etag')||'').replace(/"/g,''),b=fs.readFileSync(`data/${n}.tif`);
if(!h.ok||+h.headers.get('content-length')!==b.length)fail(n+': size differs from the server');else if(/^[0-9a-f]{32}$/.test(tag)){if(crypto.createHash('md5').update(b).digest('hex')===tag)md5++;else fail(n+': MD5 differs from the server')}else size++}
console.log(`tiles: ${md5} same MD5 as the server, ${size} same size only, ${sea} sea. ${bad?bad+' FAULTS':'No faults'}`);process.exit(bad?1:0)})().catch(e=>{console.error(e.message);process.exit(1)});
