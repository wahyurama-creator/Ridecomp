// node index.js <release tag>: writes the app's list of the terrain packs in packs/ (one per province, all 38 needed).
const fs=require('fs'),path=require('path'),crypto=require('crypto'),root=path.join(__dirname,'../..'),tag=process.argv[2];
const read=f=>JSON.parse(fs.readFileSync(path.join(root,f))),{provinces}=read('scripts/maps/provinces.json'),{places}=read('scripts/dem/places.json');
if(!/^elevation-\d{4}-\d{2}$/.test(tag||''))throw Error('usage: node index.js elevation-YYYY-MM');
const regions=provinces.map(p=>{const b=fs.readFileSync(`packs/${p.id}.rcel`),name=`elevation-${p.id}.rcel`;
return{id:`elevation-${p.id}`,name:p.name,bbox:p.bbox,places:places[p.id],files:[{name,url:`https://github.com/wahyurama-creator/Ridecomp/releases/download/${tag}/${name}`,sizeBytes:b.length,sha256:crypto.createHash('sha256').update(b).digest('hex')}]}});
const out=path.join(root,'app/src/main/assets/elevation/regions.json');fs.mkdirSync(path.dirname(out),{recursive:true});
fs.writeFileSync(out,`{"schema":1,"version":"${tag}","regions":[\n${regions.map(r=>JSON.stringify(r)).join(',\n')}\n]}\n`);console.log(out,fs.statSync(out).size+' bytes',regions.length+' provinces',(regions.reduce((s,r)=>s+r.files[0].sizeBytes,0)/1e6).toFixed(0)+' MB in all');
