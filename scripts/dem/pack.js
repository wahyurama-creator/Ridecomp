// node pack.js <id>...: terrain packs of provinces (scripts/maps/provinces.json) in packs/<id>.rcel; tiles are cached in data/.
// Format: core/src/main/kotlin/com/ridecomp/core/engine/elevation/ElevationPack.kt
const fs=require('fs'),z=require('zlib'),path=require('path'),{load}=require('./dem.js');
const provinces=JSON.parse(fs.readFileSync(path.join(__dirname,'../maps/provinces.json'))).provinces;
const PER_DEG=1800,BLOCK=256,MARGIN=2,HEADER=24;
// Tile whose north edge is `top` and west edge is `west`, as 1800 x 1800 cells of 0.5 m; null = sea, not in the data set.
const name=(top,west)=>{const s=top-1;return`${s<0?'S':'N'}${String(Math.abs(s)).padStart(2,'0')}_00_${west<0?'W':'E'}${String(Math.abs(west)).padStart(3,'0')}`};
async function tile(top,west){const n=name(top,west),f=`data/${n}.tif`,sea=`data/${n}.sea`;if(fs.existsSync(sea))return null;
if(!fs.existsSync(f)){const id=`Copernicus_DSM_COG_10_${n}_00_DEM`,r=await fetch(`https://copernicus-dem-30m.s3.amazonaws.com/${id}/${id}.tif`);
if(r.status===404){fs.writeFileSync(sea,'');return null}if(!r.ok)throw Error(`${n}: HTTP ${r.status}`);
fs.writeFileSync(f+'.part',Buffer.from(await r.arrayBuffer()));fs.renameSync(f+'.part',f)}
const t=load(f);if(t.W!==3600||t.H!==3600)throw Error(`${n}: ${t.W}x${t.H}`);const o=new Int16Array(PER_DEG*PER_DEG);
for(let r=0;r<PER_DEG;r++)for(let c=0;c<PER_DEG;c++){const i=r*2*3600+c*2,m=(t.a[i]+t.a[i+1]+t.a[i+3600]+t.a[i+3601])/4;if(!(m>-500&&m<9000))throw Error(`${n}: height ${m}`);o[r*PER_DEG+c]=Math.round(m*2)}return o}
async function pack(p){const[minLon,minLat,maxLon,maxLat]=p.bbox;
const r0=Math.floor((90-maxLat)*PER_DEG)-MARGIN,r1=Math.ceil((90-minLat)*PER_DEG)+MARGIN,c0=Math.floor((minLon+180)*PER_DEG)-MARGIN,c1=Math.ceil((maxLon+180)*PER_DEG)+MARGIN,rows=r1-r0,cols=c1-c0;
const tiles=new Map(),blocks=[];
for(let top=r0;top<r1;top+=BLOCK){const d0=Math.floor(top/PER_DEG),d1=Math.floor(Math.min(top+BLOCK-1,r1-1)/PER_DEG);
for(const k of tiles.keys())if(+k.split(',')[0]<d0)tiles.delete(k);
for(let d=d0;d<=d1;d++)for(let e=Math.floor(c0/PER_DEG);e<=Math.floor((c1-1)/PER_DEG);e++)if(!tiles.has(d+','+e))tiles.set(d+','+e,await tile(90-d,e-180));
const at=(r,c)=>{if(r>=r1||c>=c1)return 0;const t=tiles.get(Math.floor(r/PER_DEG)+','+Math.floor(c/PER_DEG));return t?t[r%PER_DEG*PER_DEG+c%PER_DEG]:0};
for(let left=c0;left<c1;left+=BLOCK){const v=new Int16Array(BLOCK*BLOCK);let any=false;for(let y=0;y<BLOCK;y++)for(let x=0;x<BLOCK;x++)if(v[y*BLOCK+x]=at(top+y,left+x))any=true;
if(!any){blocks.push(Buffer.alloc(0));continue}
const o=Buffer.alloc(BLOCK*BLOCK*2);for(let i=0;i<v.length;i++){const x=i%BLOCK,y=i>=BLOCK,l=x?v[i-1]:0,u=y?v[i-BLOCK]:0,d=((v[i]-(x&&y?l+u-v[i-BLOCK-1]:l+u))<<16)>>16,zz=(d<<1)^(d>>31);o[i]=zz&255;o[BLOCK*BLOCK+i]=zz>>8&255}
blocks.push(z.deflateRawSync(o,{level:9}))}}
const h=Buffer.alloc(HEADER+blocks.length*8);h.write('RCEL',0,'latin1');h.writeUInt16BE(1,4);h.writeUInt16BE(BLOCK,6);[r0,rows,c0,cols].forEach((v,i)=>h.writeInt32BE(v,8+i*4));
let off=h.length;blocks.forEach((b,i)=>{h.writeUInt32BE(off,HEADER+i*8);h.writeUInt32BE(b.length,HEADER+i*8+4);off+=b.length});
fs.mkdirSync('packs',{recursive:true});fs.writeFileSync(`packs/${p.id}.rcel`,Buffer.concat([h,...blocks]));console.log(p.id,(off/1e6).toFixed(2)+' MB')}
(async()=>{const ids=process.argv.slice(2);if(!ids.length)throw Error('usage: node pack.js <id>...');for(const id of ids){const p=provinces.find(x=>x.id===id);if(!p)throw Error('unknown province '+id);await pack(p)}})().catch(e=>{console.error(e.message);process.exit(1)});
