
/* the bar that comes in below the opening, and the pictures that drift along */
const wide=matchMedia('(min-width:861px)'),drift=all('[data-drift]');
function onScroll(){const h=document.querySelector('.hero .cta').getBoundingClientRect(),g=$('unduh').getBoundingClientRect();$('bar').classList.toggle('on',h.bottom<0);$('bar').classList.toggle('end',g.top<=innerHeight*.75);
  if(!still)for(const f of drift)f.style.transform=wide.matches?`translateY(${((f.parentNode.getBoundingClientRect().top+300-innerHeight/2)/innerHeight*+f.dataset.drift*2).toFixed(1)}px)`:''}
addEventListener('scroll',onScroll,{passive:true});onScroll();

/* the 3D bike further down starts at the first scroll or touch, or when the page has been open for a while */
let GX;{let on=false;const go=()=>{if(on)return;on=true;start3d()};for(const e of['scroll','pointerdown','wheel','touchstart','keydown'])addEventListener(e,go,{once:true,passive:true});addEventListener('load',()=>setTimeout(()=>self.requestIdleCallback?requestIdleCallback(go,{timeout:2000}):go(),7000))}
