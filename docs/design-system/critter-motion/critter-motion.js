// Browser review only. Artwork coordinates and travel are measured in cells.
const MOTION = {
  step: 171,
  moveSteps: 2,
  restSteps: 2,
  cricket: { count: 12, starts: [0, 20, 48, 78, 119, 181, 235, 285, 320], idle: [0, 9, 10, 11, 10, 9, 0] },
  frog: { count: 12, starts: [0, 19, 47, 76, 119, 181, 232, 282, 319], idle: [0, 9, 10, 9, 0], blink: [194, 238], blinkEvery: 4 },
  firefly: { count: 6, wingMs: 114, bobMs: 436 },
  iguana: { count: 11, gait: 8, strides: 2, idle: [0, 8, 9, 10, 9, 8, 0] },
  ant: { count: 11, gait: 8, strides: 2, idle: [0, 8, 9, 10, 9, 8, 0] },
  snail: { count: 10, gait: 7, strides: 1, idle: [0, 7, 8, 9, 8, 7, 0] },
};

const MOVE = MOTION.step * MOTION.moveSteps;
const REST = MOTION.step * MOTION.restSteps;
const CYCLE = MOVE + REST;
const TAU = 2 * Math.PI;
const mixes = (a, b, t) => a + (b - a) * t;
const clamp = t => Math.max(0, Math.min(1, t));
const ease = t => clamp(t) ** 2 * (3 - 2 * clamp(t));
const mod = (t, n) => ((t % n) + n) % n;
const SET = [
  ['GRASS', 'LEAFY', 'apple', 'cricket', 'cricketnow', 1.4, '#27863A'],
  ['DESERT', 'BERRY', 'orange', 'iguana', 'iguana', 1.2, '#D8A860'],
  ['SNOW', 'TIGER', 'carrot', 'frog', 'frog', 1.2, '#D5E4F1'],
  ['NIGHT', 'LEAFY', 'greenapple', 'firefly', 'firefly', 1.2, '#141845'],
  ['CANDY', 'LOLLY', 'candy', 'ant', 'ant', 1.2, '#4B2A1C'],
  ['STONE', 'CORAL', 'dragonfruit', 'snail', 'snail', 1.2, '#4C555C'],
];

function pose(name, state, t) {
  const spec = MOTION[name];
  if (name === 'firefly') return Math.floor(mod(t, spec.wingMs) / spec.wingMs * spec.count);
  if (state.moving) {
    if (spec.starts) return spec.starts.findLastIndex(start => state.phase >= start);
    // Advance the gait by distance. Footfall slows with the ground travel.
    const cycle = state.travel * spec.strides;
    return Math.round(cycle * spec.gait) % spec.gait;
  }
  const rest = state.phase - MOVE;
  if (spec.blink && mod(state.cycle, spec.blinkEvery) === 0 &&
    rest >= spec.blink[0] && rest < spec.blink[1]) return 11;
  return spec.idle[Math.min(spec.idle.length - 1, Math.floor(rest / REST * spec.idle.length))];
}

const group = (transform, art) => `<g transform="${transform}">${art}</g>`;
const slice = (parts, a, b) => parts.slice(a, b).join('');
function approvedParts(name) {
  const holder = document.createElement('template');
  holder.innerHTML = `<svg>${FRUIT[name]}</svg>`;
  const svg = holder.content.firstElementChild;
  const parent = name === 'cricketnow' ? svg.firstElementChild : svg;
  return Array.from(parent.children, part => part.outerHTML);
}

function cricketArt(p, i) {
  // Native coordinates inside the original cricket group.
  const legs = [
    [.24, .33, .075, .90, .79, .905], [.26, .37, .13, .90, .75, .905],
    [.17, .59, .01, .84, .81, .86], [.12, .74, -.10, .9, .85, .77],
    [.13, .76, -.13, .89, .85, .71], [.22, .62, -.02, .85, .89, .76],
    [.24, .42, .06, .86, .89, .88], [.28, .37, .11, .90, .81, .905],
    [.25, .34, .085, .90, .79, .905],
  ];
  const [kx, ky, fx, fy, ax, ay] = legs[i] || legs[0];
  const feel = [0, 0, .02, .04, .05, .04, -.02, -.035, -.01, -.04, .025, .055][i];
  const antennae = i === 0 ? p[0] : st(
    `M.66 .41Q.55 .21 ${.48 + feel} ${.065 - feel * .35}
     M.75 .44Q.84 .24 ${.94 + feel} ${.095 + feel * .35}`, '#e3bd59', .04);
  const feet = i === 0 ? p[5] : st(
    `M.47 .69L${kx} ${ky}L${fx} ${fy} M.61 .69L${ax} ${ay}`, '#64402a', .058);
  return group('translate(-.31 -.145) scale(.62 .42)', antennae + slice(p, 1, 5) + feet);
}

function frogArt(p, i) {
  const legs = [
    [-.31, .21, -.30, .30, .14, .30, .25], [-.28, .24, -.33, .30, .15, .30, .27],
    [-.35, .22, -.49, .32, .22, .25, .32], [-.41, .17, -.56, .24, .24, .19, .35],
    [-.45, .17, -.63, .19, .23, .18, .34], [-.40, .21, -.55, .23, .26, .23, .38],
    [-.34, .24, -.43, .27, .26, .29, .41], [-.28, .26, -.33, .30, .21, .30, .33],
    [-.30, .22, -.31, .30, .16, .30, .27],
  ];
  const [hx, hy, tx, ty, fx, fy, toe] = legs[i] || legs[0];
  const hind = i === 0 || i >= 9 ? p[0] : st(
    `M-.16 .16Q${hx + .11} ${hy + .03} ${hx} ${hy}L${tx} ${ty}l.075 .006`, '#3F9A34', .075);
  const thigh = i > 1 && i < 7
    ? el(mixes(-.17, hx, .32), mixes(.16, hy, .25), .17, .105, '#4AAE3B', -9)
    : p[3];
  const fore = i === 0 || i >= 9 ? p[4] : st(`M.12 .14L${fx} ${fy}H${toe}`, '#4AAE3B', .07);
  const throat = i === 9 || i === 10
    ? `<path d="M.41-.02C.38 .12 .24 .14 .2 .25C.12 .29 .02 .29-.04 .28
      C${i === 9 ? '.08 .19 .062 .052' : '.055 .185 .04 .046'} .22 .03C.32 .02 .38 .01 .41-.02Z" fill="#DDF3AE"/>`
    : p[2];
  const eyes = i === 11
    ? st('M.086-.218q.06 .034 .129 0M.278-.209q.044 .025 .085 0', '#2F7A27', .021)
    : slice(p, 7, 13);
  return hind + p[1] + throat + thigh + fore + slice(p, 5, 7) + eyes + slice(p, 13);
}

function fireflyArt(p, i) {
  const angles = [[-143, -103], [-158, -123], [-179, -150], [-194, -169], [-165, -136], [-149, -110]];
  const wing = (rootX, rootY, a, span, width, color) => {
    const r = a * Math.PI / 180;
    return el(rootX + Math.cos(r) * span * .72, rootY + Math.sin(r) * span * .72,
      width, span, color, a - 90);
  };
  const [far, near] = angles[i];
  return slice(p, 0, 7) +
    wing(.012, -.035, far, .20, .087, '#CFEBFFCC') +
    wing(.103, -.046, near, .19, .077, '#E9F7FFDD') + slice(p, 9);
}

// Each half-cycle trades the support legs. Their tips move back as the body moves forward.
function foot(i, offset, stride, lift, stance) {
  const q = mod(i / 8 + offset, 1);
  if (q < .5) return [stride * (.5 - 2 * q), stance];
  const swing = (q - .5) * 2;
  return [stride * (ease(swing) - .5), stance - Math.sin(Math.PI * swing) * lift];
}

function iguanaArt(p, i) {
  const idle = i >= 8;
  const beat = idle ? 0 : Math.sin(i / 8 * TAU);
  const sway = .012 * beat;
  const tail = [-3, -7, -9, -5, 2, 8, 10, 5, 1, 4, 1][i];
  const leg = (x, y, knee, tip, offset, far) => {
    const [dx, fy] = idle ? [0, far ? .27 : .31] : foot(i, offset, .21, .082, far ? .27 : .31);
    return st(`M${x} ${y + sway}L${knee + dx * .55} ${mixes(.17, fy, .53)}
      L${tip + dx} ${fy}h.074`, '#4B8C2B', far ? .055 : .07);
  };
  return group(`rotate(${tail} -.20 .08)`, p[0] + p[1]) +
    leg(-.08, .13, -.17, -.14, .5, true) + leg(.15, .13, .11, .14, 0, true) +
    group(`translate(0 ${sway}) rotate(${beat * 1.7} 0 .08)`, slice(p, 3)) +
    leg(-.11, .145, -.21, -.16, 0, false) + leg(.12, .145, .065, .13, .5, false);
}

function antArt(p, i) {
  const idle = i >= 8;
  const leg = (x, kx, tx, offset, far) => {
    const [dx, fy] = idle ? [0, far ? .263 : .31] : foot(i, offset, .21, .105, far ? .263 : .31);
    return st(`M${x} .104L${kx + dx * .53} ${mixes(.096, fy, .48)}
      L${tx + dx} ${fy}`, '#FF9A76', far ? .032 : .045);
  };
  const reach = [0, .019, .038, .048, .055, .039, .029, .013, -.032, .045, .068][i];
  const ends = [.31 + reach, -.30 + reach * .55, .43 + reach, -.20 - reach * .40];
  const [x1, y1, x2, y2] = ends;
  return `<g opacity=".78">${leg(-.01, -.10, -.12, .5, true)}${leg(.025, .042, .06, 0, true)}${leg(.066, .14, .16, .5, true)}</g>` +
    leg(-.02, -.12, -.15, 0, false) + leg(.02, .023, .02, .5, false) + leg(.06, .15, .19, 0, false) +
    slice(p, 1, 6) +
    st(`M.22-.14Q.22-.26 ${x1} ${y1}M.29-.11Q.35-.2 ${x2} ${y2}`, '#FF9A76', .035) +
    el(x1, y1, .028, .028, '#FF9A76') + el(x2, y2, .028, .028, '#FF9A76') + slice(p, 9);
}

function snailArt(p, i) {
  const stretch = [0, .03, .085, .11, .078, .04, .012, 0, 0, 0][i];
  const retract = [0, -.028, -.012, .028, .091, .127, .075, 0, 0, 0][i];
  const rock = [0, -3, -5, -4, 0, 4, 2, -1, 1, 0][i];
  const lag = [0, -.022, -.046, -.054, -.023, .035, .031, 0, 0, 0][i];
  const sway = [0, .02, .04, .028, -.02, -.04, -.022, -.045, .028, .054][i];
  const footShape = !stretch && !retract ? p[0] :
    `<path d="M${-.4 + retract} .3C${-.3 + retract} .18-.1 .2 .1 .2
    C.2 .2 ${.2 + stretch} .05 ${.24 + stretch}-.04
    C${.28 + stretch}-.12 ${.42 + stretch}-.1 ${.42 + stretch} .02
    C${.42 + stretch} .16 ${.38 + stretch} .3 .22 .31Q-.1 .33 ${-.4 + retract} .3Z" fill="#F3DDA6"/>`;
  return footShape + group(`translate(${stretch} 0)`,
    st(`M.3-.06Q.282-.14 ${.27 + sway}-.2M.38-.05Q.402-.12 ${.42 + sway * .8}-.18`, '#F3DDA6', .035) +
    el(.27 + sway, -.21, .032, .032, '#4A3420') + el(.42 + sway * .8, -.19, .032, .032, '#4A3420') + p[7]) +
    group(`translate(${lag} 0) rotate(${rock} -.08 .19)`, slice(p, 4, 7));
}

const BUILDERS = { cricket: cricketArt, frog: frogArt, firefly: fireflyArt, iguana: iguanaArt, ant: antArt, snail: snailArt };
const PICTURES = {};
const ART_BOX = 1.48;
async function preparePictures() {
  await Promise.all(SET.map(async ([, , , name, original]) => {
    const parts = approvedParts(original);
    PICTURES[name] = await Promise.all(Array.from({length: MOTION[name].count}, (_, index) => {
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="296" height="296" viewBox="-.74 -.74 1.48 1.48">${BUILDERS[name](parts, index)}</svg>`;
      return loadImg('data:image/svg+xml,' + encodeURIComponent(svg));
    }));
  }));
}

function motionAt(t, path) {
  const cycle = Math.floor(t / CYCLE);
  const phase = mod(t, CYCLE);
  const moving = phase < MOVE;
  const u = Math.min(1, phase / MOVE);
  const travel = ease(u);
  const a = path[mod(cycle, path.length)];
  const b = path[mod(cycle + 1, path.length)];
  const dx = b[0] - a[0], dy = b[1] - a[1];
  let face = 1;
  // Turn after the feet settle, before the next move. A vertical step keeps its facing.
  const facingCycle = phase >= MOVE + REST * .82 ? cycle + 1 : cycle;
  for (let back = 0; back < path.length; back++) {
    const k = mod(facingCycle - back, path.length);
    const horizontal = path[(k + 1) % path.length][0] - path[k][0];
    if (horizontal) {
      face = Math.sign(horizontal);
      break;
    }
  }
  return { cycle, phase, moving, u, travel, x: mixes(a[0], b[0], travel),
    y: mixes(a[1], b[1], travel), face, dx, dy };
}

function presentation(name, state, t, today) {
  const {u, dx, dy, phase, moving} = state;
  const envelope = Math.sin(Math.PI * u) ** 2;
  if (today) return { up: .58 * 4 * u * (1 - u), tilt: 0, squat: 0 }; // as in the app
  if (name === 'firefly') {
    return { up: .42 + .044 * Math.sin(t / MOTION.firefly.bobMs * TAU) + .13 * envelope,
      tilt: envelope * (8 + dy * 7), squat: 0 };
  }
  if (MOTION[name].starts) {
    const hop = Math.sin(Math.PI * clamp((phase - 37) / (MOVE - 58)));
    const takeoff = Math.sin(Math.PI * clamp(phase / 67));
    const landing = Math.sin(Math.PI * clamp((phase - 285) / 57));
    return { up: (name === 'frog' ? .66 : .62) * hop ** 1.18,
      tilt: -Math.sin(TAU * clamp((phase - 37) / 284)) * (name === 'frog' ? 14 : 19),
      squat: .16 * takeoff + .18 * landing };
  }
  const angle = Math.atan2(dy, Math.abs(dx)) * 180 / Math.PI;
  const steer = moving ? ease(u / .22) * ease((1 - u) / .21) : 0;
  return { up: 0, tilt: Math.sign(angle) * Math.min(25, Math.abs(angle)) * steer, squat: 0 };
}

function drawCritter(ctx, entry, state, t, options = {}) {
  const [, , , name, original, size] = entry;
  const {today = false, alpha = 1, shrink = 1, shadow = true} = options;
  const {up, tilt, squat} = presentation(name, state, t, today);
  const k = size * shrink;
  const image = today ? ART[original] : PICTURES[name][pose(name, state, t)];
  const width = (today ? 1.2 : ART_BOX) * k;
  ctx.save();
  if (shadow) {
    ctx.globalAlpha = alpha * (.38 - up * .22);
    ctx.fillStyle = '#060e10';
    ctx.beginPath();
    ctx.ellipse(state.x, state.y + .34 * size, (.34 - up * .12) * k, (.075 - up * .025) * k, 0, 0, TAU);
    ctx.fill();
  }
  ctx.globalAlpha = alpha;
  ctx.translate(state.x, state.y + .34 * k - up);
  ctx.scale(state.face, 1);
  ctx.rotate(tilt * Math.PI / 180);
  ctx.scale(1 + squat * .54, 1 - squat);
  ctx.drawImage(image, -width / 2, -width / 2 - .34 * k, width, width);
  ctx.restore();
}

const CORNERS = [[2.5, 2.5], [10.5, 2.5], [10.5, 18.5], [2.5, 18.5]];
const SNAKE_CELLS = CORNERS.flatMap(([x, y], i) => {
  const [endX, endY] = CORNERS[(i + 1) % CORNERS.length];
  return Array.from({length: Math.abs(endX - x) + Math.abs(endY - y)}, (_, step) =>
    [x + step * Math.sign(endX - x), y + step * Math.sign(endY - y)]);
});
const BOARD_LOOPS = [
  [[8.5, 4.5], [8.5, 3.5], [8.5, 2.5], [9.5, 3.5], [9.5, 4.5], [8.5, 5.5],
    [7.5, 6.5], [6.5, 6.5], [6.5, 5.5], [7.5, 4.5], [7.5, 5.5], [8.5, 5.5]],
  [[5.5, 10.5], [6.5, 9.5], [7.5, 9.5], [8.5, 10.5], [8.5, 11.5], [8.5, 12.5],
    [7.5, 13.5], [6.5, 13.5], [5.5, 12.5], [4.5, 12.5], [4.5, 11.5], [4.5, 10.5]],
];
const BOARD_PERIOD = SNAKE_CELLS.length * MOTION.step;
const GROUND_TICK = MOTION.step / 4;
const CATCH = MOTION.step * 5;
const PULL = MOTION.step * .78;
const COMPARE = [[-.5, .04], [.5, .04]];
const STRIP_TIMES = [0, 45, 88, 171, 250, 310, 451, 559];

function boardDemo(canvas, entry, index) {
  const [board, skin, fruit, name] = entry;
  const scene = new Scene(canvas, {w: 12, h: 20, board, skin, len: 6.2, path: CORNERS,
    closed: true, seed: 7 + index * 2, fruits: [[fruit, 4.5, 4.5]]});
  const ctx = canvas.getContext('2d');
  const offset = index * CYCLE * 2;
  const distances = SNAKE_CELLS.map(([x, y]) => {
    let nearest = 0;
    let best = Infinity;
    scene.R.forEach(([rx, ry], i) => {
      const distance = (rx - x) ** 2 + (ry - y) ** 2;
      if (distance < best) {
        nearest = i;
        best = distance;
      }
    });
    return nearest * .05;
  });
  const snakeAt = t => {
    const tick = mod(t, BOARD_PERIOD) / MOTION.step;
    const i = Math.floor(tick);
    const next = distances[(i + 1) % distances.length] + (i === distances.length - 1 ? scene.R.length * .05 : 0);
    return mixes(distances[i], next, tick - i);
  };
  const caught = motionAt(CATCH, BOARD_LOOPS[0]);
  const swallow = scene.swallow.bind(scene);
  scene.swallow = (x, f, headX, headY, angle) => {
    if (f.critter === undefined) {
      swallow(x, f, headX, headY, angle);
      return;
    }
    const q = ease((f.critter - CATCH) / PULL);
    const a = motionAt(f.critter, BOARD_LOOPS[0]);
    const up = presentation(name, a, f.clock, false).up;
    const pull = { ...a, face: caught.face,
      x: mixes(caught.x, headX + Math.cos(angle) * .51, q),
      y: mixes(caught.y, headY + Math.sin(angle) * .51, q) + q * up };
    drawCritter(x, entry, pull, f.clock, {alpha: 1 - q, shrink: 1 - .75 * q, shadow: false});
  };
  const fruits = scene.fruits;
  let lastTick;
  return t => {
    const boardTime = t + offset;
    const local = mod(boardTime, BOARD_PERIOD);
    const tick = Math.floor(boardTime / GROUND_TICK);
    if (lastTick === undefined || tick - lastTick > 120 || tick < lastTick) {
      scene.blades.forEach(b => { b.p = 0; });
      lastTick = tick - Math.ceil(5500 / GROUND_TICK);
    }
    if (scene.blades.length) {
      for (let i = lastTick + 1; i <= tick; i++) {
        scene.s = snakeAt(i * GROUND_TICK);
        scene.move(GROUND_TICK / 1000);
      }
    }
    lastTick = tick;
    scene.s = snakeAt(boardTime);
    scene.t = boardTime / 1000;
    scene.mouth = ease((local - CATCH + MOTION.step) / MOTION.step) *
      (1 - ease((local - CATCH - PULL * .4) / MOTION.step));
    const pulling = local >= CATCH && local < CATCH + PULL;
    scene.fruits = pulling ? [...fruits, {s: scene.s + .5, age: 0, critter: local, clock: boardTime}] : fruits;
    scene.draw();
    scene.fruits = fruits;
    const a = motionAt(local, BOARD_LOOPS[0]);
    if (local < CATCH || local >= CYCLE * 3) {
      const alpha = local < CATCH ? 1 : ease((local - CYCLE * 3) / 134);
      drawCritter(ctx, entry, a, boardTime, {alpha});
    }
    const b = motionAt(boardTime + CYCLE * 5 + MOVE * .39, BOARD_LOOPS[1]);
    drawCritter(ctx, entry, b, boardTime + CYCLE * 5 + MOVE * .39);
  };
}

function closeUp(canvas, entry, today) {
  const ctx = canvas.getContext('2d');
  const k = canvas.width / 2.74;
  const center = [canvas.width / 2, canvas.height * .68];
  return (t, path = COMPARE) => {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.setTransform(k, 0, 0, k, ...center);
    const state = motionAt(t, path);
    // Today's app moves at an even speed, without a soft start and stop.
    if (today && state.moving) {
      const from = path[mod(state.cycle, path.length)][0], to = path[mod(state.cycle + 1, path.length)][0];
      state.x = mixes(from, to, state.u);
    }
    drawCritter(ctx, entry, state, t, {today});
  };
}

const params = new URLSearchParams(location.search);
const still = params.has('t') && Number.isFinite(Number(params.get('t')));
const freeze = still ? Number(params.get('t')) : 0;
const caption = name => name[0].toUpperCase() + name.slice(1).toLowerCase();
const tile = (label, kind = '') =>
  `<figure class="tile"><canvas width="440" height="360" aria-label="${label}" ${kind}></canvas><figcaption>${label}</figcaption></figure>`;

function showStrips() {
  document.querySelector('#links').innerHTML = '<a href="critter-motion.html">Live boards and close-ups</a>';
  document.querySelector('#subtitle').textContent = 'Eight stills per critter · Time and prepared pose shown below each frame';
  document.querySelector('#mockup').innerHTML = '<section aria-label="Pose strips">' + SET.map(entry => {
    const [, , , name, , , color] = entry;
    return `<article class="card strip-card" style="--ground:${color}"><h2>${caption(name)}</h2>
      <div class="strip">${STRIP_TIMES.map(ms => {
        const time = still ? freeze : ms;
        const number = pose(name, motionAt(time, COMPARE), time) + 1;
        return tile(`${time} ms · Pose ${number}`);
      }).join('')}</div></article>`;
  }).join('') + '</section>';
  document.querySelectorAll('.strip-card').forEach((row, i) => {
    row.querySelectorAll('canvas').forEach((canvas, j) =>
      closeUp(canvas, SET[i], false)(still ? freeze : STRIP_TIMES[j]));
  });
}

function showLive() {
  if (still) document.querySelector('#subtitle').textContent += ` · Frozen at ${freeze} ms`;
  document.querySelector('#mockup').innerHTML = `
    <section class="grid" aria-label="Live boards">${SET.map(([board, , , name]) =>
    `<figure class="card board" style="--frame:${BOARDS[board].frame}">
       <canvas width="456" height="760" aria-label="${caption(board)} board with moving ${name} critters"></canvas>
       <figcaption>${caption(name)} <small>${caption(board)}</small></figcaption>
     </figure>`).join('')}</section>
    <section id="close-ups" aria-labelledby="comparison-title">
      <div class="section-head"><h2 id="comparison-title">Motion close-ups</h2>
        <button type="button" aria-pressed="false" ${still ? 'disabled' : ''}>Quarter speed</button>
      </div>
      <div class="grid">${SET.map(([, , , name, , , color]) =>
        `<article class="card comparison" style="--ground:${color}">
          <h3>${caption(name)}</h3><div class="pair">${tile('TODAY', 'data-today')}${tile('NEW')}</div>
        </article>`).join('')}</div>
    </section>`;
  const boards = Array.from(document.querySelectorAll('.board canvas'), (canvas, i) => boardDemo(canvas, SET[i], i));
  const comparisons = Array.from(document.querySelectorAll('.comparison'), (panel, i) =>
    Array.from(panel.querySelectorAll('canvas'), canvas => closeUp(canvas, SET[i], canvas.hasAttribute('data-today'))));
  const draw = (boardTime, comparisonTime) => {
    boards.forEach(render => render(boardTime));
    comparisons.forEach(pair => pair.forEach(render => render(comparisonTime)));
  };
  if (still) {
    draw(freeze, freeze);
    return;
  }
  let speed = 1;
  let comparisonStart = 0;
  let comparisonEpoch = performance.now();
  const clock = realTime => comparisonStart + (realTime - comparisonEpoch) * speed;
  const button = document.querySelector('button');
  button.addEventListener('click', () => {
    const now = performance.now();
    comparisonStart = clock(now);
    comparisonEpoch = now;
    speed = speed === 1 ? .25 : 1;
    button.setAttribute('aria-pressed', String(speed === .25));
  });
  const start = comparisonEpoch;
  const frame = now => {
    draw(now - start, clock(now));
    requestAnimationFrame(frame);
  };
  draw(0, 0);
  requestAnimationFrame(frame);
}

(async () => {
  try {
    await Promise.all([loadArt(), preparePictures()]);
    if (params.has('strip')) showStrips();
    else showLive();
    document.documentElement.dataset.ready = 'true';
  } catch (error) {
    document.querySelector('#notice').textContent = 'The mockup artwork could not load.';
    console.error(error);
  }
})();
