// Inspect CheerpJ runtime JS/WASM for Unsafe native implementations
const fs = require('fs');
const path = require('path');
const dir = path.join(__dirname, '..', '.build');
const js = fs.readFileSync(path.join(dir, 'cj3-4.3.js'), 'utf8');
for (const pat of ['getByteVolatile', 'getByte', 'Unsafe', 'natives']) {
  const re = new RegExp(pat.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'g');
  const m = js.match(re) || [];
  console.log('=== js', pat, 'count', m.length);
  const i = js.indexOf(pat);
  if (i >= 0) console.log(js.slice(Math.max(0, i - 260), i + 300).replace(/\n/g, ' '));
}
const w = fs.readFileSync(path.join(dir, 'cj3.wasm'));
const s = w.toString('latin1');
for (const pat of ['getByteVolatile', 'Java_sun_misc_Unsafe_getByte', 'getByte', 'Unsafe_']) {
  const re = new RegExp(pat.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'g');
  const m = s.match(re) || [];
  console.log('=== wasm', pat, 'count', m.length);
  const i = s.indexOf(pat);
  if (i >= 0) console.log(s.slice(Math.max(0, i - 120), i + 160).replace(/[^\x20-\x7e]/g, '.'));
}
