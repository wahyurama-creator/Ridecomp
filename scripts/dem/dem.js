const fs=require('fs'),z=require('zlib'),path=require('path');
exports.load=f=>{const b=fs.readFileSync(f);if(b.toString('latin1',0,2)!=='II'||b.readUInt16LE(2)!==42)throw Error('not a classic LE tiff');
let o=b.readUInt32LE(4);const n=b.readUInt16LE(o),t={};for(let i=0;i<n;i++){const e=o+2+i*12,tag=b.readUInt16LE(e),ty=b.readUInt16LE(e+2),c=b.readUInt32LE(e+4),sz={1:1,2:1,3:2,4:4,5:8,12:8}[ty]||1;let p=c*sz>4?b.readUInt32LE(e+8):e+8;const v=[];for(let k=0;k<c;k++,p+=sz)v.push(ty===3?b.readUInt16LE(p):ty===4?b.readUInt32LE(p):ty===12?b.readDoubleLE(p):b[p]);t[tag]=v}
const W=t[256][0],H=t[257][0],TW=t[322][0],TH=t[323][0],comp=t[259][0],pred=(t[317]||[1])[0];
const a=new Float32Array(W*H),ax=Math.ceil(W/TW);t[324].forEach((off,i)=>{const r=z.inflateSync(b.subarray(off,off+t[325][i])),tx=i%ax*TW,ty=Math.floor(i/ax)*TH,rb=TW*4,row=Buffer.alloc(rb);
for(let y=0;y<TH&&ty+y<H;y++){const s=r.subarray(y*rb,(y+1)*rb);if(pred===3){for(let k=1;k<rb;k++)s[k]=(s[k]+s[k-1])&255;for(let x=0;x<TW;x++)for(let k=0;k<4;k++)row[x*4+3-k]=s[k*TW+x]}else if(pred===1)s.copy(row);else throw Error('predictor '+pred);
for(let x=0;x<TW&&tx+x<W;x++)a[(ty+y)*W+tx+x]=row.readFloatLE(x*4)}});
return{W,H,a,comp,pred,scale:t[33550],tie:t[33922]}};
// File of the tile whose north edge is `top` and west edge is `west`, downloaded to `dir` once; null = sea, not in the data set.
exports.tile=async(top,west,dir)=>{const s=top-1,n=`${s<0?'S':'N'}${String(Math.abs(s)).padStart(2,'0')}_00_${west<0?'W':'E'}${String(Math.abs(west)).padStart(3,'0')}`,f=path.join(dir,n+'.tif'),sea=path.join(dir,n+'.sea');
if(fs.existsSync(sea))return null;if(fs.existsSync(f))return f;
const id=`Copernicus_DSM_COG_10_${n}_00_DEM`,r=await fetch(`https://copernicus-dem-30m.s3.amazonaws.com/${id}/${id}.tif`);
if(r.status===404){fs.writeFileSync(sea,'');return null}if(!r.ok)throw Error(`${n}: HTTP ${r.status}`);
fs.writeFileSync(f+'.part',Buffer.from(await r.arrayBuffer()));fs.renameSync(f+'.part',f);return f};
