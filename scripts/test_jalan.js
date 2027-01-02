// Test jalan.js. Jalankan: node --test scripts/test_jalan.js
const test = require('node:test');
const assert = require('node:assert/strict');
const { route, simplify, gainOf, lengthM, namesNear, roadsAround } = require('./jalan.js');

const M = 1 / 111195;
const at = (northM, eastM = 0) => [-7 + northM * M, 110 + eastM * M / Math.cos(7 * Math.PI / 180)];
let node = 0;
const way = (points, tags = {}, nodes = points.map(() => ++node)) =>
  ({ nodes, geometry: points.map(([lat, lon]) => ({ lat, lon })), tags: { highway: 'tertiary', ...tags } });
const near = (expected, actual, by = 1) => assert.ok(Math.abs(expected - actual) <= by, `${actual}, harusnya ${expected}`);

test('garis mulai dan selesai di titiknya, juga di tengah ruas jalan', () => {
  const { line, roads } = route([way([at(0), at(1000)], { name: 'Jalan Raya' })], [at(300, 5), at(800, -5)]);

  near(500, lengthM(line));
  assert.deepEqual(roads, ['Jalan Raya']);
});

test('di jalan dua jalur yang dipakai jalur naiknya', () => {
  const up = way([at(0), at(1000)], { name: 'Naik', oneway: 'yes' });
  const down = way([at(1000, 15), at(0, 15)], { name: 'Turun', oneway: 'yes' });
  const ends = [way([at(0), at(0, 15)], {}, [up.nodes[0], down.nodes[1]]), way([at(1000), at(1000, 15)], {}, [up.nodes[1], down.nodes[0]])];

  const { line, roads } = route([up, down, ...ends], [at(300, 14), at(800, 14)]);

  near(500, lengthM(line));
  assert.deepEqual(roads, ['Naik']);
});

test('satu arah dipatuhi, kecuali sepeda boleh melawan', () => {
  const up = (tags) => () => route([way([at(0), at(1000)], tags)], [at(0), at(900)]);
  const down = (tags) => () => route([way([at(0), at(1000)], tags)], [at(900), at(0)]);

  for (const tags of [{ oneway: 'yes' }, { junction: 'roundabout' }]) assert.throws(down(tags), /Tidak ada jalan/);
  assert.throws(up({ oneway: '-1' }), /Tidak ada jalan/);
  [down({ oneway: '-1' }), down({ oneway: 'no' }), down({ oneway: 'yes', 'oneway:bicycle': 'no' })].forEach((find) => find());
});

test('jalan di titiknya didahulukan dari jalan sebelah yang lebih pendek', () => {
  const clicked = way([at(0), at(500, 60), at(1000)], { name: 'Diklik' });
  const beside = way([at(0, -20), at(1000)], { name: 'Sebelah' }, [++node, clicked.nodes[2]]);

  assert.deepEqual(route([clicked, beside], [at(0), at(1000)]).roads, ['Diklik']);
});

test('titik lewat memilih jalan yang lebih panjang', () => {
  const short = way([at(0), at(1000)], { name: 'Baru' });
  const long = way([at(0), at(500, 400), at(1000)], { name: 'Lama' }, [short.nodes[0], ++node, short.nodes[1]]);

  assert.deepEqual(route([short, long], [at(0), at(1000)]).roads, ['Baru']);
  const { line, roads } = route([short, long], [at(0), at(500, 400), at(1000)]);
  assert.deepEqual(roads, ['Lama']);
  near(1281, lengthM(line), 2);
});

test('jalan yang tertutup untuk sepeda tidak dipakai', () => {
  const closed = [{ bicycle: 'no' }, { access: 'private' }, { motorroad: 'yes' }];
  closed.forEach((tags) => assert.throws(() => route([way([at(0), at(1000)], tags)], [at(0), at(900)]), /jalan/));
  route([way([at(0), at(1000)], { access: 'private', bicycle: 'yes' })], [at(0), at(900)]);
});

test('titik yang jauh dari jalan dan jalan yang tidak tersambung dijelaskan', () => {
  const roads = () => [way([at(0), at(1000)]), way([at(0, 500), at(1000, 500)])];

  assert.throws(() => route(roads(), [at(0, 200), at(900)]), /-7\.00000, 110\.00181 tidak di jalan/);
  assert.throws(() => route(roads(), [at(0), at(900, 500)]), /tidak ada jalan/i);
});

test('garis disederhanakan, tikungannya tetap ada', () => {
  const line = simplify([at(0), at(100, 2), at(200), at(300), at(300, 200)]);

  assert.deepEqual(line, [at(0), at(300), at(300, 200)]);
});

test('naiknya utuh sampai kedua ujung', async () => {
  const slope = async ([lat]) => 50 + (lat + 7) / M * 0.1;

  near(100, await gainOf([at(0), at(1000)], slope), 0.01);
  near(-100, await gainOf([at(1000), at(0)], slope), 0.01);
  // Curam 300 m pertama saja, di ruas yang panjang.
  near(30, await gainOf([at(0), at(1000)], async ([lat]) => Math.min(300, (lat + 7) / M) * 0.1), 0.01);
});

test('satu atap atau pohon di ujungnya tidak menggeser banyak', async () => {
  const roof = async ([lat]) => (lat + 7) / M * 0.1 + ((lat + 7) / M < 12 ? 8 : 0);

  near(100, await gainOf([at(0), at(1000)], roof), 5);
});

test('peta yang sedang sibuk dijelaskan', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => ({ ok: false, status: 504 }));

  await assert.rejects(roadsAround([at(0), at(1000)]), /sibuk/);
});

test('jalan di dalam lingkaran disebut sekali', async (t) => {
  const named = ['Jalan A', 'Jalan B', 'Jalan A', undefined].map((name) => ({ tags: { highway: 'primary', name } }));
  const fetch = t.mock.method(globalThis, 'fetch', async () => ({ ok: true, json: async () => ({ elements: named }) }));

  assert.deepEqual(await namesNear(at(0), 150), ['Jalan A', 'Jalan B', 'jalan tanpa nama']);
  assert.match(fetch.mock.calls[0].arguments[1].body.get('data'), /around:150,-7,110/);

  named.length = 0;
  await assert.rejects(namesNear(at(0), 150), /Tidak ada jalan dalam 150 m/);
});
