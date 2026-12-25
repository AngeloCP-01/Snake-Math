// The scenery around the board, one per board. Mockup of ideas for T-044, not app code. 390 x 844 dp.
// Every scene has the same parts: something hanging in the top corners, dim scenery at the sides, and a bright
// pile in the bottom corners. The middle stays plain and dark, so that the text over it is easy to read.
const at=(x,y,s,b,r=0)=>`<g transform="translate(${x} ${y}) rotate(${r}) scale(${s})">${b}</g>`;
const both=(x,y,s,b)=>at(x,y,s,b)+`<g transform="translate(${390-x} ${y}) scale(${-s} ${s})">${b}</g>`;
const grad=(id,a,b)=>`<linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient>`;
const scene=(id,top,glow,low,defs,body)=>`<svg class="bg" viewBox="0 0 390 844" preserveAspectRatio="xMidYMid slice"><defs><radialGradient id="${id}g" cx=".5" cy=".42" r=".62"><stop offset="0" stop-color="${glow}"/><stop offset="1" stop-color="${top}"/></radialGradient>${defs}</defs><rect width="390" height="844" fill="${low}"/><rect width="390" height="844" fill="url(#${id}g)"/>${body}</svg>`;
// ---- Pieces, standing on 0,0 ----
const pine=(c,d,snow)=>`<rect x="-5" y="-12" width="10" height="14" fill="${d}"/>`+[[38,-52,-8],[31,-80,-36],[23,-106,-64]].map(([w,t,b])=>`<path d="M0 ${t}L${w} ${b}Q0 ${b+9} ${-w} ${b}Z" fill="${c}" stroke="${c}" stroke-width="6" stroke-linejoin="round"/>`+(snow?`<path d="M0 ${t-4}L${w*.62} ${t+(b-t)*.6}q-6 7-10 0q-5 8-10 1q-4 7-9 0q-5 7-9-1Z" transform="translate(${w*.03} 0)" fill="${snow}" stroke="${snow}" stroke-width="4" stroke-linejoin="round"/>`:'')).join('');
const flake=(c)=>`<g stroke="${c}" stroke-width="1.6" stroke-linecap="round" fill="none">${[0,60,120].map(r=>`<path transform="rotate(${r})" d="M0-8V8M-2.500-6L0-3.500L2.500-6M-2.500 6L0 3.500L2.500 6"/>`).join('')}</g>`;
const cactus=(c,d,l,f)=>{const p='M0 0V-82M0-26H-25V-50M0-40H25V-66',s=(col,a,b,dx=0)=>`<g fill="none" stroke="${col}" stroke-linecap="round" stroke-linejoin="round" transform="translate(${dx} 0)"><path d="M0 0V-82" stroke-width="${a}"/><path d="M0-26H-22Q-26-26-26-30V-50M0-40H22Q26-40 26-44V-66" stroke-width="${b}"/></g>`;
 return s(d,27,18)+s(c,22,13)+(l?`<g fill="none" stroke="${l}" stroke-width="2.200" stroke-linecap="round"><path d="M-5-6V-84M4-4V-86M-28-32V-51M24-46V-67"/></g>`:'')+(f?`<g fill="${f}"><circle cx="-5" cy="-95" r="5"/><circle cx="5" cy="-95" r="5"/><circle cx="0" cy="-99" r="5"/><circle cx="26" cy="-76" r="4"/></g><circle cx="0" cy="-95" r="3" fill="#FFE27A"/>`:'')};
const barrel=(c,d,l,f)=>`<path d="M-24 0Q-32-38 0-40Q32-38 24 0Z" fill="${c}" stroke="${d}" stroke-width="3"/><path d="M-13-2Q-19-30-3-38M0-1V-39M13-2Q19-30 3-38" fill="none" stroke="${l}" stroke-width="2.200" stroke-linecap="round"/><g fill="${f}"><circle cx="-5" cy="-41" r="5"/><circle cx="5" cy="-41" r="5"/><circle cx="0" cy="-45" r="5"/></g><circle cx="0" cy="-41" r="3" fill="#FFE27A"/>`;
const pop=(a,b,stick,shine=1)=>`<path d="M0 4V-60" stroke="${stick}" stroke-width="6" stroke-linecap="round"/><circle cy="-72" r="27" fill="${a}"/>${[0,1,2,3,4,5].map(i=>`<path transform="translate(0 -72) rotate(${i*60})" d="M0 0Q14-4 13-23A27 27 0 0 1 25-10Q14 4 0 0Z" fill="${b}"/>`).join('')}${shine?'<path d="M-19-82Q-14-93-4-94" stroke="#fff" stroke-width="4" stroke-linecap="round" fill="none" opacity=".75"/>':''}`;
const cane=(a,b)=>{const p='M0 2V-62A15 15 0 0 1 30-62V-54';return `<path d="${p}" fill="none" stroke="${a}" stroke-width="13" stroke-linecap="round"/><path d="${p}" fill="none" stroke="${b}" stroke-width="13" stroke-dasharray="8 9"/><path d="M-3 0V-62" stroke="#fff" stroke-width="2.500" opacity=".6"/>`};
const sweet=(a,b)=>`<path d="M-15 0L-34-13Q-29 0-34 13ZM15 0L34-13Q29 0 34 13Z" fill="${a}" stroke="${a}" stroke-width="4" stroke-linejoin="round"/><circle r="17" fill="${a}"/><path d="M-9-14Q-2 0-9 14M1-17Q8 0 1 17M11-13Q16 0 11 13" stroke="${b}" stroke-width="4.500" fill="none"/><path d="M-10-7Q-7-12-2-13" stroke="#fff" stroke-width="3" stroke-linecap="round" fill="none" opacity=".8"/>`;
const gum=(a,l)=>`<path d="M-20 0Q-22-34 0-36Q22-34 20 0Q0 6-20 0Z" fill="${a}"/><path d="M-12-16Q-11-27-3-30" stroke="${l}" stroke-width="4" stroke-linecap="round" fill="none"/>${[[4,-24],[-6,-8],[10,-12],[2,-14],[13,-3],[-13,-4]].map(p=>`<circle cx="${p[0]}" cy="${p[1]}" r="1.400" fill="#fff" opacity=".7"/>`).join('')}`;
const poly=(p,c)=>`<path d="M${p.map(q=>q.join(' ')).join('L')}Z" fill="${c}" stroke="${c}" stroke-width="5" stroke-linejoin="round"/>`;
const rock=(w,h,c,l,d,moss)=>{const P=a=>a.map(([x,y])=>[+(x*w).toFixed(1),+(y*h).toFixed(1)]);return poly(P([[-1,0],[-.93,-.45],[-.5,-.9],[.12,-1],[.7,-.72],[1,-.26],[.96,0]]),c)+poly(P([[-.9,-.46],[-.5,-.88],[.1,-.97],[-.12,-.6],[-.56,-.4]]),l)+poly(P([[.7,-.68],[.97,-.26],[.93,0],[.42,0],[.36,-.42]]),d)+(moss?`<path d="M${-.62*w} ${-.8*h}Q${-.2*w} ${-1.16*h} ${.4*w} ${-.93*h}q-5 11-12 5q-5 10-13 4q-6 9-12 2q-7 7-14-1Z" fill="${moss}" stroke="${moss}" stroke-width="4" stroke-linejoin="round"/>`:'')};
const spike=(w,h,c,l)=>`<path d="M${-w} 0H${w}L${w*.18} ${h}Q0 ${h+4} ${-w*.12} ${h*.96}Z" fill="${c}"/><path d="M${-w*.6} 0H${-w*.1}L${-w*.02} ${h*.8}Z" fill="${l}"/>`;
const BACK={
SNOW:()=>{const far=pine('#1B5078','#174567'),near=pine('#2F7FAE','#22628A','#F4FBFF');
 return scene('sn','#0F3354','#215F8E','#0F3354',grad('sn1','#FFFFFF','#B5DAF2')+grad('sn2','#CFE8F8','#86B9DA')+grad('sn3','#1C527B','#164567'),
 `<g opacity=".75">${[[14,26,'#3F82AE'],[34,44,'#4B92C0'],[54,22,'#3F82AE'],[74,33,'#3A7AA5'],[93,15,'#3F82AE'],[316,20,'#3A7AA5'],[334,36,'#3F82AE'],[352,24,'#4B92C0'],[374,46,'#3F82AE']].map(([x,h,c])=>at(x,0,1,spike(9,h,c,'#7DB9DD'))).join('')}</g>`+
 [[352,150,1.1,.45],[120,56,.7,.4],[262,48,.8,.4],[66,150,.6,.5],[368,218,.8,.4],[20,214,.7,.35]].map(([x,y,s,o])=>`<g opacity="${o}">${at(x,y,s,flake('#D6EEFF'))}</g>`).join('')+
 [[92,98],[300,84],[206,52],[48,190],[340,190],[376,110],[12,150],[150,60],[318,140]].map(([x,y],i)=>`<circle cx="${x}" cy="${y}" r="${1.500+i%3*.6}" fill="#E6F5FF" opacity=".45"/>`).join('')+
 at(20,284,1.15,far)+at(62,290,.72,far)+at(372,288,1.2,far)+at(330,292,.7,far)+
 `<path d="M0 278Q70 256 150 284T300 280T390 272V844H0Z" fill="url(#sn3)"/>`+
 `<path d="M0 742Q50 726 92 778T195 822T298 778Q340 726 390 742V844H0Z" fill="url(#sn2)"/>`+at(30,806,.62,near)+at(362,808,.66,near)+at(74,822,.36,near)+
 `<path d="M0 786Q34 768 70 800T150 832T240 834T322 798Q352 770 390 788V844H0Z" fill="url(#sn1)"/><path d="M12 800Q30 790 46 802M340 804Q356 792 374 800" stroke="#9CCBEA" stroke-width="3" stroke-linecap="round" fill="none"/>`)},
DESERT:()=>{const far=cactus('#6E3B17','#6E3B17'),near=cactus('#5E9A3C','#2F5A20','#93C95C','#F58BA8');
 return scene('de','#43210D','#7D431A','#43210D',grad('de1','#F7CB78','#D08F3E')+grad('de2','#C9843A','#9A5C23')+grad('de3','#653513','#532A0F'),
 `<circle cx="338" cy="34" r="54" fill="#F2A33A" opacity=".14"/><circle cx="338" cy="34" r="36" fill="#F2A33A" opacity=".3"/><circle cx="338" cy="34" r="24" fill="#F7B94F" opacity=".5"/>`+
 `<g fill="#8A4E20" opacity=".55"><path d="M0 34Q26 26 40 34T84 32Q92 40 78 42H0Z"/><path d="M0 52Q18 46 34 52T52 56H0Z"/></g>`+
 `<path d="M0 226H18L26 206H58L70 240L96 286H0ZM390 214H362L352 200H330L320 236L292 288H390Z" fill="#5E3012"/>`+at(24,290,1.12,far)+at(366,292,1.2,far)+at(322,294,.62,far)+
 `<path d="M0 282Q80 262 170 286T390 274V844H0Z" fill="url(#de3)"/>`+
 `<path d="M0 760Q60 742 112 790T214 822T390 752V844H0Z" fill="url(#de2)"/>`+at(38,830,.72,near)+at(350,832,.74,near)+
 `<path d="M0 806Q46 794 96 820T214 836T312 818T390 802V844H0Z" fill="url(#de1)"/>`+at(84,836,.62,barrel('#6FA845','#2F5A20','#A9D670','#F58BA8'))+at(306,838,.5,barrel('#6FA845','#2F5A20','#A9D670','#FFD25E'))+
 `<path d="M8 822Q26 815 44 822M336 838Q354 830 376 836" stroke="#B87430" stroke-width="2.500" stroke-linecap="round" fill="none"/>`)},
CANDY:()=>{const dim=(b)=>`<g opacity=".27">${b}</g>`;
 return scene('ca','#35150F','#6B3429','#35150F',grad('ca1','#FFC1DB','#E878AA')+grad('ca2','#8A4A38','#6A3327')+grad('ca3','#4C221A','#411B14')+grad('ca4','#B24A7B','#8E3560'),
 `<path d="M0 0H390V16Q382 40 372 20Q362 6 352 26Q344 56 334 28Q326 8 314 16Q304 34 294 14Q284 4 262 8H128Q108 4 98 14Q88 30 78 14Q68 6 58 30Q48 58 38 26Q28 8 18 22Q8 40 0 18Z" fill="url(#ca4)" opacity=".75"/>`+
 [[104,74,'#F28AB8'],[286,70,'#8FD9F2'],[54,136,'#F7D548'],[344,146,'#A6DA24'],[206,54,'#FFFFFF']].map(([x,y,c],i)=>`<path d="M-4 0H4" transform="translate(${x} ${y}) rotate(${i*47})" stroke="${c}" stroke-width="3.500" stroke-linecap="round" opacity=".5"/>`).join('')+
 dim(at(24,290,1.12,pop('#F28AB8','#C2527F','#E9C3B0',0))+at(66,292,.7,pop('#FFD9A0','#D98A4E','#E9C3B0',0))+at(368,292,1.18,pop('#F7A8D0','#A6509A','#E9C3B0',0))+at(316,292,.8,cane('#F3D7DD','#C2527F')))+
 `<path d="M0 280Q50 262 100 282T200 282T300 280T390 276V844H0Z" fill="url(#ca3)"/>`+
 `<path d="M0 768Q44 744 96 786T195 824T300 784Q346 744 390 764V844H0Z" fill="url(#ca2)"/>`+at(22,822,.8,pop('#F9609C','#FFD9E8','#FFF3E6'))+at(56,832,.76,cane('#FFFFFF','#EE3F6B'))+at(366,828,.8,pop('#5CC4EA','#E2F6FF','#FFF3E6'))+at(316,834,.7,cane('#FFFFFF','#EE3F6B'))+
 `<path d="M0 814Q20 800 40 814T80 818T120 828T160 834H230Q250 836 270 828T310 818T350 814T390 808V844H0Z" fill="url(#ca1)"/>`+at(100,836,.62,gum('#8ED03C','#E3F8B8'))+at(290,836,.62,gum('#F7C62B','#FFF0B0'))+at(36,829,.56,sweet('#F7C62B','#FF8A3C'),-10)+at(350,830,.58,sweet('#B27CF0','#F1E2FF'),10))},
STONE:()=>{const far=(w,h)=>rock(w,h,'#2F383E','#364047','#283035'),m='#7FA65A';
 return scene('st','#1B2125','#3A444B','#1B2125',grad('st1','#6B7780','#48525A')+grad('st2','#2D353B','#252C31'),
 `<g opacity=".9">${[[10,46],[34,30],[56,56],[80,24],[100,14],[300,16],[318,30],[340,58],[362,34],[382,50]].map(([x,h],i)=>at(x,-2,1,spike(15,h,i%2?'#38434A':'#414D55','#55626B'))).join('')}</g>`+
 at(16,292,1,far(46,96))+at(64,296,1,far(30,48))+at(374,292,1,far(48,110))+at(322,296,1,far(32,52))+
 `<path d="M0 282Q90 268 180 288T390 278V844H0Z" fill="url(#st2)"/>`+
 at(20,812,1,rock(46,62,'#5C6870','#77848D','#434D55',m))+at(372,812,1,rock(48,68,'#5C6870','#77848D','#434D55',m))+at(74,826,1,rock(30,36,'#6B7780','#8D9AA3','#4E5961'))+at(318,826,1,rock(32,40,'#6B7780','#8D9AA3','#4E5961'))+
 `<path d="M0 820Q60 806 120 826T270 828T390 816V844H0Z" fill="url(#st1)"/>`+at(24,840,1,rock(26,25,'#87949D','#AAB6BE','#626E77',m))+at(58,843,1,rock(15,14,'#7A8790','#9BA8B1','#5A666E'))+at(108,842,1,rock(13,12,'#87949D','#AAB6BE','#626E77'))+at(366,841,1,rock(27,28,'#87949D','#AAB6BE','#626E77',m))+at(328,843,1,rock(17,16,'#7A8790','#9BA8B1','#5A666E'))+at(284,842,1,rock(12,11,'#87949D','#AAB6BE','#626E77')))}};
