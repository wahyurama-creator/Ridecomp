// Jalan untuk badge daerah, dipanggil scripts/kota.py. Peta dari OpenStreetMap, ketinggian dari Copernicus GLO-30.
// node jalan.js naik FOLDER "lat,lon" ["lewat"…] "lat,lon"   garis dari bawah ke puncak, naiknya, dan nama jalannya
// node jalan.js tempat "lat,lon" RADIUS                      nama jalan di dalam lingkaran
// FOLDER menyimpan petak ketinggian, 46 MB per derajat, supaya diunduh sekali saja.
const { load, tile } = require('./dem/dem.js');

const OVERPASS = 'https://overpass-api.de/api/interpreter';
const ROADS = '^((trunk|primary|secondary|tertiary)(_link)?|unclassified|residential|living_street|service|track|road|cycleway)$';
const M_PER_DEG = 111195;
/** Sejauh ini titik boleh meleset dari jalannya: salah klik, atau klik di jalur sebelah. */
const SNAP_M = 30;
/** Jalan yang lebih dekat ke titiknya didahulukan. */
const SNAP_COST = 3;
/** Jalan di luar kotak titiknya yang ikut diambil, sekitar 1 km. */
const MARGIN_DEG = 0.01;
/** Garis boleh meleset segini dari jalan aslinya (D-417). */
const SIMPLIFY_M = 3;
const SAMPLE_M = 5;
/** Ketinggian ujung dibaca dari jalan sepanjang ini, supaya satu atap tidak menggesernya. */
const END_M = 120;

/** Meter ke timur dan utara dari `from`. */
const offset = (from, [lat, lon]) => [(lon - from[1]) * M_PER_DEG * Math.cos(from[0] * Math.PI / 180), (lat - from[0]) * M_PER_DEG];
const distM = (a, b) => Math.hypot(...offset(a, b));
const between = (a, b, part) => [a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part];
const lengthM = (line) => line.slice(1).reduce((sum, point, i) => sum + distM(line[i], point), 0);
const show = ([lat, lon]) => `${lat.toFixed(5)}, ${lon.toFixed(5)}`;
const nameOf = (tags) => tags.name ?? 'jalan tanpa nama';

/** Bagian ruas a-b yang paling dekat ke p, dan jaraknya. */
function nearest(p, a, b) {
  const [ax, ay] = offset(p, a), [bx, by] = offset(p, b), [dx, dy] = [bx - ax, by - ay];
  const part = Math.min(1, Math.max(0, -(ax * dx + ay * dy) / (dx * dx + dy * dy || 1)));
  return { part, m: Math.hypot(ax + dx * part, ay + dy * part) };
}

const isForBikes = (tags) =>
  tags.bicycle !== 'no' && tags.motorroad !== 'yes' && (!/^(no|private)$/.test(tags.access) || tags.bicycle === 'yes');

/** Jalur terpendek lewat semua titik, arah satu jalur dipatuhi: { line, roads }. */
function route(ways, points) {
  const roads = ways.filter((way) => isForBikes(way.tags))
    .map(({ nodes, geometry, tags }) => ({ tags, nodes: [...nodes], points: geometry.map(({ lat, lon }) => [lat, lon]) }));
  const stops = points.map((point, i) => stopsAt(roads, point, `titik ${i}`));
  const at = {}, edges = {};
  const connect = (from, to, road) => (edges[from] ??= []).push([to, distM(at[from], at[to]), road]);
  for (const road of roads) {
    road.nodes.forEach((id, i) => { at[id] = road.points[i]; });
    const way = road.tags.oneway ?? (road.tags.junction === 'roundabout' ? 'yes' : 'no');
    const isBoth = road.tags['oneway:bicycle'] === 'no' || !/^(yes|1|true|-1)$/.test(way);
    for (let i = 1; i < road.nodes.length; i++) {
      if (isBoth || way !== '-1') connect(road.nodes[i - 1], road.nodes[i], road);
      if (isBoth || way === '-1') connect(road.nodes[i], road.nodes[i - 1], road);
    }
  }
  let from = stops[0];
  const line = [], names = [];
  for (const [i, to] of stops.slice(1).entries()) {
    const path = shortest(edges, from, to);
    if (!path) throw Error(`Tidak ada jalan untuk sepeda dari ${show(points[i])} ke ${show(points[i + 1])}`);
    line.push(...path.nodes.map((id) => at[id]));
    for (const road of path.roads) if (!names.includes(nameOf(road.tags))) names.push(nameOf(road.tags));
    from = { [path.nodes.at(-1)]: 0 };
  }
  return { line: line.filter((point, i) => !i || distM(line[i - 1], point) > 0), roads: names };
}

/** Menyisipkan simpul di tiap jalan dekat titik ini: { simpul: jarak ke titiknya }. */
function stopsAt(roads, point, name) {
  const stops = {};
  roads.forEach((road, r) => {
    const found = road.points.slice(1).map((end, i) => ({ i, ...nearest(point, road.points[i], end) }))
      .reduce((best, next) => (next.m < best.m ? next : best), { m: Infinity });
    if (found.m > SNAP_M) return;
    const id = `${name}, jalan ${r}`;
    road.points.splice(found.i + 1, 0, between(road.points[found.i], road.points[found.i + 1], found.part));
    road.nodes.splice(found.i + 1, 0, id);
    stops[id] = found.m;
  });
  if (!Object.keys(stops).length) throw Error(`${show(point)} tidak di jalan: tidak ada jalan untuk sepeda dalam ${SNAP_M} m`);
  return stops;
}

/** Dijkstra dari salah satu `from` ke salah satu `to`; keduanya { simpul: meter dari titiknya }. */
function shortest(edges, from, to) {
  const cost = {}, before = {}, done = new Set();
  const queue = Object.entries(from).map(([id, m]) => [cost[id] = m * SNAP_COST, id]);
  let end = null, endCost = Infinity;
  while (queue.length) {
    queue.sort((a, b) => a[0] - b[0]);
    const [total, id] = queue.shift();
    if (total >= endCost) break;
    if (done.has(id)) continue;
    done.add(id);
    if (id in to && total + to[id] * SNAP_COST < endCost) [end, endCost] = [id, total + to[id] * SNAP_COST];
    for (const [next, m, road] of edges[id] ?? []) {
      if (total + m >= (cost[next] ?? Infinity)) continue;
      cost[next] = total + m;
      before[next] = [id, road];
      queue.push([total + m, String(next)]);
    }
  }
  if (end === null) return null;
  const nodes = [end], roads = [];
  while (before[nodes[0]]) {
    const [id, road] = before[nodes[0]];
    nodes.unshift(id);
    roads.unshift(road);
  }
  return { nodes, roads };
}

/** Garis dengan lebih sedikit titik (Ramer-Douglas-Peucker). */
function simplify(line) {
  if (line.length < 3) return line;
  const worst = line.slice(1, -1).map((point, i) => ({ i: i + 1, m: nearest(point, line[0], line.at(-1)).m }))
    .reduce((a, b) => (b.m > a.m ? b : a));
  if (worst.m <= SIMPLIFY_M) return [line[0], line.at(-1)];
  return [...simplify(line.slice(0, worst.i + 1)).slice(0, -1), ...simplify(line.slice(worst.i))];
}

/** Beda tinggi kedua ujung. `heightAt` memberi meter di satu titik. */
async function gainOf(line, heightAt) {
  return await endHeight([...line].reverse(), heightAt) - await endHeight(line, heightAt);
}

/** Tinggi di awal garis menurut garis lurus lewat ketinggian END_M pertama; rata-rata saja akan terlalu dekat ke tengah. */
async function endHeight(line, heightAt) {
  const samples = [];
  let startM = 0;
  for (let i = 1; i < line.length && startM <= END_M; i++) {
    const m = distM(line[i - 1], line[i]);
    for (let s = samples.length * SAMPLE_M; s <= Math.min(startM + m, END_M); s += SAMPLE_M) {
      samples.push([s, await heightAt(between(line[i - 1], line[i], (s - startM) / m))]);
    }
    startM += m;
  }
  const mean = (k) => samples.reduce((sum, sample) => sum + sample[k], 0) / samples.length;
  const [s0, h0] = [mean(0), mean(1)];
  const slope = samples.reduce((sum, [s, h]) => sum + (s - s0) * (h - h0), 0) / samples.reduce((sum, [s]) => sum + (s - s0) ** 2, 0);
  return h0 - slope * s0;
}

/** Pembaca ketinggian dari petak di `folder`, yang diunduh kalau belum ada. */
function heights(folder) {
  const tiles = {};
  return async ([lat, lon]) => {
    const [top, west] = [Math.floor(lat) + 1, Math.floor(lon)];
    const key = `${top},${west}`;
    if (!(key in tiles)) {
      const file = await tile(top, west, folder);
      tiles[key] = file && load(file);
    }
    const t = tiles[key];
    if (!t) return 0;
    const x = (lon - t.tie[3]) / t.scale[0] - 0.5, y = (t.tie[4] - lat) / t.scale[1] - 0.5;
    const [left, up] = [Math.floor(x), Math.floor(y)], [fx, fy] = [x - left, y - up];
    const cell = (row, column) => t.a[Math.min(t.H - 1, Math.max(0, row)) * t.W + Math.min(t.W - 1, Math.max(0, column))];
    return (cell(up, left) * (1 - fx) + cell(up, left + 1) * fx) * (1 - fy) + (cell(up + 1, left) * (1 - fx) + cell(up + 1, left + 1) * fx) * fy;
  };
}

async function ask(query) {
  const reply = await fetch(OVERPASS, {
    method: 'POST', headers: { 'User-Agent': 'climb-line-tool' }, body: new URLSearchParams({ data: `[out:json][timeout:90];${query}` }),
  });
  if (!reply.ok) throw Error(`Server peta OpenStreetMap sedang sibuk (HTTP ${reply.status}). Coba lagi beberapa menit lagi`);
  return (await reply.json()).elements;
}

function roadsAround(points) {
  const range = (k) => [Math.min(...points.map((p) => p[k])) - MARGIN_DEG, Math.max(...points.map((p) => p[k])) + MARGIN_DEG];
  const [[south, north], [west, east]] = [range(0), range(1)];
  return ask(`way["highway"~"${ROADS}"](${south},${west},${north},${east});out geom;`);
}

async function namesNear([lat, lon], radiusM) {
  const ways = await ask(`way["highway"~"${ROADS}"](around:${radiusM},${lat},${lon});out tags;`);
  if (!ways.length) throw Error(`Tidak ada jalan dalam ${radiusM} m dari ${show([lat, lon])}`);
  return [...new Set(ways.map((way) => nameOf(way.tags)))];
}

async function main([kind, ...rest]) {
  const point = (text) => text.split(',').map(Number);
  if (kind === 'tempat') return { roads: await namesNear(point(rest[0]), rest[1]) };
  const [folder, ...texts] = rest;
  const points = texts.map(point);
  const found = route(await roadsAround(points), points);
  const gainM = Math.round(await gainOf(found.line, heights(folder)));
  const line = simplify(found.line).map((p) => p.map((value) => +value.toFixed(5)));
  return { line, gainM, lengthM: Math.round(lengthM(line)), roads: found.roads };
}

module.exports = { route, simplify, gainOf, lengthM, namesNear, roadsAround };

if (require.main === module) {
  main(process.argv.slice(2)).then((found) => console.log(JSON.stringify(found)), (error) => {
    console.error(error.cause ? `Tidak bisa mengunduh data peta: ${error.cause.message}` : error.message);
    process.exit(1);
  });
}
