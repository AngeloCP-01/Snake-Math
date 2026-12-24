// Draws a board, its living ground and a snake. Mockup of ideas for the app, not app code. Units are cells.
const SKINS={ // edge to middle, then the pattern colours
LEAFY:{c:['#769F0F','#8ABA16','#97C918','#A2D41B'],line:'#35520A',price:0},
BERRY:{c:['#1C58A0','#2A71C2','#3987DB','#4F9DEC'],line:'#0D2F5C',price:100},
TIGER:{c:['#C7650C','#E07A15','#F08F25','#FAA540'],line:'#4A2204',price:150},
LOLLY:{c:['#D2457D','#E65B93','#F272A7','#F98DBB'],line:'#6E1B3E',price:200},
CORAL:{c:['#A01C22','#BE282B','#D63A36','#E34E46'],line:'#3C0709',price:300},
GALAXY:{c:['#2A1760','#38217C','#472C97','#5838B0'],line:'#120833',price:400}};
const BOARDS={GRASS:{frame:'#8BD450',price:0,fade:3},SNOW:{frame:'#9CCBEA',price:100,fade:5},DESERT:{frame:'#F0B95A',price:150,fade:5},NIGHT:{frame:'#7C7FDB',price:200,fade:2.6},CANDY:{frame:'#F28AB8',price:250,fade:3.5},STONE:{frame:'#9AA9B3',price:300,fade:3}};
const SPEED=1000/240;
const rng=s=>()=>{s=(s+0x6D2B79F5)|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
const HEADS={};let ART={};
const loadImg=src=>new Promise((ok,no)=>{const i=new Image;i.onload=()=>ok(i);i.onerror=no;i.src=src});
const COINS='<ellipse cx=".02" cy=".34" rx=".3" ry=".09" fill="#000" opacity=".25"/><circle r=".36" fill="#C98A12"/><circle cy="-.03" r=".34" fill="#F7D548"/><circle cy="-.03" r=".25" fill="none" stroke="#DCA41E" stroke-width=".045"/><path d="M-.12 .1C-.16-.12 .02-.2 .15-.19C.17-.03 .08 .13-.12 .1Z" fill="#C98A12"/><path d="M-.2-.2Q-.12-.29 0-.3" stroke="#FFF1A8" stroke-width=".05" fill="none" stroke-linecap="round"/>';
async function loadArt(){
 for(const[n,s]of[...Object.entries(FRUIT),['coin',COINS]])ART[n]=await loadImg('data:image/svg+xml,'+encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="240" height="240" viewBox="-.6 -.6 1.2 1.2">${s}</svg>`));
 const src=await loadImg(HEADSRC);for(const k in SKINS)HEADS[k]=head(src,k)}
function head(src,k){const c=document.createElement('canvas');c.width=360;c.height=362;const x=c.getContext('2d',{willReadFrequently:true});x.drawImage(src,0,0);
 const S=SKINS[k];let d=x.getImageData(0,0,360,362),p=d.data;const clean=i=>{const X=i/4%360,Y=(i/4/360)|0;return Y<75||Y>302||X<14};
 for(let i=0;i<p.length;i+=4)if(clean(i))p[i+3]=0;x.putImageData(d,0,0);
 if(k!=='LEAFY'){x.globalCompositeOperation='source-atop';x.fillStyle='#A6DA12';for(const[a,b,r,s,t]of[[114,101,30,17,0],[66,163,37,29,-.7],[107,226,31,24,-.3]]){x.beginPath();x.ellipse(a,b,r,s,t,0,7);x.fill()}
  d=x.getImageData(0,0,360,362);p=d.data;const n=parseInt(S.c[3].slice(1),16),T=[n>>16,n>>8&255,n&255];
  for(let i=0;i<p.length;i+=4){if(!p[i+3])continue;const X=i/4%360,Y=(i/4/360)|0;if([[194,131],[194,247]].some(e=>((X-e[0])/35)**2+((Y-e[1])/30)**2<1))continue;
   const r=p[i],g=p[i+1],b=p[i+2],M=Math.max(r,g,b),m=Math.min(r,g,b);if(M===m)continue;let h=M===r?((g-b)/(M-m))%6:M===g?(b-r)/(M-m)+2:(r-g)/(M-m)+4;h*=60;if(h<61||h>150||(M-m)/M<.3)continue;
   const w=Math.min(1,(h-61)/9),v=M/218;for(let j=0;j<3;j++)p[i+j]=p[i+j]*(1-w)+Math.min(255,T[j]*v)*w}
  x.putImageData(d,0,0);x.lineWidth=17;x.lineCap='round';
  const L=(col,a,b,q,e,w)=>{x.strokeStyle=col;x.lineWidth=w||15;x.beginPath();x.moveTo(a,b);x.lineTo(q,e);x.stroke()};
  if(k==='TIGER'){for(const a of[62,100,138]){L('#3B1D08',a,78,a+8,128,13);L('#3B1D08',a,300,a+8,250,13)}L('#3B1D08',128,189,150,189,10)}
  if(k==='LOLLY')for(const a of[30,80,130])L('#FFF3F8',a,310,a+62,68,20);
  if(k==='CORAL'){L('#F7D548',104,70,104,310,58);L('#1D1414',104,70,104,310,32)}
  if(k==='BERRY'){x.fillStyle='#BFE3FF';x.beginPath();x.moveTo(60,189);x.lineTo(100,150);x.lineTo(140,189);x.lineTo(100,228);x.fill();x.fillStyle='#1C58A0';x.beginPath();x.moveTo(80,189);x.lineTo(100,169);x.lineTo(120,189);x.lineTo(100,209);x.fill()}
  if(k==='GALAXY'){for(const[a,b,r]of[[70,130,7],[110,180,11],[80,235,8],[140,115,6],[136,255,6],[50,180,5]])star(x,a,b,r,'#FFE9A0')}}
 // The neck fades into the body.
 x.globalCompositeOperation='destination-in';const g=x.createLinearGradient(14,0,150,0);g.addColorStop(0,'rgba(0,0,0,0)');g.addColorStop(1,'#000');x.fillStyle=g;x.fillRect(0,0,360,362);return c}
function star(x,a,b,r,c){x.fillStyle=c;x.beginPath();for(let i=0;i<8;i++){const q=i*Math.PI/4,R=i%2?r*.36:r;x.lineTo(a+Math.sin(q)*R,b-Math.cos(q)*R)}x.fill()}
// A route through cell centres with round corners, as points .05 apart. Closed routes loop.
function route(cs,closed){const P=[],n=cs.length,D=(a,b)=>[Math.sign(b[0]-a[0]),Math.sign(b[1]-a[1])];const raw=[];
 for(let i=0;i<n;i++){const a=cs[(i+n-1)%n],b=cs[i],c=cs[(i+1)%n];if(!closed&&(i===0||i===n-1)){raw.push(b);continue}
  const u=D(a,b),v=D(b,c),e=[b[0]-u[0]*.5,b[1]-u[1]*.5],f=[b[0]+v[0]*.5,b[1]+v[1]*.5];for(let t=0;t<=12;t++){const q=t/12,o=1-q;raw.push([o*o*e[0]+2*o*q*b[0]+q*q*f[0],o*o*e[1]+2*o*q*b[1]+q*q*f[1]])}}
 if(closed)raw.push(raw[0]);let left=0;for(let i=1;i<raw.length;i++){const[a,b]=[raw[i-1],raw[i]],l=Math.hypot(b[0]-a[0],b[1]-a[1]);if(!l)continue;let s=left;for(;s<l;s+=.05)P.push([a[0]+(b[0]-a[0])*s/l,a[1]+(b[1]-a[1])*s/l,Math.atan2(b[1]-a[1],b[0]-a[0])]);left=s-l}
 return P}
class Scene{
 constructor(cv,o){Object.assign(this,{w:12,h:16,len:8,seed:7,fruits:[],start:0,wind:1},o);this.cv=cv;this.R=route(o.path,o.closed);this.mouth=0;this.bumps=[];this.fruits=this.fruits.map(f=>Array.isArray(f)?{n:f[0],x:f[1],y:f[2],k:f[3]||1.2,age:9}:{k:1.25,age:9,...f});this.s=o.closed?this.start:this.R.length*.05-.05;this.t=0;this.build()}
 at(s){const n=this.R.length;let i=Math.round(s/.05);if(this.closed)return this.R[((i%n)+n)%n];if(i<0){const p=this.R[0];return[p[0]+Math.cos(p[2])*i*.05,p[1]+Math.sin(p[2])*i*.05,p[2]]}return this.R[Math.min(i,n-1)]}
 build(){const r=rng(this.seed),B=this.board,W=this.w,H=this.h;this.K=this.cv.width/W;const g=this.ground=document.createElement('canvas');g.width=this.cv.width;g.height=this.cv.height;const x=g.getContext('2d');x.scale(this.K,this.K);
  const blot=(cols,n,a,R0,R1)=>{for(let i=0;i<n;i++){const X=r()*W,Y=r()*H,R=R0+r()*(R1-R0),q=x.createRadialGradient(X,Y,0,X,Y,R),c=cols[i%cols.length];q.addColorStop(0,c+a);q.addColorStop(1,c+'00');x.fillStyle=q;x.fillRect(X-R,Y-R,2*R,2*R)}};
  const fill=c=>{x.fillStyle=c;x.fillRect(0,0,W,H)};const area=W*H/192;this.blades=[];
  const grass=(per,cols,h0,h1,w)=>{for(let j=0;j<H*2;j++)for(let i=0;i<W*2;i++)for(let k=0;k<per;k++)this.blades.push({x:(i+r())/2,y:(j+r())/2+.12,h:h0+r()*(h1-h0),l:(r()-.5)*.22,w:w*(.8+r()*.5),c:cols[(r()*cols.length)|0],f:r()*6.300,p:0,dx:0,dy:0});this.blades.sort((a,b)=>a.y-b.y)};
  if(B==='GRASS'){fill('#27863A');blot(['#38A046','#1D7031'],30*area,'99',1,3);grass(4,['#33993F','#3BA244','#47AF49','#56BC4F','#2C8F3C'],.26,.42,.085);
   for(let i=0;i<9*area;i++){const X=r()*W,Y=r()*H;this.blades.push({x:X,y:Y,flower:['#FFFFFF','#FFE27A','#F3C6E6'][i%3],h:.32,l:0,f:r()*6,p:0,dx:0,dy:0})}this.blades.sort((a,b)=>a.y-b.y)}
  if(B==='SNOW'){fill('#D5E4F1');blot(['#F4FAFF','#BFD5E8'],44*area,'CC',.8,2.6);for(let i=0;i<70*area;i++){x.fillStyle=i%3?'#FFFFFF':'#B4CCE2';x.beginPath();x.arc(r()*W,r()*H,.02+r()*.035,0,7);x.fill()}
   for(let i=0;i<7*area;i++){const X=r()*W,Y=r()*H;x.strokeStyle='#8FA9BF';x.lineWidth=.05;x.lineCap='round';x.beginPath();x.moveTo(X,Y);x.lineTo(X+.05,Y-.3);x.moveTo(X+.03,Y-.14);x.lineTo(X+.17,Y-.26);x.moveTo(X+.02,Y-.1);x.lineTo(X-.12,Y-.2);x.stroke();x.fillStyle='#F6FBFF';x.beginPath();x.ellipse(X+.02,Y+.03,.2,.07,0,0,7);x.fill()}}
  if(B==='DESERT'){fill('#D8A860');blot(['#E6BD7B','#C6924A'],36*area,'AA',1,3);x.lineCap='round';for(let i=0;i<60*area;i++){const X=r()*W,Y=r()*H,L=.5+r()*.9;x.strokeStyle=i%2?'#C3914B88':'#EBC88D99';x.lineWidth=.05;x.beginPath();x.moveTo(X,Y);x.bezierCurveTo(X+L*.3,Y-.14,X+L*.6,Y+.14,X+L,Y);x.stroke()}
   for(let i=0;i<8*area;i++){const X=r()*W,Y=r()*H;x.fillStyle='#A87838';x.beginPath();x.ellipse(X,Y,.12,.08,0,0,7);x.fill();x.fillStyle='#C79A5C';x.beginPath();x.ellipse(X-.01,Y-.02,.1,.055,0,0,7);x.fill()}}
  if(B==='NIGHT'){fill('#141845');blot(['#232A6B','#0D1033'],36*area,'BB',1,3);grass(1,['#212968','#28317A','#1C2359'],.2,.34,.07);this.flies=[...Array(Math.round(16*area)||3)].map(()=>[r()*W,r()*H,r()*6])}
  if(B==='CANDY'){fill('#4B2A1C');blot(['#5E3625','#3B1F14'],34*area,'AA',1,3);const c=['#F28AB8','#8FD9F2','#F7D548','#A6DA24','#FFFFFF'];x.lineCap='round';for(let i=0;i<70*area;i++){const X=r()*W,Y=r()*H,q=r()*3.140;x.strokeStyle=c[i%5]+'88';x.lineWidth=.07;x.beginPath();x.moveTo(X,Y);x.lineTo(X+Math.cos(q)*.17,Y+Math.sin(q)*.17);x.stroke()}}
  if(B==='STONE'){fill('#4C555C');blot(['#5D676F','#3E464C'],40*area,'BB',.8,2.4);for(let i=0;i<46*area;i++){const X=r()*W,Y=r()*H,R=.1+r()*.2;x.fillStyle='#363D42';x.beginPath();x.ellipse(X,Y+.04,R,R*.7,0,0,7);x.fill();x.fillStyle=['#6B767E','#76828A','#616B73'][i%3];x.beginPath();x.ellipse(X,Y,R,R*.68,0,0,7);x.fill()}blot(['#5D8A4A'],9*area,'66',.4,1)}
  this.grid={};this.blades.forEach(b=>{const k=(b.x|0)+','+(b.y|0);(this.grid[k]=this.grid[k]||[]).push(b)});
  // A still picture starts with its trail already behind the snake.
  const pre=this.closed?BOARDS[B].fade*SPEED+this.len:this.R.length*.05;const end=this.s;this.t=-pre/SPEED;for(let s=end-pre;s<end;s+=SPEED/30){this.s=s;this.move(1/30)}this.s=end}
 move(dt){this.t+=dt;if(!this.blades.length)return;const back=dt/BOARDS[this.board].fade;for(const b of this.blades){b.p=Math.max(0,b.p-back);b.front=0;b.under=0}
  for(const f of this.fruits)if(f.age>.2)for(let i=-1;i<2;i++)for(let j=-1;j<2;j++)for(const b of this.grid[(Math.floor(f.x)+i)+','+(Math.floor(f.y+.3)+j)]||[]){const ex=b.x-f.x,ey=(b.y-.1-f.y-.32)*1.400,d=Math.hypot(ex,ey);if(d<.72){const p=d<.42?1:Math.pow(1-(d-.42)/.3,.7)*.95;if(p>=b.p){b.p=p;b.dx=ex/(d||1);b.dy=ey/(d||1)}}}
  for(let u=-.45;u<this.len;u+=.14){const[X,Y,a]=this.at(this.s-u),R=this.rad(this.len-u);if(X<-1||Y<-1)continue;for(let i=-1;i<2;i++)for(let j=-1;j<2;j++){const g=this.grid[(Math.floor(X)+i)+','+(Math.floor(Y)+j)];if(g)for(const b of g){const ex=b.x-X,ey=b.y-.05-Y,d=Math.hypot(ex,ey),edge=R+.32;if(d>edge)continue;
    const p=d<R?1:Math.pow(1-(d-R)/.32,.7)*.9;if(p>=b.p){b.p=p;const n=d||1,m=d<R*.8?.75:.1;b.dx=ex/n*(1-m)+Math.cos(a)*m;b.dy=ey/n*(1-m)+Math.sin(a)*m}if(ey>R*.8)b.front=1;if(d<R*.92)b.under=1}}}}
 gap(f){const L=this.R.length*.05;return((f.s-this.s)%L+L)%L}
 step(dt){this.s+=dt*SPEED;for(const f of this.fruits)f.age+=dt;let near=9;for(const f of this.fruits)if(f.s!==undefined){const L=this.R.length*.05,g=this.gap(f);if(g>L-.5||g<.38){this.bumps.push(-.1);f.s=(f.s+f.hop)%L;const p=this.at(f.s);f.x=p[0];f.y=p[1];f.age=0;if(f.kinds)f.n=f.kinds[f.i=((f.i||0)+1)%f.kinds.length]}else near=Math.min(near,g)}
  const want=near<2.300?Math.min(1,(2.300-near)/.7):0;this.mouth+=(want-this.mouth)*Math.min(1,dt*(want>this.mouth?22:16));this.bumps=this.bumps.map(b=>b+dt*7).filter(b=>b<this.len);this.move(dt)}
 bump(v){let k=1;for(const b of this.bumps)k+=.34*Math.min(1,(this.len-b)/2)*Math.exp(-(((v-b)/.36)**2));return k}
 fall(f){const t=f.age;if(t>.62)return{up:0,sx:1,sy:1};if(t<.26){const q=t/.26;return{up:1.500*(1-q*q),sx:.94,sy:1.07}}const q=(t-.26)/.36,e=Math.sin(q*Math.PI*2.500)*(1-q)*.2;return{up:0,sx:1+e,sy:1-e}}
 dent(x,f){const B=this.board,a=f.age>.2?Math.min(1,(f.age-.2)/.12):0,X=f.x,Y=f.y+.4;if(!a)return;const E=(c,rx,ry,dy=0,al=1)=>{x.globalAlpha=a*al;x.fillStyle=c;x.beginPath();x.ellipse(X,Y+dy,rx,ry,0,0,7);x.fill()};
  if(B==='GRASS')E('#0F5122',.52,.27,-.02,.6);if(B==='NIGHT'){E('#5E7BFF',.62,.34,0,.2);E('#0A0D2B',.46,.2,0,.6)}
  if(B==='SNOW'){E('#FFFFFF',.64,.33,-.03);E('#8FAECB',.52,.25,-.02);E('#A9C2D9',.49,.2,.03)}if(B==='DESERT'){E('#F0D09A',.64,.33,-.03);E('#A87434',.52,.25,-.02);E('#B98444',.49,.2,.03)}
  if(B==='CANDY'){E('#6E4431',.6,.3,-.02);E('#351B11',.5,.23,0)}if(B==='STONE')E('#262D33',.5,.22,0,.6);x.globalAlpha=1}
 fruit(x,f){const w=this.fall(f),s=1.2*f.k,h=1-w.up/2.200;x.globalAlpha=.42*h;x.fillStyle='#06140C';x.beginPath();x.ellipse(f.x+.04,f.y+.41,.4*h*w.sx,.15*h,0,0,7);x.fill();x.globalAlpha=1;
  if(f.n==='coin'&&f.age>.5){x.strokeStyle='#F7D548';x.lineWidth=.07;x.lineCap='round';x.beginPath();x.arc(f.x,f.y,.62,-1.570,2.900);x.stroke()}
  x.save();x.translate(f.x,f.y+.45-w.up);x.scale(w.sx,w.sy);x.drawImage(ART[f.n],-s/2,-s/2-.45,s,s);x.restore();
  if(f.age>.24)for(const b of this.blades)if(Math.abs(b.x-f.x)<.44&&b.y>f.y+.6&&b.y<f.y+.8)this.blade(x,b,1)}
 rad(u){return .35*Math.min(1,Math.pow(Math.max(0,u)/1.15,.6))}
 blade(x,b,over){const e=b.p*b.p*(3-2*b.p),sway=Math.sin(this.t*1.700+b.f+b.x*.6)*.035*this.wind*(1-e),h=b.h*(1-e*.72),tx=b.x+b.l*(1-e)+sway+b.dx*e*.34,ty=b.y-h+b.dy*e*.2;
  if(b.flower){x.strokeStyle='#4FAF4A';x.lineWidth=.04;x.beginPath();x.moveTo(b.x,b.y);x.lineTo(tx,ty);x.stroke();x.fillStyle=b.flower;for(let i=0;i<5;i++){const q=i*1.257+b.f;x.beginPath();x.arc(tx+Math.cos(q)*.06,ty+Math.sin(q)*.05,.045,0,7);x.fill()}x.fillStyle='#F2A81D';x.beginPath();x.arc(tx,ty,.035,0,7);x.fill();return}
  x.fillStyle=e>.3&&!over?this.board==='NIGHT'?'#4A57B8':'#8AD46A':b.c;const W=b.w/2;x.beginPath();x.moveTo(b.x-W,b.y);x.quadraticCurveTo(b.x-W+b.dx*e*.1,b.y-h*.6,tx,ty);x.quadraticCurveTo(b.x+W+b.dx*e*.1,b.y-h*.6,b.x+W,b.y);x.fill()}
 trail(x){const B=this.board,F=BOARDS[B].fade*SPEED,D=this.len,step=.1;const line=(col,w,A,dx=0,dy=0,from=0)=>{x.strokeStyle=col;x.lineWidth=w;x.lineCap='butt';x.lineJoin='round';for(let u=D+F;u>from;u-=.5){const a=u<D-.4?1:Math.max(0,1-(u-D+.4)/F);if(a<=0)continue;x.globalAlpha=A*Math.pow(a,.8);const L=[],M=[];for(let k=0;k<=5;k++){const m=u-k*step;if(!this.closed&&this.s-m<-1.500)continue;const[X,Y,q]=this.at(this.s-m),n=w/2;L.push([X-Math.sin(q)*n+dx,Y+Math.cos(q)*n+dy]);M.push([X+Math.sin(q)*n+dx,Y-Math.cos(q)*n+dy])}x.fillStyle=col;x.beginPath();L.concat(M.reverse()).forEach(p=>x.lineTo(p[0],p[1]));x.fill()}x.globalAlpha=1};
  if(B==='GRASS')line('#0F5122',.66,.6);if(B==='NIGHT'){line('#5E7BFF',.9,.16);line('#8FB4FF',.5,.28);line('#D8E6FF',.12,.55)}
  if(B==='SNOW'){line('#FFFFFF',.98,.95,0,-.02);line('#8FAECB',.7,.9);line('#B3CADF',.58,.95,0,.06);line('#7F9FBE',.1,.45,0,-.27)}
  if(B==='DESERT'){line('#F0D09A',.96,.9,0,-.02);line('#A87434',.7,.8);line('#C08C48',.58,.95,0,.06)}
  if(B==='CANDY'){line('#D9568F',.74,.95,0,.04);line('#F9A3C8',.64,1);line('#FFD0E3',.14,.8,-.1,-.16)}
  if(B==='STONE'){line('#262D33',.66,.6);line('#A9C4D4',.08,.55,-.12,-.16)}
  if(B==='SNOW'||B==='DESERT'){const r=rng(5);for(let i=0,n=Math.floor((this.s-D-F)/.33);i<(D+F)/.33;i++){const k=n+i,z=rng(k*97+3),u=this.s-k*.33;if(u<.3)continue;if(!this.closed&&k<-2)continue;const a=u<D?1:1-(u-D)/F,[X,Y,q]=this.at(k*.33),m=(k&1?1:-1)*(.44+z()*.1);x.globalAlpha=Math.max(0,a);x.fillStyle=B==='SNOW'?'#FFFFFF':'#EFCB90';x.beginPath();x.arc(X-Math.sin(q)*m,Y+Math.cos(q)*m,.05+z()*.05,0,7);x.fill()}x.globalAlpha=1}}
 outline(x,k,dx=0,dy=0){const A=[],B=[];for(let u=0;u<=this.len;u+=.05){const[X,Y,a]=this.at(this.s-this.len+u),r=this.rad(u)*k*this.bump(this.len-u);A.push([X-Math.sin(a)*r+dx,Y+Math.cos(a)*r+dy]);B.push([X+Math.sin(a)*r+dx,Y-Math.cos(a)*r+dy])}x.beginPath();A.concat(B.reverse()).forEach(p=>x.lineTo(p[0],p[1]));x.closePath()}
 snake(x){const S=SKINS[this.skin],N=this.skin;x.fillStyle='rgba(4,18,10,.38)';this.outline(x,1.1,.05,.12);x.fill();x.fillStyle=S.line;this.outline(x,1.1);x.fill();S.c.forEach((c,i)=>{x.fillStyle=c;this.outline(x,[1,.86,.62,.34][i]);x.fill()});
  x.save();this.outline(x,1);x.clip();const gap={LEAFY:.62,BERRY:.85,TIGER:.44,LOLLY:.5,CORAL:1.25,GALAXY:.34}[N];
  for(let i=0,u=.75;u<this.len;u+=gap,i++){const[X,Y,a]=this.at(this.s-u),R=this.rad(this.len-u)*this.bump(u);x.save();x.translate(X,Y);x.rotate(a);const e=i%2?1:-1,E=(a,b,r,s,t,c)=>{x.fillStyle=c;x.beginPath();x.ellipse(a,b,r,s,t,0,7);x.fill()};
   if(N==='LEAFY')E(0,e*R*.42,.14,.09,.3*e,i%2?'#5F9412':'#6C9F18');
   if(N==='BERRY')for(const[k,c]of[[1,'#BFE3FF'],[.55,'#1C58A0']]){x.fillStyle=c;x.beginPath();x.moveTo(-.32*k,0);x.lineTo(0,-R*.78*k);x.lineTo(.32*k,0);x.lineTo(0,R*.78*k);x.fill()}
   if(N==='TIGER'){x.fillStyle='#3B1D08';for(const f of[1,-1]){x.beginPath();x.moveTo(-.1,f*R);x.quadraticCurveTo(-.03,f*R*.5,.06-.04*e,f*R*(f===e?.02:.35));x.quadraticCurveTo(.07,f*R*.5,.09,f*R);x.fill()}}
   if(N==='LOLLY'){x.strokeStyle='#FFF3F8';x.lineWidth=.17;x.beginPath();x.moveTo(-.2,R*1.2);x.lineTo(.2,-R*1.2);x.stroke()}
   if(N==='CORAL'){for(const[w,c]of[[.52,'#F7D548'],[.28,'#1D1414']]){x.fillStyle=c;x.fillRect(-w/2,-.4,w,.8)}}
   if(N==='GALAXY'){const z=rng(i*31+9);if(i%3===0)E(0,(z()-.5)*R,.22,.12,z()*3,i%2?'rgba(233,106,205,.45)':'rgba(82,196,240,.42)');star(x,0,(z()-.5)*R*1.5,.05+z()*.07,i%4?'#FFFFFF':'#FFE27A')}
   x.restore()}
  x.restore();const[X,Y,a]=this.at(this.s),m=this.mouth,z=1.28/332.500,zy=.88/227.500,H=1+.04*m;const pose=()=>{x.save();x.translate(X+Math.cos(a)*.12,Y+Math.sin(a)*.12);x.rotate(a);x.scale(H,H)};
  if(m>.04){pose();
   // The lower jaw has the width of the snout and ends in a soft point, so the head keeps its shape.
   const J=(c,k,dx)=>{x.fillStyle=c;const y=.222*k,e=.475+dx,b=.2,v=e-.17,r=y*.3;x.beginPath();x.moveTo(.1,-y);x.lineTo(b,-y);x.bezierCurveTo(v,-y*.98,e-.075,-y*.62,e-.028,-r);x.quadraticCurveTo(e,-r*.45,e,0);x.quadraticCurveTo(e,r*.45,e-.028,r);x.bezierCurveTo(e-.075,y*.62,v,y*.98,b,y);x.lineTo(.1,y);x.fill()},o=.255*m;
   J(S.line,1.09,o+.022);J('#E9D65C',1,o);J('#7C1024',.78,o-.062);J('#E8505C',.36,o-.13);x.restore()}
  for(const f of this.fruits)if(this.near(f))this.swallow(x,f,X,Y,a);
  pose();const I=HEADS[N],q=228,sn=m>.04?293:360;x.drawImage(I,0,0,q,362,-.62-12.500*z,-.44-75*zy,q*z,362*zy);x.drawImage(I,q-.5,0,sn-q+.5,362,-.62-12.500*z+(q-.5)*z,-.44-75*zy,(sn-q+.5)*z*(1-.12*m),362*zy);x.restore()}
 near(f){return f.s!==undefined&&this.gap(f)<1.350}
 // The fruit is pulled into the mouth and gets smaller.
 swallow(x,f,X,Y,a){const g=this.gap(f),t=Math.min(1,(1.350-g)/.9),d=g*(1-t)+.57*t,s=1.2*f.k*(1-.66*t);x.globalAlpha=1;x.drawImage(ART[f.n],X+Math.cos(a)*d-s/2,Y+Math.sin(a)*d-s/2,s,s)}
 draw(){const x=this.cv.getContext('2d');x.setTransform(1,0,0,1,0,0);x.drawImage(this.ground,0,0);x.scale(this.K,this.K);this.trail(x);for(const f of this.fruits)if(!this.near(f)||this.gap(f)>.7)this.dent(x,f);for(const b of this.blades)this.blade(x,b);
  for(const f of this.fruits)if(!this.near(f))this.fruit(x,f);
  this.snake(x);for(const b of this.blades)if(b.front&&!b.under&&b.p>.05)this.blade(x,b,1);
  if(this.flies)for(const[X,Y,f]of this.flies){const a=.5+.5*Math.sin(this.t*2+f),px=X+Math.sin(this.t*.5+f)*.4,py=Y+Math.cos(this.t*.4+f)*.3,g=x.createRadialGradient(px,py,0,px,py,.28);g.addColorStop(0,`rgba(255,236,140,${a*.8})`);g.addColorStop(1,'rgba(255,236,140,0)');x.fillStyle=g;x.fillRect(px-.3,py-.3,.6,.6)}}
}
