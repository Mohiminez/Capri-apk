// Makes the High model's pose sidecars (seated, wide-strum; the app does not use floor-guitar) from the Medium ones: each High vertex moves
// like its nearest Medium vertices of the same material and body region. Run: node tools/transfer_poses.mjs
import { readFileSync, writeFileSync } from 'node:fs';
import { gunzipSync, gzipSync } from 'node:zlib';
import { meshClips } from '../app/src/main/assets/johnny3d/js/character-mesh-motions.mjs';

const root = new URL('../app/src/main/assets/johnny3d/model/', import.meta.url);
const read = (p) => gunzipSync(readFileSync(new URL(p, root)));

const fnv = (bytes) => { let v = 2166136261; for (const b of bytes) v = Math.imul(v ^ b, 16777619); return v >>> 0; };

// delta16-planar-v1, as in character-mesh-frames.mjs
function decode(data, offset, frames, components, clipFrames, repeat) {
  const out = [];
  for (let f = 0; f < frames; f++) {
    const at = offset + f * components * 2, local = f % clipFrames;
    const prev = local ? out[f - (local >= repeat ? repeat : 1)] : null;
    const cur = new Int16Array(components);
    for (let i = 0; i < components; i++) {
      const z = data[at + i] | (data[at + components + i] << 8);
      cur[i] = (prev ? prev[i] : 0) + ((z >>> 1) ^ -(z & 1));
    }
    out.push(cur);
  }
  return out;
}

function encode(list, clipFrames, repeat) {
  const n = list[0].length, out = Buffer.alloc(list.length * n * 2);
  list.forEach((cur, f) => {
    const local = f % clipFrames, prev = local ? list[f - (local >= repeat ? repeat : 1)] : null;
    for (let i = 0; i < n; i++) {
      const d = ((cur[i] - (prev ? prev[i] : 0)) << 16) >> 16;
      const z = ((d << 1) ^ (d >> 15)) & 0xffff;
      out[f * n * 2 + i] = z & 255; out[f * n * 2 + n + i] = z >> 8;
    }
  });
  return out;
}

function mesh(quality) {
  const d = read(quality + '/character.meshbin');
  const headLen = d.readUInt32LE(0), h = JSON.parse(d.subarray(4, 4 + headLen));
  const geometry = 4 + headLen, anim = geometry + h.vertices * 32 + h.indices * 2, bpf = h.vertices * 6;
  const attr = new Float32Array(d.buffer.slice(d.byteOffset + geometry, d.byteOffset + geometry + h.vertices * 32));
  // the whole animation is delta coded as one run from frame 0 (see character-mesh-payload.mjs)
  const upTo = meshClips(h.clips).clips.guitar.offset + 1;
  const list = h.frameEncoding ? decode(d, anim, upTo, h.vertices * 3, upTo, 1)
    : [0, upTo - 1].map((f) => new Int16Array(d.buffer.slice(d.byteOffset + anim + f * bpf, d.byteOffset + anim + (f + 1) * bpf)));
  const neutral = list[0];
  return { h, attr, neutral, guitar: list[list.length - 1] };
}

const med = mesh('medium'), high = mesh('high');
const group = (m, v) => m.attr[v * 8 + 6] + ':' + Math.floor(m.attr[v * 8 + 7]);

// neighbours found once, on the neutral pose
const byGroup = new Map(), all = [];
for (let v = 0; v < med.h.vertices; v++) {
  const g = group(med, v);
  if (!byGroup.has(g)) byGroup.set(g, []);
  byGroup.get(g).push(v); all.push(v);
}
const K = 4, near = [];
let unmatched = 0;
for (let v = 0; v < high.h.vertices; v++) {
  let pool = byGroup.get(group(high, v));
  if (!pool) { pool = all; unmatched++; }
  const best = [];
  for (const n of pool) {
    let dist = 0;
    for (let a = 0; a < 3; a++) dist += (high.neutral[v * 3 + a] - med.neutral[n * 3 + a]) ** 2;
    if (best.length < K || dist < best[best.length - 1][0]) {
      best.push([dist, n]); best.sort((a, b) => a[0] - b[0]); if (best.length > K) best.pop();
    }
  }
  const w = best.map(([d]) => 1 / (d + 1)), sum = w.reduce((a, b) => a + b, 0);
  near.push(best.map(([, n], i) => [n, w[i] / sum]));
}

function move(poses, medRef, highRef) {
  return poses.map((pose) => {
    const out = new Int16Array(high.h.vertices * 3);
    near.forEach((list, v) => {
      for (let a = 0; a < 3; a++) {
        let d = 0;
        for (const [n, w] of list) d += w * (pose[n * 3 + a] - medRef[n * 3 + a]);
        out[v * 3 + a] = Math.max(-32768, Math.min(32767, Math.round(highRef[v * 3 + a] + d)));
      }
    });
    return out;
  });
}

const bytesOf = (a) => new Uint8Array(a.buffer, a.byteOffset, a.byteLength);

for (const [name, kind] of [['seated', 'neutral'], ['wide-strum', 'guitar']]) {
  const d = read('medium/' + name + '.meshbin');
  const medRef = med[kind], highRef = high[kind];
  if (d.readUInt32LE(0) !== med.h.vertices || d.readUInt32LE(4) !== fnv(bytesOf(medRef))) throw Error(name + ': medium reference mismatch');
  const clipField = d.readUInt16LE(8), rate = d.readUInt16LE(10), comps = med.h.vertices * 3;
  const frames = (d.length - 12) / (comps * 2);
  const clipFrames = name === 'seated' ? frames : clipField;
  const repeat = name === 'seated' ? 1 : clipFrames > 17 ? 2 * rate : 1;
  if (name === 'wide-strum' && clipFrames === 17) throw Error('old wide-strum layout: not handled');
  const poses = decode(d, 12, frames, comps, clipFrames, repeat);
  const head = Buffer.from(d.subarray(0, 12));
  head.writeUInt32LE(high.h.vertices, 0); head.writeUInt32LE(fnv(bytesOf(highRef)), 4);
  writeFileSync(new URL('high/' + name + '.meshbin', root), gzipSync(Buffer.concat([head, encode(move(poses, medRef, highRef), clipFrames, repeat)]), { level: 9 }));
  console.log(name, 'frames', frames, 'clip', clipFrames);
}
console.log('vertices', med.h.vertices, '->', high.h.vertices, 'unmatched', unmatched);
