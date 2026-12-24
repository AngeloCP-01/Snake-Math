// Makes app/src/main/res/raw/music_round.wav from the decoded PCM of music_round.ogg (T-029 Task 7).
//
//   node docs/verification/T-029/make-music.js <pcm> <out.wav>
//
// <pcm> is the whole tune as Android's Vorbis decoder gives it: 16-bit little-endian, stereo, 44,100 Hz,
// 1,764,000 frames. The script resamples it to 32,000 Hz treating it as a circle, so the loop point stays
// seamless, encodes it as IMA ADPCM (4 bits a sample) in a WAV file, decodes that again and reports on it.
// No packages are needed.
'use strict';
const fs = require('fs');
const crypto = require('crypto');

const [input, output] = process.argv.slice(2);
if (!output) throw new Error('usage: node make-music.js <pcm> <out.wav>');

const CHANNELS = 2;
const IN_RATE = 44100;
const OUT_RATE = 32000;
const IN_FRAMES = 1764000;
const BLOCK_ALIGN = 2048;
const FRAMES_PER_BLOCK = (BLOCK_ALIGN - 4 * CHANNELS) * 8 / (4 * CHANNELS) + 1;

const sha256 = bytes => crypto.createHash('sha256').update(bytes).digest('hex');

// ---- input
const raw = fs.readFileSync(input);
if (raw.length !== IN_FRAMES * CHANNELS * 2) throw new Error(`${raw.length} bytes, expected ${IN_FRAMES * 4}`);
const source = [0, 1].map(channel => {
  const samples = new Float64Array(IN_FRAMES);
  for (let i = 0; i < IN_FRAMES; i++) samples[i] = raw.readInt16LE((i * CHANNELS + channel) * 2);
  return samples;
});

// ---- resample: a Kaiser-windowed sinc low-pass, one set of coefficients for each output phase
const outFrames = IN_FRAMES * OUT_RATE / IN_RATE;
if (!Number.isInteger(outFrames)) throw new Error('the loop would not close on a whole frame');
const gcd = (a, b) => (b ? gcd(b, a % b) : a);
const up = OUT_RATE / gcd(IN_RATE, OUT_RATE);
const down = IN_RATE / gcd(IN_RATE, OUT_RATE);
const HALF = 128;
const CUTOFF = 15400; // Hz; the new rate holds up to 16,000
const BETA = 9;
const besselI0 = x => {
  let sum = 1;
  let term = 1;
  for (let k = 1; term > sum * 1e-12; k++) {
    term *= (x / (2 * k)) ** 2;
    sum += term;
  }
  return sum;
};
const phases = [];
for (let phase = 0; phase < up; phase++) {
  const taps = new Float64Array(2 * HALF + 1);
  let total = 0;
  for (let k = -HALF; k <= HALF; k++) {
    const distance = phase / up - k;
    const x = 2 * (CUTOFF / IN_RATE) * distance;
    const sinc = x === 0 ? 1 : Math.sin(Math.PI * x) / (Math.PI * x);
    const inside = 1 - (distance / (HALF + 1)) ** 2;
    const window = inside > 0 ? besselI0(BETA * Math.sqrt(inside)) / besselI0(BETA) : 0;
    taps[k + HALF] = sinc * window;
    total += taps[k + HALF];
  }
  phases.push(taps.map(tap => tap / total));
}
const resampled = source.map(samples => {
  const out = new Float64Array(outFrames);
  for (let n = 0; n < outFrames; n++) {
    const position = n * down;
    const base = Math.floor(position / up);
    const taps = phases[position % up];
    let sum = 0;
    for (let k = -HALF; k <= HALF; k++) {
      sum += samples[(base + k + IN_FRAMES) % IN_FRAMES] * taps[k + HALF];
    }
    out[n] = sum;
  }
  return out;
});

// ---- to 16 bit, turned down only as far as needed not to clip
let peakFloat = 0;
for (const channel of resampled) for (const value of channel) peakFloat = Math.max(peakFloat, Math.abs(value));
const gain = peakFloat > 32767 ? 32767 / peakFloat : 1;
const pcm = resampled.map(channel => Int16Array.from(channel, value => Math.round(value * gain)));

// ---- IMA ADPCM
const INDEX = [-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8];
const STEP = [
  7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97,
  107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
  876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428,
  4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350,
  22385, 24623, 27086, 29794, 32767,
];
const clamp = (value, low, high) => (value < low ? low : value > high ? high : value);

/** What the decoder does with one code. The encoder follows it, so the two never drift apart. */
function apply(state, code) {
  const step = STEP[state.index];
  let change = step >> 3;
  if (code & 4) change += step;
  if (code & 2) change += step >> 1;
  if (code & 1) change += step >> 2;
  state.predictor = clamp(state.predictor + (code & 8 ? -change : change), -32768, 32767);
  state.index = clamp(state.index + INDEX[code], 0, 88);
}

/**
 * The code for [samples][at]. It tries every code and keeps the one whose error, together with the best that
 * the following [depth] samples can then reach, is smallest.
 */
function best(state, samples, at, depth) {
  let bestCode = 0;
  let bestError = Infinity;
  const target = samples[at];
  // Only codes near the plain quantiser's choice can win, which keeps the search quick.
  const difference = target - state.predictor;
  const sign = difference < 0 ? 8 : 0;
  const plain = Math.min(7, Math.floor(Math.abs(difference) * 4 / STEP[state.index]));
  const candidates = [];
  for (let magnitude = Math.max(0, plain - 1); magnitude <= Math.min(7, plain + 1); magnitude++) {
    candidates.push(sign | magnitude);
  }
  if (plain === 0) candidates.push(sign ^ 8);
  for (const code of candidates) {
    const next = { predictor: state.predictor, index: state.index };
    apply(next, code);
    let error = (next.predictor - target) ** 2;
    if (depth > 0 && at + 1 < samples.length && error < bestError) {
      error += best(next, samples, at + 1, depth - 1).error;
    }
    if (error < bestError) {
      bestError = error;
      bestCode = code;
    }
  }
  return { code: bestCode, error: bestError };
}

const DEPTH = 3;
const blocks = Math.ceil(outFrames / FRAMES_PER_BLOCK);
const data = Buffer.alloc(blocks * BLOCK_ALIGN);
const states = [{ predictor: 0, index: 0 }, { predictor: 0, index: 0 }];
for (let block = 0; block < blocks; block++) {
  const start = block * FRAMES_PER_BLOCK;
  const offset = block * BLOCK_ALIGN;
  const parts = pcm.map(channel => {
    const part = new Int16Array(FRAMES_PER_BLOCK);
    // The last block is filled up with the start of the tune, as the loop goes on. Those samples never play.
    for (let i = 0; i < FRAMES_PER_BLOCK; i++) part[i] = channel[(start + i) % outFrames];
    return part;
  });
  for (let channel = 0; channel < CHANNELS; channel++) {
    const state = states[channel];
    // A block starts from an exact sample. The step size carries over from the block before.
    state.predictor = parts[channel][0];
    if (block === 0) {
      // No block came before, so take the step size that follows the opening best.
      let least = Infinity;
      let chosen = 0;
      for (let index = 0; index <= 88; index++) {
        const trial = { predictor: state.predictor, index };
        let error = 0;
        for (let at = 1; at <= 64; at++) {
          apply(trial, best(trial, parts[channel], at, 0).code);
          error += (trial.predictor - parts[channel][at]) ** 2;
        }
        if (error < least) {
          least = error;
          chosen = index;
        }
      }
      state.index = chosen;
    }
    data.writeInt16LE(state.predictor, offset + channel * 4);
    data.writeUInt8(state.index, offset + channel * 4 + 2);
    // Then eight samples (four bytes) of each channel in turn, the earlier sample in the low half.
    for (let group = 0; group < (FRAMES_PER_BLOCK - 1) / 8; group++) {
      for (let i = 0; i < 8; i++) {
        const at = 1 + group * 8 + i;
        const { code } = best(state, parts[channel], at, DEPTH);
        apply(state, code);
        const byte = offset + 4 * CHANNELS + group * 4 * CHANNELS + channel * 4 + (i >> 1);
        data[byte] |= code << ((i & 1) * 4);
      }
    }
  }
}

// ---- WAV
const header = Buffer.alloc(60);
header.write('RIFF', 0);
header.writeUInt32LE(header.length - 8 + data.length, 4);
header.write('WAVE', 8);
header.write('fmt ', 12);
header.writeUInt32LE(20, 16);
header.writeUInt16LE(0x11, 20); // IMA ADPCM
header.writeUInt16LE(CHANNELS, 22);
header.writeUInt32LE(OUT_RATE, 24);
header.writeUInt32LE(Math.round(OUT_RATE * BLOCK_ALIGN / FRAMES_PER_BLOCK), 28);
header.writeUInt16LE(BLOCK_ALIGN, 32);
header.writeUInt16LE(4, 34);
header.writeUInt16LE(2, 36);
header.writeUInt16LE(FRAMES_PER_BLOCK, 38);
header.write('fact', 40);
header.writeUInt32LE(4, 44);
header.writeUInt32LE(outFrames, 48);
header.write('data', 52);
header.writeUInt32LE(data.length, 56);
const wav = Buffer.concat([header, data]);
fs.writeFileSync(output, wav);

// ---- decode again, as the app does, and compare
const decoded = [new Int16Array(outFrames), new Int16Array(outFrames)];
for (let block = 0; block < blocks; block++) {
  const start = block * FRAMES_PER_BLOCK;
  const offset = block * BLOCK_ALIGN;
  for (let channel = 0; channel < CHANNELS; channel++) {
    const state = { predictor: data.readInt16LE(offset + channel * 4), index: data[offset + channel * 4 + 2] };
    if (start < outFrames) decoded[channel][start] = state.predictor;
    for (let i = 0; i < FRAMES_PER_BLOCK - 1; i++) {
      const byte = data[offset + 4 * CHANNELS + (i >> 3) * 4 * CHANNELS + channel * 4 + ((i & 7) >> 1)];
      apply(state, (byte >> ((i & 1) * 4)) & 15);
      if (start + 1 + i < outFrames) decoded[channel][start + 1 + i] = state.predictor;
    }
  }
}
const interleaved = Buffer.alloc(outFrames * CHANNELS * 2);
for (let i = 0; i < outFrames; i++) {
  for (let channel = 0; channel < CHANNELS; channel++) {
    interleaved.writeInt16LE(decoded[channel][i], (i * CHANNELS + channel) * 2);
  }
}

const decibels = (signal, noise) => 10 * Math.log10(signal / noise);
function ratio(from, to) {
  let signal = 0;
  let noise = 0;
  for (let channel = 0; channel < CHANNELS; channel++) {
    for (let i = from; i < to; i++) {
      signal += pcm[channel][i] ** 2;
      noise += (pcm[channel][i] - decoded[channel][i]) ** 2;
    }
  }
  return { signal, value: decibels(signal, noise) };
}
const seconds = [];
for (let from = 0; from + OUT_RATE <= outFrames; from += OUT_RATE) seconds.push(ratio(from, from + OUT_RATE));
seconds.sort((a, b) => a.value - b.value);

const peak = channels => channels.reduce((most, channel) =>
  channel.reduce((now, value) => Math.max(now, Math.abs(value)), most), 0);
const dBFS = value => (20 * Math.log10(value / 32768)).toFixed(2);
function loop(channels, frames) {
  return channels.map(channel => {
    const steps = new Int32Array(frames - 1);
    for (let i = 1; i < frames; i++) steps[i - 1] = Math.abs(channel[i] - channel[i - 1]);
    steps.sort();
    const jump = Math.abs(channel[0] - channel[frames - 1]);
    return {
      jump,
      medianStep: steps[steps.length >> 1],
      step99: steps[Math.floor(steps.length * 0.99)],
      largestStep: steps[steps.length - 1],
    };
  });
}

console.log(JSON.stringify({
  inputSha256: sha256(raw),
  inputPeak: peak(source),
  frames: outFrames,
  rate: OUT_RATE,
  gain,
  wavBytes: wav.length,
  wavSha256: sha256(wav),
  decodedSha256: sha256(interleaved),
  snrDb: Number(ratio(0, outFrames).value.toFixed(2)),
  worstSecondSnrDb: Number(seconds[0].value.toFixed(2)),
  medianSecondSnrDb: Number(seconds[seconds.length >> 1].value.toFixed(2)),
  peakResampled: peak(pcm),
  peakDecoded: peak(decoded),
  peakDecodedDbfs: Number(dBFS(peak(decoded))),
  clippedSamples: decoded.reduce((count, channel) =>
    count + channel.reduce((n, value) => n + (value === 32767 || value === -32768 ? 1 : 0), 0), 0),
  loopDecoded: loop(decoded, outFrames),
  loopResampled: loop(pcm, outFrames),
}, null, 2));
