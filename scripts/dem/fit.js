// Minimal FIT reader: messages as {num, fields}; ignores CRC and developer field values.
const fs=require('fs');
exports.read=f=>{const b=fs.readFileSync(f);if(b.toString('latin1',8,12)!=='.FIT')throw Error('not FIT');
let p=b[0];const end=Math.min(b.length,p+b.readUInt32LE(4)),defs={},out=[];
const sz={0:1,1:1,2:1,3:2,4:2,5:4,6:4,7:1,8:4,9:8,10:1,11:2,12:4,13:1,14:8,15:8,16:8};
while(p<end){const h=b[p++];const comp=h&128,l=comp?(h>>5)&3:h&15;
if(!comp&&h&64){p++;const be=b[p++]===1,num=be?b.readUInt16BE(p):b.readUInt16LE(p);p+=2;const n=b[p++],fl=[];for(let i=0;i<n;i++,p+=3)fl.push([b[p],b[p+1],b[p+2]&31]);let dev=0;if(h&32){const m=b[p++];for(let i=0;i<m;i++,p+=3)dev+=b[p+1]}defs[l]={be,num,fl,dev};continue}
const d=defs[l];if(!d)throw Error('undefined local '+l+' at '+p);const o={};
for(const[id,s,t]of d.fl){const u=sz[t]||1;if(t===7)o[id]=b.toString('utf8',p,p+s).replace(/\0.*$/s,'');else if(s===u){let v,e=d.be?'BE':'LE';
if(t===1)v=b.readInt8(p);else if(u===1)v=b[p];else if(t===3)v=b['readInt16'+e](p);else if(u===2)v=b['readUInt16'+e](p);else if(t===5)v=b['readInt32'+e](p);else if(t===8)v=b['readFloat'+e](p);else if(u===4)v=b['readUInt32'+e](p);
const inv={1:127,3:32767,5:2147483647}[t]??(u===1?255:u===2?65535:4294967295);if(v!==undefined&&v!==inv)o[id]=v}p+=s}p+=d.dev;out.push({num:d.num,f:o})}return out};
