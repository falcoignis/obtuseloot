// Two protocol clients for the empty loopback-only server. Expectations are the ones registered in README.md.
const fs = require('fs'), path = require('path');
const modules = process.argv[3], mc = require(path.join(modules, 'minecraft-protocol')), nbt = require(path.join(modules, 'prismarine-nbt'));
const root = process.argv[2], phase = process.argv[4], only = new RegExp(process.env.ONLY || '.');
const sleep = ms => new Promise(r => setTimeout(r, ms));
const plain = v => typeof v === 'string' ? v : Array.isArray(v) ? v.map(plain).join('') : v && typeof v === 'object'
  ? plain(v.text ?? v[''] ?? '') + (v.translate ? `<${v.translate}>` : '') + plain(v.extra ?? '') : ''; // <key> marks a message of the game itself
const text = tag => plain(tag && typeof tag === 'object' && 'type' in tag && 'value' in tag ? nbt.simplify(tag) : tag);
// The same thing with its colours and styles kept, as the picture tool reads it (render/render.cjs).
const FLAGS = ['bold', 'italic', 'underlined', 'strikethrough', 'obfuscated'];
const tidy = v => Array.isArray(v) ? v.map(tidy) : v && typeof v === 'object' ? Object.fromEntries(Object.entries(v).filter(([k]) => k === '' || k === 'text' || k === 'color' || k === 'extra' || k === 'translate' || FLAGS.includes(k))
  .map(([k, x]) => [k === '' ? 'text' : k, FLAGS.includes(k) ? !!x : k === 'extra' ? tidy(x) : k === 'translate' ? undefined : x]).concat(v.translate ? [['text', `<${v.translate}>`]] : [])) : v;
const styled = tag => tidy(tag && typeof tag === 'object' && 'type' in tag && 'value' in tag ? nbt.simplify(tag) : tag);
const seenLooks = { items: new Map(), chat: new Map(), actionbar: new Map(), bossbar: new Map() };
const keep = (kind, value, limit) => { const key = JSON.stringify(value); if (/^<[a-z_.]+>$/.test(plain(value))) return; if (!seenLooks[kind].has(key) && seenLooks[kind].size < limit) seenLooks[kind].set(key, value); };

class Player {
  constructor(name) { Object.assign(this, { name, chat: [], bar: [], barAt: [], particles: 0, motes: [], changes: new Map(), pushes: 0, bursts: 0, loves: 0, strays: 0, made: new Set(), kinds: {}, tones: [], notes: [], cameras: [], modes: [], clocks: [], thrown: null, top: [], gone: new Set(), struck: new Set(), deaths: 0, blocks: [], riders: [], window: null, slots: {}, attributes: {}, measured: [], bars: [], borders: [], waypoints: [], x: .5, y: 64, z: .5, sequence: 0 }); }
  async join() {
    // Corrected 2026-12-27: a new connection looks through the player's own eyes. The view the last connection ended with named that connection's entity number, so a player who came back after any view said nothing more of where they were (R13-15 in the whole run).
    this.camera = undefined;
    const c = this.client = mc.createClient({ host: '127.0.0.1', port: 25598, username: this.name, auth: 'offline', version: '26.1' });
    c.on('position', p => { this.x = p.x; this.y = p.y; this.z = p.z; c.write('teleport_confirm', { teleportId: p.teleportId }); });
    c.on('chunk_batch_finished', () => c.write('chunk_batch_received', { chunksPerTick: 20 }));
    c.on('login', p => { this.entityId = p.entityId; });
    c.on('system_chat', p => { (p.isActionBar ? this.bar : this.chat).push(text(p.content)); if (p.isActionBar) this.barAt.push(Date.now()); keep(p.isActionBar ? 'actionbar' : 'chat', styled(p.content), 80); });
    c.on('action_bar', p => { this.bar.push(text(p.text)); this.barAt.push(Date.now()); keep('actionbar', styled(p.text), 80); });
    c.on('boss_bar', p => { if (p.title !== undefined && p.title !== null) { this.top.push(text(p.title)); keep('bossbar', styled(p.title), 60); } }); // a bar at the top of the screen, when it appears and when its words change
    // Round 18 (2026-12-28): everything this game is told of bars at the top of the screen. Action 0 a bar appears, 1 it goes, 2 how full it is, 4 its colour and notches.
    c.on('boss_bar', p => this.bars.push({ at: Date.now(), id: String(p.entityUUID), action: p.action, health: p.health, color: p.color, dividers: p.dividers, title: p.title !== undefined && p.title !== null ? text(p.title) : undefined }));
    c.on('entity_status', p => { if (p.entityStatus === 18) this.loves++; }); // hearts about an animal that was fed: round 23
    c.on('world_particles', p => { this.particles++; const kind = String(p.particle?.type ?? p.particleId); this.kinds[kind] = (this.kinds[kind] || 0) + 1;
      if (kind === 'dust' || kind === 'end_rod' || kind === 'soul') this.motes.push([kind, p.x, p.y, p.z]); }); // motes, added 2026-12-29 for round 21: where each small light of a marked way was shown; soul: round 24, a ghost's wisps
    c.on('entity_metadata', p => { this.changes.set(p.entityId, (this.changes.get(p.entityId) || 0) + 1); }); // round 24: how often this game was told that something about a thing has changed
    c.on('sound_effect', p => { this.tones.push([Math.round(p.volume * 100) / 100, Math.round(p.pitch * 100) / 100]); this.notes.push([Math.round(p.volume * 100) / 100, Math.round(p.pitch * 100) / 100, Date.now(), JSON.stringify(p.sound ?? p.soundId ?? null)]); }); // notes: also when, and which of the game's sounds
    c.on('camera', p => { this.camera = p.cameraId; this.cameras.push(p.cameraId); });
    c.on('update_time', p => { this.clocks.push((p.clockUpdates || []).map(u => [u.id, Number(u.totalTicks), u.rate])); }); // what each of the game's clocks is said to show, every time the server says it
    c.on('game_state_change', p => { if (p.reason === 'change_game_mode' || p.reason === 3) this.modes.push(p.gameMode); });
    c.on('open_window', p => { this.window = { id: p.windowId, items: [], type: p.inventoryType }; }); // type: added 2026-12-28 for round 17, which of the game's screens it is
    c.on('window_items', p => { if (this.window && p.windowId === this.window.id) Object.assign(this.window, { items: p.items.map(slotText), stateId: p.stateId }); });
    c.on('set_slot', p => { if (this.window && p.windowId === this.window.id) { this.window.items[p.slot] = slotText(p.item); this.window.stateId = p.stateId; } });
    c.on('entity_update_attributes', p => { if (p.entityId === this.entityId) for (const a of p.properties) this.attributes[a.key] = a; });
    // Round 14 (2026-12-27): what this game is told of the plugin's own changes to a body's weight, hold on the ground, reach and harm from falls, for any creature it sees; and everything it is told of the world's border.
    c.on('entity_update_attributes', p => { for (const a of p.properties) { const ours = (a.modifiers || []).map(m => [JSON.stringify(m, (k, v) => typeof v === 'bigint' ? String(v) : v), m.amount]).filter(([id]) => id.includes('obtuseloot:'));
      for (const kind of ['weight', 'grip', 'reach', 'light_fall', 'stride', 'view']) { const mine = ours.find(([id]) => id.includes('obtuseloot:' + kind + '"')); if (mine) this.measured.push({ at: Date.now(), entityId: p.entityId, kind, amount: mine[1], base: a.value, key: a.key }); } } }); // key: added 2026-12-28 for round 17, the game's own name or number for that measure
    for (const name of ['initialize_world_border', 'world_border_center', 'world_border_lerp_size', 'world_border_size', 'world_border_warning_delay', 'world_border_warning_reach'])
      c.on(name, p => this.borders.push({ at: Date.now(), name, ...JSON.parse(JSON.stringify(p, (k, v) => typeof v === 'bigint' ? String(v) : v)) }));
    // Round 16 (2026-12-28): everything this game is told of what its locator bar shows.
    c.on('tracked_waypoint', p => this.waypoints.push({ at: Date.now(), ...JSON.parse(JSON.stringify(p, (k, v) => typeof v === 'bigint' ? String(v) : v)) }));
    c.on('damage_event', p => { this.struck.add(p.entityId); });
    // N7: the blocks the player is shown one by one, and who sits on whom.
    c.on('block_change', p => this.blocks.push({ at: Date.now(), x: p.location.x, y: p.location.y, z: p.location.z, type: p.type }));
    c.on('multi_block_change', p => { try { for (const r of p.records) { const v = BigInt(r); this.blocks.push({ at: Date.now(), x: p.chunkCoordinates.x * 16 + Number((v >> 8n) & 15n), y: p.chunkCoordinates.y * 16 + Number(v & 15n), z: p.chunkCoordinates.z * 16 + Number((v >> 4n) & 15n), type: Number(v >> 12n) }); } } catch (e) { this.blocks.push({ at: Date.now(), x: null, y: null, z: null, type: 'unread ' + e.message }); } });
    c.on('set_passengers', p => this.riders.push({ at: Date.now(), entityId: p.entityId, passengers: p.passengers }));
    c.on('entity_velocity', p => { if (p.entityId === this.entityId) { this.pushes++; this.thrown = p.velocity; } });
    // P1 to P7: every message about this player's own movement, as parsed and as it came (the bytes after the packet's number).
    c.on('packet', (data, meta, buffer) => { const n = meta.name; if (!this.heardMoves || !(n === 'position' || n === 'abilities' || ((n === 'entity_velocity' || n === 'entity_update_attributes' || n === 'entity_teleport' || n === 'sync_entity_position') && data.entityId === this.entityId))) return;
      this.heardMoves.push({ at: Date.now(), name: n, data: JSON.parse(JSON.stringify(data, (k, v) => typeof v === 'bigint' ? String(v) : v)), raw: buffer.toString('hex') }); });
    // 17: a firework this player's game is told to burst (2026-12-27). Since the change of design the same day it counts only for a thing this game was told of before and has not been told is gone: a game cannot burst what it has not got.
    c.on('spawn_entity', p => this.made.add(p.entityId));
    c.on('entity_status', p => { if (p.entityStatus === 3) this.gone.add(p.entityId); if (p.entityStatus === 17) { if (this.made.has(p.entityId) && !this.gone.has(p.entityId)) this.bursts++; else this.strays++; } });
    c.on('entity_destroy', p => p.entityIds.forEach(id => this.gone.add(id)));
    c.on('update_health', p => { if (p.health <= 0) { this.fallen = true; this.deaths++; if (!this.stays) c.write('client_command', { actionId: 'perform_respawn' }); } }); // stays: left on the death screen, for a check where a plugin does the respawning (R19-21)
    c.on('respawn', () => c.write('player_loaded', {}));
    c.on('tab_complete', p => { this.offers = p.matches.map(m => m.match); });
    c.on('error', e => console.error('CLIENT_ERROR', this.name, e.message.slice(0, 300)));
    c.on('kick_disconnect', p => console.error('KICK', this.name, text(p.reason)));
    for (let i = 0; i < 400 && c.state !== 'play'; i++) await sleep(50);
    if (c.state !== 'play') throw Error('login failed ' + this.name);
    c.write('player_loaded', {});
    // quiet (2026-12-27): a game whose player stands still says nothing of where it is, where this client says it every tick; a scenario sets it for as long as that matters.
    this.loop = setInterval(() => { if (c.state === 'play' && !this.quiet && (this.camera ?? this.entityId) === this.entityId) { c.write('position', { x: this.x, y: this.y, z: this.z, flags: { onGround: this.y === 64 || !this.jumping, hasHorizontalCollision: false } }); c.write('tick_end', {}); } }, 50);
    await sleep(600);
  }
  async leave() { clearInterval(this.loop); this.client.end(); await sleep(600); }
  async walk(distance) { for (let i = 0; i < Math.round(Math.abs(distance) / .25); i++) { this.x += Math.sign(distance) * .25; await sleep(50); } await sleep(700); }
  async click(x, y, z, direction = 1) {
    this.client.write('block_place', { hand: 'main_hand', location: { x, y, z }, direction, cursorX: .5, cursorY: direction === 1 ? 1 : .5, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++this.sequence }); await sleep(500);
  }
  // Starting to dig breaks only what breaks at once, like a flower. Harder blocks need the end of the dig too.
  async mine(x, y, z) { await this.dig(x, y, z); await sleep(1500); this.client.write('block_dig', { status: 2, location: { x, y, z }, face: 1, sequence: ++this.sequence }); await sleep(500); }
  async dig(x, y, z) { this.client.write('block_dig', { status: 0, location: { x, y, z }, face: 1, sequence: ++this.sequence }); await sleep(500); }
  async drop() { this.client.write('block_dig', { status: 3, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); await sleep(300); }
  async take(slot) { this.client.write('window_click', { windowId: this.window.id, stateId: this.window.stateId, slot, mouseButton: 0, mode: 1, changedSlots: [], cursorItem: undefined }); await sleep(500); }
  async hold(slotId) { this.client.write('held_item_slot', { slotId }); await sleep(400); }
  async face(yaw, pitch) { this.client.write('look', { yaw, pitch, flags: { onGround: true, hasHorizontalCollision: false } }); await sleep(150); }
  async raise(yaw = -90) { this.client.write('use_item', { hand: 'off_hand', sequence: ++this.sequence, rotation: { x: yaw, y: 0 } }); await sleep(100); }
  async lower() { this.client.write('block_dig', { status: 5, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); await sleep(200); }
  async sneak(on) { this.client.write('player_input', { inputs: { shift: on } }); await sleep(300); }
  // The server takes whether a player sneaks from this click as well, so a sneaking player has to say so here.
  async touch(target, sneaking = false) { this.client.write('use_entity', { target, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking }); await sleep(500); }
  async attack(target) { this.client.write('attack', { entityId: target }); this.client.write('arm_animation', { hand: 'main_hand' }); await sleep(600); }
  async glide() { this.client.write('entity_action', { entityId: this.entityId, actionId: 'start_fall_flying', jumpBoost: 0 }); await sleep(200); }
  async sprint(on = true) { this.client.write('entity_action', { entityId: this.entityId, actionId: on ? 'start_sprinting' : 'stop_sprinting', jumpBoost: 0 }); await sleep(300); }
  async eat() { this.client.write('use_item', { hand: 'main_hand', sequence: ++this.sequence, rotation: { x: 0, y: 0 } }); await sleep(2400); }
  // The server takes a player's word for where they are, so a fall is a run of lower and lower places and then ground.
  async fall(to) { this.jumping = true; while (this.y - .5 > to) { this.y -= .5; await sleep(50); } this.y = to; this.jumping = false; await sleep(500); }
  async close() { this.client.write('close_window', { windowId: this.window.id }); this.window = null; await sleep(300); }
  async complete(typed) { this.offers = null; this.client.write('tab_complete', { transactionId: ++this.sequence, text: typed }); for (let i = 0; i < 40 && !this.offers; i++) await sleep(50); return this.offers; }
  async command(command) { const from = this.chat.length; this.client.write('chat_command', { command }); await sleep(900); return this.chat.slice(from); }
}
const slotText = item => !item || !item.itemCount ? null : { count: item.itemCount,
  name: text((item.components.find(c => c.type === 'custom_name') || {}).data) || null, lore: ((item.components.find(c => c.type === 'lore') || {}).data || []).map(text) };

let serial = Date.now();
async function request(action, extra = {}) {
  const id = String(++serial), temp = path.join(root, 'request.tmp');
  fs.writeFileSync(temp, [`id=${id}`, `action=${action}`, ...Object.entries(extra).map(([k, v]) => `${k}=${v}`)].join('\n') + '\n');
  fs.renameSync(temp, path.join(root, 'request.properties'));
  for (let i = 0; i < 1500; i++) {
    if (fs.existsSync(path.join(root, 'failure.txt'))) throw Error('PROBE ' + fs.readFileSync(path.join(root, 'failure.txt'), 'utf8'));
    if (fs.existsSync(path.join(root, 'snapshot.json'))) { const value = JSON.parse(fs.readFileSync(path.join(root, 'snapshot.json'))); if (value.id === id) { look(value); return value; } }
    await sleep(20);
  }
  throw Error('request timeout ' + action);
}
let current = 'start';
const title = s => String(s || '').toLowerCase().replace(/_/g, ' ').replace(/\b[a-z]/g, m => m.toUpperCase());
function look(value) { // what a player would see on hovering over the item in their hand
  for (const [who, p] of Object.entries(value.players || {})) {
    if (!p || !p.key || !(p.lore || []).length) continue;
    const item = { name: p.name || '', material: title(p.held), lore: p.lore, enchantments: p.enchantLines || [], attributes: p.attributeLines || [], rarity: String(p.rarity || 'common').toLowerCase() };
    const key = JSON.stringify(item); if (!seenLooks.items.has(key) && seenLooks.items.size < 80) seenLooks.items.set(key, { label: `${current} (${who})`, ...item });
  }
}
const settle = async item => { for (let i = 0; i < 400; i++) { const s = await request('snapshot'); if (s.tick >= s.items[item].readyAt) return s; await sleep(60); } throw Error('recovery never ended ' + item); };
const results = [];
// Every expectation is recorded; a failure never stops the later cases.
const expect = (id, ok, detail) => { results.push({ id, passed: !!ok, detail }); console.log(ok ? 'PASS' : 'FAIL', id, JSON.stringify(detail) ?? ''); };
async function scenario(name, body) {
  if (!only.test(name) && name !== 'before-restart') return;
  try { current = name; await request('case', { role: name }); await sleep(300); await body(); }
  catch (e) { if (e.message.startsWith('PROBE')) throw e; expect(name + ':completed', false, e.stack.split('\n').slice(0, 3)); }
}
const A = new Player('OLAlpha'), B = new Player('OLBeta');
const WITNESS = { abilities: 'social.witness_imprint', trait: 'RESONANCE', gene: 0 }, INSIGHT = { abilities: 'precision.material_insight', trait: 'PRECISION_AFFINITY', gene: 0 };
const place = async (a, b) => { await request('goto', { player: A.name, x: a }); await request('goto', { player: B.name, x: b }); await sleep(700); };
const told = (p, from, start) => p.chat.slice(from).filter(l => l.startsWith(start));
const dormant = (p, from) => p.chat.slice(from).filter(l => l.includes('is dormant: another copy'));
const strip = s => (s ?? '').replace(/§./g, '');
const pieces = (list, count) => list.reduce((n, i) => n + count(i), 0); // the game splits stacks between slots
const readable = lines => lines.map(strip).filter(l => l !== '');

// Lore the plugin wrote: short lines, no ids, tags or underscores. T1.
const loreFaults = lore => (lore ?? []).map(strip).filter(l => l.length > 40 || /[\[\]_]|[0-9a-f]{8}|:[a-z]/.test(l));
const artifactText = lore => (lore ?? []).map(strip).some(l => l === 'Abilities' || l === 'No abilities have formed yet.');

async function play() {
  await A.join(); await B.join();
  await scenario('loot', async () => {
    await place(.5, 30.5); let total = 0, taken = null; const lines = [];
    for (const seed of [11, 22, 33]) {
      await request('chest', { seed }); await A.click(2, 64, 0); await sleep(500); const s = await request('snapshot');
      const rows = s.loot.slice(total); total = s.loot.length; const shown = (A.window?.items ?? []).slice(0, 27).filter(Boolean);
      const gear = shown.filter(i => i.lore.some(l => l === 'Abilities' || l === 'No abilities have formed yet.')), equipment = rows.filter(r => r.equipment && r.amount === 1);
      lines.push(...gear.map(i => i.lore)); expect('I1:text-' + seed, equipment.length === gear.length && gear.every(i => i.name), { equipment: equipment.length, readable: gear.length, sample: gear[0] });
      expect('I1:other-' + seed, pieces(shown.filter(i => !gear.includes(i)), i => i.count) === pieces(rows.filter(r => !r.equipment), r => r.amount) && rows.filter(r => !r.equipment).every(r => r.key === null) && shown.every(i => gear.includes(i) || !i.name && !i.lore.length), shown.filter(i => !gear.includes(i)));
      expect('I1:enchants-' + seed, rows.every(r => r.before === r.after), rows.map(r => r.type + r.after));
      if (gear.length && !taken) {
        const slot = A.window.items.indexOf(gear[0]); await A.take(slot); await A.close(); await A.hold(8); const after = await request('snapshot');
        taken = gear[0]; const info = await A.command('ol info');
        expect('I3:info', after.players.OLAlpha.key && JSON.stringify(readable(info)) === JSON.stringify(readable([taken.name, ...taken.lore])), { info, item: taken }); await A.hold(0);
      } else if (A.window) await A.close();
    }
    expect('T1:loot', lines.length > 0 && lines.every(l => loreFaults(l).length === 0), { items: lines.length, faults: lines.flatMap(loreFaults) });
  });
  await scenario('vaults', async () => {
    await place(.5, 30.5); let seen = 0, found = null; const wait = async (count, limit) => { // everything dispensed has been thrown out
      for (let i = 0; i < limit; i++) { const s = await request('snapshot'); if (s.dispensed.length > count && s.block.includes('vault_state=') && !/unlocking|ejecting/.test(s.block)) return s; await sleep(250); } throw Error('the vault never finished: ' + JSON.stringify((await request('snapshot')).block)); };
    const all = [], items = [];
    for (let n = 0; n < 14 && (n < 6 || items.length < 4); n++) {
      await request('vault', { ominous: n % 2 === 1 }); await sleep(1600); await A.click(2, 64, 0, 4); const s = await wait(seen, 80), rows = s.dispensed.slice(seen); seen = s.dispensed.length; all.push(...rows);
      for (const row of rows.filter(r => r.equipment && r.amount === 1)) items.push({ row, item: s.visible.find(v => v.key && v.key === row.key), holder: s.items[row.item]?.holder });
    }
    const s = await request('snapshot');
    expect('V1:equipment', items.length > 0 && items.every(i => i.row.key && i.item && i.item.name && artifactText(i.item.lore) && i.holder === i.row.player), items);
    expect('V1:unchanged', all.length > 0 && all.every(r => r.sameItem && r.before === r.after) && items.every(i => i.item?.type === i.row.type && i.item?.enchants === i.row.before), all.map(r => r.amount + ' ' + r.type + r.after));
    expect('V1:other', all.filter(r => !r.equipment).every(r => r.key === null) && s.visible.filter(v => !v.key).every(v => !artifactText(v.lore)), s.visible.filter(v => !v.key).map(v => v.type));
    expect('T1:vaults', items.every(i => loreFaults(i.item?.lore).length === 0), items.flatMap(i => loreFaults(i.item?.lore)));
    await request('clear'); await request('goto', { player: A.name, x: 2.5, z: 1.5 }); await sleep(1500); await request('goto', { player: A.name, x: 1.5, z: -.5 }); await sleep(1500);
    const mine = (await request('snapshot')).visible.find(v => v.place === A.name && v.key); expect('V2:picked-up', !!mine, mine);
    if (mine) { await request('hold', { key: mine.key }); await sleep(500); const info = await A.command('ol info'); expect('V2:info', JSON.stringify(readable(info)) === JSON.stringify(readable([mine.name, ...mine.lore])), { info, mine }); }
  });
  await scenario('spawner', async () => {
    await place(.5, 30.5); const from = (await request('snapshot')).dispensed.length; let s, gear = [];
    for (let n = 0; n < 5 && !gear.length; n++) { // one reward in eleven holds no equipment
      const before = (await request('snapshot')).dispensed.length; await request('spawner');
      for (let i = 0; i < 200; i++) { s = await request('snapshot'); if (s.entities.includes('ZOMBIE')) await request('spawner-kill'); if (s.dispensed.length > before) break; await sleep(250); }
      await sleep(1500); s = await request('snapshot'); gear = s.dispensed.slice(from).filter(r => r.equipment && r.amount === 1);
    }
    await request('peaceful');
    expect('V3:spawner', gear.length > 0 && gear.every(r => r.key && r.block === 'TRIAL_SPAWNER' && r.player === null && r.before === r.after && artifactText(s.visible.find(v => v.key === r.key)?.lore)), { block: s.block, gear, holders: gear.map(r => s.items[r.item]?.holder) });
  });
  await scenario('monster', async () => {
    await place(.5, 30.5); await request('clear'); await request('monster'); let s; for (let i = 0; i < 40; i++) { s = await request('monster-gear'); if (s.notes.monster.length === 3) break; await sleep(100); }
    const carried = s.notes.monster; await request('monster-kill'); await sleep(300); const gear = drops => drops.filter(d => ['IRON_HELMET', 'IRON_BOOTS', 'GOLDEN_AXE'].includes(d.type)), ground = gear((await request('monster-drops')).notes.monsterDrops); await request('peaceful');
    expect('M1:ground', ground.length === 4 && ground.every(d => d.place === 'ground' && d.key === null && !artifactText(d.lore)), { carried, ground }); // nothing is stored for what nobody takes
    for (const [x, z] of [[4.5, .5], [5.5, 2.5]]) { await request('goto', { player: A.name, x, z }); await sleep(1500); }
    s = await request('monster-drops'); const got = gear(s.notes.monsterDrops).filter(d => d.place === A.name), of = type => got.filter(d => d.type === type), own = of('IRON_HELMET').filter(d => d.key);
    expect('M1:own', of('IRON_HELMET').length === 2 && own.length === 1 && own[0].name && artifactText(own[0].lore) && loreFaults(own[0].lore).length === 0 && s.items[own[0].item].holder === s.notes.killer, { carried, own, holder: s.items[own[0]?.item]?.holder });
    expect('M1:ordinary', got.length === 4 && ['IRON_BOOTS', 'GOLDEN_AXE'].every(type => of(type).length === 1 && of(type)[0].key === null), got);
  });
  await scenario('reports', async () => {
    const report = async (item, title, act) => { const from = A.chat.length, bar = A.bar.length; await act(); const got = [...A.chat.slice(from), ...A.bar.slice(bar)].map(strip).filter(l => l.startsWith(title + ': ')); await settle(item); return got; };
    const good = l => !/[_{}\[\]]|null|true|false/.test(l);
    await place(.5, 30.5); await request('block', { data: 'minecraft:stone' }); await request('fixture', { abilities: 'mobility.footprint_memory', item: 'reports-way', gene: 1, trait: 'MOBILITY_AFFINITY' }); await sleep(400);
    const way = []; await A.sneak(true); way.push(...await report('reports-way', 'Footprint Memory', () => A.click(2, 64, 0, 4))); way.push(...await report('reports-way', 'Footprint Memory', () => A.click(2, 64, 0, 1)));
    await request('goto', { player: A.name, x: -1.5 }); await A.sneak(true); way.push(...await report('reports-way', 'Footprint Memory', () => A.click(2, 64, 0, 4))); await A.sneak(false);
    expect('T4:footprint', way.length === 3 && way[0].includes('no return point') && way[1].includes('remembered') && /the return point is \d+ blocks? east/.test(way[2]) && way.every(good), way);
    await request('case', { role: 'reports' }); await place(.5, 30.5); await request('fixture', { abilities: 'survival.herd_instinct', item: 'reports-herd', gene: 1, trait: 'RESONANCE' }); const herd = [];
    for (const age of [0, -6000]) { const s = await request('animal', { age }); await sleep(600); herd.push(...await report('reports-herd', 'Herd Instinct', () => A.touch(s.notes.animal))); await request('case', { role: 'reports' }); await request('give', { item: 'reports-herd' }); await sleep(300); }
    expect('T4:herd', herd.length === 2 && herd[0].includes('adult') && herd[1].includes('young, grows up in ') && herd.every(good), herd);
    await request('case', { role: 'reports' }); await place(.5, 30.5); const sky = [];
    for (const rain of [false, true]) { await request('weather', { rain }); await request('case', { role: 'reports' }); await request('goto', { player: A.name, x: rain ? 30.5 : 14.5 }); await sleep(500); if (rain) await request('give', { item: 'reports-sky' }); else await request('fixture', { abilities: 'survival.weather_omen', item: 'reports-sky', gene: 1, trait: 'SURVIVAL_INSTINCT' }); await sleep(300); sky.push(...await report('reports-sky', 'Weather Omen', () => A.walk(4))); }
    await request('weather', { rain: false }); expect('T4:weather', sky.length === 2 && sky[0].includes('the sky is clear') && sky[1].includes('it is raining') && sky.every(good), sky);
  });
  await scenario('reading', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'reading', player: B.name }); await sleep(500); const ecosystem = (await B.command('ol ecosystem')).map(strip); await request('clear', { player: B.name }); await sleep(300);
    const about = (await B.command('ol info')).map(strip), offers = await B.complete('/ol ');
    expect('T3:info', about.some(l => l.includes('generated chests and trial vaults')) && about.some(l => l.startsWith('Hold an artifact')), about);
    expect('T3:ecosystem', ecosystem.length > 0 && /[1-9]/.test(ecosystem.join(' ')) && !ecosystem.some(l => /_|permission/.test(l)), ecosystem);
    expect('T3:tab', JSON.stringify([...(offers ?? [])].sort()) === JSON.stringify(['ecosystem', 'help', 'info']), offers);
  });
  await scenario('enchant', async () => {
    await place(.5, 30.5); await request('table'); await A.click(2, 64, 0); await request('table-fill'); await sleep(600);
    A.client.write('enchant_item', { windowId: A.window.id, enchantment: 0 }); await sleep(700); const s = await request('table-read'), item = A.window.items[0], row = s.notes.enchanted;
    expect('I2:enchanted', row.after !== '{}' && s.notes.enchantAdded.every(e => row.after.includes(e)), { added: s.notes.enchantAdded, after: row.after });
    expect('I2:text', row.key && item?.name && item.lore.some(l => l === 'Abilities' || l === 'No abilities have formed yet.'), item); await A.close();
  });
  await scenario('names', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'info' }); const before = (await request('snapshot')).players.OLAlpha;
    // Added 2026-12-25 with the look, before its first run: the name has the colour of the item's rarity, the first line says the rarity with its sign in that colour, the game's own rarity agrees, the traits follow, and each ability is listed in gold.
    const SHADES = { COMMON: ['§f', '◇ Common'], UNCOMMON: ['§e', '◆ Uncommon'], RARE: ['§b', '✦ Rare'], EPIC: ['§d', '★ Epic'] }, shade = SHADES[before.rarity] || [];
    const listed = before.lore.slice(before.lore.indexOf('§7Abilities') + 1).filter(l => !l.replace(/§./g, '').startsWith('  '));
    expect('L1:look', before.name.startsWith(shade[0]) && before.lore[0].startsWith(shade[0] + shade[1] + ' §8· §7') && /^§7Traits §f[a-z]+ §8· §f[a-z]+ §8· §f[a-z]+$/.test(before.lore[1])
      && listed.length > 0 && listed.every(l => l.startsWith('§6▸ ')), { name: before.name, rarity: before.rarity, lore: before.lore });
    const s = await request('rename', { name: 'Grandfathers Blade' }), now = s.players.OLAlpha;
    expect('I4:name', strip(now.name) === 'Grandfathers Blade' && now.lore.at(-1) === '§aKept by another plugin', now.lore);
    expect('I4:abilities', before.lore.every((l, i) => now.lore[i] === l) && now.lore.length === before.lore.length + 1, { before: before.lore, after: now.lore });
  });
  await scenario('transform', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'transform' }); await request('op'); await request('history'); const before = (await request('wear')).players.OLAlpha;
    for (const command of ['force-awaken', 'force-converge']) {
      const said = await A.command('ol ' + command), s = await request('snapshot'), now = s.players.OLAlpha;
      const verb = command === 'force-awaken' ? 'awakened' : 'converged', heard = said.map(strip), at = heard.findIndex(l => l.startsWith('Your '));
      expect('T2:' + verb, new RegExp('^Your [a-z]+ ' + verb + ': [A-Z][A-Za-z\' ]+$').test(heard[at]) && /^[A-Z][^<_]*[.!?]$/.test(heard[at + 1]) && heard.length === 3, said);
      expect('I5:' + command, said.some(l => l.startsWith(command === 'force-awaken' ? 'Awakening forced' : 'Convergence forced')) && ['held', 'key', 'enchants', 'damage'].every(k => now[k] === before[k]), { said, before: [before.held, before.enchants, before.damage, before.key], after: [now.held, now.enchants, now.damage, now.key], name: now.name });
    }
    await sleep(1200); const later = (await request('snapshot')).players.OLAlpha;
    expect('I5:stays', later.awakening !== 'dormant' && later.convergence !== 'none', [later.awakening, later.convergence]); expect('T1:transform', loreFaults(later.lore).length === 0, loreFaults(later.lore)); expect('I5:text', !/netherite|trident|elytra|[0-9a-f]{6}|variant/i.test([later.name, ...later.lore].join(' ')), later.lore);
  });
  await scenario('transform-kill', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'transform-kill' }); await request('history'); const before = (await request('wear')).players.OLAlpha;
    await request('kill'); await sleep(1200); const now = (await request('snapshot')).players.OLAlpha;
    expect('I6:kill', now.awakening !== 'dormant' && now.convergence !== 'none' && ['held', 'key', 'enchants'].every(k => now[k] === before[k]), { before, now });
  });
  const seen = 'Witness Imprint: ', beta = seen + 'OLBeta shares this chunk', alpha = seen + 'OLAlpha shares this chunk';
  await scenario('witness-walk', async () => {
    await place(4.5, 18.5); await request('fixture', { ...WITNESS, item: 'walk' }); await sleep(400); let a = A.chat.length, b = B.chat.length; await B.walk(-6);
    expect('W1:holder', told(A, a, seen).length === 1 && told(A, a, seen)[0] === beta, told(A, a, seen)); expect('W1:visitor', told(B, b, seen).length === 0, told(B, b, seen));
    await settle('walk'); a = A.chat.length; await B.walk(6); await B.walk(-6); expect('W2:quiet', told(A, a, seen).length === 0, told(A, a, seen));
  });
  await scenario('witness-teleport', async () => {
    await place(4.5, 30.5); await request('fixture', { ...WITNESS, item: 'teleport' }); await sleep(400); const a = A.chat.length; await request('goto', { player: B.name, x: 8.5 }); await sleep(900);
    expect('W3:teleport', told(A, a, seen).length === 1 && told(A, a, seen)[0] === beta, told(A, a, seen));
  });
  await scenario('witness-join', async () => {
    await place(4.5, 8.5); await B.leave(); await request('fixture', { ...WITNESS, item: 'join' }); await sleep(400); const a = A.chat.length; await B.join(); await sleep(900);
    expect('W3:join', told(A, a, seen).length === 1 && told(A, a, seen)[0] === beta, told(A, a, seen));
  });
  await scenario('witness-both', async () => {
    await place(4.5, 18.5); await request('fixture', { ...WITNESS, item: 'both-a' }); await request('fixture', { ...WITNESS, item: 'both-b', player: B.name }); await sleep(400); const a = A.chat.length, b = B.chat.length; await B.walk(-6);
    expect('W4:both', told(A, a, seen).join() === beta && told(B, b, seen).join() === alpha, [told(A, a, seen), told(B, b, seen)]);
  });
  await scenario('witness-unseen', async () => {
    await request('fixture', { ...WITNESS, item: 'unseen' });
    const attempt = async (id, prepare, target = 8.5) => { await place(4.5, 30.5); await prepare(); const a = A.chat.length; await request('goto', { player: B.name, x: target }); await sleep(900); expect(id, told(A, a, seen).length === 0, told(A, a, seen)); };
    await attempt('W5:next-chunk', async () => { await request('goto', { player: A.name, x: 14.5 }); await sleep(500); }, 16.5);
    await attempt('W5:invisible', () => request('invisible', { player: B.name })); await request('case', { role: 'witness-unseen' }); await request('give', { item: 'unseen' });
    await attempt('W5:spectator', () => request('mode', { player: B.name, mode: 'SPECTATOR' })); await request('mode', { player: B.name, mode: 'SURVIVAL' });
    await attempt('W5:hidden', () => request('hide', { other: B.name })); await request('case', { role: 'witness-unseen' }); await request('give', { item: 'unseen' });
    await place(4.5, 30.5); const a = A.chat.length; await request('goto', { player: B.name, x: 8.5 }); await sleep(900);
    expect('W5:control', told(A, a, seen).join() === beta, told(A, a, seen));
  });
  const insight = 'Material Insight: ';
  await scenario('copy-own', async () => {
    await place(.5, 30.5); await request('block', { data: 'minecraft:stone' }); await request('fixture', { ...INSIGHT, item: 'copy-a' }); const a = A.chat.length; await request('give', { item: 'copy-a', slot: 'OFF_HAND' });
    await A.click(2, 64, 0); await sleep(3200); const s = await request('snapshot'), logs = s.warnings.filter(w => w.role === 'copy-own');
    expect('D1:one-report', told(A, a, insight).length === 1 && told(A, a, insight)[0] === insight + 'stone | light level 15', told(A, a, insight)); expect('D1:message', dormant(A, a).length === 1, dormant(A, a)); expect('D1:log', logs.length === 1 && logs[0].text.includes('OLAlpha has two copies equipped'), logs);
  });
  await scenario('copy-other', async () => {
    await place(.5, 3.5); await request('block', { data: 'minecraft:stone' }); await request('fixture', { ...INSIGHT, item: 'copy-b' }); const a = A.chat.length, b = B.chat.length; await request('give', { item: 'copy-b', player: B.name }); await sleep(3200);
    const info = await B.command('ol info'); await B.click(2, 64, 0); await A.click(2, 64, 0); let s = await request('snapshot'); const logs = s.warnings.filter(w => w.role === 'copy-other');
    expect('D2:message', dormant(B, b).filter(l => !l.startsWith('This copy')).length === 1 && dormant(A, a).length === 0, [dormant(A, a), dormant(B, b)]);
    expect('D2:info', info.some(l => l.startsWith('This copy is dormant')), info); expect('D2:clicks', told(B, b, insight).length === 0 && told(A, a, insight).length === 1, [told(A, a, insight), told(B, b, insight)]);
    expect('D2:log', logs.length === 1 && logs[0].text.includes('OLAlpha is using one copy and OLBeta has another equipped'), logs);
    await settle('copy-b'); await request('clear'); await sleep(500); const later = B.chat.length; await B.click(2, 64, 0); expect('D3:freed', told(B, later, insight).length === 1, told(B, later, insight));
  });
  await scenario('hand-over', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'gift' }); await sleep(300); const before = await request('snapshot'), a = A.chat.length, b = B.chat.length; await A.drop(); await sleep(500);
    const lying = (await request('snapshot')).drops; await request('goto', { player: A.name, x: 30.5 }); await request('goto', { player: B.name, x: lying[0]?.[2] ?? 2.5 }); await sleep(3000);
    await request('block', { data: 'minecraft:stone' }); await request('goto', { player: B.name, x: .5 }); await sleep(400); await B.click(2, 64, 0); await sleep(1500); const s = await request('snapshot'), had = before.items.gift, has = s.items.gift;
    expect('D4:received', s.players.OLBeta.key === had.key && has.seed === had.seed && has.genes === had.genes && has.name === had.name && has.holder !== had.holder, { lying, held: s.players.OLBeta.held, holder: [had.holder, has.holder] });
    expect('D4:quiet', dormant(A, a).length + dormant(B, b).length === 0 && s.warnings.every(w => w.role !== 'hand-over'), s.warnings.filter(w => w.role === 'hand-over')); expect('D4:works', told(B, b, insight).length === 1, told(B, b, insight));
  });
  await scenario('harvest', async () => {
    await place(.5, 30.5); await request('fixture', { abilities: 'survival.gentle_harvest,precision.material_insight', trait: 'PRECISION_AFFINITY', gene: 1, item: 'harvest' });
    const field = async () => { await request('block', { data: 'minecraft:farmland[moisture=7]' }); await request('block', { y: 65, data: 'minecraft:wheat[age=7]' }); };
    await field(); const a = A.chat.length; await A.click(2, 65, 0); await A.dig(2, 65, 0); let s = await request('snapshot');
    expect('A1:recovering', told(A, a, insight).length === 1 && s.crop === 'minecraft:air' && s.tick < s.items.harvest.readyAt, { crop: s.crop, tick: s.tick, readyAt: s.items.harvest.readyAt });
    await settle('harvest'); await request('goto', { player: A.name, x: .5 }); const seeds = d => d.filter(i => i[0] === 'WHEAT_SEEDS').reduce((n, i) => n + i[1], 0); await field(); const earlier = seeds((await request('snapshot')).drops); await A.dig(2, 65, 0); s = await request('snapshot');
    expect('A1:ready', s.crop === 'minecraft:wheat[age=0]', { crop: s.crop, seedDrops: [earlier, seeds(s.drops)], said: A.chat.slice(a) });
  });
  await scenario('boots', async () => {
    await place(.5, 30.5); const speed = async () => (await request('snapshot')).players.OLAlpha.speed; const plainSpeed = await speed(); await request('fixture', { abilities: 'mobility.fleetfoot', item: 'boots', slot: 'FEET' }); await sleep(400); const worn = await speed(); await request('clear', { slot: 'FEET' }); await sleep(400); const after = await speed();
    const near = (v, w) => Math.abs(v - w) < 1e-6; expect('A2:speed', near(plainSpeed, .1) && near(worn, .105) && near(after, .1), [plainSpeed, worn, after]);
  });
  if (process.env.COMPANIONS) await scenario('companions', async () => {
    await place(.5, 30.5); await request('op'); const speed = async () => (await request('snapshot')).players.OLAlpha.speed, near = (v, w) => Math.abs(v - w) < 1e-6;
    const papi = async name => (await A.command(`papi parse me %obtuseloot_${name}%`)).join('|'), names = ['luckperms', 'placeholderapi', 'auraskills'];
    const seen = []; for (const name of names) seen.push(await papi('integration_' + name)); expect('X1:detected', seen.every(v => v === 'true'), seen);
    const bare = await speed(); await request('fixture', { abilities: 'mobility.fleetfoot', item: 'companions', slot: 'FEET' }); await sleep(600); const worn = await speed();
    const shown = [await papi('feet_abilities'), await papi('equipped_count')]; expect('X3:placeholders', shown[0].includes('Fleetfoot') && shown[1] === '1', shown);
    const node = 'lp user OLAlpha permission ', id = 'obtuseloot.ability.mobility.fleetfoot';
    await request('console', { command: `${node}set ${id} false` }); await sleep(1500); const refused = (await request('snapshot')).players.OLAlpha, denied = refused.speed; await request('console', { command: `${node}unset ${id}` }); await sleep(1500); const back = await speed();
    expect('X2:denied', near(denied, .1) && near(back, .105), [refused.fleetfootAllowed, denied, back]); await request('clear', { slot: 'FEET' }); await sleep(600); expect('X4:speed', near(bare, .1) && near(worn, .105) && near(await speed(), .1), [bare, worn, await speed()]);
  });
  await scenario('comparator', async () => {
    await place(.5, 30.5); await request('fixture', { abilities: 'engineering.redstone_sympathy', trait: 'PRECISION_AFFINITY', gene: 1, item: 'circuit' }); await request('block', { data: 'minecraft:comparator[facing=east,mode=compare,powered=false]' }); const a = A.chat.length; await A.click(2, 64, 0); const s = await request('snapshot'), got = told(A, a, 'Redstone Sympathy: ');
    expect('A3:comparator', got.length === 1 && got[0] === 'Redstone Sympathy: comparator | not powered | compare mode | facing east' && s.block.includes('mode=subtract'), { got, block: s.block });
  });
  // What an item tells while its holder travels stands at the top of the screen; the line above the hotbar stays empty (the owner's rule of 2026-12-24).
  const crossing = async () => { await request('goto', { player: A.name, x: 14.5 }); await sleep(500); const chat = A.chat.length, bar = A.bar.length, top = A.top.length; await A.walk(3); return { top: A.top.slice(top).map(strip), chat: A.chat.slice(chat).map(strip), bar: A.bar.slice(bar).map(strip) }; };
  const parent = async item => { const s = await request('parents'); return s.notes.parents.includes(s.items[item].key); };
  const poppy = async (wall = 'air') => { await request('at', { x: 19, y: 63, z: 3, data: 'minecraft:grass_block' }); await request('at', { x: 19, z: 3, data: 'minecraft:poppy' }); for (let z = 0; z <= 5; z++) for (const y of [64, 65, 66]) await request('at', { x: 18, y, z, data: 'minecraft:' + wall }); };
  await scenario('sense-travel', async () => {
    await place(14.5, 60.5); await poppy('stone'); await request('sense', { item: 'poppies', program: 'on_world_scan tell holder/near:poppy[]:8.where' }); await sleep(400);
    let got = await crossing(); expect('E2:walled', got.top.length === 0 && got.bar.length === 0 && got.chat.length === 0, got);
    await poppy(); got = await crossing(); expect('E1:told', got.bar.length === 0 && got.top.length === 1 && /^Poppy Sense: poppy [45] blocks south-east$/.test(got.top[0]) && got.chat.length === 0, got);
    const before = await parent('poppies'); await A.click(17, 63, 1); const other = await parent('poppies'); await A.dig(19, 64, 3); const after = await parent('poppies'), left = (await request('snapshot')).drops;
    expect('E3:credit', !before && !other && after, { before, other, after, left });
    // Every item here that was of use for something this holder deals with may be the parent, each with the chance the place gives it.
    const chances = (await request('chances')).notes.chances, kin = []; let own = null;
    for (let batch = 0; batch < 12 && (own === null || kin.filter(k => k.parent === own.key).length < 16); batch++) { const s = await request('offspring'); own = s.items.poppies; kin.push(...s.notes.offspring); }
    const mine = kin.filter(k => k.parent === own.key), same = mine.filter(k => k.abilities.includes(own.abilities.slice(1, -1))).length, strangers = kin.filter(k => !(k.parent in chances)).length;
    expect('E5:descend', strangers === 0 && chances[own.key] > 0 && mine.length >= 16 && same > 0 && same < mine.length && kin.every(k => k.abilities !== '[]'),
      { own: own.abilities, chance: chances[own.key], parents: Object.keys(chances).length, born: kin.length, mine: mine.length, same, strangers, abilities: mine.map(k => k.abilities) });
  });
  await scenario('sense-one-line', async () => {
    await place(14.5, 60.5); await poppy(); await request('at', { x: 19, y: 63, z: 5, data: 'minecraft:grass_block' }); await request('at', { x: 19, z: 5, data: 'minecraft:dandelion' });
    await request('sense', { item: 'first', program: 'on_world_scan tell holder/near:poppy[]:8.where' }); await request('sense', { item: 'second', slot: 'OFF_HAND', program: 'on_world_scan tell holder.biome' }); await sleep(400);
    let got = await crossing(); expect('E11:one-line', got.bar.length === 0 && got.top.length === 2 && /^Poppy Sense: poppy [45] blocks south-east$/.test(got.top[0]) && got.top[1].startsWith(got.top[0] + ' \u00b7 ') && /: biome [a-z ]+$/.test(got.top[1]) && got.top[1].length <= 80 && got.chat.length === 0, got);
    await request('sense', { item: 'third', program: 'on_world_scan tell holder/near:poppy[]:8.where' }); await request('sense', { item: 'fourth', slot: 'OFF_HAND', program: 'on_world_scan tell holder/near:dandelion[]:8.where' }); await sleep(1500);
    got = await crossing(); expect('E12:no-room', got.bar.length === 0 && got.top.length === 1 && /^Poppy Sense: poppy [45] blocks south-east$/.test(got.top[0]) && got.chat.length === 0, got);
    await request('clear', { slot: 'HAND' }); await sleep(1500); got = await crossing(); expect('E12:told-later', got.bar.length === 0 && got.top.length === 1 && /^Dandelion Sense: dandelion \d blocks? [a-z-]+$/.test(got.top[0]), got);
    await request('clear', { slot: 'OFF_HAND' }); await request('at', { x: 19, z: 5, data: 'minecraft:air' }); await sleep(600);
  });
  await scenario('sense-click', async () => {
    await place(.5, 60.5); await request('at', { x: 2, z: 0, data: 'minecraft:poppy' }); await request('sense', { item: 'namer', program: 'on_block_inspect tell target.kind' }); await sleep(400);
    const from = A.chat.length; await A.click(2, 64, 0); await settle('namer'); await A.click(2, 64, 0); await settle('namer'); const said = A.chat.slice(from).map(strip), clicked = await parent('namer'); await A.dig(2, 64, 0); const broken = await parent('namer');
    expect('E4:clicks', said.length === 2 && said.every(l => l === 'Name Sense: poppy') && !clicked && broken, { said, clicked, broken });
  });
  await scenario('sense-hidden', async () => {
    await place(.5, 60.5); for (const y of [64, 65]) await request('at', { x: 2, y, z: 0, data: 'minecraft:stone' }); await request('at', { x: 2, y: 63, z: 0, data: 'minecraft:diamond_ore' });
    await request('sense', { item: 'digger', program: 'on_block_inspect tell target/down/down.kind' }); await sleep(400);
    let from = A.chat.length; await A.click(2, 65, 0); await settle('digger'); const hidden = A.chat.slice(from).map(strip);
    await request('at', { x: 1, y: 63, z: 0, data: 'minecraft:air' }); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:air' }); from = A.chat.length; await A.click(2, 65, 0); await settle('digger'); const open = A.chat.slice(from).map(strip);
    await request('at', { x: 1, y: 63, z: 0, data: 'minecraft:stone' }); await request('at', { x: 2, y: 65, z: 0, data: 'minecraft:air' });
    expect('E7:hidden', hidden.length === 0 && open.length === 1 && open[0] === 'Name Sense: diamond ore 2 blocks east and 1 block down', { hidden, open });
  });
  await scenario('sense-return', async () => {
    await place(.5, 60.5); await request('at', { x: 2, z: 0, data: 'minecraft:stone' }); await request('at', { x: -7, z: 0, data: 'minecraft:stone' }); await request('sense', { item: 'returner', program: 'on_block_inspect tell mark.where + target.remember' }); await sleep(400);
    const from = A.chat.length; for (let i = 0; i < 3; i++) { await A.click(2, 64, 0); await settle('returner'); } await sleep(1500); const stayed = await parent('returner');
    await A.walk(-6); await A.click(-7, 64, 0); await settle('returner'); await sleep(1500); const away = await parent('returner'); await A.walk(6); await sleep(1500); const back = await parent('returner');
    expect('E8:return', !stayed && !away && back, { stayed, away, back, said: A.chat.slice(from).map(strip) });
  });
  await scenario('sense-marks', async () => {
    const ask = async () => { const from = B.chat.length; await B.click(26, 64, 0); await settle('reader'); return B.chat.slice(from).map(strip); };
    await place(.5, 24.5); await request('at', { x: 2, z: 0, data: 'minecraft:diamond_ore' }); await request('at', { x: 26, z: 0, data: 'minecraft:stone' });
    await request('sense', { item: 'marker', program: 'on_block_inspect tell target.remember' }); await request('sense', { player: B.name, item: 'reader', program: 'on_block_inspect tell target/near:mark_of_diamond_ore[]:6.where' }); await sleep(400);
    const unmarked = await ask(), start = A.chat.length; await A.click(2, 64, 0); await settle('marker'); const left = A.chat.slice(start).map(strip), marked = await ask(), early = [await parent('marker'), await parent('reader')];
    expect('E9:told', unmarked.length === 0 && left.join() === 'Path Sense: diamond ore marked' && marked.length === 1 && /^Diamond Ore Mark Sense: mark of diamond ore 2[1-3] blocks west$/.test(marked[0]), { unmarked, left, marked });
    await request('goto', { player: B.name, x: .5 }); await sleep(700); await B.mine(2, 64, 0); const mined = (await request('snapshot')).drops, late = [await parent('marker'), await parent('reader')];
    await request('goto', { player: B.name, x: 24.5 }); await sleep(700); const gone = await ask();
    expect('E9:credit', !early.includes(true) && !late.includes(false), { early, late, mined }); expect('E9:gone', gone.length === 0, gone);
  });
  await scenario('sense-acts', async () => {
    const fire = async () => (await request('look', { x: 19, z: 3 })).notes.look;
    await place(14.5, 60.5); await poppy(); await request('at', { x: 19, z: 3, data: 'minecraft:campfire[lit=false]' });
    await request('sense', { item: 'walker', program: 'on_world_scan tell holder/near:campfire[lit=false]:8.do-kindle' }); await sleep(400);
    const alone = await crossing(), untouched = await fire(); expect('E10:alone', alone.top.length === 0 && alone.bar.length === 0 && alone.chat.length === 0 && untouched.includes('lit=false'), { alone, untouched });
    await request('sense', { item: 'kindler', program: 'on_block_inspect tell target/near:campfire[lit=false]:8.do-kindle' }); await request('permit', { ability: 'survival.kindle', value: 'false' }); await sleep(1200);
    let from = A.chat.length; await A.click(17, 63, 1); await sleep(500); const refused = A.chat.slice(from).map(strip), cold = await fire(); await request('permit', { ability: 'survival.kindle', value: 'true' }); await sleep(1200);
    expect('E10:refused', refused.length === 0 && cold.includes('lit=false'), { refused, cold });
    const before = await parent('kindler'); from = A.chat.length; await A.click(17, 63, 1); await sleep(500); const said = A.chat.slice(from).map(strip), lit = await fire(), after = await parent('kindler');
    expect('E10:lit', said.length === 1 && /^Campfire Kindle Reflex: campfire \d blocks? [a-z-]+, lit the campfire$/.test(said[0]) && lit.includes('lit=true'), { said, lit });
    expect('E10:credit', !before && after, { before, after }); await request('at', { x: 19, z: 3, data: 'minecraft:air' });
  });
  await scenario('sense-cost', async () => { await place(15.5, 60.5); await request('crossings'); await sleep(9500);
    // Added 2026-12-24: the search itself, which the crossing event only books. Six items, each with one sense of so many readings, at reach ten and at six.
    for (const [label, readings, range] of [['short', 2, 10], ['long', 12, 10], ['long-reach-6', 12, 6], ['longest', 20, 10]]) { await request('scans', { label, readings, range }); await sleep(38500); }
    const s = await request('snapshot'), scans = Object.fromEntries(Object.entries(s.notes).filter(([k]) => k.startsWith('scans:')));
    console.log('COST', JSON.stringify({ crossing: s.notes.crossings, ...scans }));
    results.push({ id: 'sense-cost', passed: !!s.notes.crossings && Object.keys(scans).length === 4, detail: { crossing: s.notes.crossings, ...scans } }); });
  // ---- abilities that act: one ability on one item with middling genes, see README D1 to D31 ----
  const me = s => s.players.OLAlpha, deed = (abilities, extra = {}) => request('deed', { abilities, ...extra }), near = (v, w) => Math.abs(v - w) < 1e-6;
  const has = (s, who, type) => pieces(s.visible.filter(v => v.place === who && v.type === type), v => v.amount);
  await scenario('wards', async () => {
    await place(.5, 30.5); await request('state', { health: 20 }); const bare = me(await request('hurt', { type: 'fall', amount: 7 })).health;
    await deed('survival.feather_landing'); await request('state', { health: 20 }); const bar = A.bar.length; const first = me(await request('hurt', { type: 'fall', amount: 7 })).health; await sleep(300);
    const second = me(await request('hurt', { type: 'fall', amount: 7 })).health; expect('D1:feather-landing', bare === 13 && first === 19 && second === 12 && A.bar.slice(bar).map(strip).includes('Feather Landing: softened your fall'), { bare, first, second, bar: A.bar.slice(bar).map(strip) });
    await request('clear'); await request('state', { health: 20, fire: 200 }); await sleep(1500); const burnt = me(await request('snapshot')).health;
    await deed('survival.quench'); await request('state', { health: 20, fire: 200 }); await sleep(1500); let s = me(await request('snapshot')); expect('D2:quench', burnt < 20 && s.health === 20 && s.fire <= 0, { burnt, health: s.health, fire: s.fire });
    await deed('survival.deep_breath'); await request('state', { health: 20, air: 0 }); s = me(await request('hurt', { type: 'drown', amount: 2 })); expect('D3:deep-breath', s.health === 20 && s.air === 100, { health: s.health, air: s.air });
    // A cactus the player leans on: the server only calls damage "contact" when a block did it.
    const lean = async () => { await request('at', { x: 1, z: 0, data: 'minecraft:cactus' }); await request('state', { health: 20 }); await request('goto', { player: A.name, x: .72 }); await sleep(1600); const got = me(await request('snapshot')).health;
      await request('at', { x: 1, z: 0, data: 'minecraft:air' }); await request('goto', { player: A.name, x: .5 }); await sleep(300); return got; };
    await request('clear'); const pricked = await lean(); await deed('survival.hardy_skin'); const quiet = [A.bar.length, A.chat.length], unhurt = await lean();
    expect('D4:hardy-skin', pricked < 20 && unhurt === 20 && A.bar.length === quiet[0] && A.chat.length === quiet[1], { pricked, unhurt, said: [A.bar.slice(quiet[0]), A.chat.slice(quiet[1])] });
    await deed('mobility.soft_wings'); await request('state', { health: 20 }); s = me(await request('hurt', { type: 'fly_into_wall', amount: 10 })); expect('D5:soft-wings', s.health === 18, { health: s.health });
    await deed('survival.second_wind'); await request('state', { health: 20 }); const light = me(await request('hurt', { type: 'generic', amount: 8 })); await sleep(200); const heavy = me(await request('hurt', { type: 'generic', amount: 7 })); await sleep(200); s = me(await request('snapshot'));
    expect('D6:second-wind', light.health === 12 && !light.effects.includes('speed') && heavy.health === 5 && s.effects.includes('speed'), { light: [light.health, light.effects], heavy: [heavy.health, s.effects] });
    const meal = async () => { await request('stock', { type: 'PUFFERFISH' }); await request('state', { food: 10 }); await sleep(300); await A.eat(); const now = me(await request('snapshot')); return { ate: now.food > 10, ill: now.effects.filter(e => ['hunger', 'nausea', 'poison'].includes(e)) }; };
    await request('case', { role: 'wards' }); await place(.5, 30.5); const sick = await meal(); await request('case', { role: 'wards' }); await place(.5, 30.5); await deed('survival.clean_blood', { type: 'iron_boots', slot: 'FEET' }); const spared = await meal();
    expect('D32:clean-blood', sick.ate && sick.ill.length === 3 && spared.ate && spared.ill.length === 2, { sick, spared });
  });
  await scenario('strikes', async () => {
    await place(.5, 30.5); const cow = async extra => (await request('mob', { type: 'COW', health: 100, ...extra })).notes;
    await deed('combat.marking_strike', { type: 'iron_sword' }); let n = await cow({ name: 'marked' }); await sleep(700); let bar = A.bar.length; await A.attack(n['mob:marked']); let s = await request('snapshot');
    expect('D7:marking-strike', s.mobs.marked.glowing && A.bar.slice(bar).map(strip).includes('Marking Strike: marked the cow'), { mob: s.mobs.marked, bar: A.bar.slice(bar).map(strip) });
    await request('case', { role: 'strikes' }); await deed('combat.staggering_blow', { type: 'iron_sword' }); n = await cow({ name: 'slowed' }); await sleep(700); await A.attack(n['mob:slowed']); s = await request('snapshot');
    expect('D8:staggering-blow', s.mobs.slowed.effects.includes('slowness'), s.mobs.slowed);
    await request('case', { role: 'strikes' }); await deed('combat.grapple_strike', { type: 'iron_sword' }); n = await cow({ name: 'pushed', x: .5, z: -2.5 }); await sleep(700); await A.attack(n['mob:pushed']); await sleep(600);
    n = await cow({ name: 'pulled', x: 3.5 }); await sleep(300); await A.sneak(true); await A.attack(n['mob:pulled']); await sleep(600); await A.sneak(false); s = await request('snapshot');
    expect('D9:grapple-strike', s.mobs.pushed.z <= -2.5 && s.mobs.pulled.x < 3.2, { pushedZ: s.mobs.pushed.z, pulledX: s.mobs.pulled.x });
    const slay = async () => { n = await cow({ name: 'slain', health: 1, x: 3.5 }); await sleep(700); await A.attack(n['mob:slain']); await sleep(800); const now = await request('snapshot'); return { ground: has(now, 'ground', 'BEEF') + has(now, 'ground', 'LEATHER'), taken: has(now, 'OLAlpha', 'BEEF') }; };
    await request('case', { role: 'strikes' }); await request('stock', { type: 'IRON_SWORD' }); const lay = await slay(); await request('case', { role: 'strikes' }); await deed('gathering.reapers_reach', { type: 'iron_sword' }); const came = await slay();
    expect('D33:reapers-reach', lay.ground > 0 && lay.taken === 0 && came.ground === 0 && came.taken > 0, { without: lay, with: came });
    // After the husk's first blow: whom it is after, eight times over a second and a half.
    const hunt = async health => { await request('state', { health }); await request('mob', { type: 'HUSK', aware: true }); let hit = false; for (let i = 0; i < 60 && !hit; i++) { await sleep(150); hit = me(await request('snapshot')).health < health; }
      const after = []; for (let i = 0; i < 8; i++) { after.push((await request('snapshot')).mobs.HUSK.target); await sleep(180); } return { hit, after }; };
    await request('case', { role: 'strikes' }); await place(.5, 30.5); const hunted = await hunt(20); await request('case', { role: 'strikes' }); await place(.5, 30.5); await deed('stealth.smoke_veil'); const veiled = await hunt(7);
    expect('D34:smoke-veil', hunted.hit && hunted.after.every(t => t === 'OLAlpha') && veiled.hit && veiled.after.every(t => t === null), { without: hunted, with: veiled });
    await request('case', { role: 'strikes' }); await place(.5, 5.5); await deed('support.guardian_strike', { type: 'iron_sword' }); n = (await request('mob', { type: 'HUSK', target: 'OLBeta' })).notes; await request('mob', { type: 'HUSK', name: 'second', target: 'OLBeta', x: 4.5, z: 2.5 }); await sleep(700);
    const before = (await request('snapshot')).mobs; await A.attack(n['mob:HUSK']); s = await request('snapshot');
    expect('D10:guardian-strike', before.HUSK.target === 'OLBeta' && before.second.target === 'OLBeta' && s.mobs.HUSK.target === 'OLAlpha' && s.mobs.second.target === 'OLAlpha', { before: [before.HUSK.target, before.second.target], after: [s.mobs.HUSK.target, s.mobs.second.target] });
  });
  await scenario('harvests', async () => {
    await place(.5, 30.5); await request('stock', { type: 'IRON_PICKAXE' }); await request('at', { x: 4, z: 0, data: 'minecraft:stone' }); await sleep(400); await A.mine(4, 64, 0); await sleep(600); let s = await request('snapshot');
    const left = [has(s, 'ground', 'COBBLESTONE'), has(s, 'OLAlpha', 'COBBLESTONE')]; await request('case', { role: 'harvests' }); await place(.5, 30.5);
    await deed('gathering.magnet_hands'); await request('at', { x: 4, z: 0, data: 'minecraft:stone' }); await sleep(400); await A.mine(4, 64, 0); await sleep(600); s = await request('snapshot');
    expect('D11:magnet-hands', left[0] === 1 && left[1] === 0 && has(s, 'ground', 'COBBLESTONE') === 0 && has(s, 'OLAlpha', 'COBBLESTONE') === 1, { without: left, with: [has(s, 'ground', 'COBBLESTONE'), has(s, 'OLAlpha', 'COBBLESTONE')] });
    await request('case', { role: 'harvests' }); await place(.5, 30.5); await deed('engineering.smelters_touch'); await request('block', { data: 'minecraft:iron_ore' }); await sleep(400); await A.mine(2, 64, 0); await sleep(600); s = await request('snapshot');
    const got = s.visible.map(v => v.type).filter(t => /IRON/.test(t) && t !== 'IRON_PICKAXE'); expect('D12:smelters-touch', got.length === 1 && got[0] === 'IRON_INGOT', got);
    await request('case', { role: 'harvests' }); await place(.5, 30.5); await deed('survival.sapling_promise', { type: 'iron_axe' }); await request('stock', { type: 'OAK_SAPLING', amount: 2, slot: 'OFF_HAND' });
    await request('at', { x: 2, y: 63, z: 0, data: 'minecraft:dirt' }); await request('block', { data: 'minecraft:oak_log' }); await sleep(400); await A.mine(2, 64, 0); await sleep(600); s = await request('snapshot');
    expect('D13:sapling-promise', s.block.startsWith('minecraft:oak_sapling') && has(s, 'OLAlpha', 'OAK_SAPLING') === 1, { block: s.block, saplings: has(s, 'OLAlpha', 'OAK_SAPLING') });
  });
  await scenario('gestures', async () => {
    await place(.5, 5.5); await deed('survival.kindle'); await request('block', { data: 'minecraft:campfire[lit=false]' }); await sleep(400); await A.click(2, 64, 0); await sleep(400); let s = await request('snapshot');
    expect('D14:kindle', s.block.includes('lit=true'), s.block);
    await request('case', { role: 'gestures' }); await place(.5, 5.5); await deed('survival.nurture'); await request('state', { food: 20 }); await request('block', { data: 'minecraft:farmland[moisture=7]' }); await request('block', { y: 65, data: 'minecraft:wheat[age=3]' }); await sleep(400);
    await A.click(2, 65, 0); await sleep(400); const upright = (await request('snapshot')).crop; await A.sneak(true); await A.click(2, 65, 0); await sleep(400); await A.sneak(false); s = await request('snapshot');
    expect('D15:nurture', upright === 'minecraft:wheat[age=3]' && s.crop === 'minecraft:wheat[age=4]' && me(s).food === 19, { upright, crop: s.crop, food: me(s).food });
    await request('case', { role: 'gestures' }); await place(.5, 5.5); await deed('engineering.twin_doors');
    for (const [z, hinge] of [[0, 'left'], [1, 'right']]) for (const [y, half] of [[64, 'lower'], [65, 'upper']]) await request('at', { x: 2, y, z, data: `minecraft:oak_door[facing=east,half=${half},hinge=${hinge},open=false]` });
    await sleep(400); await A.click(2, 64, 0); await sleep(400); const clicked = (await request('look', { x: 2, z: 0 })).notes.look, other = (await request('look', { x: 2, z: 1 })).notes.look;
    expect('D16:twin-doors', clicked.includes('open=true') && other.includes('open=true'), { clicked, other });
    await request('case', { role: 'gestures' }); await place(.5, 5.5); await deed('social.town_crier'); await request('block', { data: 'minecraft:bell[attachment=floor,facing=north,powered=false]' }); await sleep(400); const heard = [B.bar.length, B.chat.length]; await A.click(2, 64, 0); await sleep(500);
    const lines = B.bar.slice(heard[0]).map(strip).concat(B.chat.slice(heard[1]).map(strip)); expect('D17:town-crier', lines.length === 1 && lines[0].startsWith('Town Crier: OLAlpha rings the bell'), lines);
    await request('case', { role: 'gestures' }); await place(.5, 5.5); await deed('engineering.stoke'); await request('furnace'); await sleep(1200); const cold = (await request('look', { x: 2 })).notes.cook; await A.click(2, 64, 0); await sleep(300);
    const stoked = (await request('look', { x: 2 })).notes.cook; if (A.window) await A.close(); expect('D18:stoke', cold > 0 && stoked - cold >= 55, { cold, stoked });
  });
  await scenario('company', async () => {
    await place(.5, 2.5); await deed('support.menders_touch'); await request('state', { player: 'OLBeta', health: 10 }); await sleep(400); let bar = B.bar.length; await A.touch(B.entityId); await sleep(300); let s = await request('snapshot');
    expect('D19:menders-touch', s.players.OLBeta.health === 14 && me(s).health === 16 && B.bar.slice(bar).map(strip).includes('Mender\'s Touch: OLAlpha gave you some of their health'), { given: s.players.OLBeta.health, kept: me(s).health, bar: B.bar.slice(bar).map(strip) });
    await request('case', { role: 'company' }); await place(.5, 2.5); await deed('social.open_hand'); await request('stock', { type: 'BREAD', amount: 3, slot: 'OFF_HAND' }); await sleep(400); await A.sneak(true); await A.touch(B.entityId, true); await sleep(300); s = await request('snapshot');
    const bread = [has(s, 'OLAlpha', 'BREAD'), has(s, 'OLBeta', 'BREAD')]; await deed('survival.kindle', { type: 'shield', slot: 'OFF_HAND', item: 'gift' }); await sleep(1500); await A.touch(B.entityId, true); await sleep(300); await A.sneak(false); s = await request('snapshot');
    expect('D20:open-hand', bread[0] === 2 && bread[1] === 1 && has(s, 'OLAlpha', 'SHIELD') === 1 && has(s, 'OLBeta', 'SHIELD') === 0, { bread, shields: [has(s, 'OLAlpha', 'SHIELD'), has(s, 'OLBeta', 'SHIELD')] });
    await request('case', { role: 'company' }); await place(.5, 30.5); await deed('social.pack_order'); let n = (await request('mob', { type: 'WOLF', name: 'told', owned: true, aware: true })).notes; await request('mob', { type: 'WOLF', name: 'other', owned: true, aware: true, z: 2.5 }); await sleep(700);
    bar = A.bar.length; await A.touch(n['mob:told']); await sleep(900); s = await request('snapshot'); expect('D21:pack-order', s.mobs.told.sitting && s.mobs.other.sitting, { told: s.mobs.told.sitting, other: s.mobs.other.sitting, bar: A.bar.slice(bar).map(strip), chat: A.chat.slice(-3).map(strip) });
    await request('case', { role: 'company' }); await place(.5, 30.5); await deed('social.soothing_hand'); n = (await request('mob', { type: 'WOLF', angry: true, target: 'OLAlpha', difficulty: 'EASY' })).notes; await sleep(700); const was = (await request('snapshot')).mobs.WOLF;
    await A.touch(n['mob:WOLF']); await sleep(300); s = await request('snapshot'); expect('D22:soothing-hand', was.angry && was.target === 'OLAlpha' && !s.mobs.WOLF.angry && s.mobs.WOLF.target === null, { was: [was.angry, was.target], now: [s.mobs.WOLF.angry, s.mobs.WOLF.target] });
    for (let again = 0; again < +(process.env.AGAIN || 1); again++) { // AGAIN=30 repeats this one check, to catch a failure that comes once in many runs
    await request('case', { role: 'company' }); await place(.5, 30.5); await deed('social.shepherds_call'); n = (await request('mob', { type: 'COW', name: 'near', aware: true })).notes; await request('mob', { type: 'COW', name: 'far', aware: true, x: 9.5 }); await request('mob', { type: 'COW', name: 'aside', aware: true, x: 7.5, z: 2.5 }); if (process.env.BLOCKER) await request('mob', { type: 'COW', name: 'blocker', x: +process.env.BLOCKER });
    await sleep(700); await A.touch(n['mob:near']); const came = { far: [], aside: [], near: [] }, way = { far: [], aside: [], near: [] }; for (let i = 0; i < 10; i++) { await sleep(400); s = await request('snapshot'); for (const cow in came) { came[cow].push(Math.round(s.mobs[cow].x * 10) / 10); way[cow].push([Math.round(s.mobs[cow].z * 10) / 10, s.mobs[cow].to, (s.mobs[cow].goals || []).join('+')]); } }
    expect('D23:shepherds-call' + (again ? '#' + again : ''), Math.min(...came.far) < 4.5 && Math.min(...came.aside) < 4.5, { ...came, way, caller: [me(s).x, me(s).z] });
    }
    await request('case', { role: 'company' }); await place(.5, 30.5); await deed('social.shepherds_call'); n = (await request('mob', { type: 'COW', name: 'near', aware: true })).notes; await request('mob', { type: 'COW', name: 'far', aware: true, x: 9.5 });
    await request('wanderer', { name: 'far', x: 16 }); await sleep(700); const left = (await request('snapshot')).mobs.far.x; await A.touch(n['mob:near']); const back = [];
    for (let i = 0; i < 10; i++) { await sleep(400); s = await request('snapshot'); back.push([Math.round(s.mobs.far.x * 10) / 10, (s.mobs.far.goals || []).join('+')]); }
    expect('D36:called-from-wandering', left > 9.6 && Math.min(...back.map(b => b[0])) < 4.5 && back[0][1].includes('called'), { left, back });
    await request('case', { role: 'company' }); await place(30.5, .5); await deed('support.companions_pace', { player: 'OLBeta', type: 'iron_boots', slot: 'FEET' }); await sleep(600); await request('goto', { player: A.name, x: 1.5 }); await sleep(1200); s = await request('snapshot');
    expect('D24:companions-pace', me(s).effects.includes('speed') && !s.players.OLBeta.effects.includes('speed'), { arriving: me(s).effects, wearer: s.players.OLBeta.effects });
    await request('case', { role: 'company' }); await place(.5, 2.5); await deed('social.shared_meal', { type: 'iron_boots', slot: 'FEET' }); await request('stock', { type: 'BREAD', amount: 2 }); await request('state', { food: 10 }); await request('state', { player: 'OLBeta', food: 10 }); await sleep(400);
    await A.eat(); s = await request('snapshot'); expect('D29:shared-meal', me(s).food === 15 && s.players.OLBeta.food === 12, { eater: me(s).food, other: s.players.OLBeta.food });
    await request('case', { role: 'company' }); await place(.5, 30.5); await deed('survival.nursery', { type: 'iron_boots', slot: 'FEET' }); await request('stock', { type: 'WHEAT', amount: 2 });
    n = (await request('mob', { type: 'COW', name: 'one', aware: true })).notes; n = (await request('mob', { type: 'COW', name: 'two', aware: true, z: 1.5 })).notes; await sleep(700); await A.touch(n['mob:one']); await A.touch(n['mob:two']);
    let young = []; for (let i = 0; i < 40 && !young.length; i++) { await sleep(500); young = (await request('snapshot')).young; } await sleep(300); young = (await request('snapshot')).young;
    expect('D30:nursery', young.length === 1 && young[0] > -17500 && young[0] < -16000, young);
  });
  await scenario('moves', async () => {
    await place(.5, 30.5); await deed('sensing.night_eyes'); await sleep(400); await A.sneak(true); await A.sneak(false); const day = me(await request('snapshot')).effects; await request('console', { command: 'time set 18000' }); await sleep(600);
    await A.sneak(true); await A.sneak(false); let s = await request('snapshot'); expect('D25:night-eyes', !day.includes('night_vision') && me(s).effects.includes('night_vision'), { day, night: me(s).effects });
    await request('case', { role: 'moves' }); await place(.5, 30.5); const hunted = async () => { await request('state', { rest: 100000 }); await request('mob', { type: 'PHANTOM', aware: true, x: .5, y: 74 }); let target = null; for (let i = 0; i < 16 && !target; i++) { await sleep(500); target = (await request('snapshot')).mobs.PHANTOM.target; } return target; };
    const bare = await hunted(); await request('case', { role: 'moves' }); await place(.5, 30.5); await deed('survival.unhaunted', { type: 'iron_helmet', slot: 'HEAD' }); await sleep(400); const worn = await hunted();
    expect('D26:unhaunted', bare === 'OLAlpha' && worn === null, { bare, worn });
    const landing = async () => { await request('at', { x: 2, y: 63, z: 0, data: 'minecraft:farmland[moisture=7]' }); await request('goto', { player: A.name, x: 2.5, y: 67 }); await sleep(500); await A.fall(63.9375); const block = (await request('look', { x: 2, y: 63 })).notes.look; await request('goto', { player: A.name, x: .5 }); await sleep(400); return block; };
    await request('case', { role: 'moves' }); await place(.5, 30.5); const trampled = await landing(); await deed('survival.light_step', { type: 'iron_boots', slot: 'FEET' }); await sleep(400); const kept = await landing();
    expect('D27:light-step', trampled === 'minecraft:dirt' && kept.startsWith('minecraft:farmland'), { trampled, kept });
    await request('case', { role: 'moves' }); await place(.5, 30.5); await deed('mobility.slide'); await sleep(400); let pushes = A.pushes; await A.sneak(true); await A.sneak(false); const walking = A.pushes - pushes; await A.sprint(); pushes = A.pushes; await A.sneak(true); await sleep(300); await A.sneak(false); await A.sprint(false);
    expect('D31:slide', walking === 0 && A.pushes - pushes === 1, { walking, sprinting: A.pushes - pushes });
    await request('case', { role: 'moves' }); await place(.5, 30.5); await deed('mobility.glide_burst', { type: 'elytra', slot: 'CHEST' }); await request('goto', { player: A.name, x: .5, y: 110 }); await sleep(500);
    A.jumping = true; for (let i = 0; i < 6; i++) { A.y -= .5; await sleep(50); } await A.glide(); const wind = A.bar.length; for (let i = 0; i < 6; i++) { A.y -= .2; await sleep(50); } await A.sneak(true); s = await request('snapshot'); await A.sneak(false);
    A.jumping = false; await request('goto', { player: A.name, x: .5 }); await sleep(400);
    expect('D35:glide-burst', s.entities.includes('FIREWORK_ROCKET') && A.bar.slice(wind).map(strip).includes('Glide Burst: the wind takes you'), { entities: s.entities, bar: A.bar.slice(wind).map(strip) });
    await request('case', { role: 'moves' }); await place(.5, 30.5); const seen = [];
    for (const [id, attribute, amount] of [['mobility.sure_step', 'step_height', .5], ['mobility.tide_runner', 'water_movement_efficiency', .33], ['engineering.long_reach', 'block_interaction_range', 1], ['stealth.soft_tread', 'sneaking_speed', .15],
      ['survival.deep_lungs', 'oxygen_bonus', 1], ['gathering.divers_pick', 'submerged_mining_speed', .4], ['mobility.mire_walker', 'movement_efficiency', .5]]) {
      const read = async () => me(await request('snapshot')).attributes[attribute], before = await read(); await deed(id, { type: 'iron_boots', slot: 'FEET', item: id }); await sleep(400); const worn = await read(); await request('clear', { slot: 'FEET' }); await sleep(400);
      const after = await read(); seen.push({ id, before, worn, after, ok: near(worn, before + amount) && near(after, before) });
    }
    expect('D28:worn', seen.every(row => row.ok), seen);
  });
  // What evolved abilities do: F1 to F11. Each item has one ability, written out as its program.
  const feat = (item, program, extra = {}) => request('sense', { item, program, ...extra }), cowAt = async (extra = {}) => (await request('mob', { type: 'COW', health: 100, name: 'cow', ...extra })).notes['mob:cow'];
  const hit = async (p, id) => { p.client.write('attack', { entityId: id }); p.client.write('arm_animation', { hand: 'main_hand' }); };
  const jab = async p => { p.client.write('look', { yaw: -90, pitch: 12, flags: { onGround: true, hasHorizontalCollision: false } }); await sleep(120); p.client.write('block_dig', { status: 7, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); p.client.write('arm_animation', { hand: 'main_hand' }); };
  const quiet = (p, from) => p.chat.slice(from[0]).concat(p.bar.slice(from[1])).map(strip).filter(l => !l.startsWith('<chat.type.advancement')), mark = p => [p.chat.length, p.bar.length];
  const rests = (s, item) => s.items[item].readyAt > s.tick, sizes = async (count = 14) => { const seen = []; for (let i = 0; i < count; i++) { seen.push(me(await request('snapshot')).scale); await sleep(70); } return seen; };
  const between = (seen, a, b) => seen.some(v => v > Math.min(a, b) + .01 && v < Math.max(a, b) - .01), hop = async p => { p.jumping = true; p.y += .42; await sleep(120); p.y -= .42; p.jumping = false; await sleep(450); };
  const drop5 = async p => { p.jumping = true; for (let i = 0; i < 10; i++) { p.y += .5; await sleep(50); } await p.fall(64); await sleep(300); };
  await scenario('feats-vault', async () => {
    await place(.5, 4.5); await request('state', { health: 20 }); const cow = await cowAt({ x: 3.5 }); await feat('vault', 'on_strike tell target.do-push-over-2', { type: 'iron_spear' }); await sleep(900);
    let pushes = A.pushes, clouds = [A.kinds.cloud || 0, B.kinds.cloud || 0], from = mark(A); await jab(A); await sleep(350); let s = await request('snapshot'); const v = me(s).velocity, said = quiet(A, from);
    expect('F1:thrown', A.pushes > pushes && A.thrown && A.thrown.y > .3 && A.thrown.x > .3 && Math.abs(A.thrown.z) < .05, { pushes: A.pushes - pushes, server: v, client: A.thrown });
    expect('F1:seen-not-told', (A.kinds.cloud || 0) > clouds[0] && (B.kinds.cloud || 0) > clouds[1] && said.length === 0, { clouds, now: [A.kinds.cloud, B.kinds.cloud], said });
    // Changed 2026-12-25 with the counting rule, before its next run: a throw at a blow came unasked and counts for nothing by itself. It counts when its holder goes on with the creature, here by the second blow.
    const unasked = await parent('vault'); expect('F1:rests-uncounted', rests(s, 'vault') && !unasked, { parent: unasked, readyAt: s.items.vault.readyAt, tick: s.tick });
    pushes = A.pushes; await sleep(700); await jab(A); await sleep(400); expect('F1:resting', A.pushes === pushes, A.pushes - pushes);
    const went = await parent('vault'); expect('F1:counts-when-gone-on', went, went);
    const own = (await request('snapshot')).items.vault, vault = 'on_strike tell target.do-push-over-2', kin = []; let born = 0; // other items that earned something stand within reach in a full run, so spears are found until sixty descend from this one, or two hundred are found
    while (kin.length < 60 && born < 200) { const found = (await request('offspring', { type: 'iron_spear' })).notes.offspring; born += found.length; kin.push(...found.filter(k => k.parent === own.key)); }
    const tally = {}; for (const k of kin) { const p = k.programs.join(' ; '); tally[p] = (tally[p] || 0) + 1; }
    const same = kin.filter(k => k.programs.includes(vault)).length, varied = kin.filter(k => k.programs.some(p => p.includes('.do-push') && p !== vault)).length, acting = kin.filter(k => k.programs.some(p => p.includes('.do-'))).length;
    expect('F3:lines', kin.length > 0 && same > 0 && (varied > 0 || kin.length < 40), { born, kin: kin.length, same, varied, acting, programs: Object.entries(tally).sort((a, b) => b[1] - a[1]) });
    await settle('vault'); await request('state', { health: 20 }); await sleep(700); pushes = A.pushes; await jab(A); await sleep(150); await drop5(A); const again = A.pushes - pushes; const soft = me(await request('snapshot')).health;
    await request('clear'); await sleep(900); await request('state', { health: 20 }); await drop5(A); const hard = me(await request('snapshot')).health; expect('F1:landing', again > 0 && soft === 20 && hard === 18, { again, soft, hard });
    await request('state', { health: 20 }); await feat('barred', 'on_strike tell target.do-push-over-2', { type: 'iron_spear' }); await request('permit', { node: 'obtuseloot.verb.push', value: 'false' }); await sleep(1200);
    pushes = A.pushes; A.struck.clear(); await jab(A); await sleep(400); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.push', value: 'true' }); expect('F2:refused', A.pushes === pushes && !rests(s, 'barred') && A.struck.has(cow), { pushes: A.pushes - pushes, readyAt: s.items.barred.readyAt, tick: s.tick, struck: A.struck.has(cow) });
  });
  await scenario('feats-size', async () => {
    await place(.5, 4.5); let from = mark(A); const before = me(await request('snapshot')).scale; await feat('small', 'on_worn tell holder.do-size-2-5', { slot: 'HEAD' }); const down = await sizes(); await sleep(600); let s = await request('snapshot');
    expect('F4:small', near(before, 1) && Math.abs(me(s).scale - 1 / 1.8) < .001 && between(down, 1, 1 / 1.8), { before, down, now: me(s).scale });
    expect('F4:quiet', !rests(s, 'small') && quiet(A, from).length === 0, { readyAt: s.items.small.readyAt, said: quiet(A, from) });
    await request('clear', { slot: 'HEAD' }); const up = await sizes(); await sleep(600); s = await request('snapshot'); expect('F4:back', near(me(s).scale, 1) && between(up, 1 / 1.8, 1), { up, now: me(s).scale });
    await feat('tall', 'on_worn tell holder.do-size-6-5', { slot: 'HEAD' }); await sleep(1500); const open = me(await request('snapshot')).scale; await request('clear', { slot: 'HEAD' }); await sleep(1500);
    for (const x of [-1, 0, 1]) for (const z of [-1, 0, 1]) await request('at', { x, y: 66, z, data: 'minecraft:glass' });
    await request('give', { item: 'tall', slot: 'HEAD' }); await sleep(1500); const under = me(await request('snapshot')).scale; for (const x of [-1, 0, 1]) for (const z of [-1, 0, 1]) await request('at', { x, y: 66, z, data: 'minecraft:air' });
    await sleep(1500); const freed = me(await request('snapshot')).scale; expect('F4:tall', Math.abs(open - 3 / 1.8) < .001 && near(under, 1) && Math.abs(freed - 3 / 1.8) < .001, { open, under, freed });
    await request('clear', { slot: 'HEAD' }); await sleep(1200);
  });
  await scenario('feats-view', async () => {
    const seeing = s => ({ mode: me(s).mode, through: me(s).through, likeness: s.likeness.length, display: s.entities.includes('ITEM_DISPLAY'), x: me(s).x, y: me(s).y, shots: s.shots });
    await place(.5, 2.5); await request('state', { health: 20 }); await feat('zenith', 'on_projectile_apex tell target.do-hold-10 + target.do-view-10', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    let from = mark(A), cameras = A.cameras.length; await shoot(A, -80); await sleep(3800); let s = await request('snapshot'); const hung = seeing(s), high = s.shots[0]?.y;
    expect('F5:hangs', s.shots.length === 1 && s.shots[0].gravity === false && s.shots[0].speed < 1e-6 && high > 80, s.shots);
    expect('F5:looks', hung.mode === 'SPECTATOR' && hung.through === 'ITEM_DISPLAY' && hung.likeness === 1 && A.cameras.slice(cameras).some(id => id !== A.entityId), { ...hung, cameras: A.cameras.slice(cameras), self: A.entityId });
    expect('F5:rests', rests(s, 'zenith'), { readyAt: s.items.zenith.readyAt, tick: s.tick }); await sleep(4000); s = await request('snapshot'); expect('F5:still', s.shots.length === 1 && Math.abs(s.shots[0].y - high) < .01 && me(s).mode === 'SPECTATOR', { high, shots: s.shots, mode: me(s).mode });
    await sleep(6800); s = await request('snapshot'); const back = seeing(s);
    expect('F5:back', back.mode === 'SURVIVAL' && back.likeness === 0 && !back.display && Math.abs(back.x - .5) < .1 && near(back.y, 64) && A.cameras.at(-1) === A.entityId && quiet(A, from).length === 0, { ...back, cameras: A.cameras.slice(cameras), said: quiet(A, from) });
    await sleep(5000); s = await request('snapshot'); expect('F5:falls', s.shots.every(shot => shot.gravity && (shot.stuck || shot.y < high - 5)), s.shots);
    await request('case', { role: 'feats-view' }); await place(.5, 2.5); await request('state', { health: 20 }); await feat('glance', 'on_projectile_apex tell target.do-hold-3 + target.do-view-8', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    await shoot(A, -80); await sleep(3800); const viewing = seeing(await request('snapshot')); await A.sneak(true); await sleep(800); const left = seeing(await request('snapshot')); await A.sneak(false);
    expect('F6:sneak', viewing.mode === 'SPECTATOR' && left.mode === 'SURVIVAL' && left.likeness === 0 && Math.abs(left.x - .5) < .1 && near(left.y, 64), { viewing, left });
    await sleep(6000); await feat('glance-2', 'on_projectile_apex tell target.do-hold-3 + target.do-view-8', { type: 'bow' }); await sleep(900); await shoot(A, -80); await sleep(3800); s = await request('snapshot'); const stood = seeing(s);
    if (s.likeness.length) await hit(B, s.likeness[0]); await sleep(800); s = await request('snapshot'); const struck = seeing(s);
    expect('F6:struck', stood.mode === 'SPECTATOR' && stood.likeness === 1 && struck.mode === 'SURVIVAL' && struck.likeness === 0 && Math.abs(struck.x - .5) < .1 && me(s).health < 20, { stood, struck, health: me(s).health });
    await sleep(6000);
  });
  await scenario('feats-charges', async () => {
    await place(.5, 4.5); await feat('hops', 'on_jump holds 2 by clock tell holder.do-push-up-3', { type: 'iron_boots' }); await sleep(500); const info = (await A.command('ol info')).map(strip), named = /Holds 2 charges; one returns after (\d+) s, also while you are away\./.exec(info.map(l => l.trim()).join(' '));
    await request('clear'); await request('give', { item: 'hops', slot: 'FEET' }); await sleep(900); const jump = async () => { const pushes = A.pushes, bar = A.bar.length; await hop(A); return { thrown: A.pushes > pushes, bar: A.bar.slice(bar).map(strip) }; };
    const first = await jump(), second = await jump(), third = await jump(), wait = named ? Number(named[1]) * 1000 : 9000; let s = await request('snapshot');
    expect('F7:told', !!named, info); expect('F7:spent', first.thrown && first.bar.some(l => l.endsWith('· 1 of 2 charges')) && second.thrown && second.bar.some(l => l.endsWith('· 0 of 2 charges')) && !third.thrown && third.bar.length === 0, { first, second, third });
    await sleep(wait / 2 - 1000); const early = await jump(); await sleep(wait / 2 + 1500); const late = await jump(); s = await request('snapshot');
    expect('F7:returns', !early.thrown && late.thrown && !rests(s, 'hops'), { wait, early, late, readyAt: s.items.hops.readyAt, tick: s.tick, charges: s.items.hops.charges });
    await request('case', { role: 'feats-charges' }); await place(.5, 4.5); const cow = await cowAt(); await feat('heave', 'on_strike holds 1 by on_slay tell target.do-toss-up-2', { type: 'iron_sword' }); await sleep(900);
    const strike = async () => { const bar = A.bar.length; await hit(A, cow); let top = 64; for (let i = 0; i < 9; i++) { top = Math.max(top, (await request('snapshot')).mobs.cow.y); await sleep(60); } await sleep(1300); return { top, bar: A.bar.slice(bar).map(strip) }; };
    const thrown = await strike(), spent = await strike(); const hen = (await request('mob', { type: 'CHICKEN', name: 'hen', z: 1.5 })).notes['mob:hen']; await sleep(700); const bar = A.bar.length; await hit(A, hen); await sleep(900); const told = A.bar.slice(bar).map(strip), again = await strike();
    expect('F8:deed', thrown.top > 65.5 && thrown.bar.length === 1 && thrown.bar[0].endsWith('· 0 of 1 charge') && spent.top < 65.2 && spent.bar.length === 0 && told.length === 1 && told[0].endsWith('· 1 of 1 charge') && again.top > 65.5, { thrown, spent, told, again, hen: A.gone.has(hen) });
  });
  await scenario('feats-shows', async () => {
    const flames = () => [A.kinds.flame || 0, B.kinds.flame || 0], over = async ms => { const from = flames(); await sleep(ms); const to = flames(); return [to[0] - from[0], to[1] - from[1]]; };
    await place(.5, 4.5); await feat('aura', 'on_worn tell holder.do-show-flame-spiral', { slot: 'CHEST' }); await sleep(600); const worn = await over(2000), s = await request('snapshot'); await request('clear', { slot: 'CHEST' }); await sleep(800); const off = await over(1500);
    await request('give', { item: 'aura', slot: 'CHEST' }); await request('invisible'); await sleep(800); const unseen = await over(2000); await request('clear', { slot: 'CHEST' });
    expect('F9:aura', worn[0] >= 32 && worn[1] >= 32 && off[0] === 0 && off[1] === 0 && unseen[0] >= 32 && unseen[1] === 0 && !rests(s, 'aura'), { worn, off, unseen });
    await request('case', { role: 'feats-shows' }); await place(.5, 4.5); const cow = await cowAt(); await feat('spark', 'on_strike tell target.do-show-flame-burst + target.do-sound-block.amethyst_block.chime-12', { type: 'iron_sword' }); await sleep(900);
    const tone = p => p.tones.filter(t => t[0] === .6 && t[1] === 1.2).length, heard = [tone(A), tone(B)], lit = flames(); await hit(A, cow); await sleep(500); const s2 = await request('snapshot'), now = flames();
    expect('F9:strike', now[0] > lit[0] && now[1] > lit[1] && tone(A) > heard[0] && tone(B) > heard[1] && !rests(s2, 'spark') && !(await parent('spark')), { lit, now, heard, tones: [tone(A), tone(B)], readyAt: s2.items.spark.readyAt, tick: s2.tick });
  });
  await scenario('feats-creatures', async () => {
    await place(.5, 4.5); let cow = await cowAt(); await feat('halt', 'on_strike tell target.do-hold-3', { type: 'iron_sword' }); await sleep(900); await hit(A, cow); await sleep(500); const held = (await request('snapshot')).mobs.cow; await sleep(3500); const free = (await request('snapshot')).mobs.cow;
    expect('F10:hold', held.ai === false && held.gravity === false && free.ai === true && free.gravity === true, { held: [held.ai, held.gravity], free: [free.ai, free.gravity] });
    await request('case', { role: 'feats-creatures' }); await place(.5, 4.5); cow = await cowAt(); await feat('trade', 'on_strike tell target.do-swap', { type: 'iron_sword' }); await sleep(900); await hit(A, cow); await sleep(600); let s = await request('snapshot');
    expect('F10:swap', Math.abs(me(s).x - 2.5) < .3 && s.mobs.cow.x < .8, { player: me(s).x, cow: s.mobs.cow.x });
    await request('case', { role: 'feats-creatures' }); await place(.5, 4.5); cow = await cowAt(); await feat('shrink', 'on_strike tell target.do-size-2-10', { type: 'iron_sword' }); await sleep(900); await hit(A, cow); await sleep(1500); s = await request('snapshot');
    expect('F10:size', Math.abs(s.mobs.cow.scale - 1 / 1.8) < .001, s.mobs.cow.scale);
    await request('case', { role: 'feats-creatures' }); await place(.5, -3.5); await feat('step', 'on_projectile_land tell target.do-put-48', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900); await shoot(A); await sleep(2500); s = await request('snapshot');
    const landed = s.notes.landed; expect('F10:put', !!landed && landed.block && me(s).x > 6 && Math.abs(me(s).x - landed.x) < .5 && rests(s, 'step'), { player: [me(s).x, me(s).y], shots: s.shots, landed, readyAt: s.items.step.readyAt, tick: s.tick });
    // Added 2026-12-24 with the occasion, before its first run: a shot that strikes a creature.
    await request('case', { role: 'feats-creatures' }); await place(.5, -3.5); cow = await cowAt({ x: 7.5 }); await feat('lift', 'on_projectile_hit tell target.do-toss-up-3', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    const from = mark(A); await shoot(A); let top = 64, hurt = 100; for (let i = 0; i < 10; i++) { const mob = (await request('snapshot')).mobs.cow; top = Math.max(top, mob.y); hurt = Math.min(hurt, mob.health); await sleep(90); } s = await request('snapshot');
    // Changed 2026-12-25 with the counting rule, before its next run: the lift came unasked, so the bow is no possible parent yet. A second shot that strikes the same cow is going on with it.
    const lifted = await parent('lift'); expect('F13:shot-strikes', hurt < 100 && top > 65.5 && rests(s, 'lift') && quiet(A, from).length === 0 && !lifted, { top, hurt, parent: lifted, readyAt: s.items.lift.readyAt, tick: s.tick, said: quiet(A, from) });
    await sleep(600); await shoot(A); await sleep(1500); const after = (await request('snapshot')).mobs.cow.health, again = await parent('lift'); expect('F13:counts-when-shot-again', after < hurt && again, { hurt, after, parent: again });
  });
  await scenario('feats-kept', async () => {
    await place(.5, 4.5); const sees = async () => me(await request('snapshot')).effects.includes('night_vision'); await request('time', { at: 6000 }); await feat('owl', 'on_worn when holder.time is night tell holder.do-give-night_vision-5', { slot: 'HEAD' }); await sleep(1500); const day = await sees();
    await request('time', { at: 18000 }); await sleep(2000); const night = await sees(); await request('time', { at: 6000 }); await sleep(2000); const morning = await sees(); expect('F11:night', !day && night && !morning, { day, night, morning });
  });
  // ---- guards: abilities obey whoever guards the ground. G1 to G7, added 2026-12-26 before their first run (README). ----
  // The ground from x 28 on is guarded against OLAlpha: by WorldGuard a region OLBeta is a member of (from x 36 on a second
  // one where anyone may click), by GriefPrevention a claim of OLBeta's.
  const LINE = ' may not do that here', heard = (p, bar, chat) => ({ line: p.bar.slice(bar).map(strip).filter(l => l.endsWith(LINE)), bar: p.bar.slice(bar).map(strip), chat: p.chat.slice(chat).map(strip) });
  // One act of each kind the gate is asked about, by that player standing at x. Each says whether it was done, whether it cost anything and what the player was told.
  const acts = {
    build: async (p, x) => { // Nurture: a sneaking click on young wheat two blocks on
      await request('goto', { player: p.name, x: x + .5 }); await deed('survival.nurture', { player: p.name, item: 'guard-build' }); await request('state', { player: p.name, food: 20 });
      await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:farmland[moisture=7]' }); await request('at', { x: x + 2, y: 65, z: 0, data: 'minecraft:wheat[age=3]' }); await sleep(600);
      const bar = p.bar.length, chat = p.chat.length; await p.sneak(true); await p.click(x + 2, 65, 0); await sleep(400); await p.sneak(false);
      const s = await request('look', { x: x + 2, y: 65, z: 0 }), crop = s.notes.look, food = s.players[p.name].food;
      return { did: crop === 'minecraft:wheat[age=4]', cost: food !== 20 || rests(s, 'guard-build'), same: crop === 'minecraft:wheat[age=3]', crop, food, ...heard(p, bar, chat) };
    },
    use: async (p, x) => { // Twin Doors: the wing at x is clicked, the other wing stands at x + 1
      await request('goto', { player: p.name, x: x + .5, z: 2.5, yaw: 180 }); await deed('engineering.twin_doors', { player: p.name, item: 'guard-use' });
      for (const [dx, hinge] of [[0, 'left'], [1, 'right']]) for (const [y, half] of [[64, 'lower'], [65, 'upper']]) await request('at', { x: x + dx, y, z: 0, data: `minecraft:oak_door[facing=north,half=${half},hinge=${hinge},open=false]` });
      await sleep(600); const bar = p.bar.length, chat = p.chat.length; await p.click(x, 64, 0, 3); await sleep(400);
      const clicked = (await request('look', { x, z: 0 })).notes.look, s = await request('look', { x: x + 1, z: 0 }), other = s.notes.look;
      return { did: clicked.includes('open=true') && other.includes('open=true'), cost: rests(s, 'guard-use'), same: other.includes('open=false'), clicked, other, ...heard(p, bar, chat) };
    },
    tend: async (p, x) => { // Shepherd's Call: the cow beside the caller is clicked, two others stand seven and nine blocks from the caller
      await request('goto', { player: p.name, x: x + .5 }); await deed('social.shepherds_call', { player: p.name, item: 'guard-tend' });
      const near = (await request('mob', { type: 'COW', name: 'near', aware: true, x: x + 2.5 })).notes['mob:near']; for (const [name, far] of [['far', 7.5], ['farther', 9.5]]) await request('mob', { type: 'COW', name, aware: true, x: x + far });
      await sleep(700); const bar = p.bar.length, chat = p.chat.length; await p.touch(near); const seen = []; let first = null;
      for (let i = 0; i < 10; i++) { const s = await request('snapshot'); first ??= s; seen.push(['far', 'farther'].map(name => [Math.round((s.mobs[name].x - x - .5) * 10) / 10, (s.mobs[name].goals || []).some(g => g.includes('called'))])); await sleep(400); }
      const called = seen.some(row => row.some(cow => cow[1])), nearest = Math.min(...seen.flat().map(cow => cow[0]));
      return { did: called && nearest < 4.5, cost: rests(first, 'guard-tend'), same: !called, called, nearest, seen, ...heard(p, bar, chat) };
    },
    harm: async (p, x, type) => { // an item whose holder clicks a creature to toss it three blocks up, with two charges
      await request('goto', { player: p.name, x: x + .5 }); await feat('guard-harm', 'on_entity_inspect holds 2 by clock tell target.do-toss-up-3', { player: p.name });
      const id = (await request('mob', { type, name: 'tossed', health: 100, x: x + 2.5 })).notes['mob:tossed']; await sleep(900); p.struck.clear();
      const bar = p.bar.length, chat = p.chat.length; p.client.write('use_entity', { target: id, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking: false });
      let top = 64, health = 100, s; for (let i = 0; i < 12; i++) { s = await request('snapshot'); top = Math.max(top, s.mobs.tossed.y); health = Math.min(health, s.mobs.tossed.health); await sleep(60); } await sleep(300);
      const charges = s.items['guard-harm'].charges;
      return { did: top > 65.2, cost: rests(s, 'guard-harm') || Object.values(charges).some(c => parseFloat(c) > 0), same: top < 64.2 && health === 100 && !p.struck.has(id), top, health, struck: p.struck.has(id), charges, ...heard(p, bar, chat) };
    } };
  const KINDS = ['build', 'use', 'tend', 'harm'], EVENT = { build: 'place', use: 'use', tend: 'tend', harm: 'harm' }; // the event by which each kind is asked
  let guard; const guardOf = async () => guard ??= (g => ({ ...g, names: ['WorldGuard', 'GriefPrevention'].filter(n => g[n] && g[n] !== 'disabled') }))((await request('guards')).notes.guards);
  // Where the acts are done. In: the thing acted on stands in guarded ground and the click that asks for it is one the guard lets through
  // (the clicked door wing and the clicked cow stand outside; under WorldGuard the tossed creature stands where anyone may click, under
  // GriefPrevention it is an iron golem, which that plugin lets anyone click). Out: all of it outside. Member: all of it inside, done by OLBeta.
  const spots = async () => { const g = await guardOf(), wg = g.names.includes('WorldGuard'); return { tossed: wg ? 'COW' : 'IRON_GOLEM', in: { build: 30, use: 27, tend: 23, harm: wg ? 36 : 33 }, out: { build: 4, use: 8, tend: 3, harm: 6 }, member: { build: 30, use: 30, tend: 28, harm: 30 } }; };
  const round = async (who, at, tossed) => { // the four acts, each from a clean slate; what was asked and seen meanwhile goes into the log
    await request('watch'); const other = who === A ? B : A, got = {};
    for (const kind of KINDS) { await request('case', { role: current }); await request('goto', { player: other.name, x: -4.5 }); await sleep(300); got[kind] = await acts[kind](who, at[kind], tossed); }
    const n = (await request('snapshot')).notes; console.log('GUARDS', current, who.name, JSON.stringify({ asked: n.watch, settled: n.settled })); got.asked = n.watch[who.name] || {}; return got;
  };
  // open (2026-12-26, README): kinds the guard itself lets anybody do there, so the act is done. GriefPrevention as shipped lets anybody open a wooden door.
  const refusedAll = (id, got, more = () => true, open = []) => { for (const kind of KINDS) open.includes(kind) ? expect(`${id}-${kind}`, got[kind].did && got[kind].line.length === 0, { ...got[kind], asked: got.asked })
    : expect(`${id}-${kind}`, !got[kind].did && got[kind].same && !got[kind].cost && got[kind].line.length === 1 && more(kind), { ...got[kind], asked: got.asked }); };
  // kept (2026-12-26, README): kinds whose act raises a real event of the game that the guard answers for itself, whatever the gate was told: nothing done, nothing spent.
  const doneAll = (id, got, kept = []) => { for (const kind of KINDS) kept.includes(kind) ? expect(`${id}-${kind}`, !got[kind].did && got[kind].same && !got[kind].cost, { ...got[kind], asked: got.asked })
    : expect(`${id}-${kind}`, got[kind].did && got[kind].line.length === 0 && (kind === 'use' || got[kind].cost), { ...got[kind], asked: got.asked }); };
  const OPEN = g => g.names.includes('GriefPrevention') ? ['use'] : [];
  // GUARD names the plugin the run is about (WorldGuard or GriefPrevention); without it these scenarios are left out, as in a run with the other companions.
  const guards = (name, body) => process.env.GUARD ? scenario(name, async () => { const g = await guardOf(); if (!g.names.includes(process.env.GUARD)) { expect(name + ':guard-installed', false, g); return; } await body(g, await spots()); }) : null;
  await guards('guards-found', async g => {
    const log = fs.readFileSync(path.join(root, '..', '..', 'play.log'), 'utf8').split('\n').filter(l => l.includes('found: abilities ask it before they act'));
    expect('G1:found-log', g.names.every(n => log.some(l => l.includes('[ObtuseLoot] ' + n + ' found: abilities ask it before they act'))), { installed: g, log });
    await request('permit', { node: 'obtuseloot.debug', value: 'true' }); await sleep(600); const said = (await A.command('ol debug protection')).map(strip); await request('permit', { node: 'obtuseloot.debug', value: 'false' });
    const line = said.find(l => l.includes('asked directly=')) || '';
    expect('G1:debug', g.names.every(n => line.includes(n)) && line.includes('hooks=true') && line.includes('ask-by-events=true') && JSON.stringify([...g.askedDirectly].sort()) === JSON.stringify([...g.names].sort()), { said, askedDirectly: g.askedDirectly });
    if (g.names.includes('GriefPrevention')) { const claim = (await request('claim', { owner: B.name, x1: 28, x2: 40, z1: -8, z2: 8 })).notes.claim; expect('G1:claim', claim.succeeded === true, claim); }
  });
  await guards('guards-refused', async (g, at) => { const got = await round(A, at.in, at.tossed); refusedAll('G2:refused', got, kind => kind !== 'use' || got.use.clicked.includes('open=true'), OPEN(g)); });
  await guards('guards-allowed', async (g, at) => { doneAll('G3:outside', await round(A, at.out, at.tossed)); doneAll('G3:member', await round(B, at.member, at.tossed)); });
  await guards('guards-bypass', async (g, at) => {
    await request('permit', { node: 'obtuseloot.protection.bypass', value: 'true' }); await sleep(600);
    try { doneAll('G5:bypass', await round(A, at.in, at.tossed), ['build']); } finally { await request('permit', { node: 'obtuseloot.protection.bypass', value: 'false' }); }
  });
  await guards('guards-own-event', async (g, at) => { // another plugin says no to the gate's own event, on ground nobody guards
    await request('veto', { value: 'true' });
    try { const got = await round(A, at.out, at.tossed); refusedAll('G7:own-event', got, kind => (got.asked[`gate:${kind}:cancelled`] || 0) > 0); } finally { await request('veto', { value: 'false' }); }
  });
  await guards('guards-by-events', async (g, at) => {
    try {
      let set = (await request('protection', { hooks: false })).notes.protection; expect('G4:hooks-off', set.reloaded && set.hooks === false && set.askByEvents === true, set);
      let got = await round(A, at.in, at.tossed); refusedAll('G4:by-events', got, kind => (got.asked['asked:' + EVENT[kind]] || 0) > 0, OPEN(g));
      if (g.names.includes('GriefPrevention')) { // added 2026-12-26 after the first run beside GriefPrevention, before its own first run: told to lock wooden doors, GriefPrevention answers the question about the other wing with no
        await request('gp', { field: 'config_claims_lockWoodenDoors', value: 'true' });
        try { await request('case', { role: current }); await sleep(300); const locked = await acts.use(A, at.in.use); expect('G4:by-events-use-locked', !locked.did && locked.same && locked.line.length === 1 && locked.clicked.includes('open=true'), locked); }
        finally { await request('gp', { field: 'config_claims_lockWoodenDoors', value: 'false' }); }
      }
      set = (await request('protection', { 'ask-by-events': false })).notes.protection; expect('G4:both-off', set.reloaded && set.hooks === false && set.askByEvents === false, set);
      got = await round(A, at.in, at.tossed); doneAll('G4:unasked', got, ['build']); expect('G4:unasked-nobody', KINDS.every(kind => !got.asked['asked:' + EVENT[kind]]), got.asked);
    } finally { const back = (await request('protection', { hooks: true, 'ask-by-events': true })).notes.protection; expect('G4:restored', back.hooks === true && back.askByEvents === true, back); }
  });
  await guards('guards-watchers', async g => { // over all the rounds above: questions were asked, and a plugin that only watches was handed none of them
    const totals = (await request('snapshot')).notes.watchTotals || {}, sum = start => Object.values(totals).reduce((n, row) => n + Object.entries(row).filter(([k]) => k.startsWith(start)).reduce((m, [, v]) => m + v, 0), 0);
    expect('G6:watchers', sum('asked:') > 0 && KINDS.every(kind => sum('asked:' + EVENT[kind]) > 0) && sum('watcher-saw-question') === 0 && sum('watcher-saw-blow-of-nothing') === 0, totals);
  });
  // ---- arriving as by a pearl. G8 and G9, added 2026-12-27 before their first run (README). The ground from x 28 on is OLBeta's.
  await guards('guards-arrive', async g => {
    const gp = g.names.includes('GriefPrevention');
    // A blink to where a shot lands, loosed from x 14.5 level along the lane: it lands some 17 blocks on, in the guarded ground.
    await request('case', { role: 'guards-arrive' }); await request('goto', { player: B.name, x: -4.5 }); await request('goto', { player: A.name, x: 14.5 }); await request('state', { health: 20 });
    await feat('step', 'on_projectile_land tell target.do-put-48', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    let s = await request('snapshot'); const had = me(s).pearls, chat = A.chat.length; await shoot(A); await sleep(2500); s = await request('snapshot');
    const landed = s.notes.landed, blink = { x: me(s).x, pearls: me(s).pearls, had, landed: landed?.x ?? null, said: A.chat.slice(chat).map(strip) };
    // GriefPrevention lets nobody arrive by pearl in a claim they have no access to, and hands the pearl back; WorldGuard's region as set up here lets pearls in.
    if (gp) expect('G8:a-refused-blink-leaves-them-where-they-stood-and-hands-out-no-pearl', !!landed && landed.x > 28 && Math.abs(blink.x - 14.5) < .1 && had === 0 && blink.pearls === 0, blink);
    else expect('G8:a-blink-arrives-where-pearls-are-let-in', !!landed && landed.x > 28 && Math.abs(blink.x - landed.x) < .5 && blink.pearls === 0, blink);
    // Going along with a shot: they arrive as by a pearl where it comes down, or are back where they got on.
    await request('goto', { player: A.name, x: 14.5 }); await sleep(700); await feat('stow', 'on_shoot tell target.do-hitch-10', { type: 'bow' }); await sleep(900);
    A.jumping = true; await shoot(A); const seen = []; for (let i = 0; i < 30; i++) { const p = me(await request('snapshot')); seen.push([p.vehicle, Math.round(p.x * 10) / 10, Math.round(p.y * 10) / 10, p.health]); await sleep(100); } await A.fall(64); s = await request('snapshot');
    const far = Math.max(...seen.map(r => r[1])), ride = { x: me(s).x, y: me(s).y, health: me(s).health, pearls: me(s).pearls, far, on: seen.filter(r => r[0] === 'ARROW').length, seen: seen.filter((_, i) => i % 3 === 0) };
    // 2026-12-27: a level shot is down within a second and the helper that looses it waits that long itself, so one sighting on the arrow is all there is time for; the first run asked for two (script mistake).
    if (gp) expect('G9:a-ride-into-a-claim-ends-where-they-got-on-with-no-pearl', ride.on >= 1 && far > 28 && Math.abs(ride.x - 14.5) < .1 && near(ride.y, 64) && ride.health === 20 && ride.pearls === 0, ride);
    else expect('G9:a-ride-ends-where-pearls-are-let-in', ride.on >= 1 && ride.x > 28 && near(ride.y, 64) && ride.health === 20 && ride.pearls === 0, ride);
  });
  // G10, added 2026-12-27 before its first run (round 14): another weight and slick ground are things done to a creature, and are asked about as harm is. In guarded ground the creature keeps its own
  // weight and its own hold on the ground, nothing is spent and the holder is told once; outside, it is done.
  // G11, added 2026-12-28 before its first run (round 18): a fire on guarded ground is its keeper's. The holder is asked about every fire as about a block they would change.
  // A sneak is no click: the plugin tells a holder that they may not do something only in answer to a click, so here they are told nothing either way.
  await guards('guards-douse', async (g, at) => {
    for (const [where, x] of [['in', at.in.build], ['out', at.out.build]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:netherrack' }); await request('at', { x: x + 2, y: 65, z: 0, data: 'minecraft:fire' });
      await feat('guard-douse', 'on_sneak tell holder.do-douse-3', { player: A.name }); await sleep(900);
      const bar = A.bar.length, chat = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(900);
      const s = await request('look', { x: x + 2, y: 65, z: 0 }), fire = s.notes.look, said = heard(A, bar, chat), cost = rests(s, 'guard-douse');
      if (where === 'in') expect('G11:refused-douse', /minecraft:fire/.test(fire) && !cost && said.line.length === 0, { fire, cost, ...said });
      else expect('G11:outside-douse', fire === 'minecraft:air' && cost && said.line.length === 0, { fire, cost, ...said });
      for (const y of [65, 64]) await request('at', { x: x + 2, y, z: 0, data: 'minecraft:air' });
    }
  });
  // G12, added 2026-12-28 with the fix a review asked for, and first run on the build before it, where it has to fail (README): a fire the holder may put out goes out whatever the guard says
  // about lighting one. Under WorldGuard the whole world forbids lighters for the time; under GriefPrevention, set to forbid fires lit near other players, the other player stands beside the fire.
  await guards('guards-douse-lit', async (g, at) => {
    const wg = g.names.includes('WorldGuard'), x = at.out.build, flag = async value => (await request('console', { command: `rg flag -w world __global__ lighter${value ? ' ' + value : ''}` })).notes.console;
    // GriefPrevention's two settings for fires lit near other players, one for worlds with fights and one for worlds without, as its config.yml would set them: off, then as they were.
    const FIELDS = ['config_pvp_allowFireNearPlayers', 'config_pvp_allowFireNearPlayers_NonPvp'], gp = async (field, value) => (await request('gp', { field, value: String(value) })).notes['gp:' + field];
    await request('case', { role: current }); await request('goto', { player: B.name, x: wg ? -4.5 : x + 3.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
    await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:netherrack' }); await request('at', { x: x + 2, y: 65, z: 0, data: 'minecraft:fire' });
    await feat('guard-douse-lit', 'on_sneak tell holder.do-douse-3', { player: A.name }); const was = {}; let set;
    if (wg) set = await flag('deny'); else { for (const field of FIELDS) was[field] = await gp(field, false); set = FIELDS.every(field => was[field][1] === false); }
    await sleep(900);
    try {
      const bar = A.bar.length, chat = A.chat.length, all = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(900);
      const s = await request('look', { x: x + 2, y: 65, z: 0 }), fire = s.notes.look, said = heard(A, bar, chat), told = A.chat.slice(all).map(strip), cost = rests(s, 'guard-douse-lit');
      expect('G12:a-fire-goes-out-where-lighting-one-is-forbidden', fire === 'minecraft:air' && cost && said.line.length === 0 && !told.some(l => /fire/i.test(l)) && set === true, { fire, cost, set, was, told, ...said });
    } finally { if (wg) await flag(''); else for (const field of FIELDS) if (was[field]) await gp(field, was[field][0]); for (const y of [65, 64]) await request('at', { x: x + 2, y, z: 0, data: 'minecraft:air' }); }
  });
  // G13, added 2026-12-28 after the third review, before its first run: where GriefPrevention lets nobody build outside a claim, a douse on ground nobody claimed is refused and the holder is told nothing by anybody.
  // Widened the same day after the fourth review, which found that it passed just the same if the douse was never tried: it now reads what was asked (once, and no event), and tries again once building is free.
  await guards('guards-douse-unclaimed', async (g, at) => {
    if (!g.names.includes('GriefPrevention')) return;
    const x = at.out.build; let mode;
    await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await request('goto', { player: A.name, x: x + .5 });
    await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:netherrack' }); await request('at', { x: x + 2, y: 65, z: 0, data: 'minecraft:fire' });
    await feat('guard-douse-unclaimed', 'on_sneak tell holder.do-douse-3', { player: A.name }); await sleep(900);
    try {
      mode = (await request('gpmode', { value: 'SurvivalRequiringClaims' })).notes.gpmode; await request('watch');
      const bar = A.bar.length, chat = A.chat.length, all = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(900);
      let s = await request('look', { x: x + 2, y: 65, z: 0 }); const fire = s.notes.look, asked = s.notes.watch[A.name] || {}, said = heard(A, bar, chat), told = A.chat.slice(all).map(strip), cost = rests(s, 'guard-douse-unclaimed');
      await request('gpmode', { value: mode[0] }); await sleep(300); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('look', { x: x + 2, y: 65, z: 0 });
      const then = { fire: s.notes.look, cost: rests(s, 'guard-douse-unclaimed') };
      expect('G13:where-nobody-builds-outside-a-claim-a-refused-douse-says-nothing', /^minecraft:fire/.test(fire) && !cost && said.line.length === 0 && told.length === 0 && mode[1] === 'SurvivalRequiringClaims'
        && asked['gate:build'] === 1 && !asked['asked:break'] && then.fire === 'minecraft:air' && then.cost, { fire, cost, mode, asked, then, told, ...said });
    } finally { if (mode) await request('gpmode', { value: mode[0] }); for (const y of [65, 64]) await request('at', { x: x + 2, y, z: 0, data: 'minecraft:air' }); }
  });
  // G14, added 2026-12-28 after the fourth review, before its first run: the same for a question about building. A likeness for a holder who is hurt is refused on ground nobody claimed where GriefPrevention
  // lets nobody build outside a claim, GriefPrevention is asked directly and no placement is announced, and nobody writes to the holder; once building is free the likeness stands.
  await guards('guards-lure-unclaimed', async (g, at) => {
    if (!g.names.includes('GriefPrevention')) return;
    const x = at.out.build; let mode;
    await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await request('goto', { player: A.name, x: x + .5 }); await request('state', { health: 7 });
    await feat('guard-lure-unclaimed', 'on_hurt when holder.health below 8 tell holder.do-lure-8', { player: A.name, slot: 'CHEST' }); await sleep(900);
    try {
      mode = (await request('gpmode', { value: 'SurvivalRequiringClaims' })).notes.gpmode; await request('watch');
      const bar = A.bar.length, chat = A.chat.length, all = A.chat.length; await request('hurt', { type: 'generic', amount: 1 }); await sleep(600);
      let s = await request('snapshot'); const likeness = s.likeness.length, asked = s.notes.watch[A.name] || {}, said = heard(A, bar, chat), told = A.chat.slice(all).map(strip), cost = rests(s, 'guard-lure-unclaimed');
      await request('gpmode', { value: mode[0] }); await request('state', { health: 7 }); await sleep(700); await request('hurt', { type: 'generic', amount: 1 }); await sleep(600); s = await request('snapshot');
      const then = { likeness: s.likeness.length, cost: rests(s, 'guard-lure-unclaimed') };
      expect('G14:where-nobody-builds-outside-a-claim-a-refused-likeness-says-nothing', likeness === 0 && !cost && said.line.length === 0 && told.length === 0 && mode[1] === 'SurvivalRequiringClaims'
        && asked['gate:build'] === 1 && !asked['asked:place'] && then.likeness === 1 && then.cost, { likeness, cost, mode, asked, then, told, ...said });
    } finally { if (mode) await request('gpmode', { value: mode[0] }); }
  });
  // G15 to G17, added 2026-12-28 before their first run (round 19). Farmland on guarded ground is its keeper's and is asked about as a block the holder would change; a creature there is asked about
  // as for a helping hand; and no camp is pitched on ground the holder may not build on. A sneak is no click, so a refused watering tells the holder nothing; a refused click tells them once.
  await guards('guards-soak', async (g, at) => {
    for (const [where, x] of [['in', at.in.build], ['out', at.out.build]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await request('at', { x: x + 2, y: 63, z: 0, data: 'minecraft:farmland[moisture=0]' }); await feat('guard-soak', 'on_sneak tell holder.do-soak-2', { player: A.name }); await sleep(900);
      const bar = A.bar.length, chat = A.chat.length, all = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(900);
      const s = await request('look', { x: x + 2, y: 63, z: 0 }), plot = s.notes.look, said = heard(A, bar, chat), told = A.chat.slice(all).map(strip), cost = rests(s, 'guard-soak');
      if (where === 'in') expect('G15:refused-soak', /moisture=0/.test(plot) && !cost && said.line.length === 0 && told.length === 0, { plot, cost, told, ...said });
      else expect('G15:outside-soak', /moisture=7/.test(plot) && cost && said.line.length === 0 && told.length === 0, { plot, cost, told, ...said });
      await request('at', { x: x + 2, y: 63, z: 0, data: 'minecraft:stone' });
    }
  });
  // G16 as corrected before its first run (a review): the sheep stands in the guarded ground and is clicked from just outside it. Both guards cancel a stranger's click on a farm animal themselves
  // (README, "The guarded ground"), so no ability is asked for at all and it is the guard that speaks, if anybody does; what the check holds is that nothing is dyed and nothing spent.
  await guards('guards-dye', async (g, at) => {
    for (const [where, x] of [['in', 26], ['out', at.out.tend]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await feat('guard-dye', 'on_entity_inspect tell target.do-dye-red', { player: A.name }); const id = (await request('mob', { type: 'SHEEP', name: 'dyed', health: 100, colour: 'WHITE', x: x + 2.5 })).notes['mob:dyed']; await sleep(900);
      const bar = A.bar.length, chat = A.chat.length; A.client.write('use_entity', { target: id, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking: false }); await sleep(1500);
      const s = await request('snapshot'), colour = s.mobs.dyed.colour, said = heard(A, bar, chat), cost = rests(s, 'guard-dye');
      if (where === 'in') expect('G16:refused-dye', colour === 'WHITE' && !cost && s.mobs.dyed.x > 28, { colour, cost, x: s.mobs.dyed.x, ...said });
      else expect('G16:outside-dye', colour === 'RED' && cost && said.line.length === 0, { colour, cost, ...said });
    }
  });
  // G20, added 2026-12-29 for round 21 before its first run. A calf stands in the guarded ground, and another outside it: a stranger's item keeps the one outside young and the one inside is left.
  // As G16: both guards call off a stranger's click on a farm animal themselves, so inside no ability is asked for at all, and what the check holds is that nothing is kept and nothing spent.
  // The plugin's own question about the calf is held by unit tests only (a review said so before the first run). The holder's own ender chest is nobody's ground: it opens for a stranger in the guarded ground as anywhere.
  await guards('guards-keep', async (g, at) => {
    for (const [where, x] of [['in', 26], ['out', at.out.tend]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await feat('guard-keep', 'on_entity_inspect tell target.do-keep-either', { player: A.name }); const id = (await request('mob', { type: 'COW', name: 'calf', health: 100, baby: 'true', x: x + 2.5 })).notes['mob:calf']; await sleep(900);
      const bar = A.bar.length, chat = A.chat.length; A.client.write('use_entity', { target: id, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking: false }); await sleep(1500);
      const s = await request('snapshot'), kept = s.mobs.calf.kept, said = heard(A, bar, chat), cost = rests(s, 'guard-keep');
      if (where === 'in') expect('G20:refused-keep', !kept && !cost && s.aged.length === 0 && s.mobs.calf.x > 28, { kept, cost, announced: s.aged, x: s.mobs.calf.x, ...said });
      else expect('G20:outside-keep', kept && cost && said.line.length === 0, { kept, cost, announced: s.aged, ...said });
    }
    await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: 30.5 });
    await feat('guard-stash', 'on_block_inspect tell holder.do-stash', { player: A.name }); await sleep(900);
    A.window = null; await A.click(32, 63, 0); await sleep(900); const s = await request('snapshot'), open = s.players.OLAlpha.open; if (A.window) await A.close();
    expect('G20:their-own-ender-chest-opens-in-the-guarded-ground', open === 'ENDER_CHEST' && rests(s, 'guard-stash'), { open, cost: rests(s, 'guard-stash') });
  });
  // G21, added 2026-12-29 for round 23 before its first run. The holder stands just outside the guarded ground and clicks the ground at their feet, so the click is nobody's business and it is the plugin that has to ask
  // about each stand and each cow: a stand inside is left and one outside beside it strikes the pose; where only the one inside is near, nothing is spent and the refused click tells the holder once.
  // The same for a cow outside whose only fellow stands inside: neither is put in the mood.
  await guards('guards-pose', async g => {
    const EASE = [0, 0, 0, 0, 0, 0, -10, 0, -10, -15, 0, 10, -1, 0, -1, 1, 0, 1], STATUE = [0, -30, 0, 0, 12, 0, -15, 0, -20, -10, 0, 170, -20, 0, -6, 20, 0, 6], like = (row, angles) => row.angles.every((v, i) => Math.abs(v - angles[i]) < .05);
    for (const both of [false, true]) {
      await request('unstand'); await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: 26.5 });
      await request('stand', { name: 'inside', x: 29.5 }); if (both) await request('stand', { name: 'outside', x: 24.5, z: 2.5 }); await feat('guard-pose', 'on_block_inspect tell holder.do-pose-4-3-3-1-5-3', { player: A.name }); await sleep(900);
      const bar = A.bar.length, chat = A.chat.length; await A.click(25, 63, 0); await sleep(1200); const s = await request('snapshot'), said = heard(A, bar, chat), cost = rests(s, 'guard-pose'), stays = like(s.poses.inside, EASE) && !s.poses.inside.arms;
      if (both) expect('G21:only-the-stand-outside-strikes-the-pose', stays && like(s.poses.outside, STATUE) && cost && said.line.length === 0, { stays, outside: s.poses.outside.angles, cost, ...said });
      else expect('G21:refused-pose', stays && !cost && said.line.length === 1, { stays, cost, ...said });
    }
    await request('unstand');
    await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: 24.5 }); await feat('guard-court', 'on_entity_inspect tell target.do-court-2', { player: A.name });
    let id = (await request('mob', { type: 'COW', name: 'outside', health: 100, x: 26.5 })).notes['mob:outside']; await request('mob', { type: 'COW', name: 'inside', health: 100, x: 30.5 }); await sleep(900);
    let bar = A.bar.length, chat = A.chat.length; await A.touch(id); await sleep(900); let s = await request('snapshot'), said = heard(A, bar, chat); const refused = { loves: [s.mobs.outside.love, s.mobs.inside.love], cost: rests(s, 'guard-court'), announced: s.loved, x: [s.mobs.outside.x, s.mobs.inside.x] };
    expect('G21:refused-court', refused.loves.every(l => l === 0) && !refused.cost && refused.announced.length === 0 && refused.x[0] < 28 && refused.x[1] > 28, { ...refused, ...said });
    await request('shift', { name: 'inside', x: 25.5, z: 2.5 }); await sleep(600); await A.touch(id); await sleep(900); s = await request('snapshot');
    expect('G21:outside-court', s.mobs.outside.love > 0 && s.mobs.inside.love > 0 && rests(s, 'guard-court'), { loves: [s.mobs.outside.love, s.mobs.inside.love], cost: rests(s, 'guard-court'), announced: s.loved });
    // A pool in the guarded ground and one before it. Whoever may not build in a region may set no boat down there (WorldGuard has a flag for that and has a stranger off whatever they get into), and a claim wants the trust for things that hold things
    // (GriefPrevention): no boat is begun, nothing is paid, and a sneak is no click, so nothing is said. In the other pool the same holder has one. (Changed after a review, before the first run: only WorldGuard was thought to have a say.)
    const boatAt = async x => { A.jumping = true; await request('goto', { player: A.name, x, y: 62.9 }); A.x = x; A.y = 62.9; await sleep(1100); const wet = (await request('snapshot')).players.OLAlpha.wet; bar = A.bar.length; chat = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot');
      // Corrected 2026-12-29 after the first run: whether they swim is asked before the boat comes. Whoever sits in one is not in the water.
      return { vehicle: s.players.OLAlpha.vehicle, wet, boats: s.boats.length, cost: rests(s, 'guard-skiff'), ...heard(A, bar, chat) }; };
    await request('case', { role: current }); await request('pool', { from: 30, to: 34 }); await request('pool', { from: 20, to: 24 });
    try {
      await feat('guard-skiff', 'on_sneak tell holder.do-skiff-cherry', { player: A.name });
      const inside = await boatAt(32.5); expect('G21:refused-skiff', inside.wet && inside.vehicle === null && inside.boats === 0 && !inside.cost && inside.line.length === 0, inside);
      const outside = await boatAt(22.5); expect('G21:outside-skiff', outside.wet && outside.vehicle === 'CHERRY_BOAT' && outside.boats === 1 && outside.cost && outside.line.length === 0, outside);
      if (outside.vehicle) { await A.sneak(true); await A.sneak(false); await sleep(400); }
    } finally { A.jumping = false; await request('goto', { player: A.name, x: 4.5 }); await request('unstray'); for (const [from, to] of [[30, 34], [20, 24]]) await request('pool', { from, to, gone: 'true' }); await request('case', { role: current }); }
  });
  // G18, added 2026-12-29 for round 20 before its first run. A bell stands in the guarded ground, and another outside it. What a guard makes of a stranger's hand on a bell differs from guard to guard,
  // so the check holds the ability to the hand: the stranger first clicks the bell themselves, and the ability may ring it only if the hand did.
  await guards('guards-peal', async (g, at) => {
    for (const [where, x] of [['in', at.in.use], ['out', at.out.use]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:bell[attachment=floor,facing=north]' }); await sleep(600);
      await A.click(x + 2, 64, 0, 2); await sleep(600); let s = await request('snapshot'); const hand = s.rung.filter(r => !r.startsWith('refused:')).length; await sleep(3500); // a side the bell can be rung from (corrected after a review, before the first run); a bell swings for fifty ticks
      await feat('guard-peal', 'on_sneak tell holder.do-peal-4', { player: A.name }); await sleep(900);
      const bar = A.bar.length, chat = A.chat.length, all = A.chat.length; await A.sneak(true); await A.sneak(false); await sleep(900);
      s = await request('snapshot'); const rang = s.rung.filter(r => !r.startsWith('refused:')).length - hand, said = heard(A, bar, chat), told = A.chat.slice(all).map(strip), cost = rests(s, 'guard-peal');
      // Nothing is said by anybody, the guard included, about a bell the ability did not ring: it was not asked for (added after a review, before the first run).
      if (where === 'in') expect('G18:peal-rings-on-guarded-ground-only-what-a-hand-may', rang === hand && cost === (hand === 1) && said.line.length === 0 && told.length === 0, { hand, rang, cost, rung: s.rung, told, ...said });
      else expect('G18:outside-peal', hand === 1 && rang === 1 && cost && said.line.length === 0 && told.length === 0, { hand, rang, cost, rung: s.rung, told, ...said });
      await request('at', { x: x + 2, y: 64, z: 0, data: 'minecraft:air' });
    }
  });
  // G19, added 2026-12-29 after two reviews of round 20, before its first run. WorldGuard has a player off anything they get onto where they may not build and neither riding nor interacting is
  // allowed, and tells them (read in its code); GriefPrevention has no rule about it. The plugin asks WorldGuard that same rule first. So beside WorldGuard: no seat is begun on guarded ground,
  // nothing is paid and the plugin says its one line; where the region allows interacting (the kit's second region) or riding, a stranger sits; and where riding is denied not even a member does.
  // Beside GriefPrevention somebody sits in a claim as anywhere, and nobody says anything.
  await guards('guards-perch', async (g, at) => {
    const wg = g.names.includes('WorldGuard'), ride = async value => (await request('console', { command: `rg flag -w world guarded ride${value ? ' ' + value : ''}` })).notes.console;
    const sit = async (p, x, item, ground) => {
      await request('case', { role: current }); const other = p === A ? B : A; await request('goto', { player: other.name, x: -4.5 }); await sleep(300);
      if (ground) await request('at', { x, y: 63, z: 0, data: ground });
      await request('goto', { player: p.name, x: x + .5 });
      await feat(item, 'on_block_inspect tell holder.do-perch-30', { player: p.name }); await sleep(900);
      const bar = p.bar.length, chat = p.chat.length, all = p.chat.length; await p.click(x + 2, 63, 0); await sleep(1500);
      const s = await request('snapshot'), said = heard(p, bar, chat), got = { vehicle: s.players[p.name].vehicle, cost: rests(s, item), seats: s.seats, mounts: s.mounts, told: p.chat.slice(all).map(strip), ...said };
      await p.sneak(true); await sleep(300); await p.sneak(false); await sleep(500); return got;
    };
    const seated = got => got.vehicle === 'BLOCK_DISPLAY' && got.cost && got.line.length === 0 && got.told.length === 0;
    const refused = got => got.vehicle === null && !got.cost && got.seats === 0 && got.mounts.length === 0 && got.line.length === 1 && got.told.length === 0;
    const inside = await sit(A, at.in.build, 'guard-perch');
    if (wg) expect('G19:refused-perch', refused(inside), inside); else expect('G19:perch-in-a-claim-as-anywhere', seated(inside), inside);
    const outside = await sit(A, at.out.build, 'guard-perch-out'); expect('G19:outside-perch', seated(outside), outside);
    if (wg) {
      const petting = await sit(A, 37, 'guard-perch-interact'); expect('G19:a-stranger-sits-where-the-region-allows-interacting', seated(petting), petting);
      const allowed = await ride('allow');
      try { const got = await sit(A, at.in.build, 'guard-perch-ride'); expect('G19:a-stranger-sits-where-the-region-allows-riding', seated(got), { ...got, flag: allowed }); } finally { await ride(''); }
      const denied = await ride('deny');
      try { const got = await sit(B, at.member.build, 'guard-perch-member'); expect('G19:not-even-a-member-sits-where-the-region-denies-riding', refused(got), { ...got, flag: denied }); } finally { await ride(''); }
      const again = await sit(B, at.member.build, 'guard-perch-member-again'); expect('G19:a-member-sits-in-their-region', seated(again), again);
      // Four more, added 2026-12-29 after a third review and after G19 had run. The place of the seat is what is asked about: a stranger one block outside the region, whose click lands inside
      // it, sits. Whoever WorldGuard itself lets pass everything sits on guarded ground. And the limit the documents state, shown: whoever this plugin lets pass every guard is not asked
      // about, so there WorldGuard calls the seating off itself, in its own words, and the act has been paid for. Its answers about who passes are kept for two seconds, hence the waits.
      const edge = await sit(A, at.in.build - 3, 'guard-perch-edge');
      expect('G19:a-stranger-just-outside-sits-though-their-click-lands-inside', at.in.build - 3 === 27 && seated(edge), edge);
      const pass = async (node, value) => { await request('permit', { player: A.name, node, value }); await sleep(2600); };
      await pass('worldguard.region.bypass.world', true);
      try { const got = await sit(A, at.in.build, 'guard-perch-pass'); expect('G19:whoever-the-guard-lets-pass-everything-sits', seated(got), got); } finally { await pass('worldguard.region.bypass.world', false); }
      await pass('obtuseloot.protection.bypass', true);
      try {
        const got = await sit(A, at.in.build, 'guard-perch-ours');
        expect('G19:whoever-this-plugin-lets-pass-is-not-asked-about-and-the-guard-refuses-in-its-own-words', got.vehicle === null && got.cost && got.seats === 0 && got.line.length === 0
          && got.mounts.join() === 'refused:' + A.name && got.told.length === 1 && /ride that/.test(got.told[0]), got);
      } finally { await pass('obtuseloot.protection.bypass', false); }
      const back = await sit(A, at.in.build, 'guard-perch-back'); expect('G19:refused-again-once-the-passes-are-taken-back', refused(back), back);
    } else {
      // Added 2026-12-29 after G19 had run: a note block is one of the blocks GriefPrevention keeps from a stranger's hand in a claim, and sitting on one is no click on it.
      const note = await sit(A, at.in.build, 'guard-perch-note', 'minecraft:note_block'); expect('G19:perch-on-a-block-the-claim-keeps-from-a-hand', seated(note), note);
    }
  });
  await guards('guards-camp', async (g, at) => {
    const smoke = () => A.kinds.campfire_cosy_smoke || 0;
    for (const [where, x] of [['in', at.in.build], ['out', at.out.build]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300); await request('goto', { player: A.name, x: x + .5 });
      await feat('guard-camp', 'on_block_inspect tell holder.do-camp-5', { player: A.name }); await sleep(900);
      const bar = A.bar.length, chat = A.chat.length, seen = smoke(); await A.click(x + 2, 63, 0); await sleep(1500);
      const s = await request('snapshot'), said = heard(A, bar, chat), cost = rests(s, 'guard-camp'), shown = smoke() - seen;
      if (where === 'in') expect('G17:refused-camp', !cost && shown === 0 && said.line.length === 1, { cost, shown, ...said });
      else expect('G17:outside-camp', cost && shown > 0 && said.line.length === 0, { cost, shown, ...said });
    }
  });
  await guards('guards-measures', async (g, at) => {
    for (const [verb, key, own] of [['weight-quarter-5', 'weight', .08], ['slide-ice-5', 'grip', 1]]) for (const [where, x] of [['in', at.in.harm], ['out', at.out.harm]]) {
      await request('case', { role: current }); await request('goto', { player: B.name, x: -4.5 }); await sleep(300);
      await request('goto', { player: A.name, x: x + .5 }); await feat('guard-measure', `on_entity_inspect tell target.do-${verb}`, { player: A.name });
      const id = (await request('mob', { type: at.tossed, name: 'tossed', health: 100, x: x + 2.5 })).notes['mob:tossed']; await sleep(900);
      const bar = A.bar.length, chat = A.chat.length; A.client.write('use_entity', { target: id, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking: false }); await sleep(1500);
      const s = await request('snapshot'), now = s.mobs.tossed[key], said = heard(A, bar, chat), cost = rests(s, 'guard-measure');
      if (where === 'in') expect(`G10:refused-${key}`, near(now, own) && !cost && said.line.length === 1, { now, own, cost, ...said });
      else expect(`G10:outside-${key}`, !near(now, own) && cost && said.line.length === 0, { now, own, cost, ...said });
    }
  });
  // ---- announced: every movement an ability causes reaches the client as something the server said. P1 to P7, added 2026-12-26 before their first run (README). ----
  await scenario('announced', async () => {
    A.heardMoves = []; const evidence = {}, speed = v => Math.hypot(v.x, v.y, v.z), LATE = 1500, effective = a => { let base = a.value, more = 1; for (const m of a.modifiers || []) { const op = String(m.operation); if (op === '0' || op === 'add_value' || op === 'add') base += m.amount; }
      for (const m of a.modifiers || []) { const op = String(m.operation); if (op === '1' || op === 'add_multiplied_base') more += m.amount; } let total = base * more; for (const m of a.modifiers || []) { const op = String(m.operation); if (op === '2' || op === 'add_multiplied_total') total *= 1 + m.amount; } return total; };
    // The attributes of a message as they came: the game's own number for each (25 is minecraft:scale in 26.1), its value and its modifiers. The client
    // library's table for this message still names number 25 "submerged_mining_speed", so its parsed names are not used here.
    const SCALE = 25, attributesOf = hex => { const b = Buffer.from(hex, 'hex'); let at = 0; const varint = () => { let v = 0, shift = 0, byte; do { byte = b[at++]; v |= (byte & 127) << shift; shift += 7; } while (byte & 128); return v; }, double = () => { const v = b.readDoubleBE(at); at += 8; return v; };
      varint(); varint(); const rows = []; for (let n = varint(); n > 0; n--) { const row = { id: varint(), value: double(), modifiers: [] }; for (let m = varint(); m > 0; m--) { const length = varint(), id = b.toString('utf8', at, at + length); at += length; row.modifiers.push({ id, amount: double(), operation: b[at++] }); } rows.push(row); } return rows; };
    // One movement: what the server did to OLAlpha (the probe's record, with the server's tick and clock) beside what OLAlpha's game was sent meanwhile.
    const stage = async (name, prepare, act, wait) => { await request('case', { role: 'announced' }); await place(.5, 30.5); await prepare(); await sleep(900); await request('watch'); await sleep(200); const from = A.heardMoves.length; await act(); await sleep(wait);
      const server = ((await request('snapshot')).notes.moves || []).filter(m => m.player === A.name), client = A.heardMoves.slice(from); evidence[name] = { server, client };
      return { server, client, sped: server.filter(m => m.kind === 'velocity' && !m.cancelled), told: client.filter(m => m.name === 'entity_velocity').map(m => ({ at: m.at, ...m.data.velocity, length: speed(m.data.velocity), raw: m.raw })) }; };
    // Each speed the server set arrived as one velocity message of that speed, not later than a second and a half after it was set.
    const thrown = got => got.sped.length > 0 && got.sped.length === got.told.length && got.sped.every((row, i) => Math.abs(row.length - got.told[i].length) < .01 && Math.abs(row.y - got.told[i].y) < .01 && got.told[i].at - row.ms > -100 && got.told[i].at - row.ms < LATE);
    const boots = program => () => feat('announced', program, { slot: 'FEET' }), lean = got => ({ server: got.sped, client: got.told });
    let got = await stage('push', boots('on_jump tell holder.do-push-up-3'), () => hop(A), 600);
    expect('P1:push', thrown(got) && got.told.length === 1 && got.told[0].y > .5 && got.told.every(v => v.length <= 3.0001), lean(got));
    got = await stage('two-pushes', boots('on_jump tell holder.do-push-up-3 + holder.do-push-over-2'), () => hop(A), 900); const ticks = got.sped.map(row => row.tick);
    expect('P2:spaced', thrown(got) && ticks.every((tick, i) => i === 0 || tick - ticks[i - 1] >= 2) && got.told.every(v => v.length <= 3.0001), { ticks, ...lean(got) });
    try { const set = (await request('protection', { 'max-speed': 0.4 })).notes.protection; got = await stage('capped', boots('on_jump tell holder.do-push-up-3'), () => hop(A), 600);
      expect('P3:capped', set.maxSpeed === .4 && thrown(got) && got.told.every(v => v.length <= .4001), { set, ...lean(got) }); }
    finally { const back = (await request('protection', { 'max-speed': '3.0' })).notes.protection; expect('P3:restored', back.maxSpeed === 3, back); }
    got = await stage('slide', () => deed('mobility.slide'), async () => { await A.sprint(); await A.sneak(true); await sleep(300); await A.sneak(false); await A.sprint(false); }, 400);
    expect('P4:slide', thrown(got) && got.told.length === 1 && got.told.every(v => v.length <= 3.0001), lean(got));
    // Held in the air: the game is told it flies at no speed, and told again when the hold ends. The player stays where the jump took them meanwhile, as a held player does.
    got = await stage('hold', boots('on_jump tell holder.do-hold-2'), async () => { A.jumping = true; A.y += .42; await sleep(3200); A.y = 64; A.jumping = false; }, 800);
    let flights = got.server.filter(m => m.kind === 'flight'), said = got.client.filter(m => m.name === 'abilities').map(m => ({ at: m.at, ...m.data, raw: m.raw })); const up = flights.find(m => m.flying), down = flights.find(m => up && m.tick > up.tick && !m.flying), on = said.find(m => m.flags & 2 && m.flyingSpeed === 0), off = said.find(m => on && m.at > on.at && !(m.flags & 2));
    expect('P5:hold', !!up && !!down && up.speed === 0 && !!on && !!off && (on.flags & 4) === 4 && on.flyingSpeed === 0 && Math.abs(on.at - up.ms) < LATE && Math.abs(off.at - down.ms) < LATE && down.tick - up.tick >= 30 && off.flyingSpeed > 0, { server: flights, client: said });
    // Carried somewhere: the place the server put the player is the place their game was told.
    got = await stage('put', () => feat('announced', 'on_block_inspect tell target.do-put-8'), () => A.click(4, 63, 0), 700);
    const ports = got.server.filter(m => m.kind === 'teleport' && !m.cancelled), places = got.client.filter(m => m.name === 'position').map(m => ({ at: m.at, ...m.data, raw: m.raw })), now = me(await request('snapshot'));
    expect('P6:put', ports.length === 1 && places.length === 1 && ['x', 'y', 'z'].every(k => Math.abs(ports[0][k] - places[0][k]) < .01) && Math.abs(now.x - ports[0].x) < .01 && Math.abs(ports[0].x - .5) > 2 && Math.abs(places[0].at - ports[0].ms) < LATE, { server: ports, client: places, player: [now.x, now.y, now.z] });
    // A change of size: the scale the server holds is the scale the game was told, on the way there and at the end.
    got = await stage('size', async () => {}, () => feat('announced', 'on_worn tell holder.do-size-2-5', { slot: 'HEAD' }), 2200);
    const scales = got.server.filter(m => m.kind === 'scale').slice(1), shown = got.client.filter(m => m.name === 'entity_update_attributes').flatMap(m => attributesOf(m.raw).filter(a => a.id === SCALE).map(a => ({ at: m.at, scale: effective(a), key: a.id, raw: m.raw })));
    const firstSmall = scales.find(m => m.value < 1), toldSmall = shown.find(m => m.scale < 1);
    expect('P7:size', scales.length > 1 && shown.length > 1 && Math.abs(scales.at(-1).value - 1 / 1.8) < .001 && Math.abs(shown.at(-1).scale - 1 / 1.8) < .001 && shown.some(m => m.scale < .99 && m.scale > 1 / 1.8 + .01) && !!firstSmall && !!toldSmall && Math.abs(toldSmall.at - firstSmall.ms) < LATE, { server: scales, client: shown.map(m => ({ at: m.at, scale: m.scale, key: m.key })), last: shown.at(-1), keys: [...new Set(got.client.filter(m => m.name === 'entity_update_attributes').flatMap(m => attributesOf(m.raw).map(a => a.id)))] });
    await request('clear', { slot: 'HEAD' }); await sleep(1200);
    // U1, added 2026-12-26 before its first run (README): with trials on, some of what an item does unasked is let pass, silently and at no cost; with them off again, none.
    const hops = async n => { let thrown = 0; for (let i = 0; i < n; i++) { got = await stage('trial', boots('on_jump tell holder.do-push-up-3'), () => hop(A), 500); thrown += got.sped.length > 0 ? 1 : 0; } return thrown; };
    try { const set = (await request('trial', { 'one-in': 2 })).notes.trial, quiet = [A.bar.length, A.chat.length], thrown = await hops(16);
      expect('U1:some-pass', set === 2 && thrown >= 1 && thrown <= 15 && A.chat.length === quiet[1], { set, thrown, of: 16, said: A.chat.slice(quiet[1]).map(strip) }); }
    finally { const back = (await request('trial', { 'one-in': 0 })).notes.trial; expect('U1:off-none-pass', back === 0 && await hops(6) === 6, { back }); }
    A.heardMoves = null;
    fs.writeFileSync(path.join(root, `announced-${phase}.json`), JSON.stringify(evidence, null, 1));
  });
  // Added 2026-12-24 with the closer integration, before its first run: what the three plugins are shown and asked.
  if (process.env.COMPANIONS) await scenario('companions-state', async () => {
    await place(.5, 30.5); await request('op'); await request('clear'); const papi = async name => (await A.command(`papi parse me %obtuseloot_${name}%`)).join('|');
    await feat('paced', 'on_jump holds 2 by clock tell holder.do-push-up-3', { type: 'iron_boots' }); await request('clear'); await request('give', { item: 'paced', slot: 'FEET' }); await sleep(1200);
    const full = []; for (const field of ['charges', 'ready', 'recovery', 'awakened', 'converged']) full.push(await papi('feet_' + field));
    // Added 2027-01-01, before its first run: both were worked out for every item and refused to whoever asked.
    const words = [await papi('feet_rarity'), await papi('feet_traits')], empty = [await papi('head_rarity'), await papi('head_traits')];
    expect('X9:rarity-and-traits', words.every(word => word && !word.includes('%')) && empty.every(word => word === ''), { words, empty });
    const bar = A.bar.length, pushes = A.pushes; await hop(A); let at = -1; for (let i = 0; i < 20 && at < 0; i++) { at = A.bar.slice(bar).map(strip).findIndex(l => l.endsWith('· 1 of 2 charges')); if (at < 0) await sleep(100); }
    const shown = bar + at + 1, since = at < 0 ? Date.now() : A.barAt[bar + at], after = await papi('feet_charges'), none = await papi('head_charges') + '/' + await papi('head_ready');
    await sleep(Math.max(0, 6000 - (Date.now() - since))); const later = A.barAt.slice(shown).map(t => t - since), held = later.filter(t => t < 2500), back = later.filter(t => t >= 2500 && t < 6000), before = A.barAt.slice(Math.max(0, bar - 4), bar + at).map(t => t - since);
    expect('X6:placeholders', / 2\/2$/.test(full[0]) && full[1] === 'true' && full[2] === '0' && full[3] === 'false' && full[4] === 'false' && / 1\/2$/.test(after) && none === '/false', { full, after, none });
    expect('X7:state-line', A.pushes > pushes && at >= 0 && held.length === 0 && back.length > 0, { shown: at >= 0, before, held, back: back.slice(0, 3), pushed: A.pushes > pushes });
    const node = 'lp user OLAlpha permission ', id = 'obtuseloot.probe.context', has = async () => (await request('has', { permission: id })).notes.has;
    await request('console', { command: `${node}set ${id} false obtuseloot:equipped=true` }); await sleep(1500); const worn = await has(); await request('clear', { slot: 'FEET' }); await sleep(1500); const bare = await has();
    await request('console', { command: `${node}unset ${id} obtuseloot:equipped=true` }); await sleep(600);
    expect('X8:context', worn === false && bare === true, { worn, bare });
  });
  await scenario('commands', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'command' }); const help = (await B.command('ol help')).join('\n'), usage = u => help.includes('/ol ' + u + ' ');
    expect('C1:help', usage('help') && usage('info') && !['give', 'reload', 'debug'].some(u => help.includes('/ol ' + u)), help.split('\n')); const refused = await B.command('ol ecosystem map'); expect('C3:refused', refused.length === 1 && /permission/i.test(refused[0]), refused);
    await request('op'); const debug = await A.command('ol debug help'); expect('C2:operator', debug.length === 1 && debug[0].includes('obtuseloot.debug'), debug); const s = await request('console', { command: 'ol debug help' }); expect('C2:console', s.notes.console === true, s.notes.console);
    const before = (await request('snapshot')).entities, a = A.particles, b = B.particles, bars = A.bar.length; const said = await A.command('ol ecosystem map'); await sleep(3500); const during = (await request('snapshot')).entities;
    expect('C3:particles', A.particles > a && B.particles === b, { operator: A.particles - a, other: B.particles - b, said, bar: A.bar.slice(bars) }); expect('C3:words', A.bar.length > bars && A.bar.slice(bars).map(strip).every(l => /^Ecosystem map: strongest spot (right here|\d+ blocks away) \(\w+\)$/.test(l)), A.bar.slice(bars)); expect('C3:entities', !during.some(e => e.includes('ARMOR_STAND') || e.includes('DISPLAY')) && during.length <= before.length, { before, during });
    await A.command('ol ecosystem map off'); await sleep(500); const off = A.particles; await sleep(3500); expect('C3:off', A.particles === off, A.particles - off);
    const reload = await A.command('ol reload'); await request('block', { data: 'minecraft:stone' }); const from = A.chat.length; await A.click(2, 64, 0); expect('C4:reload', reload.length > 0 && !/fail|error/i.test(reload.join()) && told(A, from, insight).length === 1, { reload, report: told(A, from, insight) });
  });
  await scenario('cost', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'cost-b' }); await request('fixture', { ...INSIGHT, item: 'cost' }); await request('hits', { label: 'artifact' }); await sleep(8000);
    await request('clear'); await sleep(300); const s0 = await request('snapshot'); await request('case', { role: 'cost' }); await request('hits', { label: 'empty hand' }); await sleep(8000); await request('switches'); await sleep(8000); const s = await request('snapshot');
    console.log('COST', JSON.stringify({ artifact: s0.notes['hits:artifact'], plain: s.notes['hits:empty hand'], switches: s.notes.switches })); results.push({ id: 'cost', passed: true, detail: s.notes });
  });
  // A measurement, not an expectation (added 2026-12-24): what the periodic save holds the server for, with everything
  // this run changed since the last one, and again straight after, when nothing has changed.
  await scenario('save-cost', async () => {
    await request('saves', { label: 'changed' }); await request('saves', { label: 'unchanged' }); const s = await request('snapshot');
    console.log('SAVES', JSON.stringify({ changed: s.notes['saves:changed'], unchanged: s.notes['saves:unchanged'] })); results.push({ id: 'save-cost', passed: true, detail: { changed: s.notes['saves:changed'], unchanged: s.notes['saves:unchanged'] } });
  });
  // Round 7's new abilities on a server: N7-1 to N7-12 (added 2026-12-26, before their first run). README has each expectation.
  const shows = (p, from, x, y, z) => p.blocks.slice(from).filter(b => b.x === x && b.y === y && b.z === z), real = async (x, y, z) => (await request('read', { x, y, z })).notes.read;
  const ridden = (p, from) => p.riders.slice(from).filter(r => r.entityId === p.entityId).map(r => r.passengers);
  await scenario('n7-carry', async () => {
    await place(.5, 30.5); let cow = await cowAt(); await feat('carry', 'on_entity_inspect tell target.do-carry-20'); await sleep(900);
    let from = A.riders.length; await A.touch(cow); await sleep(600); let s = await request('snapshot');
    const up = { passengers: me(s).passengers, vehicle: s.mobs.cow.vehicle, told: ridden(A, from), cow };
    expect('N7-1:lifted', up.passengers.includes('COW') && up.vehicle === 'PLAYER' && up.told.some(l => l.includes(cow)), up);
    from = A.riders.length; await A.sneak(true); await sleep(500); s = await request('snapshot'); await A.sneak(false);
    const down = { passengers: me(s).passengers, vehicle: s.mobs.cow.vehicle, apart: Math.abs(s.mobs.cow.x - me(s).x), told: ridden(A, from) };
    expect('N7-1:set-down-on-sneak', down.passengers.length === 0 && down.vehicle === null && down.apart < 1.6, down);
    await request('case', { role: 'n7-carry' }); await place(.5, 30.5); cow = await cowAt(); await feat('carry-short', 'on_entity_inspect tell target.do-carry-5'); await sleep(900);
    await A.touch(cow); await sleep(600); const held = me(await request('snapshot')).passengers; await sleep(5400); s = await request('snapshot');
    expect('N7-1:set-down-in-time', held.includes('COW') && me(s).passengers.length === 0 && s.mobs.cow.vehicle === null, { held, after: me(s).passengers, cow: [s.mobs.cow.x, s.mobs.cow.y] });
  });
  await scenario('n7-ride', async () => {
    await request('goto', { player: A.name, x: 8.5 }); await request('goto', { player: B.name, x: 30.5 }); await sleep(700);
    const cow = (await request('mob', { type: 'COW', health: 100, name: 'cow', x: 10.5, aware: true })).notes['mob:cow'];
    await feat('ride', 'on_entity_inspect holds 2 by clock tell target.do-ride-30'); await sleep(900); await A.touch(cow); await sleep(600);
    let s = await request('snapshot'); const x0 = s.mobs.cow.x;
    expect('N7-2:mounted', me(s).vehicle === 'COW' && s.mobs.cow.passengers.includes('PLAYER'), { vehicle: me(s).vehicle, passengers: s.mobs.cow.passengers });
    await A.face(-90, 0); await sleep(3000); s = await request('snapshot'); const x1 = s.mobs.cow.x, z1 = s.mobs.cow.z;
    await A.face(90, 0); await sleep(3500); s = await request('snapshot'); const x2 = s.mobs.cow.x;
    expect('N7-2:goes-where-looked', x1 - x0 > 1.5 && x1 - x2 > 1.5 && me(s).vehicle === 'COW', { x0, x1, x2, z1, z2: s.mobs.cow.z, vehicle: me(s).vehicle, to: s.mobs.cow.to });
    await A.sneak(true); await sleep(600); s = await request('snapshot'); await A.sneak(false);
    expect('N7-2:sneak-dismounts', me(s).vehicle === null && s.mobs.cow.passengers.length === 0, { vehicle: me(s).vehicle, passengers: s.mobs.cow.passengers });
  });
  await scenario('n7-tether', async () => {
    await place(.5, 30.5); const cow = await cowAt(); await feat('tether', 'on_entity_inspect tell target.do-tether-6-15'); await sleep(900); await A.touch(cow); const tied = Date.now(); await sleep(500);
    let s = await request('snapshot'); const x0 = s.mobs.cow.x; await request('goto', { player: A.name, x: 14.5 }); await sleep(3000); s = await request('snapshot'); const x1 = s.mobs.cow.x;
    expect('N7-3:drawn-after', x0 < 3 && x1 - x0 > 2, { x0, x1, player: me(s).x, rests: rests(s, 'tether') });
    await sleep(Math.max(0, 15500 - (Date.now() - tied))); s = await request('snapshot'); const x2 = s.mobs.cow.x, far = Math.min(38.5, x2 + 14);
    await request('goto', { player: A.name, x: far }); await sleep(2500); s = await request('snapshot');
    expect('N7-3:ends-in-time', far - x2 > 6 && Math.abs(s.mobs.cow.x - x2) < .5, { x2, after: s.mobs.cow.x, player: me(s).x });
  });
  await scenario('n7-lure', async () => {
    await place(.5, 30.5); await request('time', { at: 18000 }); await request('state', { health: 7 });
    await feat('lure', 'on_hurt when holder.health below 8 tell holder.do-lure-8', { slot: 'CHEST' }); await sleep(900);
    await request('mob', { type: 'ZOMBIE', name: 'zombie', x: 9.5, aware: true, target: A.name, health: 100 }); await sleep(300);
    let s = await request('snapshot'); const before = { target: s.mobs.zombie.target, likeness: s.likeness.length };
    await request('hurt', { type: 'generic', amount: 1 }); const at = Date.now(); await sleep(500); s = await request('snapshot');
    const after = { target: s.mobs.zombie.target, targetType: s.mobs.zombie.targetType, likeness: s.likeness.length, health: me(s).health, rests: rests(s, 'lure') };
    expect('N7-4:likeness', before.target === 'OLAlpha' && before.likeness === 0 && after.likeness === 1 && after.targetType === 'MANNEQUIN', { before, after });
    // Whether it stays drawn: what the zombie is after, ten times a second for three seconds.
    const after3 = []; let turns = []; for (let i = 0; i < 30; i++) { await sleep(100); s = await request('snapshot'); after3.push(s.mobs.zombie.targetType); turns = s.turns; }
    // Each turn of the zombie as the game asked for it and as it was settled: reason>to, with a ! where it was refused.
    const told = turns.filter(turn => turn.mob === 'zombie').map(turn => `${turn.tick}${turn.when === 'asked' ? '?' : '='}${turn.reason}>${turn.to}${turn.cancelled ? '!' : ''}`);
    expect('N7-4b:stays-drawn', after3.filter(type => type === 'MANNEQUIN').length >= 27, { likeness: after3.filter(type => type === 'MANNEQUIN').length, holder: after3.filter(type => type === 'PLAYER').length, none: after3.filter(type => type == null).length, seen: after3.map(type => type === 'MANNEQUIN' ? 'L' : type === 'PLAYER' ? 'P' : '-').join(''), turns: told });
    // The zombie finds the holder again while the likeness stands: it is the likeness it is after, at once.
    await request('finds', { mob: 'zombie' }); s = await request('snapshot');
    const found = s.turns.filter(turn => turn.mob === 'zombie').slice(-2).map(turn => `${turn.when} ${turn.reason}>${turn.to}`);
    expect('N7-4c:found-again-is-the-likeness', s.likeness.length === 1 && s.mobs.zombie.targetType === 'MANNEQUIN' && found.length === 2 && found[0] === 'asked CLOSEST_PLAYER>PLAYER' && found[1] === 'settled CLOSEST_PLAYER>MANNEQUIN',
      { likeness: s.likeness.length, after: s.mobs.zombie.targetType, found, sinceBlow: Date.now() - at });
    await request('goto', { player: A.name, x: 20.5 }); await sleep(Math.max(0, 8500 - (Date.now() - at))); s = await request('snapshot');
    expect('N7-4:gone-in-time', s.likeness.length === 0, { likeness: s.likeness.length, entities: s.entities });
    // Once the likeness is gone, a zombie that finds the holder is after the holder.
    await request('goto', { player: A.name, x: .5 }); await sleep(200); await request('finds', { mob: 'zombie' }); s = await request('snapshot');
    expect('N7-4c:and-the-holder-once-it-is-gone', s.mobs.zombie.targetType === 'PLAYER', { after: s.mobs.zombie.targetType, target: s.mobs.zombie.target, turns: s.turns.filter(turn => turn.mob === 'zombie').slice(-2).map(turn => `${turn.when} ${turn.reason}>${turn.to}`) });
    // Beside a plate: the holder a quarter of a block from its edge, so that only the likeness would stand on it.
    await request('case', { role: 'n7-lure' }); await place(.5, 30.5); await request('at', { x: 1, y: 64, z: 0, data: 'minecraft:stone_pressure_plate' });
    await request('goto', { player: A.name, x: .75 }); await request('state', { health: 7 }); await feat('lure-plate', 'on_hurt when holder.health below 8 tell holder.do-lure-8', { slot: 'CHEST' }); await sleep(900);
    const plate0 = await real(1, 64, 0); await request('hurt', { type: 'generic', amount: 1 }); await sleep(600); s = await request('snapshot'); const plate1 = await real(1, 64, 0);
    expect('N7-4:refused-at-a-plate', s.likeness.length === 0 && plate0.includes('powered=false') && plate1.includes('powered=false'), { likeness: s.likeness.length, plate0, plate1, x: me(s).x, health: me(s).health, rests: rests(s, 'lure-plate') });
    // On the plate itself. The holder's own weight powers it, so only the likeness is judged.
    await request('case', { role: 'n7-lure' }); await place(.5, 30.5); await request('at', { x: 0, y: 64, z: 0, data: 'minecraft:stone_pressure_plate' });
    await request('state', { health: 7 }); await feat('lure-on-plate', 'on_hurt when holder.health below 8 tell holder.do-lure-8', { slot: 'CHEST' }); await sleep(900);
    const on0 = await real(0, 64, 0); await request('hurt', { type: 'generic', amount: 1 }); await sleep(600); s = await request('snapshot'); const on1 = await real(0, 64, 0);
    expect('N7-4:refused-on-a-plate', s.likeness.length === 0, { likeness: s.likeness.length, plate0: on0, plate1: on1, x: me(s).x });
    await request('at', { x: 0, y: 64, z: 0, data: 'minecraft:air' }); await request('at', { x: 1, y: 64, z: 0, data: 'minecraft:air' });
  });
  await scenario('n7-recall', async () => {
    await place(.5, 30.5); await feat('recall', 'on_hurt holds 1 by clock when holder.health below 6 tell holder.do-recall-5', { slot: 'CHEST' }); await sleep(7500);
    await request('goto', { player: A.name, x: 10.5 }); await sleep(2000); await request('state', { health: 5 }); const before = me(await request('snapshot')).x;
    await request('hurt', { type: 'generic', amount: 1 }); await sleep(700); const s = await request('snapshot');
    expect('N7-5:back', Math.abs(before - 10.5) < .3 && Math.abs(me(s).x - .5) < .6 && Math.abs(A.x - .5) < .6, { before, server: me(s).x, client: A.x, health: me(s).health, rests: rests(s, 'recall') });
  });
  // A full draw east; as the arrow leaves, the holder turns to look north. Where the arrows are is read for two seconds.
  const northward = async () => {
    A.client.write('look', { yaw: -90, pitch: 2, flags: { onGround: true, hasHorizontalCollision: false } }); A.client.write('use_item', { hand: 'main_hand', sequence: ++A.sequence, rotation: { x: -90, y: 2 } }); await sleep(1100);
    // 2026-12-26: the look packet sent here never turned the player on the server (it faced east throughout, by the probe), so the server turns them.
    A.client.write('block_dig', { status: 5, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); await sleep(60); await request('goto', { player: A.name, x: .5, yaw: -170 });
    let north = 9, seen = 0; const path = []; for (let i = 0; i < 16; i++) { await sleep(90); const s = await request('snapshot'); seen = Math.max(seen, s.shots.length); for (const shot of s.shots) north = Math.min(north, shot.z); path.push([s.tick, s.players?.[A.name]?.yaw ?? null, ...s.shots.map(shot => [shot.x, shot.z, shot.vx].map(n => typeof n === 'number' ? +n.toFixed(2) : n))]); }
    return { north, seen, path };
  };
  await scenario('n7-guide', async () => {
    await place(.5, -3.5); await request('stock', { type: 'BOW' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(600); const plainShot = await northward();
    await request('case', { role: 'n7-guide' }); await place(.5, -3.5); await feat('guide', 'on_shoot tell target.do-guide-6-3', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    const guided = await northward(), s = await request('snapshot');
    expect('N7-6:bends', plainShot.seen > 0 && Math.abs(plainShot.north - .5) < .4 && guided.north < -1.5, { plain: plainShot, guided, rests: rests(s, 'guide'), programs: s.items.guide.programs, readyAt: s.items.guide.readyAt, tick: s.tick, loosed: s.notes.loosed });
  });
  await scenario('n7-gather', async () => {
    await place(.5, -3.5); await feat('gather', 'on_projectile_land tell target.do-gather-6-5', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    const old = JSON.stringify((await request('snapshot')).notes.landed ?? null); await shoot(A); let landed = null;
    for (let i = 0; i < 30 && !landed; i++) { await sleep(100); const now = (await request('snapshot')).notes.landed; if (now && JSON.stringify(now) !== old) landed = now; }
    if (!landed) return expect('N7-7:drifts', false, { landed: null });
    const lay = landed.x - 3; await request('loose', { x: lay, type: 'DIAMOND' }); await sleep(2500); const s = await request('snapshot'), diamond = s.drops.filter(d => d[0] === 'DIAMOND').map(d => d[2]);
    expect('N7-7:drifts', landed.block && diamond.length === 1 && Math.abs(diamond[0] - landed.x) < 1.3 && rests(s, 'gather'), { landed, lay, diamond, rests: rests(s, 'gather'), before: JSON.parse(old), readyAt: s.items.gather.readyAt, tick: s.tick });
  });
  await scenario('n7-lantern', async () => {
    await place(.5, 3.5); let fromA = A.blocks.length; const fromB = B.blocks.length; await feat('lantern', 'on_worn tell holder.do-lantern-12-60', { slot: 'HEAD' }); await sleep(1500);
    const lit = [shows(A, fromA, 0, 65, 0), shows(B, fromB, 0, 65, 0)].map(l => l.map(b => b.type)), real0 = await real(0, 65, 0);
    expect('N7-8:shown', lit[0].length >= 1 && lit[0].at(-1) !== 0 && lit[1].length >= 1 && lit[1].at(-1) !== 0 && real0 === 'minecraft:air', { holder: lit[0], other: lit[1], real: real0 });
    fromA = A.blocks.length; await request('goto', { player: A.name, x: 6.5 }); await sleep(1500);
    const back = shows(A, fromA, 0, 65, 0).map(b => b.type), next = shows(A, fromA, 6, 65, 0).map(b => b.type), reals = [await real(0, 65, 0), await real(6, 65, 0)];
    expect('N7-8:taken-back-on-moving', back.at(-1) === 0 && next.length >= 1 && next.at(-1) !== 0 && reals.every(r => r === 'minecraft:air'), { old: back, next, reals });
    fromA = A.blocks.length; await request('clear', { slot: 'HEAD' }); await sleep(3000); const off = shows(A, fromA, 6, 65, 0).map(b => b.type);
    expect('N7-8:dark-when-taken-off', off.at(-1) === 0 && await real(6, 65, 0) === 'minecraft:air', { sent: off });
  });
  await scenario('n7-strew', async () => {
    // The world is looked over when the holder walks into another chunk (first run, 2026-12-26: the script stood still and nothing was looked over).
    await place(.5, 30.5); for (let x = 13; x <= 20; x++) for (let z = -2; z <= 2; z++) await request('at', { x, y: 63, z, data: 'minecraft:grass_block' });
    await request('goto', { player: A.name, x: 14.5 }); await sleep(500); await feat('strew', 'on_world_scan tell holder.do-strew-poppy'); await sleep(900); const from = A.blocks.length; await A.walk(3); let first = null;
    for (let i = 0; i < 50 && !first; i++) { await sleep(100); first = A.blocks.slice(from).find(b => b.y === 64 && b.type !== 0); }
    if (!first) { const before = A.blocks.length, scan = (await request('scan')).notes.scan; await sleep(500); const s = await request('snapshot'); return expect('N7-9:shown', false, { askedDirectly: scan, sentAfterAsking: A.blocks.length - before, soil: (await request('soil', { x: 17 })).notes.soil, y: me(s).y, sent: A.blocks.slice(from).length, crossed: s.notes['crossed:OLAlpha'], tick: s.tick, x: me(s).x, programs: s.items.strew.programs, ground: await real(17, 63, 0), above: await real(17, 64, 0), top: A.top.slice(-2).map(strip), bar: A.bar.slice(-2).map(strip) }); }
    await sleep(400); const shown = A.blocks.slice(from).filter(b => b.y === 64 && b.type !== 0), realNow = await real(first.x, 64, first.z);
    expect('N7-9:shown', shown.length >= 1 && shown.every(b => b.x >= 14 && b.x <= 19 && Math.abs(b.z) <= 2) && realNow === 'minecraft:air', { places: shown.map(b => [b.x, b.z, b.type]), real: realNow });
    await sleep(4500); const all = A.blocks.slice(from), kept = shown.filter(b => !all.some(c => c.x === b.x && c.z === b.z && c.y === 64 && c.type === 0 && c.at >= b.at));
    expect('N7-9:taken-back', kept.length === 0 && await real(first.x, 64, first.z) === 'minecraft:air', { stillShown: kept.map(b => [b.x, b.z]), changes: all.filter(b => b.y === 64).length });
  });
  await scenario('n7-strew-dirt', async () => {
    await place(.5, 30.5); for (let x = 13; x <= 20; x++) for (let z = -2; z <= 2; z++) await request('at', { x, y: 63, z, data: 'minecraft:dirt' });
    await request('goto', { player: A.name, x: 14.5 }); await sleep(500); await feat('strew-dirt', 'on_world_scan tell holder.do-strew-poppy'); await sleep(900); const from = A.blocks.length; await A.walk(3); let first = null;
    for (let i = 0; i < 50 && !first; i++) { await sleep(100); first = A.blocks.slice(from).find(b => b.y === 64 && b.type !== 0); }
    if (!first) { const s = await request('snapshot'); return expect('N7-9b:shown-on-dirt', false, { sent: A.blocks.slice(from).length, crossed: s.notes['crossed:OLAlpha'], soil: (await request('soil', { x: 17 })).notes.soil }); }
    await sleep(400); const shown = A.blocks.slice(from).filter(b => b.y === 64 && b.type !== 0), realNow = await real(first.x, 64, first.z);
    expect('N7-9b:shown-on-dirt', shown.length >= 1 && shown.every(b => b.x >= 14 && b.x <= 19 && Math.abs(b.z) <= 2) && realNow === 'minecraft:air', { places: shown.map(b => [b.x, b.z, b.type]), real: realNow });
    await sleep(4500); const all = A.blocks.slice(from), kept = shown.filter(b => !all.some(c => c.x === b.x && c.z === b.z && c.y === 64 && c.type === 0 && c.at >= b.at));
    expect('N7-9b:taken-back-on-dirt', kept.length === 0 && await real(first.x, 64, first.z) === 'minecraft:air', { stillShown: kept.map(b => [b.x, b.z]), changes: all.filter(b => b.y === 64).length });
  });
  // An arrow at 1.6 blocks a tick against a raised shield; the fastest it is then seen going east.
  const shotAtShield = async () => {
    await A.face(-90, 0); await A.raise(); await sleep(700); let s = await request('snapshot'); const blocking = me(s).blocking, health0 = me(s).health; await request('arrow', { x: 10.5, by: 'archer' });
    let east = 0; const seen = []; for (let i = 0; i < 14; i++) { await sleep(60); s = await request('snapshot'); for (const shot of s.shots) { east = Math.max(east, shot.vx); if (Math.abs(shot.vx) > .01) seen.push([Math.round(shot.x * 10) / 10, Math.round(shot.vx * 100) / 100]); } }
    await A.lower(); return { blocking, health: [health0, me(s).health], east, seen: seen.slice(0, 12) };
  };
  await scenario('n7-returned-fire', async () => {
    await place(.5, -3.5); await request('time', { at: 18000 }); await request('state', { health: 20 }); await request('mob', { type: 'SKELETON', name: 'archer', x: 14.5, health: 100 });
    await request('stock', { type: 'SHIELD', slot: 'OFF_HAND' }); await sleep(600); const plainShield = await shotAtShield();
    await request('case', { role: 'n7-returned-fire' }); await place(.5, -3.5); await request('time', { at: 18000 }); await request('state', { health: 20 }); await request('mob', { type: 'SKELETON', name: 'archer', x: 14.5, health: 100 });
    await deed('combat.returned_fire', { type: 'shield', slot: 'OFF_HAND', item: 'returned' }); await sleep(900); const back = await shotAtShield(), s = await request('snapshot');
    expect('N7-10:flies-back', plainShield.blocking && back.blocking && back.health[1] === back.health[0] && back.east > 1.2 && plainShield.east < 1.0 && rests(s, 'returned'), { plain: plainShield, returned: back, rests: rests(s, 'returned') });
  });
  // Up eight blocks, down four, then down to the ground, sneaking or not from there; how high the cow beside the landing is seen.
  const dropFrom8 = async sneaking => {
    A.jumping = true; for (let i = 0; i < 16; i++) { A.y += .5; await sleep(50); } for (let i = 0; i < 8; i++) { A.y -= .5; await sleep(50); }
    const fell = me(await request('snapshot')).fall; if (sneaking) A.client.write('player_input', { inputs: { shift: true } });
    while (A.y - .5 > 64) { A.y -= .5; await sleep(50); } A.y = 64; A.jumping = false;
    let high = 0, s = null; for (let i = 0; i < 12; i++) { await sleep(70); s = await request('snapshot'); high = Math.max(high, s.mobs.cow.y); }
    if (sneaking) await A.sneak(false); return { fell, health: me(s).health, cow: high };
  };
  await scenario('n7-ground-slam', async () => {
    await place(.5, 30.5); await request('state', { health: 20 }); await cowAt(); await sleep(400); const plainFall = await dropFrom8(true);
    await request('case', { role: 'n7-ground-slam' }); await place(.5, 30.5); await request('state', { health: 20 }); await cowAt(); await deed('mobility.ground_slam', { item: 'slam' }); await sleep(900);
    const slam = await dropFrom8(true), s = await request('snapshot');
    expect('N7-11:spares-and-tosses', plainFall.health < 20 && plainFall.cow < 64.05 && slam.fell >= 3 && slam.health === 20 && slam.cow > 64.1 && rests(s, 'slam'), { plain: plainFall, slam, rests: rests(s, 'slam') });
  });
  // A zombie's own blow on a raised shield; how far east it is a second later.
  const blowOnShield = async () => {
    await request('mob', { type: 'ZOMBIE', name: 'zombie', x: 1.8, health: 100 }); await A.face(-90, 0); await A.raise(); await sleep(700);
    let s = await request('snapshot'); const blocking = me(s).blocking, health0 = me(s).health, x0 = s.mobs.zombie.x; await request('strike', { by: 'zombie' });
    let east = x0; for (let i = 0; i < 14; i++) { await sleep(70); s = await request('snapshot'); east = Math.max(east, s.mobs.zombie.x); }
    await A.lower(); return { blocking, health: [health0, me(s).health], from: x0, to: east };
  };
  await scenario('n7-shield-shove', async () => {
    await place(.5, -3.5); await request('time', { at: 18000 }); await request('state', { health: 20 }); await request('stock', { type: 'SHIELD', slot: 'OFF_HAND' }); await sleep(600); const plainBlow = await blowOnShield();
    await request('case', { role: 'n7-shield-shove' }); await place(.5, -3.5); await request('time', { at: 18000 }); await request('state', { health: 20 });
    await deed('combat.shield_shove', { type: 'shield', slot: 'OFF_HAND', item: 'shove' }); await sleep(900); const shoved = await blowOnShield(), s = await request('snapshot');
    expect('N7-12:shoved', plainBlow.blocking && shoved.blocking && shoved.health[1] === shoved.health[0] && shoved.to - shoved.from > plainBlow.to - plainBlow.from + 1 && rests(s, 'shove'), { plain: plainBlow, shoved, rests: rests(s, 'shove') });
  });
  // Round 9 (2026-12-26, written before their first run): a click the game used for a trade is the game's, and Wall Kick.
  await scenario('r9-trade-click', async () => {
    await place(.5, 30.5); const trader = (await request('mob', { type: 'WANDERING_TRADER', name: 'trader', x: 2.5 })).notes['mob:trader'];
    await feat('tether', 'on_entity_inspect tell target.do-tether-6-15'); await sleep(900); A.window = null; await A.touch(trader); await sleep(400);
    let s = await request('snapshot'); const opened = A.window != null, rested = rests(s, 'tether'), x0 = s.mobs.trader.x; if (A.window) await A.close();
    await request('goto', { player: A.name, x: 14.5 }); await sleep(2500); s = await request('snapshot');
    expect('R9-1:a-trade-is-a-trade', opened && !rested && Math.abs(s.mobs.trader.x - x0) < .5, { opened, rested, x0, after: s.mobs.trader.x });
  });
  await scenario('r9-wall-kick', async () => {
    const rise = async () => {
      A.jumping = true; for (let i = 0; i < 6; i++) { A.y += .5; await sleep(50); } const before = A.pushes; A.thrown = null; A.client.write('player_input', { inputs: { shift: true } }); await sleep(500);
      const got = { pushes: A.pushes - before, thrown: A.thrown }; A.client.write('player_input', { inputs: { shift: false } }); while (A.y > 64) { A.y -= .5; await sleep(50); } A.y = 64; A.jumping = false; await sleep(300); return got;
    };
    await place(.35, 30.5); await deed('mobility.wall_kick', { item: 'kick' }); await sleep(900); const open = await rise(); let s = await request('snapshot'); const openRests = rests(s, 'kick');
    for (let y = 65; y <= 69; y++) await request('at', { x: -1, y, z: 0, data: 'minecraft:stone' }); await sleep(300);
    const walled = await rise(); s = await request('snapshot'); for (let y = 65; y <= 69; y++) await request('at', { x: -1, y, z: 0, data: 'minecraft:air' });
    expect('R9-2:kicks-off-a-wall', open.pushes === 0 && !openRests && walled.pushes >= 1 && walled.thrown && walled.thrown.x > 0 && walled.thrown.y > 0 && rests(s, 'kick'), { open, openRests, walled, rests: rests(s, 'kick'), x: me(s).x });
  });
  // An arrow from an ordinary bow is high in the air when its shooter takes up a bow that answers landings.
  await scenario('r9-shot-belongs-to-its-bow', async () => {
    const lands = async old => { for (let i = 0; i < 100; i++) { await sleep(100); const now = (await request('snapshot')).notes.landed; if (now && JSON.stringify(now) !== old) return now; } return null; };
    await place(.5, -3.5); await request('stock', { type: 'BOW' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(600);
    let old = JSON.stringify((await request('snapshot')).notes.landed ?? null); await shoot(A, -80);
    await feat('other', 'on_projectile_land tell target.do-gather-6-5', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' });
    const stray = await lands(old); await sleep(200); let s = await request('snapshot'); const strayRests = rests(s, 'other'), strayReadyAt = s.items.other.readyAt, strayTick = s.tick;
    await sleep(4000); old = JSON.stringify((await request('snapshot')).notes.landed ?? null); await shoot(A); const own = await lands(old); await sleep(200); s = await request('snapshot');
    expect('R9-3:a-shot-belongs-to-its-bow', !!stray && stray.block && stray.listens && !strayRests && !!own && rests(s, 'other'), { stray, strayRests, strayReadyAt, strayTick, own, ownRests: rests(s, 'other') });
  });
  // A thrown trident has left the hand when it lands: it is its own shot, and answers for its own flight.
  await scenario('r10-thrown-trident', async () => {
    const lands = async old => { for (let i = 0; i < 100; i++) { await sleep(100); const now = (await request('snapshot')).notes.landed; if (now && JSON.stringify(now) !== old) return now; } return null; };
    await place(.5, -3.5); await feat('prong', 'on_projectile_land tell target.do-gather-6-5', { type: 'trident' }); await sleep(900);
    const old = JSON.stringify((await request('snapshot')).notes.landed ?? null); await shoot(A); const landed = await lands(old);
    if (!landed) return expect('R10-1:a-thrown-trident-answers-its-landing', false, { landed: null });
    const lay = landed.x - 3; await request('loose', { x: lay, type: 'DIAMOND' }); await sleep(2500); let s = await request('snapshot');
    const diamond = s.drops.filter(d => d[0] === 'DIAMOND').map(d => d[2]), rested = rests(s, 'prong'), readyAt = s.items.prong.readyAt;
    expect('R10-1:a-thrown-trident-answers-its-landing', landed.block && rested && diamond.length === 1 && Math.abs(diamond[0] - landed.x) < 1.3, { landed, lay, diamond, rested, readyAt, tick: s.tick });
    await request('goto', { player: A.name, x: landed.x - .5 }); await sleep(1500); s = await request('snapshot');
    // 2026-12-27: where an item is, is in the snapshot's list of what is visible, not in the item's own row (script mistake of the first run).
    const back = s.visible.find(v => v.key === s.items.prong.key);
    expect('R10-1:kept-when-picked-up', rested && !!back && back.place === A.name && s.items.prong.readyAt === readyAt, { place: back?.place ?? null, readyAt: s.items.prong.readyAt, was: readyAt, tick: s.tick, lying: s.shots.length });
    // Its highest point and its hit are its own as well.
    await request('case', { role: 'r10-apex' }); await place(.5, -3.5); await feat('hang', 'on_projectile_apex tell target.do-hold-10', { type: 'trident' }); await sleep(900);
    await shoot(A, -80); await sleep(3800); s = await request('snapshot');
    // 2026-12-27: in a whole run the arrows of earlier scenarios are still stuck in the ground; the shot meant is the one in the air (script mistake of the first whole run).
    const flying = s.shots.filter(shot => !shot.stuck);
    expect('R10-2:hangs-at-its-highest', flying.length === 1 && flying[0].gravity === false && flying[0].speed < 1e-6 && flying[0].y > 70 && rests(s, 'hang'), { shots: s.shots, readyAt: s.items.hang.readyAt, tick: s.tick });
    await sleep(11000); await request('case', { role: 'r10-hit' }); await place(.5, -3.5); const cow = await cowAt({ x: 7.5 }); await feat('lift', 'on_projectile_hit tell target.do-toss-up-3', { type: 'trident' }); await sleep(900);
    await shoot(A); let top = 64, hurt = 100; for (let i = 0; i < 10; i++) { const mob = (await request('snapshot')).mobs.cow; top = Math.max(top, mob.y); hurt = Math.min(hurt, mob.health); await sleep(90); } s = await request('snapshot');
    expect('R10-3:tosses-what-it-strikes', hurt < 100 && top > 65.5 && rests(s, 'lift'), { top, hurt, readyAt: s.items.lift.readyAt, tick: s.tick });
  });
  // Round 11 (added 2026-12-27, before their first run): eyes that go along, a sky of one's own, a sneak held from before, a trident that waits. README has each expectation.
  await scenario('r11-follow', async () => {
    const watch = async ms => { const began = Date.now(), seen = []; while (Date.now() - began < ms) { const s = await request('snapshot'), eyes = me(s).eyes, flying = s.shots.filter(shot => !shot.stuck).sort((a, b) => !eyes ? 0 : Math.hypot(a.x - eyes[0], a.y - eyes[1]) - Math.hypot(b.x - eyes[0], b.y - eyes[1]))[0]; seen.push({ t: Date.now() - began, mode: me(s).mode, through: me(s).through, eyes, likeness: s.likeness.length, shot: flying ? [flying.x, flying.y] : null }); if (seen.length > 4 && me(s).mode === 'SURVIVAL') break; await sleep(60); } return seen; };
    await place(.5, -3.5); await request('state', { health: 20 }); await feat('hawk', 'on_shoot when holder.stance is sneaking tell target.do-follow-8', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    // 2026-12-27: the lane is 40 blocks long. The first run shot at 16 degrees, off its end into a part of the world the server was not running, and compared the eyes with the first arrow in the list, which was the standing shot hanging there (script mistakes). Now both shots go up and come down on the lane, and the eyes are compared with the flying arrow nearest them.
    await shoot(A, -80); const stood = await watch(1200); let s = await request('snapshot');
    expect('R11-1:standing-it-is-not-asked-for', stood.every(r => r.mode === 'SURVIVAL') && !rests(s, 'hawk'), { modes: [...new Set(stood.map(r => r.mode))], readyAt: s.items.hawk.readyAt, tick: s.tick });
    await sleep(6000); await A.sneak(true); await shoot(A, -80); const flown = await watch(9300); s = await request('snapshot'); await A.sneak(false);
    const along = flown.filter(r => r.mode === 'SPECTATOR' && r.eyes && r.shot), beside = along.filter(r => Math.hypot(r.eyes[0] - r.shot[0], r.eyes[1] - r.shot[1]) < 8), high = Math.max(0, ...flown.filter(r => r.eyes).map(r => r.eyes[1]));
    expect('R11-1:the-eyes-go-with-the-shot', along.length >= 10 && beside.length >= along.length - 1 && high > 94 && flown.some(r => r.through === 'ITEM_DISPLAY' && r.likeness === 1) && rests(s, 'hawk'), { along: along.length, beside: beside.length, high, track: flown.filter((_, i) => i % 5 === 0), readyAt: s.items.hawk.readyAt, tick: s.tick });
    expect('R11-1:and-are-back-when-it-has-landed', me(s).mode === 'SURVIVAL' && flown.at(-1).t < 8000 && Math.abs(me(s).x - .5) < .1 && near(me(s).y, 64) && s.likeness.length === 0, { took: flown.at(-1).t, mode: me(s).mode, x: me(s).x, y: me(s).y, likeness: s.likeness.length });
    // A creature's shoulder, and never another player's eyes.
    await request('case', { role: 'r11-creature' }); await place(.5, -1.5); const cow = await cowAt(); await feat('rider', 'on_entity_inspect tell target.do-follow-4'); await sleep(900);
    await A.touch(B.entityId); await sleep(400); s = await request('snapshot');
    expect('R11-2:never-out-of-another-players-eyes', me(s).mode === 'SURVIVAL' && !rests(s, 'rider'), { mode: me(s).mode, readyAt: s.items.rider.readyAt, tick: s.tick });
    await A.touch(cow); await sleep(1200); s = await request('snapshot'); const at = s.mobs.cow, eyes = me(s).eyes;
    expect('R11-2:over-a-creatures-shoulder', me(s).mode === 'SPECTATOR' && me(s).through === 'ITEM_DISPLAY' && !!eyes && Math.hypot(eyes[0] - at.x, eyes[2] - at.z) < 2 && eyes[1] > at.y + .8 && s.likeness.length === 1 && rests(s, 'rider') && at.health === 100, { eyes, cow: [at.x, at.y, at.z], mode: me(s).mode, likeness: s.likeness.length, health: at.health, readyAt: s.items.rider.readyAt, tick: s.tick });
    await sleep(5500); s = await request('snapshot');
    expect('R11-2:and-back', me(s).mode === 'SURVIVAL' && Math.abs(me(s).x - .5) < .1 && near(me(s).y, 64) && s.likeness.length === 0, { mode: me(s).mode, x: me(s).x, y: me(s).y, likeness: s.likeness.length });
  });
  await scenario('r11-sky', async () => {
    // Which of the game's clocks is this world's: the one the other player is told stands at the hour the world was just set to.
    const hour = v => ((v % 24000) + 24000) % 24000, apart = (a, b) => Math.min(hour(a - b), hour(b - a));
    // 2026-12-27: the server tells a game its clocks only when one changes, so the last thing told is often nothing; the clock is looked for in everything told since the hour was set (script mistake of the first run).
    const was = (await request('snapshot')).worldTime, sinceB = B.clocks.length; await place(.5, 2.5); await request('time', { at: 18000 }); await sleep(1500);
    const clock = B.clocks.slice(sinceB).flat().find(u => apart(u[1], 18000) < 400)?.[0], told = (p, from) => p.clocks.slice(from).map(c => c.find(u => u[0] === clock)).filter(Boolean).map(u => hour(u[1]));
    let fromA = A.clocks.length, fromB = B.clocks.length; await feat('noon', 'on_worn when holder.time is night tell holder.do-sky-noon-60', { slot: 'HEAD' }); await sleep(3000); let s = await request('snapshot');
    const slid = told(A, fromA), others = told(B, fromB), steps = slid.slice(1).map((h, i) => apart(h, slid[i]));
    expect('R11-3:the-wearer-alone-sees-noon', clock !== undefined && me(s).sky === 6000 && s.players.OLBeta.sky === null && slid.at(-1) === 6000 && others.every(h => apart(h, 18000) < 400) && apart(s.worldTime, 18000) < 400, { clock, sky: me(s).sky, other: s.players.OLBeta.sky, last: slid.at(-1) ?? null, others, worldTime: s.worldTime, heard: [A.clocks.length, B.clocks.length], lastHeard: [A.clocks.slice(-2), B.clocks.slice(sinceB).filter(c => c.length).slice(-2)] });
    expect('R11-3:the-sun-slides-there', slid.length >= 10 && Math.max(0, ...steps) <= 600, { slid, steps });
    fromA = A.clocks.length; await request('clear', { slot: 'HEAD' }); await sleep(3000); s = await request('snapshot'); const home = told(A, fromA), homeSteps = home.slice(1).map((h, i) => apart(h, home[i]));
    expect('R11-3:and-back-when-it-comes-off', me(s).sky === null && home.length >= 10 && Math.max(0, ...homeSteps) <= 600 && apart(home.at(-1), s.worldTime) < 400, { sky: me(s).sky, home, worldTime: s.worldTime });
    // One that runs out, asked for by sneaking.
    await request('case', { role: 'r11-sky-timed' }); await place(.5, 2.5); await request('time', { at: 1000 }); await feat('dusk', 'on_sneak tell holder.do-sky-dusk-10'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1500); s = await request('snapshot'); const during = me(s).sky, paid = rests(s, 'dusk'); await sleep(11000); s = await request('snapshot');
    expect('R11-4:a-sky-that-runs-out', during === 12800 && paid && me(s).sky === null && apart(s.worldTime, 1000) < 400, { during, paid, after: me(s).sky, worldTime: s.worldTime });
    await request('time', { at: was });
  });
  await scenario('r11-held-sneak', async () => {
    await place(.5, 2.5); await request('state', { health: 20 }); await feat('crouch', 'on_projectile_apex tell target.do-hold-3 + target.do-view-4', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    await A.sneak(true); await shoot(A, -80); await sleep(3300); let s = await request('snapshot'); const held = me(s).mode;
    await A.sneak(false); s = await request('snapshot'); const letGo = me(s).mode; await A.sneak(true); await sleep(500); s = await request('snapshot'); const again = me(s).mode; await A.sneak(false);
    expect('R11-5:a-sneak-held-from-before-does-not-end-a-view', held === 'SPECTATOR' && letGo === 'SPECTATOR' && again === 'SURVIVAL' && Math.abs(me(s).x - .5) < .1, { held, letGo, again, x: me(s).x });
    await sleep(4000);
  });
  await scenario('r11-trident-waits', async () => {
    // Thrown along the lane, a trident that comes back: where it is, and where its item is, ten times a second until it is in the hand again.
    const thrown = async item => { await shoot(A); const seen = []; let back = null; for (let i = 0; i < 120 && back === null; i++) { await sleep(100); const s = await request('snapshot'), held = s.visible.find(v => v.key === s.items[item].key);
      seen.push({ i, mode: me(s).mode, lying: s.drops.filter(d => d[0] === 'TRIDENT').length, flying: s.shots.filter(x => x.type === 'TRIDENT').map(x => [Math.round(x.x), x.stuck, x.loyalty]), place: held?.place ?? null }); if (me(s).mode === 'SURVIVAL' && held?.place === A.name) back = i; } return { seen, back }; };
    await place(.5, -3.5); await request('state', { health: 20 }); await feat('plain', 'on_projectile_land tell target.do-show-flame-burst', { type: 'trident' }); await request('enchant', { level: 3 }); await sleep(900);
    const plain = await thrown('plain');
    expect('R11-6:a-trident-that-comes-back-does', plain.back !== null && plain.seen.some(r => r.flying.some(f => f[2] === 3)) && !plain.seen.some(r => r.lying > 0), { back: plain.back, seen: plain.seen.filter((_, i) => i % 4 === 0) });
    await request('case', { role: 'r11-trident-view' }); await place(.5, -3.5); await feat('faithful', 'on_projectile_land tell target.do-view-4', { type: 'trident' }); await request('enchant', { level: 3 }); await sleep(900);
    const waited = await thrown('faithful'), viewed = waited.seen.some(r => r.mode === 'SPECTATOR'), lay = waited.seen.some(r => r.lying > 0);
    expect('R11-6:and-waits-for-its-owners-eyes', viewed && !lay && waited.back !== null, { viewed, lay, back: waited.back, seen: waited.seen.filter((_, i) => i % 5 === 0) });
  });
  // Round 12 (R12-1 to R12-5, added 2026-12-27, before their first run): going along with a shot, taking after a creature, a tune.
  await scenario('r12-hitch', async () => {
    // Where the holder is and what they sit on, ten times a second.
    const watch = async ms => { const began = Date.now(), seen = []; while (Date.now() - began < ms) { const p = me(await request('snapshot')); seen.push({ t: Date.now() - began, on: p.vehicle, x: p.x, y: p.y, health: p.health, mode: p.mode, hurtBy: p.hurtBy }); await sleep(100); } return seen; };
    // From the near end of the lane: a shot loosed almost straight up comes down some thirty blocks along it.
    await place(-5.5, 2.5); await request('state', { health: 20 }); await feat('stow', 'on_shoot tell target.do-hitch-10', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    // 2026-12-27: the test client has no body of its own: it stays where the server put it until the script moves it. The first run waited for a fall that nothing made (script mistake); now where they were set down is read first, and then the client reports the fall from there itself.
    // 2026-12-27, third run: the last sighting on the arrow is up to 150 ms old, and an arrow coming down flies some four blocks a tick, so how high they were then says little (set down at 65.28, last seen at 69.42). How high they are set down is now held against the lane itself: on it or within one tick of flight above it.
    A.jumping = true; await shoot(A, -80); const flown = await watch(9500); let s = await request('snapshot'); const set = { x: me(s).x, y: me(s).y, on: me(s).vehicle }; // jumping: above the lane the client says it is in the air, as a player's game would
    const on = flown.filter(r => r.on === 'ARROW'), high = Math.max(...flown.map(r => r.y)), last = on.at(-1); await A.fall(64); s = await request('snapshot');
    expect('R12-1:the-holder-goes-with-the-shot', on.length >= 20 && high > 94 && flown.every(r => r.mode === 'SURVIVAL') && rests(s, 'stow'), { on: on.length, high, track: flown.filter((_, i) => i % 5 === 0), readyAt: s.items.stow.readyAt, tick: s.tick });
    expect('R12-1:and-is-set-down-unhurt-where-it-came-down', set.on === null && !!last && Math.abs(set.x - last.x) < 4 && set.y >= 64 && set.y < 68.5 && set.x > 10 && near(me(s).y, 64) && flown.every(r => r.health === 20) && me(s).health === 20, { set, last, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // A sneak held from before the shot is not a wish to get off; letting go and sneaking again is, and the fall from there does not hurt.
    await request('goto', { player: A.name, x: -5.5 }); await sleep(700); await feat('off', 'on_shoot tell target.do-hitch-10', { type: 'bow' }); await sleep(900);
    s = await request('snapshot'); const whole = [me(s).health, me(s).food, me(s).hurtBy]; A.jumping = true; await A.sneak(true); await shoot(A, -80); await sleep(1200); s = await request('snapshot'); const held = me(s).vehicle, up = me(s).y; whole.push(me(s).health, me(s).hurtBy);
    await A.sneak(false); s = await request('snapshot'); const letGo = me(s).vehicle; await A.sneak(true); await sleep(300); s = await request('snapshot'); const again = me(s).vehicle, from = me(s).y; await A.sneak(false);
    const hung = await watch(500); await A.fall(64); const fell = [...hung, ...await watch(1000)]; s = await request('snapshot');
    expect('R12-2:a-sneak-held-from-before-does-not-end-the-ride', held === 'ARROW' && letGo === 'ARROW' && up > 80, { held, letGo, up });
    expect('R12-2:sneaking-again-gets-off-and-the-fall-does-not-hurt', again === null && from > 80 && near(me(s).y, 64) && fell.every(r => r.health === 20) && me(s).health === 20, { again, from, y: me(s).y, health: me(s).health, lowest: Math.min(...fell.map(r => r.health)), whole, hurtBy: me(s).hurtBy, track: fell.filter((_, i) => i % 6 === 0) });
  });
  // R12-6, added 2026-12-27 before its first run (README): a rocket from a crossbow is a shot too, and one with a star bursts where it stops.
  await scenario('r12-rocket', async () => {
    await place(-5.5, 2.5); await request('state', { health: 20 }); await feat('rocket', 'on_shoot tell target.do-hitch-10', { type: 'crossbow' }); await request('load'); await sleep(900);
    let s = await request('snapshot'); const before = [me(s).health, me(s).hurtBy]; A.jumping = true;
    A.client.write('look', { yaw: -90, pitch: -20, flags: { onGround: true, hasHorizontalCollision: false } }); A.client.write('use_item', { hand: 'main_hand', sequence: ++A.sequence, rotation: { x: -90, y: -20 } });
    const seen = []; for (let i = 0; i < 40; i++) { const p = me(await request('snapshot')); seen.push([p.vehicle, Math.round(p.x * 10) / 10, Math.round(p.y * 10) / 10, p.health, p.hurtBy]); await sleep(75); }
    await A.fall(64); s = await request('snapshot'); const on = seen.filter(r => String(r[0]).includes('FIREWORK')), far = Math.max(...seen.map(r => r[1])), high = Math.max(...seen.map(r => r[2]));
    expect('R12-6:a-rocket-carries-its-holder', on.length >= 2 && far > 4 && high > 67 && rests(s, 'rocket'), { on: on.length, far, high, seen: seen.filter((_, i) => i % 3 === 0), readyAt: s.items.rocket.readyAt, tick: s.tick });
    expect('R12-6:and-its-burst-does-not-hurt-them', on.length >= 2 && me(s).vehicle === null && near(me(s).y, 64) && seen.every(r => r[3] === 20) && me(s).health === 20, { before, health: me(s).health, lowest: Math.min(...seen.map(r => r[3])), hurtBy: me(s).hurtBy, on: me(s).vehicle, y: me(s).y });
  });
  await scenario('r12-mimic', async () => {
    await request('case', { role: 'r12-mimic' }); await place(.5, -3.5); await request('state', { health: 20 });
    const hen = (await request('mob', { type: 'CHICKEN', name: 'hen', x: 2.5 })).notes['mob:hen'], cow = await cowAt({ x: -1.5 });
    await feat('nature', 'on_entity_inspect tell target.do-mimic-30'); await sleep(900); let s = await request('snapshot'); const before = me(s).effects;
    await A.touch(cow); await sleep(300); s = await request('snapshot');
    expect('R12-3:a-cow-has-nothing-to-lend', !before.includes('slow_falling') && JSON.stringify(me(s).effects) === JSON.stringify(before) && !rests(s, 'nature'), { before, effects: me(s).effects, readyAt: s.items.nature.readyAt, tick: s.tick });
    await A.touch(B.entityId); await sleep(300); s = await request('snapshot');
    expect('R12-3:nor-has-another-player', JSON.stringify(me(s).effects) === JSON.stringify(before) && !rests(s, 'nature'), { effects: me(s).effects, readyAt: s.items.nature.readyAt, tick: s.tick });
    await A.touch(hen); await sleep(300); s = await request('snapshot');
    expect('R12-3:a-hen-lends-its-slow-fall-and-is-left-as-it-was', me(s).effects.includes('slow_falling') && rests(s, 'nature') && s.mobs.hen.valid && s.mobs.hen.health === 4 && s.mobs.hen.effects.length === 0 && s.players.OLBeta.effects.every(e => e !== 'slow_falling'),
      { effects: me(s).effects, hen: [s.mobs.hen.valid, s.mobs.hen.health, s.mobs.hen.effects], other: s.players.OLBeta.effects, readyAt: s.items.nature.readyAt, tick: s.tick });
  });
  await scenario('r12-tune', async () => {
    // The five notes a player's game is told to play, by their pitch, with how long the five took and which of the game's sounds they were.
    const heard = (p, from, pitches) => { const got = p.notes.slice(from).filter(n => n[0] === .6 && pitches.includes(n[1])); return { pitches: got.map(n => n[1]), took: got.length ? got.at(-1)[2] - got[0][2] : null, voices: [...new Set(got.map(n => n[3]))] }; };
    await place(.5, 4.5); await feat('air', 'on_sneak tell holder.do-tune-harp-0-2-4-5-7'); await sleep(900);
    let from = [A.notes.length, B.notes.length]; await A.sneak(true); await sleep(1700); await A.sneak(false);
    const harp = [.5, .63, .84, 1, 1.26], mine = heard(A, from[0], harp), theirs = heard(B, from[1], harp), fits = h => JSON.stringify(h.pitches) === JSON.stringify(harp) && h.took >= 600 && h.took <= 1100 && h.voices.length === 1;
    expect('R12-4:five-notes-in-order-for-whoever-is-near', fits(mine) && fits(theirs), { mine, theirs });
    await feat('other', 'on_sneak tell holder.do-tune-bell-9-0-4-4-1'); await sleep(1500);
    from = [A.notes.length, B.notes.length]; await A.sneak(true); await sleep(1700); await A.sneak(false);
    const bell = heard(A, from[0], [1.68, .5, .84, .56]);
    expect('R12-5:another-item-another-tune-in-another-voice', JSON.stringify(bell.pitches) === JSON.stringify([1.68, .5, .84, .84, .56]) && bell.voices.length === 1 && bell.voices[0] !== mine.voices[0], { bell, harp: mine.voices });
  });
  // Round 13 (R13-1 to R13-10, added 2026-12-27, before their first run): a glide without wings, landings that throw back up, a burst in the item's own shape and colours.
  await scenario('r13-soar', async () => {
    // Whether the holder glides, ten times a second.
    const watch = async ms => { const began = Date.now(), seen = []; while (Date.now() - began < ms) { const p = me(await request('snapshot')); seen.push({ t: Date.now() - began, at: Date.now(), gliding: p.gliding, health: p.health }); await sleep(100); } return seen; };
    // Straight up, half a block a tick, saying it is in the air as a player's game would.
    const climb = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y += .5; await sleep(50); } };
    await request('case', { role: 'r13-soar' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('arms', 'on_sneak tell holder.do-soar-4'); await sleep(900);
    await A.sneak(true); let s = await request('snapshot'); await A.sneak(false);
    expect('R13-1:standing-on-the-ground-there-is-nothing-to-glide-from', me(s).gliding === false && !rests(s, 'arms'), { gliding: me(s).gliding, readyAt: s.items.arms.readyAt, tick: s.tick });
    // Twelve blocks up. Without wings the game folds a glide within a tick; this one is the item's and stays.
    await climb(12); s = await request('snapshot'); const before = me(s).gliding, sneaked = Date.now(); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } });
    const flown = await watch(3200); s = await request('snapshot');
    expect('R13-2:in-the-air-they-glide-without-wings', before === false && flown.length >= 15 && flown.every(r => r.gliding === true) && rests(s, 'arms'), { before, sightings: flown.length, gliding: flown.filter(r => r.gliding).length, readyAt: s.items.arms.readyAt, tick: s.tick });
    // Four seconds on the dial: then it lets go of them, twelve blocks up, and that fall does not hurt.
    // 2026-12-27, after a review: "over at some time in this watch" passed for five seconds as for four (script weakness). Asked now: over no later than 4.6 s after the crouch; the first watch has it gliding up to 3.3 s.
    const after = await watch(1800), over = after.findIndex(r => r.gliding === false), ended = over < 0 ? null : after[over].at - sneaked; await A.fall(64); s = await request('snapshot');
    expect('R13-2:for-the-time-on-the-dial-and-come-down-unhurt', over >= 0 && ended <= 4600 && after.slice(over).every(r => r.gliding === false) && near(me(s).y, 64) && me(s).health === 20, { ended, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // A glide of twenty seconds that reaches the ground after two is over there. What a landing on wings costs is the game's own affair and is only written down.
    await request('state', { health: 20 }); await feat('long', 'on_sneak tell holder.do-soar-20'); await sleep(900); await climb(6); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } });
    await sleep(500); s = await request('snapshot'); const up = me(s).gliding; await A.fall(64); s = await request('snapshot');
    expect('R13-3:on-the-ground-the-glide-is-over', up === true && me(s).gliding === false && near(me(s).y, 64), { up, gliding: me(s).gliding, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-12, added 2026-12-27 before its first run: a glide may begin at a jump, when the server still has the holder on the ground they are leaving. Every climb here begins with a jump.
    await request('state', { health: 20 }); await feat('leap', 'on_jump tell holder.do-soar-4'); await sleep(900); await climb(6); await sleep(300); s = await request('snapshot'); const leapt = { gliding: me(s).gliding, rests: rests(s, 'leap') }; await A.fall(64);
    expect('R13-12:a-glide-begins-at-a-jump', leapt.gliding === true && leapt.rests, leapt);
    // R13-14, added 2026-12-27 before its first run: boots that would hang their holder in the air at the same crouch do not take them out of the glide the item in hand has just begun, and are not spent.
    await request('state', { health: 20 }); await feat('glider', 'on_sneak tell holder.do-soar-10'); await feat('halt', 'on_sneak tell holder.do-hold-4', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    await climb(8); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(700); s = await request('snapshot');
    const both = { gliding: me(s).gliding, glider: rests(s, 'glider'), halt: rests(s, 'halt') }; await A.fall(64);
    expect('R13-14:a-hover-does-not-end-the-glide-the-same-crouch-began', both.gliding === true && both.glider && !both.halt, both);
    // R13-16, added 2026-12-27 before its first run: let go of twelve blocks up, the whole way down is spared. A small throw on the way down spares a few blocks of its own and does not take that away.
    // The boots answer the same crouch as the glide; while the holder glides they are refused, so the first crouch spends only the glide.
    await request('clear'); await request('state', { health: 20 }); await feat('brief', 'on_sneak tell holder.do-soar-2'); await feat('nudge', 'on_sneak tell holder.do-push-up-2', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(2600); s = await request('snapshot');
    const letGo = { gliding: me(s).gliding, nudge: rests(s, 'nudge') }, thrownBefore = A.pushes; A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(400);
    s = await request('snapshot'); const nudged = { pushes: A.pushes - thrownBefore, nudge: rests(s, 'nudge') }; await A.fall(64); s = await request('snapshot');
    expect('R13-16:a-throw-on-the-way-down-does-not-take-the-spared-fall-away', letGo.gliding === false && !letGo.nudge && nudged.pushes === 1 && nudged.nudge && near(me(s).y, 64) && me(s).health === 20, { letGo, nudged, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-17, added 2026-12-27 before its first run: water high up is not the ground. A glide that passes through it is over there, and the fall beyond is spared like any fall a glide lets go into.
    // One block of water eight blocks up, set without telling its neighbours, so it stays where it is put.
    const tap = async () => { A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); };
    await request('clear'); await request('state', { health: 20 }); await request('at', { x: 0, y: 72, z: 0, data: 'minecraft:water' }); await feat('wide', 'on_sneak tell holder.do-soar-20'); await sleep(900);
    await climb(12); await tap(); await sleep(500); s = await request('snapshot'); const dry = me(s).gliding;
    while (A.y > 72.3) { A.y -= .5; await sleep(50); } await sleep(300); s = await request('snapshot'); const wet = { gliding: me(s).gliding, y: me(s).y };
    await A.fall(64); s = await request('snapshot'); await request('at', { x: 0, y: 72, z: 0, data: 'minecraft:air' });
    expect('R13-17:a-glide-through-water-high-up-ends-there-and-the-fall-beyond-is-spared', dry === true && wet.gliding === false && near(wet.y, 72) && near(me(s).y, 64) && me(s).health === 20, { dry, wet, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-20, added 2026-12-27 before its first run: whoever glides by an item is not taken out of the glide to look from elsewhere. A bow whose shot would show the view from its highest point is not answered and not spent.
    await request('clear'); await request('state', { health: 20 }); await feat('wing', 'on_sneak tell holder.do-soar-20', { type: 'iron_chestplate', slot: 'CHEST' }); await feat('zen', 'on_projectile_apex tell target.do-view-6', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 4, slot: 'OFF_HAND' }); await sleep(900);
    // Loosed straight up without a word about standing: the kit's own shot says the shooter is on the ground, which would end a glide.
    await climb(12); await tap(); await sleep(400); A.client.write('look', { yaw: -90, pitch: -80, flags: { onGround: false, hasHorizontalCollision: false } }); A.client.write('use_item', { hand: 'main_hand', sequence: ++A.sequence, rotation: { x: -90, y: -80 } }); await sleep(1100);
    A.client.write('block_dig', { status: 5, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); await sleep(250); await sleep(3800); s = await request('snapshot');
    const eyes = { gliding: me(s).gliding, mode: me(s).mode, zen: rests(s, 'zen'), wing: rests(s, 'wing') };
    // Should it have begun after all, it is let run out before anything else is asked.
    for (let i = 0; i < 30 && me(s).mode === 'SPECTATOR'; i++) { await sleep(500); s = await request('snapshot'); } await A.fall(64);
    expect('R13-20:no-view-takes-a-glider-out-of-the-glide', eyes.gliding === true && eyes.mode === 'SURVIVAL' && !eyes.zen && eyes.wing, eyes);
  });
  await scenario('r13-bounce', async () => {
    const climb = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y += .5; await sleep(50); } }, drop = async blocks => { await climb(blocks); await A.fall(64); await sleep(300); };
    // A fall that is over the moment the ground is reached, with nothing after it: what the server does about the landing is read at once.
    const land = async () => { while (A.y - .5 > 64) { A.y -= .5; await sleep(50); } A.y = 64; A.jumping = false; await sleep(150); };
    await request('case', { role: 'r13-bounce' }); await place(.5, 4.5); await request('state', { health: 20 });
    await drop(8); let s = await request('snapshot'); const plain = me(s).health;
    expect('R13-4:a-fall-of-eight-blocks-hurts-whoever-has-no-spring', plain < 20, { plain, hurtBy: me(s).hurtBy });
    // One charge that only crafting brings back: the jump that begins each climb cannot wind the spring again.
    await request('state', { health: 20 }); await feat('heel', 'on_jump holds 1 by on_craft tell holder.do-bounce-2'); await sleep(900); await hop(A);
    let pushes = A.pushes; A.thrown = null; await climb(8); await land(); s = await request('snapshot'); const first = { pushes: A.pushes - pushes, thrown: A.thrown, health: me(s).health, hurtBy: me(s).hurtBy };
    // Six tenths of eight blocks is 4.8, which takes a speed of 0.89 blocks a tick straight up.
    expect('R13-4:a-spring-throws-them-back-up-by-a-share-of-the-fall-unhurt', first.pushes === 1 && !!first.thrown && Math.abs(first.thrown.y - .8896) < .02 && Math.abs(first.thrown.x) < .01 && Math.abs(first.thrown.z) < .01 && first.health === 20, first);
    // The client has no body: thrown by its second landing, it goes up and comes down by itself.
    // 2026-12-27, after a review: it went up three and a half blocks, a fall that costs nobody anything, so "comes down unhurt" could not fail (script mistake). Now five: more than the three a body falls unhurt, less than the 6.6 the last throw spares.
    pushes = A.pushes; A.thrown = null; await climb(6); await land(); const second = { pushes: A.pushes - pushes, thrown: A.thrown }; await climb(5); await A.fall(64); s = await request('snapshot'); second.health = me(s).health; second.hurtBy = me(s).hurtBy;
    expect('R13-4:the-last-throw-is-smaller-and-comes-down-unhurt-too', second.pushes === 1 && !!second.thrown && Math.abs(second.thrown.y - .7572) < .02 && second.health === 20, second);
    // 2026-12-27, after the first run: whoever is hurt is sent their speed by the game itself, so "no speed was set" could not hold for a fall that hurts (script mistake). What is asked now: no speed upward.
    pushes = A.pushes; A.thrown = null; await drop(8); s = await request('snapshot');
    expect('R13-4:a-spent-spring-spares-nothing', !(A.thrown && A.thrown.y > .1) && me(s).health < 20, { pushes: A.pushes - pushes, thrown: A.thrown, health: me(s).health, hurtBy: me(s).hurtBy });
    // Whoever crouches means to stay down, and does, unhurt; the spring of three is then spent whole.
    await request('state', { health: 20 }); await feat('heel2', 'on_jump holds 1 by on_craft tell holder.do-bounce-3'); await sleep(900); await hop(A);
    pushes = A.pushes; await climb(8); await A.sneak(true); await land(); s = await request('snapshot'); const stayed = { pushes: A.pushes - pushes, health: me(s).health, sneaking: me(s).sneaking }; await A.sneak(false);
    expect('R13-5:whoever-crouches-stays-down-unhurt', stayed.pushes === 0 && stayed.health === 20 && stayed.sneaking === true, stayed);
    pushes = A.pushes; A.thrown = null; await drop(8); s = await request('snapshot'); // 2026-12-27: as above, no speed upward
    expect('R13-5:and-the-spring-is-spent-whole', !(A.thrown && A.thrown.y > .1) && me(s).health < 20, { pushes: A.pushes - pushes, thrown: A.thrown, health: me(s).health });
    // R13-13, added 2026-12-27 before its first run: a spring that is there and no emptier has nothing to gain, and the jump spends nothing. Two charges that only crafting brings back: the first jump takes one, the second none.
    await request('state', { health: 20 }); await feat('heel3', 'on_jump holds 2 by on_craft tell holder.do-bounce-2'); await sleep(900); s = await request('snapshot'); const held = [JSON.stringify(s.items.heel3.charges)];
    await hop(A); s = await request('snapshot'); held.push(JSON.stringify(s.items.heel3.charges)); await hop(A); s = await request('snapshot'); held.push(JSON.stringify(s.items.heel3.charges));
    expect('R13-13:a-full-spring-is-not-wound-again-and-costs-nothing', held[0] !== held[1] && held[1] === held[2], held);
    // R13-21, added 2026-12-27 before its first run: a ward that softens a fall is not spent, nor spoken of, on a landing the spring takes whole. Afterwards a plain fall finds the ward fresh (D1: 7 becomes 1).
    // 2026-12-27, after its first run: the spring R13-13 winds and never lands on was still there, so the one asked for here was refused and the fall meant for the ward was thrown back too (script mistake). It is spent first, whole, by a landing crouched.
    await request('clear'); await request('state', { health: 20 }); await climb(8); await A.sneak(true); await land(); await A.sneak(false);
    await deed('survival.feather_landing'); await feat('heel5', 'on_jump holds 1 by on_craft tell holder.do-bounce-1', { type: 'iron_boots', slot: 'FEET' }); await sleep(900); await hop(A);
    let said = A.bar.length; pushes = A.pushes; await climb(8); await land(); await sleep(300); s = await request('snapshot'); const sprung = { pushes: A.pushes - pushes, health: me(s).health, bar: A.bar.slice(said).map(strip) };
    // The client goes up as thrown and comes down; then the throw's own spared fall is forgotten and a fall is a fall again.
    await climb(3); await A.fall(64); await sleep(1200); said = A.bar.length; pushes = A.pushes; s = await request('hurt', { type: 'fall', amount: 7 }); const softened = me(s).health, probe = { pushes: A.pushes - pushes, hurtBy: me(s).hurtBy, held: s.items.heel5 ? Object.keys(s.items) : null }; await sleep(300);
    expect('R13-21:a-ward-is-not-spent-on-a-landing-the-spring-takes', sprung.pushes === 1 && sprung.health === 20 && !sprung.bar.includes('Feather Landing: softened your fall') && softened === 19 && A.bar.slice(said).map(strip).includes('Feather Landing: softened your fall'), { sprung, softened, probe, after: A.bar.slice(said).map(strip) });
    // R13-22, added 2026-12-27 before its first run: a fall another plugin refuses, as a guard does where landings are not to hurt, is no hard landing and spends no spring. The probe refuses this player's falls late, as guards do.
    await request('clear'); await request('state', { health: 20 }); await feat('heel6', 'on_jump holds 1 by on_craft tell holder.do-bounce-2', { type: 'iron_boots', slot: 'FEET' }); await sleep(900); await hop(A);
    await request('nofall', { value: 'true' }); pushes = A.pushes; A.thrown = null; let guarded;
    try { await drop(8); s = await request('snapshot'); guarded = { pushes: A.pushes - pushes, thrown: A.thrown, health: me(s).health }; } finally { await request('nofall', { value: 'false' }); }
    pushes = A.pushes; A.thrown = null; await climb(8); await land(); s = await request('snapshot'); const unguarded = { pushes: A.pushes - pushes, thrown: A.thrown, health: me(s).health }; await climb(3); await A.fall(64);
    expect('R13-22:a-fall-another-plugin-refuses-spends-no-spring', guarded.pushes === 0 && guarded.health === 20 && unguarded.pushes === 1 && !!unguarded.thrown && Math.abs(unguarded.thrown.y - .8896) < .02 && unguarded.health === 20, { guarded, unguarded });
    // R13-23, added 2026-12-27 before its first run; rewritten 2026-12-27 before its next run, with the design (a fourth review): a speed upward is taken for a jump only for as long as a message takes there and back,
    // counted from when it is sent. Before, the first jump within two seconds of a throw off the ground was the throw; mostly the server sees no jump for a throw at all, and then that swallowed the jump a player made after coming down.
    // Counted by an item in the hand that shows flames at every jump: how many flames this player's game has been shown. (First written to count charges; an act that costs nothing takes none: script mistake, corrected before it was counted.)
    // First as a game on a good connection does it: it stands still after the landing, rises by the throw when that reaches it, comes down and jumps a second after the throw. That jump is a jump.
    // Then the throw's own leaving of the ground, seen by the server as a jump because the game said it stood just before: that is the throw, once, and the jump after it is a jump.
    await request('clear'); await request('state', { health: 20 }); await feat('heel7', 'on_jump holds 1 by on_craft tell holder.do-bounce-2', { type: 'iron_boots', slot: 'FEET' }); await feat('count', 'on_jump tell holder.do-show-flame-burst'); await sleep(900);
    const counted = async () => { await sleep(200); return A.kinds.flame || 0; }, tally = [await counted()];
    const at = (y, onGround) => A.client.write('position', { x: A.x, y, z: A.z, flags: { onGround, hasHorizontalCollision: false } });
    const reached = async before => { for (let i = 0; i < 100 && A.pushes === before; i++) await sleep(10); return A.pushes > before; };
    const downTo64 = async () => { while (A.y - .5 > 64) { A.y -= .5; await sleep(50); } A.quiet = true; at(64, true); A.y = 64; };
    // 2026-12-27, after its first run in this form: the readings were taken across each climb, and a climb from the ground begins with a jump of its own, which shows flames (script mistake: 0, 12, 36, 48, 60 was every jump answered and neither throw). Each reading is now taken once the climb is under way.
    await hop(A); tally.push(await counted());
    let unthrown = A.pushes; await climb(8); tally.push(await counted()); await downTo64(); const throw1 = await reached(unthrown); A.jumping = true; A.y = 64.5; A.quiet = false;
    await climb(2); await A.fall(64); tally.push(A.kinds.flame || 0); await hop(A); tally.push(await counted());
    unthrown = A.pushes; await climb(8); tally.push(await counted()); await downTo64(); const throw2 = await reached(unthrown); at(64, true); at(64.5, false); A.y = 64.5; A.jumping = true; A.quiet = false; tally.push(await counted());
    await A.fall(64); await sleep(300); await hop(A); tally.push(await counted());
    expect('R13-23:a-jump-after-a-throw-is-a-jump-and-the-throws-own-leaving-of-the-ground-is-not', throw1 && throw2 && tally[1] > tally[0] && tally[3] === tally[2] && tally[4] > tally[3] && tally[6] === tally[5] && tally[7] > tally[6], { tally, throw1, throw2 });
    // R13-26, added 2026-12-27 before its first run: thrown upward a block off the ground, and the player's own game touches the ground before the throw reaches it and leaves it by the throw.
    // The server takes that for a jump as well; it is the throw, once, and the jump after it is a jump. The landing and the leaving are written together, as soon as the throw has reached this game.
    // 2026-12-27, after its first run: they were first written in the same instant as the crouch, and so reached the server before the throw they were to follow, which the plugin makes in the tick after the crouch (script mistake: what the check then showed was a jump before any throw, answered as one).
    // 2026-12-27, later: then two ticks after the crouch; now when the speed arrives, which is when a game answers it and does not depend on how the ticks fall.
    await request('clear'); await request('state', { health: 20 }); await feat('count2', 'on_jump tell holder.do-show-flame-burst'); await feat('leap', 'on_sneak tell holder.do-push-up-2', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    const late = [await counted()]; await climb(1); late.push(await counted());
    unthrown = A.pushes; A.client.write('player_input', { inputs: { shift: true } }); await reached(unthrown); at(64, true); at(64.5, false); A.y = 64.5; A.jumping = true;
    late.push(await counted()); const threw = A.pushes - unthrown; A.client.write('player_input', { inputs: { shift: false } });
    await A.fall(64); await sleep(300); await hop(A); late.push(await counted());
    expect('R13-26:a-throw-just-before-landing-is-not-answered-as-a-jump-and-the-next-jump-is', threw === 1 && late[1] > late[0] && late[2] === late[1] && late[3] > late[2], { late, threw });
    // R13-29, added 2026-12-27 before its first run (a fifth review): another player's blow on one who stands. The server asks about the speed from before the blow and sends the knock, and it keeps the struck player on its
    // ground, so their first step up by the knock is always seen as a jump. It is the knock: no flames. The jump after it is a jump. This game rises by exactly what it was sent, as a game does.
    await request('clear'); await request('state', { health: 20 }); await place(.5, 2.5); await feat('count3', 'on_jump tell holder.do-show-flame-burst'); await sleep(900);
    A.quiet = true; at(64, true); const struck = [await counted()]; unthrown = A.pushes; A.thrown = null;
    hit(B, A.entityId); const knocked = await reached(unthrown), knock = A.thrown ? A.thrown.y : 0;
    at(64 + knock, false); A.y = 64 + knock; A.jumping = true; A.quiet = false; struck.push(await counted());
    await A.fall(64); await sleep(300); await hop(A); struck.push(await counted()); s = await request('snapshot');
    expect('R13-29:the-knock-of-another-players-blow-is-not-answered-as-a-jump-and-the-next-jump-is', knocked && knock > .2 && knock < .41 && struck[1] === struck[0] && struck[2] > struck[1], { struck, knock, hurtBy: me(s).hurtBy });
    // R13-30, added 2026-12-27 before its first run (a fifth review): a jump of the player's own is told by its first step, even right after a speed was sent. Thrown up and on the way, the holder is hurt: the server sends
    // what speed they have, still upward, though their game is in the air and leaves no ground by it. Then their game says it stands and jumps, at once: on a slow connection it could have come down by then, and this
    // client stands in for one. The step is a jump's (0.42) and the speed sent was plainly another, so it is a jump: flames. The hurt is asked for without waiting, and answered the moment its speed arrives.
    await request('clear'); await request('state', { health: 20 }); await feat('count4', 'on_jump tell holder.do-show-flame-burst'); await feat('leap7', 'on_sneak tell holder.do-push-up-6', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    A.quiet = true; at(64, true); const rising = [await counted()]; unthrown = A.pushes; A.thrown = null; A.client.write('player_input', { inputs: { shift: true } }); const up6 = await reached(unthrown); A.client.write('player_input', { inputs: { shift: false } });
    A.y = 64 + (A.thrown ? A.thrown.y : 1); at(A.y, false); A.jumping = true; A.quiet = false;
    unthrown = A.pushes; A.thrown = null; const asked = request('hurt', { type: 'generic', amount: 1 }); const stung = await reached(unthrown), carried = A.thrown ? A.thrown.y : 0;
    A.quiet = true; at(64, true); at(64.42, false); A.y = 64.42; A.quiet = false; await asked; rising.push(await counted());
    await A.fall(64);
    expect('R13-30:a-jump-of-their-own-right-after-a-speed-reached-them-in-the-air-is-a-jump', up6 && stung && carried > .02 && Math.abs(carried - .42) > .02 && rising[1] > rising[0], { rising, carried, up6, stung });
    // R13-34, added 2026-12-27 before its first run (a sixth review): a speed somebody changed is sent as changed. The probe, as another plugin might, takes the rise out of every speed this player is sent. The other
    // player sprints and strikes: the knock the blow left on them goes 0.4 up, as near to a jump's first step as a speed gets, but what is sent goes nowhere up and lifts nobody. Their jump right after it is a jump: flames.
    await request('clear'); await request('state', { health: 20 }); await place(.5, 2.5); await feat('count5', 'on_jump tell holder.do-show-flame-burst'); await sleep(900);
    await request('flat', { value: 'true' }); let flat;
    try {
      await B.sprint(true); A.quiet = true; at(64, true); const calm = [await counted()]; unthrown = A.pushes; A.thrown = null;
      hit(B, A.entityId); const told = await reached(unthrown), sentY = A.thrown ? A.thrown.y : null;
      at(64.42, false); A.y = 64.42; A.jumping = true; A.quiet = false; calm.push(await counted()); flat = { calm, told, sentY };
    } finally { await request('flat', { value: 'false' }); await B.sprint(false); }
    await A.fall(64); s = await request('snapshot');
    expect('R13-34:a-knock-another-plugin-took-the-rise-out-of-leaves-the-next-jump-a-jump', flat.told && flat.sentY !== null && Math.abs(flat.sentY) < .01 && flat.calm[1] > flat.calm[0], { ...flat, hurtBy: me(s).hurtBy });
    // R13-37, added 2026-12-27 before its first run (a sixth review): honey halves a jump, and a jump off honey is told by its halved first step. R13-30 again with honey for the floor under the holder: thrown up, hurt
    // on the way, and then their game says it stands and jumps, with a first step of 0.21. Flames.
    await request('clear'); await request('state', { health: 20 }); await feat('count6', 'on_jump tell holder.do-show-flame-burst'); await feat('leap8', 'on_sneak tell holder.do-push-up-6', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    const honey = { x: Math.floor(A.x), y: 63, z: Math.floor(A.z) }; await request('at', { ...honey, data: 'minecraft:honey_block' });
    A.quiet = true; at(64, true); const sticky = [await counted()]; unthrown = A.pushes; A.thrown = null; A.client.write('player_input', { inputs: { shift: true } }); const upH = await reached(unthrown); A.client.write('player_input', { inputs: { shift: false } });
    A.y = 64 + (A.thrown ? A.thrown.y : 1); at(A.y, false); A.jumping = true; A.quiet = false;
    unthrown = A.pushes; A.thrown = null; const askedH = request('hurt', { type: 'generic', amount: 1 }); const stungH = await reached(unthrown), carriedH = A.thrown ? A.thrown.y : 0;
    A.quiet = true; at(64, true); at(64.21, false); A.y = 64.21; A.quiet = false; await askedH; sticky.push(await counted());
    await A.fall(64); await request('at', { ...honey, data: 'minecraft:stone' });
    expect('R13-37:a-jump-off-honey-is-told-by-its-halved-first-step', upH && stungH && carriedH > .02 && Math.abs(carriedH - .21) > .02 && sticky[1] > sticky[0], { sticky, carriedH, upH, stungH });
    // R13-41 and R13-42, added 2026-12-27 before their first run (an eighth review): a mace brought down from a fall sends two speeds that nobody is asked about. Whoever stands near what it strikes is pushed away and
    // 0.7 upward, and the wielder is sent their own speed with a hair of a rise (0.01) in it. R13-41: the other player falls two and a half blocks with a mace beside a cow and strikes it; the holder, two blocks from
    // the cow, is sent the push and rises by it: no flames, and the jump after it is a jump. R13-42: the holder is the wielder, in boots that show flames at every jump; their game has come down by the time the hair
    // of a rise reaches it and leaves the ground by that hair: no flames, and the jump after it is a jump.
    // 2026-12-27, after R13-41's control run on the build before the fix: it passed there, and so told nothing. The server moves the pushed player up by itself in its next tick and no longer has them standing when
    // their rise arrives after it; whether a tick fell between was chance (script mistake). Now their game says it stands and then rises in one, as one that walks does each tick, so the rise is seen from the ground.
    await request('clear'); await request('state', { health: 20 }); await place(.5, 4.5); await feat('count7', 'on_jump tell holder.do-show-flame-burst'); await sleep(900);
    const calf = (await request('mob', { type: 'COW', health: 200, name: 'calf', x: 2.5 })).notes['mob:calf']; await request('stock', { player: 'OLBeta', type: 'MACE' }); await sleep(700);
    const smash = async p => { p.jumping = true; for (let i = 0; i < 8; i++) { p.y += .5; await sleep(50); } for (let i = 0; i < 5; i++) { p.y -= .5; await sleep(50); } await sleep(120); await hit(p, calf); };
    A.quiet = true; at(64, true); const near41 = [await counted()]; unthrown = A.pushes; A.thrown = null;
    await smash(B); const pushed = await reached(unthrown), push = A.thrown ? A.thrown.y : 0;
    at(64, true); at(64 + push, false); A.y = 64 + push; A.jumping = true; A.quiet = false; near41.push(await counted()); await B.fall(64);
    await A.fall(64); await sleep(300); await hop(A); near41.push(await counted()); await request('clear', { player: 'OLBeta' });
    expect('R13-41:whoever-is-pushed-up-by-a-maces-smash-beside-them-did-not-jump-and-the-next-jump-is-one', pushed && push > .5 && push < .75 && near41[1] === near41[0] && near41[2] > near41[1], { near41, push, pushed });
    await request('clear'); await feat('count8', 'on_jump tell holder.do-show-flame-burst', { type: 'iron_boots', slot: 'FEET' }); await request('stock', { type: 'MACE' }); await sleep(900);
    A.jumping = true; A.y += .5; await sleep(300); const own42 = [await counted()]; A.y -= .5; unthrown = A.pushes; A.thrown = null; A.quiet = false;
    await smash(A); const hair = await reached(unthrown), sent42 = A.thrown ? A.thrown.y : null;
    A.quiet = true; at(64, true); at(64.01, false); A.y = 64.01; A.jumping = true; A.quiet = false; own42.push(await counted());
    await A.fall(64); await sleep(300); await hop(A); own42.push(await counted()); await request('clear');
    expect('R13-42:the-hair-of-a-rise-a-smash-sends-its-wielder-is-no-jump-and-the-next-jump-is-one', hair && sent42 !== null && Math.abs(sent42 - .01) < .005 && own42[1] === own42[0] && own42[2] > own42[1], { own42, sent42, hair });
    // R13-43, added 2026-12-27 before its first run (a ninth review): not every push by another thing is sent to the pushed player's game. A perched dragon's wing pushes whoever is near 0.2 upward in every tick, and
    // the server tells only the others. The probe gives the holder that push in the cow's name for six ticks, by the server's own code. No speed reaches their game, and a jump of theirs meanwhile is a jump: flames,
    // though its first step is no jump's (half a block, as against the edge of a slab), which right after a speed that was sent would be taken for the speed.
    await request('clear'); await request('state', { health: 20 }); await feat('count9', 'on_jump tell holder.do-show-flame-burst'); await sleep(900);
    A.quiet = true; at(64, true); const wing = [await counted()]; unthrown = A.pushes;
    const winged = (await request('wing', { by: 'calf' })).notes.wing, told43 = A.pushes - unthrown;
    at(64, true); at(64.5, false); A.y = 64.5; A.jumping = true; A.quiet = false; wing.push(await counted()); await A.fall(64);
    expect('R13-43:a-push-nobody-sends-to-the-pushed-players-game-leaves-their-jump-a-jump', winged > .1 && told43 === 0 && wing[1] > wing[0], { wing, winged, told43 });
  });
  await scenario('r13-flare', async () => {
    const bursts = s => s.notes.bursts ?? [], crouch = async () => { await A.sneak(true); await sleep(400); await A.sneak(false); };
    // The other player and a cow each within the five blocks a firework of the game's hurts in; nothing stands along the lane ahead.
    await request('case', { role: 'r13-flare' }); await place(.5, -2.5); await request('state', { health: 20 }); await cowAt({ x: -1.5 }); await request('stand', { x: .5, z: 2.5 });
    await feat('colours', 'on_sneak tell holder.do-flare-star-red-yellow-trail'); await sleep(900);
    let s = await request('snapshot'), from = bursts(s).length, saw = [A.bursts, B.bursts]; const whole = [me(s).health, s.players.OLBeta.health, s.mobs.cow.health];
    await crouch(); s = await request('snapshot'); let got = bursts(s).slice(from);
    // 2026-12-27, a change of design before the third run: the firework is no longer burst by the server and refused its hurt; it is made, shown, told to burst in the players' games and taken away in one tick.
    // So the probe now writes a firework down when it is made, and what is asked here is that the server never burst it and that it was there for no tick.
    expect('R13-6:a-burst-in-the-items-shape-and-colours-above-its-holder', got.length === 1 && got[0].stars.length === 1 && got[0].stars[0] === 'STAR:RED:YELLOW:trail' && Math.abs(got[0].x - .5) < .1 && got[0].y > 67 && got[0].y < 69 && got[0].exploded === false && got[0].lived === 0, got);
    expect('R13-6:seen-by-whoever-is-near-and-not-heard-to-launch', A.bursts === saw[0] + 1 && B.bursts === saw[1] + 1 && A.strays === 0 && B.strays === 0 && got.length === 1 && got[0].silent === true && got[0].shownToAll === false, { A: A.bursts - saw[0], B: B.bursts - saw[1], strays: [A.strays, B.strays], silent: got[0]?.silent, shownToAll: got[0]?.shownToAll });
    expect('R13-6:it-hurts-nobody', got.length === 1 && me(s).health === whole[0] && s.players.OLBeta.health === whole[1] && s.mobs.cow.health === whole[2] && s.mobs.cow.valid, { whole, now: [me(s).health, s.players.OLBeta.health, s.mobs.cow.health], hurtBy: [me(s).hurtBy, s.players.OLBeta.hurtBy] });
    // R13-11, added 2026-12-27 before its first run: an armour stand two blocks from the holder is not alive, and a blast of the game's breaks one.
    expect('R13-11:and-breaks-nothing', got.length === 1 && s.stands.stand === true, { stands: s.stands });
    await sleep(2200); s = await request('snapshot'); from = bursts(s).length; await A.sneak(true); await A.sneak(false); await A.sneak(true); await A.sneak(false); await sleep(400); s = await request('snapshot');
    expect('R13-7:no-oftener-than-every-two-seconds', bursts(s).length - from === 1, { bursts: bursts(s).length - from });
    await feat('other', 'on_sneak tell holder.do-flare-creeper-lime-lime-both'); await sleep(2200); s = await request('snapshot'); from = bursts(s).length; await crouch(); s = await request('snapshot'); got = bursts(s).slice(from);
    expect('R13-8:another-item-another-burst', got.length === 1 && got[0].stars[0] === 'CREEPER:LIME:LIME:trail+twinkle', got);
    await feat('signal', 'on_projectile_land tell target.do-flare-burst-blue-white-twinkle', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 8, slot: 'OFF_HAND' }); await sleep(2200);
    s = await request('snapshot'); from = bursts(s).length; await shoot(A); await sleep(2500); s = await request('snapshot'); got = bursts(s).slice(from); const landed = s.notes.landed;
    expect('R13-9:a-burst-where-the-shot-came-down', got.length === 1 && got[0].stars[0] === 'BURST:BLUE:WHITE:twinkle' && !!landed && landed.block === true && Math.abs(got[0].x - landed.x) < 1 && Math.abs(got[0].y - landed.y - 1) < 1, { got, landed });
    // Nobody learns of a hidden holder from what their item shows: the burst is theirs alone to see.
    await feat('unseen', 'on_sneak tell holder.do-flare-ball-white-white-plain'); await request('invisible'); await sleep(2200); s = await request('snapshot'); from = bursts(s).length; saw = [A.bursts, B.bursts];
    await crouch(); s = await request('snapshot'); await request('visible');
    expect('R13-10:nobody-learns-of-a-hidden-holder-from-their-burst', bursts(s).length - from === 1 && A.bursts === saw[0] + 1 && B.bursts === saw[1], { bursts: bursts(s).length - from, A: A.bursts - saw[0], B: B.bursts - saw[1] });
  });
  await scenario('r13-leave', async () => {
    // R13-15, added 2026-12-27 before its first run: whoever leaves the server in a glide comes back into the air with no glide. They take the game's slow fall with them, and the way down costs nothing.
    const climb = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y += .5; await sleep(50); } };
    await request('case', { role: 'r13-leave' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('arms', 'on_sneak tell holder.do-soar-20'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(500);
    let s = await request('snapshot'); const was = { gliding: me(s).gliding, y: me(s).y, effects: me(s).effects };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const back = { gliding: me(s).gliding, y: me(s).y, effects: me(s).effects };
    // 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. So: back in the air, with no glide and no effect.
    expect('R13-15:whoever-leaves-in-a-glide-comes-back-into-the-air-with-no-glide-and-no-effect', was.gliding === true && !was.effects.includes('slow_falling') && back.y > 70 && back.gliding === false && !back.effects.includes('slow_falling'), { was, back });
    // R13-31, added 2026-12-27 before its first run (a fifth review): water high up is passed through, as a waterfall is, and the fall beyond it is still to be spared. Water is put where they are, twelve blocks up; the
    // server has them in water. 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. So what is asked of the water is that it ends nothing: the way down after it, in R13-15's second half, still costs nothing.
    await request('at', { x: Math.floor(A.x), y: Math.floor(A.y), z: Math.floor(A.z), data: 'minecraft:water' }); await sleep(400); s = await request('snapshot'); const wet = { wet: me(s).wet, y: me(s).y, effects: me(s).effects };
    await request('at', { x: Math.floor(A.x), y: Math.floor(A.y), z: Math.floor(A.z), data: 'minecraft:air' }); await sleep(200);
    expect('R13-31:water-high-up-is-passed-through-on-the-way-down', wet.wet === true && wet.y > 70 && !wet.effects.includes('slow_falling'), wet);
    await A.fall(64); s = await request('snapshot');
    expect('R13-15:and-the-way-down-costs-nothing', near(me(s).y, 64) && me(s).health === 20, { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-27 (the slow fall is taken back once they are down) is withdrawn. 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. R13-15 now asks that none is on them at any time.
    // R13-18, added 2026-12-27 before its first run: the slow fall is for a fall that would hurt. Whoever leaves two blocks up in a glide brings none along, however often they do it.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('low', 'on_sneak tell holder.do-soar-20'); await sleep(900);
    await climb(2); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(300);
    s = await request('snapshot'); const lowWas = { gliding: me(s).gliding, y: me(s).y, effects: me(s).effects };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const lowBack = { y: me(s).y, effects: me(s).effects }; await A.fall(64);
    expect('R13-18:leaving-two-blocks-up-in-a-glide-brings-no-slow-fall-along', lowWas.gliding === true && near(lowWas.y, 66) && !lowBack.effects.includes('slow_falling'), { lowWas, lowBack });
    // R13-35, added 2026-12-27 before its first run (a sixth review): what was kept for the return is spent at the landing, as any spared fall is. They are down from those two blocks; a second later they go
    // eight blocks up and come down, and that fall is a fall: 5 health.
    await sleep(900); await climb(8); await A.fall(64); s = await request('snapshot');
    expect('R13-35:what-was-kept-for-the-return-is-spent-at-the-landing', near(me(s).y, 64) && me(s).health === 15 && me(s).hurtBy === 'FALL:5.0', { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-19, added 2026-12-27 before its first run: thrown up by a spring that still waits, and gone at the top. Back up there with no spring, they have the slow fall and come down unhurt.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('heel', 'on_jump holds 1 by on_craft tell holder.do-bounce-3', { type: 'iron_boots', slot: 'FEET' }); await sleep(900); await hop(A);
    await climb(8); while (A.y - .5 > 64) { A.y -= .5; await sleep(50); } A.y = 64; A.jumping = false; await sleep(150); await climb(8); s = await request('snapshot'); const upWas = { y: me(s).y, effects: me(s).effects };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const upBack = { y: me(s).y, effects: me(s).effects };
    await A.fall(64); s = await request('snapshot');
    // 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed.
    expect('R13-19:leaving-at-the-top-of-a-springs-throw-and-coming-back-costs-nothing', near(upWas.y, 72) && !upWas.effects.includes('slow_falling') && near(upBack.y, 72) && !upBack.effects.includes('slow_falling') && near(me(s).y, 64) && me(s).health === 20, { upWas, upBack, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-24, added 2026-12-27 before its first run: leaving makes no fall harmless that staying would not. A throw of two blocks spares a fall of a few; twenty blocks up it spares nothing of the drop below, and whoever leaves there comes back with no slow fall and pays the fall.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('leap', 'on_sneak tell holder.do-push-up-2', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    await climb(20); const unthrown = A.pushes; A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(300); const leapt = A.pushes - unthrown;
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const overBack = { y: me(s).y, effects: me(s).effects };
    await A.fall(64); s = await request('snapshot');
    expect('R13-24:a-short-throw-over-a-long-drop-and-leaving-brings-no-slow-fall-along', leapt === 1 && near(overBack.y, 84) && !overBack.effects.includes('slow_falling') && near(me(s).y, 64) && me(s).health < 20, { leapt, overBack, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-25, added 2026-12-27 before its first run: a glide of two seconds lets its holder go twelve blocks up, and they leave two and a half blocks above the ground with most of that fall behind them. The server keeps how far a player has fallen; what was to be spared is not paid on return.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('brief', 'on_sneak tell holder.do-soar-2'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(2700);
    s = await request('snapshot'); const letGo = { gliding: me(s).gliding, y: me(s).y };
    while (A.y - .5 > 66.5) { A.y -= .5; await sleep(50); } A.y = 66.5; await sleep(150);
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const nearBack = { y: me(s).y, effects: me(s).effects };
    await A.fall(64); s = await request('snapshot');
    expect('R13-25:leaving-in-the-last-blocks-of-a-spared-fall-costs-nothing', letGo.gliding === false && near(letGo.y, 76) && near(nearBack.y, 66.5) && !nearBack.effects.includes('slow_falling') && near(me(s).y, 64) && me(s).health === 20, { letGo, nearBack, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-28, added 2026-12-27 before its first run: a body comes down on whatever any part of it is over. One block of the floor is taken out, and the holder stands at its rim with the middle of their feet over the hole.
    // Thrown six blocks straight up (a fall of nine is spared) they leave at the top. Back there they come down on the rim: the slow fall is theirs, the landing costs nothing, and the slow fall is gone once they stand.
    // 2026-12-27, after its first run: this check was first put between R13-25's last reading and its verdict, so R13-25 was judged on this check's reading (script mistake, found by the control on the earlier jar, where R13-25 then seemed to fail). It now follows it.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await request('at', { x: 0, y: 63, z: 0, data: 'minecraft:air' }); await request('goto', { player: A.name, x: 0.8 }); await sleep(700);
    await feat('leap6', 'on_sneak tell holder.do-push-up-6', { type: 'iron_boots', slot: 'FEET' }); await sleep(900);
    const unlifted = A.pushes; A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(150); const lifted6 = A.pushes - unlifted;
    await climb(6); await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const rimBack = { x: A.x, y: me(s).y, effects: me(s).effects };
    await A.fall(64); s = await request('snapshot'); const rimDown = { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy, effects: me(s).effects };
    await request('at', { x: 0, y: 63, z: 0, data: 'minecraft:stone' }); await request('goto', { player: A.name, x: 0.5 }); await sleep(700);
    // 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. Nothing is measured any more: the fall of six is within the nine that were spared.
    expect('R13-28:whoever-leaves-above-a-rim-comes-down-on-it-unhurt', lifted6 === 1 && near(rimBack.x, .8) && near(rimBack.y, 70) && !rimBack.effects.includes('slow_falling') && near(rimDown.y, 64) && rimDown.health === 20 && !rimDown.effects.includes('slow_falling'), { lifted6, rimBack, rimDown });
    // R13-32, added 2026-12-27 before its first run (a fifth review): the way down is measured for the body they come back with. A worn item makes the holder three blocks tall and one wide; they glide twelve blocks
    // up, and a block is put two below them where only the larger body is over it. They leave. A size given by an item is not kept, so they come back at their own, beside that block, with twelve blocks to fall:
    // the slow fall is theirs and the way down costs nothing. (The build before measured with the larger body, found the block, and handed out nothing.) The block is taken away before they come down.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await request('goto', { player: A.name, x: 0.6 }); await sleep(700);
    await feat('arms2', 'on_sneak tell holder.do-soar-20'); await feat('tall', 'on_worn tell holder.do-size-6-5', { slot: 'HEAD' }); await sleep(1800);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(500);
    await request('at', { x: 1, y: 73, z: Math.floor(A.z), data: 'minecraft:stone' }); s = await request('snapshot'); const tallWas = { gliding: me(s).gliding, scale: me(s).scale, x: me(s).x, y: me(s).y };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const tallBack = { y: me(s).y, effects: me(s).effects };
    await request('at', { x: 1, y: 73, z: Math.floor(A.z), data: 'minecraft:air' }); await A.fall(64); s = await request('snapshot'); const tallDown = { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy };
    await request('clear', { slot: 'HEAD' }); await request('goto', { player: A.name, x: 0.5 }); await sleep(700);
    // 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. Nothing is measured any more, with any body: what is asked is that the way down costs nothing.
    expect('R13-32:a-body-an-item-made-larger-changes-nothing-about-the-way-down-on-return', tallWas.gliding === true && Math.abs(tallWas.scale - 3 / 1.8) < .01 && near(tallWas.x, .6) && near(tallBack.y, 76) && !tallBack.effects.includes('slow_falling') && near(tallDown.y, 64) && tallDown.health === 20, { tallWas, tallBack, tallDown });
    // R13-33, added 2026-12-27 before its first run (a fifth review): a potion's slow fall with less time left than the one handed out goes into it, as the game joins two of a kind. When the one handed out is
    // taken back at the landing, they get the potion's back for what would be left of it, made as a potion's is. (The build before took all of it away.)
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('arms3', 'on_sneak tell holder.do-soar-20'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(500);
    await request('slowfall', { ticks: 150 }); s = await request('snapshot'); const sipped = { gliding: me(s).gliding, slow: me(s).slow };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const sipBack = { y: me(s).y, slow: me(s).slow };
    await A.fall(64); s = await request('snapshot'); const sipDown = { y: me(s).y, health: me(s).health, slow: me(s).slow };
    // 2026-12-27, a change of design before this check's next run (a sixth review): no slow fall is handed out any more. What fall was to be spared is kept with the player and spared by the plugin itself when they are back, as it would have been had they stayed. A potion's slow fall is therefore never touched: it is on them when they are back as it was when they left, and after the landing.
    expect('R13-33:a-potions-slow-fall-is-left-as-it-was', sipped.gliding === true && !!sipped.slow && sipped.slow.ambient === false && !!sipBack.slow && sipBack.slow.ambient === false && sipBack.slow.particles === true && sipBack.slow.ticks > 100 && sipBack.slow.ticks < 150
      && near(sipDown.y, 64) && sipDown.health === 20 && !!sipDown.slow && sipDown.slow.ambient === false && sipDown.slow.particles === true && sipDown.slow.ticks > 20 && sipDown.slow.ticks < sipBack.slow.ticks, { sipped, sipBack, sipDown });
    // R13-36, added 2026-12-27 before its first run (a sixth review): a game that has to show the world again is slow to begin falling. Back twelve blocks up, this one does not move for 22 seconds, longer than a fall
    // is spared after a throw (20 seconds). The fall is still spared: a return is given a minute. (2026-12-27, a seventh review, before this check's next run: no longer a minute. The time a fall is
    // spared now runs only while they move, and they do not. What is asked is unchanged.)
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('arms4', 'on_sneak tell holder.do-soar-20'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(500);
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(22000); s = await request('snapshot'); const lateBack = { y: me(s).y, gliding: me(s).gliding };
    await A.fall(64); s = await request('snapshot');
    expect('R13-36:a-return-that-is-slow-to-begin-falling-is-still-spared', near(lateBack.y, 76) && lateBack.gliding === false && near(me(s).y, 64) && me(s).health === 20, { lateBack, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-38, added 2026-12-27 before its first run (a seventh review): a connection that goes silent takes half a minute to become a leave, and the player hangs meanwhile where the server last heard of them. A glide of
    // two seconds lets its holder go twelve blocks up. They stay exactly there for 22 seconds, longer than a fall is spared (20), and only then leave. Back, the way down costs nothing: the time ran only while they moved.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('brief2', 'on_sneak tell holder.do-soar-2'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(2700);
    s = await request('snapshot'); const hung = { gliding: me(s).gliding, y: me(s).y }; await sleep(22000);
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const hungBack = { y: me(s).y };
    await A.fall(64); s = await request('snapshot');
    expect('R13-38:a-fall-is-spared-for-as-long-as-they-hang-where-they-were-and-then-leave', hung.gliding === false && near(hung.y, 76) && near(hungBack.y, 76) && near(me(s).y, 64) && me(s).health === 20, { hung, hungBack, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-39, added 2026-12-27 before its first run (a seventh review): leaving and coming back gives no new time. Let go of twelve blocks up as before, the holder drifts sideways without falling for 14 seconds, leaves,
    // comes back and drifts for 14 more: 28 seconds of moving, where a fall is spared for 20. Then they fall, and that fall is a fall: 9 health. The drift is a two-thousandth of a block fifty times a second, so that
    // every position the server hears differs from the last.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('brief3', 'on_sneak tell holder.do-soar-2'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(2700);
    const drift = setInterval(() => { A.x += .0005; }, 20); let drifted;
    try {
      await sleep(14000); await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(14000); s = await request('snapshot'); drifted = { y: me(s).y, health: me(s).health };
    } finally { clearInterval(drift); }
    await A.fall(64); s = await request('snapshot');
    expect('R13-39:leaving-and-coming-back-gives-a-spared-fall-no-new-time', near(drifted.y, 76) && drifted.health === 20 && near(me(s).y, 64) && me(s).health === 11 && me(s).hurtBy === 'FALL:9.0', { drifted, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R13-40, added 2026-12-27 before its first run (an eighth review): the server takes a player for standing from a step it tries for them each tick as well, with a speed of its own that grows while their game says
    // nothing. Let go of twelve blocks up as before, with a block put three blocks under their feet, the holder's game is silent for six seconds: by then that step reaches the block. They are not down, and the
    // fall is still spared: the block is taken away, they fall the twelve blocks, and it costs nothing.
    await request('case', { role: 'r13-leave' }); await request('state', { health: 20 }); await feat('brief4', 'on_sneak tell holder.do-soar-2'); await sleep(900);
    await climb(12); A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(2700);
    const ledge = { x: Math.floor(A.x), y: 72, z: Math.floor(A.z) }; await request('at', { ...ledge, data: 'minecraft:stone' });
    A.quiet = true; await sleep(6000); s = await request('snapshot'); const over = { y: me(s).y, health: me(s).health }; await request('at', { ...ledge, data: 'minecraft:air' }); A.quiet = false;
    await A.fall(64); s = await request('snapshot');
    expect('R13-40:hanging-silent-a-little-above-a-ledge-is-not-standing-on-it', near(over.y, 76) && over.health === 20 && near(me(s).y, 64) && me(s).health === 20, { over, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    await request('case', { role: 'r13-leave' });
  });
  // Round 14 (2026-12-27): another weight, ground that is slick underfoot, a longer reach for blocks, and sight that reddens at its edges. Every check from here to the restart was added before its first run.
  // What a game was told of one of the plugin's own changes to a creature's measures: the amounts, in the order they came.
  // 2026-12-28: this was named told, as the helper at the top that reads chat is, and so hid that one from every scenario in this function: in the first whole run the scenarios before this line
  // stopped with "Cannot access 'told' before initialization" (script mistake; the runs of round 14 alone never reached them). Renamed.
  const measuredAs = (p, id, kind, from) => p.measured.slice(from).filter(m => m.entityId === id && m.kind === kind).map(m => m.amount), falls = list => list.every((a, i) => i === 0 || a <= list[i - 1]), rises = list => list.every((a, i) => i === 0 || a >= list[i - 1]);
  await scenario('r14-weight', async () => {
    // Straight up and straight down, half a block a tick, saying it is in the air as a player's game would; sink does not land.
    const climb = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y += .5; await sleep(50); } }, sink = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y -= .5; await sleep(50); } };
    await request('case', { role: 'r14-weight' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('moon', 'on_sneak tell holder.do-weight-quarter-12'); await sleep(900);
    let s = await request('snapshot'); const own = { weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier };
    const fromA = A.measured.length, fromB = B.measured.length, began = Date.now(); await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot');
    const light = { weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, other: s.players.OLBeta.attributes.gravity, marked: me(s).markedFor, paid: rests(s, 'moon') }, heard = measuredAs(A, A.entityId, 'weight', fromA), seen = measuredAs(B, A.entityId, 'weight', fromB);
    expect('R14-1:a-quarter-of-their-weight-for-them-alone-and-no-fall-hurts', near(own.weight, .08) && near(own.harm, 1) && near(light.weight, .02) && near(light.harm, 0) && near(light.other, .08) && light.paid && light.marked > 0, { own, light });
    expect('R14-1:it-eases-there-and-their-own-game-and-whoever-sees-them-is-told', new Set(heard).size >= 5 && falls(heard) && near(heard.at(-1), -.75) && new Set(seen).size >= 5 && falls(seen) && near(seen.at(-1), -.75), { heard, seen });
    // Ten blocks up and down again while light: a fall that would cost seven costs nothing.
    await climb(10); await A.fall(64); s = await request('snapshot');
    expect('R14-2:a-fall-while-light-does-not-hurt', near(me(s).y, 64) && me(s).health === 20 && near(me(s).attributes.gravity, .02), { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy, weight: me(s).attributes.gravity, ms: Date.now() - began });
    // Twenty up, ten down, and there they hang until the weight is back: what was fallen while light no longer counts, and the ten blocks still below them count as any fall does.
    await climb(20); await sink(10); s = await request('snapshot'); const hanging = { y: me(s).y, fall: me(s).fall, weight: me(s).attributes.gravity, ms: Date.now() - began };
    while (Date.now() - began < 13800) await sleep(100); s = await request('snapshot'); const back = { fall: me(s).fall, weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, health: me(s).health };
    await A.fall(64); s = await request('snapshot');
    expect('R14-3:when-the-weight-is-back-the-fall-begins-anew', near(hanging.y, 74) && hanging.fall >= 9 && near(hanging.weight, .02) && near(back.weight, .08) && near(back.harm, 1) && back.fall === 0 && back.health === 20 && near(me(s).y, 64) && me(s).health === 13,
      { hanging, back, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // A creature that is struck: light for five seconds, for whoever sees it too, and its own weight again afterwards. The holder's own weight is untouched.
    await request('case', { role: 'r14-weight-cow' }); await place(.5, 4.5); await request('state', { health: 20 }); const cow = await cowAt({ x: 2.5 }); await feat('lift', 'on_strike tell target.do-weight-quarter-5', { type: 'iron_sword' }); await sleep(900);
    const fromCow = B.measured.length; await hit(A, cow); await sleep(1500); s = await request('snapshot'); const lifted = { weight: s.mobs.cow.weight, harm: s.mobs.cow.fallHarm, paid: rests(s, 'lift'), mine: me(s).attributes.gravity }, shown = measuredAs(B, cow, 'weight', fromCow);
    await sleep(5500); s = await request('snapshot');
    expect('R14-4:a-struck-creature-is-light-for-a-while-and-then-its-own-weight-again', near(lifted.weight, .02) && near(lifted.harm, 0) && lifted.paid && near(lifted.mine, .08) && new Set(shown).size >= 3 && falls(shown) && near(shown.at(-1), -.75) && near(s.mobs.cow.weight, .08) && near(s.mobs.cow.fallHarm, 1),
      { lifted, shown, after: { weight: s.mobs.cow.weight, harm: s.mobs.cow.fallHarm } });
    // Whoever leaves the server lighter is their own weight when they are back, and falls hurt them as they did.
    await request('case', { role: 'r14-weight-leaves' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('half', 'on_sneak tell holder.do-weight-half-20'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot'); const before = { weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier };
    await A.leave(); await sleep(400); await A.join(); await sleep(900); s = await request('snapshot');
    expect('R14-5:whoever-leaves-lighter-comes-back-their-own-weight', near(before.weight, .04) && near(before.harm, 0) && near(me(s).attributes.gravity, .08) && near(me(s).attributes.fall_damage_multiplier, 1), { before, back: { weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier } });
    // R14-18, added 2026-12-27 before its first run on the build with the fix (a review): twelve blocks up and a quarter of their weight for twenty seconds, of which a second and a half are gone, the holder
    // leaves. Had they stayed they would have come down unhurt. They are back at their own weight, twelve blocks up, and the fall still costs nothing: what the lightness had left is kept as a spared fall.
    await request('case', { role: 'r14-leaves-light' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('moon2', 'on_sneak tell holder.do-weight-quarter-20'); await sleep(900);
    await climb(12); await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot'); const aloft = { y: me(s).y, weight: me(s).attributes.gravity };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(900); s = await request('snapshot'); const returned = { y: me(s).y, weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier };
    await A.fall(64); s = await request('snapshot');
    expect('R14-18:whoever-leaves-lighter-in-the-air-comes-down-unhurt-as-they-would-have', near(aloft.y, 76) && near(aloft.weight, .02) && near(returned.y, 76) && near(returned.weight, .08) && near(returned.harm, 1) && near(me(s).y, 64) && me(s).health === 20,
      { aloft, returned, y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy });
    // R14-21, added 2026-12-27 before its first run on the build with the fix (a review): a ridden creature is moved by its rider's own game, with the creature's weight. The other player rides a pig; the
    // holder strikes the pig lighter. The rider is marked as moved, as they would be had it been done to them.
    await request('case', { role: 'r14-rider' }); await place(.5, 4.5); await request('state', { health: 20 }); const steed = (await request('mob', { type: 'PIG', name: 'steed', health: 100, x: 2.5 })).notes['mob:steed'];
    await request('mount', { player: B.name, name: 'steed' }); await feat('lift2', 'on_strike tell target.do-weight-quarter-5', { type: 'iron_sword' }); await sleep(900);
    s = await request('snapshot'); const unmarked = s.players.OLBeta.markedFor; await hit(A, steed); await sleep(1500); s = await request('snapshot');
    expect('R14-21:whoever-rides-a-creature-made-lighter-is-marked-as-moved', unmarked === 0 && s.players.OLBeta.vehicle === 'PIG' && near(s.mobs.steed.weight, .02) && s.players.OLBeta.markedFor > 30,
      { unmarked, vehicle: s.players.OLBeta.vehicle, weight: s.mobs.steed.weight, marked: s.players.OLBeta.markedFor, paid: rests(s, 'lift2') });
    // R14-24, added 2026-12-27 before its first run on the build with the fix (a second review): what a leaver is owed is as far as they would have come down had they stayed, and no further. Fifty-five blocks
    // up, a quarter of their weight for five seconds, of which about four are left when they go: from standing, such a body comes down some forty blocks in that time, not fifty-five. Back at their own weight
    // they fall the fifty-five, two blocks a tick so that it is over well inside those four seconds, and it costs what fifty-five blocks cost anybody: fifty-two. They are given a hundred health for it.
    await request('case', { role: 'r14-owed-no-further' }); await place(.5, 4.5); await request('console', { command: 'attribute ' + A.name + ' minecraft:max_health base set 100' }); await request('state', { health: 100 });
    await feat('moon3', 'on_sneak tell holder.do-weight-quarter-5'); await sleep(900); await climb(55); await A.sneak(true); await A.sneak(false); await sleep(300); s = await request('snapshot');
    const high = { y: me(s).y, weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, health: me(s).health };
    await A.leave(); await sleep(400); await A.join(); A.jumping = true; await sleep(300); while (A.y - 2 > 64) { A.y -= 2; await sleep(50); } A.y = 64; A.jumping = false; await sleep(500); s = await request('snapshot');
    const landed = { y: me(s).y, health: me(s).health, hurtBy: me(s).hurtBy };
    await request('console', { command: 'attribute ' + A.name + ' minecraft:max_health base set 20' }); await request('state', { health: 20 });
    expect('R14-24:whoever-leaves-lighter-is-owed-no-further-than-they-would-have-come-down', near(high.y, 119) && high.harm < .01 && high.health === 100 && near(landed.y, 64) && landed.health === 48, { high, landed });
    await request('case', { role: 'r14-weight' });
  });
  await scenario('r14-slide', async () => {
    // Corrected 2026-12-27 after the first run (a mistake in these two checks, not in the plugin; the first run is kept): they asked that the two games be told of the new grip as they are of a new weight. The test
    // games speak the version of the game before this one, through ViaBackwards, and that version has no such measure: the bridge leaves it out, so they are never told. What they asked of the server stands. In
    // place of what a game is told, R14-6 now measures the thing itself: a cow struck with a plain sword against one struck with the sword that makes the ground slick, and how far each slides from the blow.
    // Corrected again the same day after the second run (kept too): the other player stood four blocks off in the cow's way, both cows were pushed back by them, and the slick one slid further back. They now
    // stand thirty blocks off, and "further" is by half a block or more: by the game's own arithmetic the blow carries a cow about three blocks over ordinary ground and about a block more over ice.
    await request('case', { role: 'r14-slide' }); await place(.5, 30.5); await request('state', { health: 20 }); const plain = await cowAt({ x: 2.5 }); await request('stock', { type: 'IRON_SWORD' }); await sleep(900);
    let s = await request('snapshot'); const from = s.mobs.cow.x; await hit(A, plain); await sleep(3000); s = await request('snapshot'); const slid = s.mobs.cow.x - from;
    await request('case', { role: 'r14-slide-ice' }); await place(.5, 30.5); await request('state', { health: 20 }); const cow = await cowAt({ x: 2.5 }); await feat('ice', 'on_strike tell target.do-slide-ice-6', { type: 'iron_sword' }); await sleep(900);
    s = await request('snapshot'); const own = s.mobs.cow.grip, start = s.mobs.cow.x; await hit(A, cow); await sleep(1500); s = await request('snapshot');
    const slick = { grip: s.mobs.cow.grip, harm: s.mobs.cow.fallHarm, weight: s.mobs.cow.weight, paid: rests(s, 'ice'), mine: me(s).attributes.friction_modifier }; await sleep(1500); s = await request('snapshot'); const skid = s.mobs.cow.x - start; await sleep(5000); s = await request('snapshot');
    expect('R14-6:any-ground-is-ice-under-a-struck-creature-for-a-while', near(own, 1) && near(slick.grip, .05) && near(slick.harm, 1) && near(slick.weight, .08) && slick.paid && near(slick.mine, 1) && near(s.mobs.cow.grip, 1), { own, slick, after: s.mobs.cow.grip });
    expect('R14-6:and-it-slides-further-from-the-same-blow', slid > 1 && skid > slid + .5, { slid, skid });
    // Under the holder themselves, as slime: for them alone, marked for as long as it lasts, and over when its time is up.
    await request('case', { role: 'r14-slide-self' }); await place(.5, 4.5); await feat('slime', 'on_sneak tell holder.do-slide-slime-5'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot');
    const during = { grip: me(s).attributes.friction_modifier, marked: me(s).markedFor, paid: rests(s, 'slime'), other: s.players.OLBeta.attributes.friction_modifier, harm: me(s).attributes.fall_damage_multiplier };
    await sleep(2000); s = await request('snapshot'); const later = me(s).markedFor; await sleep(3500); s = await request('snapshot');
    expect('R14-7:slick-under-the-holder-alone-marked-while-it-lasts-and-over-when-its-time-is-up', near(during.grip, .5) && during.marked > 0 && later > 0 && during.paid && near(during.other, 1) && near(during.harm, 1)
      && near(me(s).attributes.friction_modifier, 1), { during, later, after: me(s).attributes.friction_modifier });
    await request('case', { role: 'r14-slide' });
  });
  await scenario('r14-reach', async () => {
    // Two levers on the floor in front of the holder, whose eyes are at 0.5, 65.62: the nearer is 7.5 blocks from them, the further 9.5. A player's own reach is 4.5, and the server allows a block more than that.
    const lever = async x => (await request('look', { x, y: 64, z: 0 })).notes.look, set = async () => { for (const x of [8, 10]) await request('at', { x, y: 64, z: 0, data: 'minecraft:lever[face=floor,facing=north,powered=false]' }); };
    await request('case', { role: 'r14-reach' }); await place(.5, 30.5); await set(); let s = await request('snapshot'); const own = me(s).attributes.block_interaction_range; await A.click(8, 64, 0); const untouched = await lever(8);
    const fromA = A.measured.length; await feat('arms', 'on_worn tell holder.do-reach-3-60', { slot: 'CHEST' }); await sleep(1500); s = await request('snapshot');
    const worn = { reach: me(s).attributes.block_interaction_range, other: s.players.OLBeta.attributes.block_interaction_range, weight: me(s).attributes.gravity }, heard = measuredAs(A, A.entityId, 'reach', fromA);
    expect('R14-8:worn-their-hands-reach-three-blocks-further-and-theirs-alone', near(own, 4.5) && near(worn.reach, 7.5) && near(worn.other, 4.5) && near(worn.weight, .08) && new Set(heard).size >= 5 && rises(heard) && near(heard.at(-1), 3), { own, worn, heard });
    await A.click(8, 64, 0); const reached = await lever(8); await A.click(10, 64, 0); const beyond = await lever(10);
    expect('R14-9:the-server-lets-them-use-a-block-that-far-off-and-none-further', /powered=false/.test(untouched) && /powered=true/.test(reached) && /powered=false/.test(beyond), { untouched, reached, beyond });
    await request('clear', { slot: 'CHEST' }); await sleep(1500); s = await request('snapshot'); await A.click(8, 64, 0); const after = await lever(8);
    expect('R14-10:taken-off-their-reach-is-their-own-again', near(me(s).attributes.block_interaction_range, 4.5) && /powered=true/.test(after), { reach: me(s).attributes.block_interaction_range, after });
    // One that runs out and is longer has its way for its time, and what is worn is still there afterwards. A shorter one is not begun and costs nothing.
    await feat('arms', 'on_worn tell holder.do-reach-3-60', { slot: 'CHEST' }); await feat('stretch', 'on_sneak tell holder.do-reach-6-5'); await sleep(1500);
    await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot'); const long = { reach: me(s).attributes.block_interaction_range, paid: rests(s, 'stretch'), marked: me(s).markedFor }; await sleep(6200); s = await request('snapshot'); const then = me(s).attributes.block_interaction_range;
    await feat('short', 'on_sneak tell holder.do-reach-2-5'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R14-11:the-longer-of-worn-and-lent-has-its-way-and-a-shorter-one-is-not-begun', near(long.reach, 10.5) && long.paid && long.marked > 0 && near(then, 7.5) && near(me(s).attributes.block_interaction_range, 7.5) && !rests(s, 'short'),
      { long, then, now: me(s).attributes.block_interaction_range, readyAt: s.items.short.readyAt, tick: s.tick });
    for (const x of [8, 10]) await request('at', { x, y: 64, z: 0, data: 'minecraft:air' });
    // R14-20, added 2026-12-27 before its first run on the build with the fix (a review): another plugin calls a death off, as an arena does, and the holder lives on with ten health. What they wear and what
    // they had begun is still theirs: the worn reach, a quarter of their weight with no harm from falls, and the reddened sight.
    await request('case', { role: 'r14-undying' }); await place(.5, 30.5); await request('state', { health: 20 }); await feat('arms2', 'on_worn tell holder.do-reach-3-60', { slot: 'CHEST' });
    await feat('both2', 'on_sneak tell holder.do-weight-quarter-6 + holder.do-tint-deep-6'); await sleep(1500); await A.sneak(true); await A.sneak(false); await sleep(1200);
    await request('undying', { value: true }); await request('hurt', { type: 'generic', amount: 1000 }); await sleep(1500); s = await request('snapshot'); await request('undying', { value: false });
    const lives = { health: me(s).health, reach: me(s).attributes.block_interaction_range, weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, border: me(s).border };
    expect('R14-20:a-death-that-is-called-off-takes-nothing-away', lives.health === 10 && near(lives.reach, 7.5) && near(lives.weight, .02) && near(lives.harm, 0) && lives.border !== null && !lives.border.foreign, lives);
    // 2026-12-27, after its first run on the build with the fix: what lives on here ran for twenty seconds and so into the checks after it, which begin with a holder who is shown no border (script mistake:
    // three of them failed on it). It now lasts six seconds and is waited out.
    await sleep(5000); await request('case', { role: 'r14-reach' });
  });
  await scenario('r14-tint', async () => {
    // What a game shows of a border: one less the share of its warning distance that somebody still has to go to it. Worked out here from where the holder stands and where the world's border is.
    const depth = (warning, s) => { const b = s.worldBorder, p = me(s); return 1 - (b.size / 2 - Math.max(Math.abs(p.x - b.x), Math.abs(p.z - b.z))) / warning; };
    const warned = (p, from) => p.borders.slice(from).filter(b => b.name === 'world_border_warning_reach').map(b => b.warningBlocks);
    const was = (await request('snapshot')).worldTime; await request('case', { role: 'r14-tint' }); await place(.5, 4.5); await request('time', { at: 6000 });
    await feat('wary', 'on_worn when holder.time is night tell holder.do-tint-faint-10', { slot: 'HEAD' }); await sleep(2000); let s = await request('snapshot'); const day = me(s).border;
    let fromA = A.borders.length, fromB = B.borders.length; await request('time', { at: 18000 }); await sleep(3000); s = await request('snapshot');
    const night = me(s).border, rising = warned(A, fromA), others = B.borders.length - fromB, world = s.worldBorder, red = night && depth(night.warning, s);
    expect('R14-12:worn-at-night-the-edges-of-their-own-sight-redden-and-the-border-stays-where-it-is', day === null && night !== null && !night.foreign && night.size === world.size && night.x === world.x && night.z === world.z && red >= .3 && red <= .312
      && s.players.OLBeta.border === null && others === 0 && world.warning === 5, { day, night, red, world, other: s.players.OLBeta.border, others });
    expect('R14-12:it-comes-gently', new Set(rising).size >= 6 && rises(rising) && night !== null && rising.at(-1) === night.warning, { rising });
    fromA = A.borders.length; await request('time', { at: 6000 }); await sleep(3000); s = await request('snapshot'); const falling = warned(A, fromA);
    expect('R14-13:by-day-it-goes-as-it-came-and-the-worlds-own-border-is-theirs-again', me(s).border === null && new Set(falling).size >= 6 && falls(falling) && falling.at(-1) === 5, { border: me(s).border, falling });
    // One that runs out, deeper, asked for by sneaking.
    await request('case', { role: 'r14-tint-timed' }); await place(.5, 4.5); await feat('dread', 'on_sneak tell holder.do-tint-deep-3'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1500); s = await request('snapshot'); const deep = me(s).border, deepness = deep && depth(deep.warning, s), paid = rests(s, 'dread'); await sleep(3200); s = await request('snapshot');
    expect('R14-14:a-tint-that-runs-out', deep !== null && deepness >= .8 && deepness <= .81 && paid && me(s).border === null, { deep, deepness, paid, after: me(s).border });
    // Over a border some other plugin shows them, nothing is begun and nothing is paid.
    await request('border', { value: true }); await sleep(400); fromA = A.borders.length; await A.sneak(true); await A.sneak(false); await sleep(1500); s = await request('snapshot'); const theirs = me(s).border, unpaid = !rests(s, 'dread'), heardNothing = A.borders.length - fromA;
    await request('border', { value: false }); await sleep(400);
    expect('R14-15:a-border-that-is-not-ours-is-left-alone', theirs !== null && theirs.foreign && theirs.warning === 7 && theirs.size === 2000 && unpaid && heardNothing === 0, { theirs, unpaid, heardNothing });
    // And one that comes while ours is shown stays: ours is over, and it is not taken back over theirs.
    await A.sneak(true); await A.sneak(false); await sleep(1000); s = await request('snapshot'); const ours = me(s).border; await request('border', { value: true }); await sleep(1000); s = await request('snapshot'); const taken = me(s).border;
    await sleep(3500); s = await request('snapshot'); const still = me(s).border; await request('border', { value: false }); await sleep(400); s = await request('snapshot');
    expect('R14-16:a-border-given-them-while-ours-is-shown-stays-theirs', ours !== null && !ours.foreign && taken !== null && taken.foreign && still !== null && still.foreign && still.warning === 7 && me(s).border === null, { ours, taken, still, after: me(s).border });
    // Whoever dies lighter and with reddened sight comes back their own weight, hurt by falls as anyone, and with their sight clear.
    await request('case', { role: 'r14-dies' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('both', 'on_sneak tell holder.do-weight-quarter-20 + holder.do-tint-deep-20'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot'); const alive = { weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, border: me(s).border };
    const deaths = A.deaths; await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); s = await request('snapshot');
    expect('R14-17:whoever-dies-comes-back-their-own-weight-and-with-clear-sight', near(alive.weight, .02) && near(alive.harm, 0) && alive.border !== null && A.deaths === deaths + 1 && near(me(s).attributes.gravity, .08)
      && near(me(s).attributes.fall_damage_multiplier, 1) && me(s).border === null && me(s).health === 20, { alive, deaths: A.deaths - deaths, weight: me(s).attributes.gravity, harm: me(s).attributes.fall_damage_multiplier, border: me(s).border, health: me(s).health });
    // R14-19, added 2026-12-27 before its first run on the build with the fix (a review): a helmet keeps the sight deeply red, and a sneak asks for a faint red for thirty seconds. That would change nothing:
    // it is not begun, and the item does not rest.
    await request('case', { role: 'r14-tint-worn-deeper' }); await place(.5, 4.5); await feat('deep', 'on_worn tell holder.do-tint-deep-10', { slot: 'HEAD' }); await feat('faint', 'on_sneak tell holder.do-tint-faint-30'); await sleep(2000);
    await A.sneak(true); await A.sneak(false); await sleep(1000); s = await request('snapshot'); const kept = me(s).border, keptDepth = kept && depth(kept.warning, s);
    expect('R14-19:a-tint-no-deeper-than-what-is-worn-is-not-begun-and-costs-nothing', kept !== null && keptDepth >= .8 && keptDepth <= .81 && !rests(s, 'faint'), { kept, keptDepth, readyAt: s.items.faint.readyAt, tick: s.tick });
    // R14-22, added 2026-12-27 before its first run on the build with the fix (a review): a world's border on the move is the game's to show, and it tells how fast it comes only to players who have no border
    // of their own. While the world's border shrinks, the holder is shown the world's; two seconds after it stands still again, the red is back.
    await request('case', { role: 'r14-border-moves' }); await place(.5, 4.5); await feat('long', 'on_sneak tell holder.do-tint-deep-12'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1500); s = await request('snapshot'); const standing = me(s).border, full = s.worldBorder.size;
    await request('console', { command: 'worldborder add -1000 600' }); await sleep(1500); s = await request('snapshot'); const moving = { mine: me(s).border, world: s.worldBorder.size };
    await request('console', { command: 'worldborder set ' + full }); await sleep(3500); s = await request('snapshot'); const again = { mine: me(s).border, world: s.worldBorder.size };
    expect('R14-22:while-the-worlds-border-moves-it-is-the-worlds-they-are-shown', standing !== null && moving.mine === null && moving.world < full && again.world === full && again.mine !== null && !again.mine.foreign && again.mine.size === full,
      { standing, moving, again, full });
    await sleep(6000); // the twelve seconds are waited out, as above
    // R14-23, added 2026-12-27 before its first run on the build with the fix (a second review): a world's border that is on the move, and stays on the move, shows no tint of ours. One asked for meanwhile
    // is not begun and the item does not rest; once the world's border stands again, the same sneak begins it.
    await request('case', { role: 'r14-border-keeps-moving' }); await place(.5, 4.5); await feat('late', 'on_sneak tell holder.do-tint-deep-4'); await sleep(900);
    await request('console', { command: 'worldborder add -1000 600' }); await sleep(600); await A.sneak(true); await A.sneak(false); await sleep(800); s = await request('snapshot');
    const meanwhile = { mine: me(s).border, rests: rests(s, 'late'), world: s.worldBorder.size };
    await request('console', { command: 'worldborder set ' + full }); await sleep(2600); await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot');
    const then = { mine: me(s).border, rests: rests(s, 'late'), world: s.worldBorder.size };
    expect('R14-23:under-a-border-that-keeps-moving-a-tint-is-not-begun-and-costs-nothing', meanwhile.mine === null && !meanwhile.rests && meanwhile.world < full && then.world === full && then.mine !== null && !then.mine.foreign && then.rests, { meanwhile, then, full });
    await sleep(4000); await request('time', { at: was }); await request('case', { role: 'r14-tint' });
  });
  // Round 16 (2026-12-28). Every check here was added before its first run.
  await scenario('r16-beacon', async () => {
    const sentOf = (p, from, dot) => dot ? p.waypoints.slice(from).filter(w => w.waypoint?.uuid === dot.uuid) : [], ops = list => list.map(w => w.operation);
    await place(.5, 30.5); const cow = await cowAt(); await feat('bearing', 'on_entity_inspect tell target.do-beacon-red-10'); await sleep(900);
    let fromA = A.waypoints.length, fromB = B.waypoints.length; const before = (await request('snapshot')).dots.length; await A.touch(cow); await sleep(900); let s = await request('snapshot');
    const dot = s.dots[0] ?? null, mine = sentOf(A, fromA, dot), track = mine.find(w => w.operation === 'track') ?? null;
    expect('R16-1:a-creature-the-holder-met-is-on-their-own-locator-bar', before === 0 && s.dots.length === 1 && Math.abs(dot.x - s.mobs.cow.x) < .01 && Math.abs(dot.z - s.mobs.cow.z) < .01 && dot.for === 'OLAlpha' && dot.far === 512 && track !== null && rests(s, 'bearing'),
      { before, dots: s.dots, cow: [s.mobs.cow.x, s.mobs.cow.z], told: ops(mine), rests: rests(s, 'bearing') });
    expect('R16-2:and-on-nobody-elses', dot !== null && dot.seenBy.join() === 'OLAlpha' && sentOf(B, fromB, dot).length === 0, { seenBy: dot?.seenBy, other: ops(sentOf(B, fromB, dot)) });
    // Changed 2026-12-28 with the design, after a review and before the next run: it is also as small as the game makes anything, and nothing can be put on it.
    expect('R16-3:nobody-sees-hears-or-keeps-the-thing-that-stands-there', dot !== null && dot.marker && dot.invisible && !dot.persistent && dot.ticks && dot.small && dot.scale === .0625 && dot.closed === dot.slots, dot);
    // Corrected 2026-12-28 after its first run: the script expected six slots closed. This game has eight (a body and a saddle besides), all eight were closed, and the probe now says how many there are.
    expect('R16-4:in-the-color-it-was-born-with-and-not-in-a-players-shape', dot !== null && dot.color === 0xB02E26 && dot.style === 'minecraft:bowtie' && track !== null && JSON.stringify(track.waypoint.icon).includes('bowtie'), { color: dot?.color, style: dot?.style, icon: track?.waypoint?.icon });
    // The creature is somewhere else: the dot goes after it within a quarter of a second, and the holder's game is told.
    fromA = A.waypoints.length; fromB = B.waypoints.length; await request('shift', { name: 'cow', x: 6.5 }); await sleep(700); s = await request('snapshot');
    expect('R16-5:it-goes-with-the-creature', s.dots.length === 1 && Math.abs(s.dots[0].x - 6.5) < .01 && s.dots[0].uuid === dot?.uuid && sentOf(B, fromB, dot).length === 0, { dots: s.dots, told: ops(sentOf(A, fromA, dot)), other: ops(sentOf(B, fromB, dot)) });
    // The item is rested (two and a half seconds); the same creature again is on the bar already, so nothing is begun and nothing is spent.
    await sleep(2400); await A.touch(cow); await sleep(500); s = await request('snapshot');
    expect('R16-6:what-the-bar-shows-already-is-not-put-on-it-again', s.dots.length === 1 && s.dots[0].uuid === dot?.uuid && !rests(s, 'bearing'), { dots: s.dots.map(d => d.uuid), rests: rests(s, 'bearing') });
    // Another creature takes its place.
    const pig = (await request('mob', { type: 'PIG', health: 100, name: 'pig', x: 2.5, z: -1.5 })).notes['mob:pig']; await sleep(300); fromA = A.waypoints.length; await A.touch(pig); await sleep(900); s = await request('snapshot');
    const second = s.dots[0] ?? null;
    expect('R16-7:another-takes-its-place', s.dots.length === 1 && second.uuid !== dot?.uuid && Math.abs(second.x - 2.5) < .01 && ops(sentOf(A, fromA, dot)).includes('untrack') && ops(sentOf(A, fromA, second)).includes('track'),
      { dots: s.dots, first: ops(sentOf(A, fromA, dot)), second: ops(sentOf(A, fromA, second)) });
    // It is over by itself after its ten seconds.
    fromA = A.waypoints.length; await sleep(10500); s = await request('snapshot');
    expect('R16-8:it-is-over-by-itself', s.dots.length === 0 && ops(sentOf(A, fromA, second)).includes('untrack'), { dots: s.dots, told: ops(sentOf(A, fromA, second)) });
    // Where the world shows no locator bar there is nothing to put on it: nothing stands there and nothing is spent.
    await request('bar', { value: false }); await sleep(300); await A.touch(cow); await sleep(700); s = await request('snapshot'); const off = { dots: s.dots.length, rests: rests(s, 'bearing') };
    await request('bar', { value: true }); await sleep(300);
    expect('R16-9:where-no-locator-bar-is-shown-nothing-is-begun-and-nothing-spent', off.dots === 0 && !off.rests, off);
    // Whoever dies has nothing on their bar afterwards.
    await request('state', { health: 20 }); await A.touch(cow); await sleep(900); s = await request('snapshot'); const alive = s.dots.length, deaths = A.deaths; await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); s = await request('snapshot');
    expect('R16-10:whoever-dies-has-nothing-on-their-bar', alive === 1 && A.deaths === deaths + 1 && s.dots.length === 0, { alive, deaths: A.deaths - deaths, dots: s.dots });
    // A thing the item found, six blocks off: the dot stands in it, in the color of that line.
    await request('case', { role: 'r16-beacon-found' }); await place(.5, 30.5); await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:gold_block' });
    await feat('finder', 'on_sneak tell holder/near:gold_block[]:8.do-beacon-blue-10'); await sleep(900); fromA = A.waypoints.length; fromB = B.waypoints.length; await A.sneak(true); await A.sneak(false); await sleep(700); s = await request('snapshot');
    const found = s.dots[0] ?? null;
    expect('R16-11:a-thing-the-item-found-is-on-the-bar-where-it-stands', s.dots.length === 1 && Math.abs(found.x - 6.5) <= .5 && Math.abs(found.z - .5) <= .5 && found.color === 0x3C44AA && ops(sentOf(A, fromA, found)).includes('track') && sentOf(B, fromB, found).length === 0 && rests(s, 'finder'),
      { dots: s.dots, told: ops(sentOf(A, fromA, found)), other: ops(sentOf(B, fromB, found)), rests: rests(s, 'finder') });
    // A second player who was not there when it began is told nothing of it either: they leave, come back, and their bar shows only the other player.
    await B.leave(); await sleep(800); await B.join(); await sleep(2500); s = await request('snapshot');
    expect('R16-12:somebody-who-comes-later-is-told-nothing-of-it', s.dots.length === 1 && s.dots[0].seenBy.join() === 'OLAlpha' && B.waypoints.filter(w => w.waypoint?.uuid === found?.uuid).length === 0, { dots: s.dots, other: B.waypoints.filter(w => w.waypoint?.uuid === found?.uuid).length });
    await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:air' }); await sleep(8000); s = await request('snapshot');
    expect('R16-13:and-nothing-of-it-is-left-standing-afterwards', s.dots.length === 0, { dots: s.dots });
    // R16-14 to R16-16, added 2026-12-28 after a review, before their first run on the build with the fixes.
    // R16-14: both players go a thousand blocks off, each their own way, so the world goes to sleep where the marked block is. The mark is not over: a marker stands on the straight way back, sixteen blocks from the holder,
    // and their game is told of it. Back at the block, one marker stands in the block again and no second one is found anywhere near.
    await request('case', { role: 'r16-beacon-far' }); await place(.5, 30.5); await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:gold_block' }); await request('at', { x: 1000, y: 63, z: 0, data: 'minecraft:stone' }); await request('at', { x: -1000, y: 63, z: 0, data: 'minecraft:stone' });
    await feat('far', 'on_sneak tell holder/near:gold_block[]:8.do-beacon-blue-60'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(700); s = await request('snapshot'); const home = s.dots[0] ?? null;
    fromA = A.waypoints.length; await request('goto', { player: B.name, x: -1000.5 }); await request('goto', { player: A.name, x: 1000.5 }); await sleep(14000); s = await request('snapshot'); const away = s.dots.filter(d => d.for === 'OLAlpha');
    const heard = away[0] ? A.waypoints.slice(fromA).filter(w => w.waypoint?.uuid === away[0].uuid).map(w => w.operation) : [];
    expect('R16-14:a-mark-outlasts-the-sleep-of-the-world-about-it', home !== null && Math.abs(home.x - 6.5) <= .5 && away.length === 1 && Math.abs(away[0].x - 984.5) < .6 && away[0].seenBy.join() === 'OLAlpha' && away[0].far === 512 && heard.length > 0 && Math.abs(me(s).x - 1000.5) < .01,
      { home, away, heard, at: me(s).x });
    await place(.5, 30.5); await sleep(2500); s = await request('snapshot');
    expect('R16-14:and-back-at-the-thing-one-marker-stands-in-it-and-none-was-left-behind', s.dots.length === 1 && Math.abs(s.dots[0].x - 6.5) <= .5 && s.dots[0].seenBy.join() === 'OLAlpha' && s.dots[0].far === 512, { dots: s.dots });
    await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:air' });
    // R16-15: the other player is clicked and is on the holder's bar. They crouch, which takes a player off every bar the game keeps: the marker is gone. Clicked again while they crouch, nothing is begun and the item does not rest.
    await request('case', { role: 'r16-beacon-hides' }); await place(.5, 2.5); await feat('watcher', 'on_entity_inspect tell target.do-beacon-red-10'); await sleep(900);
    await A.touch(B.entityId); await sleep(700); s = await request('snapshot'); const onBar = s.dots.filter(d => d.for === 'OLAlpha').map(d => d.x);
    await sleep(2200); await B.sneak(true); await sleep(300); s = await request('snapshot'); const crouched = s.dots.length; await A.touch(B.entityId); await sleep(500); s = await request('snapshot'); const again = { dots: s.dots.length, rests: rests(s, 'watcher') };
    await B.sneak(false);
    // R16-16, added 2026-12-28 after a second review, before its first run on the build with its fix: the other player stays beside the marked block, so the world is awake there, and the holder goes a thousand blocks off.
    // A dot shows from 512 blocks at most, so one that stayed in the block would show nothing: the marker stands sixteen blocks from the holder on the straight way back, as where the world sleeps.
    await request('case', { role: 'r16-beacon-beyond' }); await place(.5, 8.5); await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:gold_block' }); await request('at', { x: 1000, y: 63, z: 0, data: 'minecraft:stone' });
    await feat('beyond', 'on_sneak tell holder/near:gold_block[]:8.do-beacon-blue-60'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(700);
    await request('goto', { player: A.name, x: 1000.5 }); await sleep(3000); s = await request('snapshot'); const beyond = s.dots.filter(d => d.for === 'OLAlpha').map(d => d.x);
    await place(.5, 30.5); await sleep(1500); s = await request('snapshot'); const backIn = s.dots.map(d => d.x); await request('at', { x: 6, y: 64, z: 0, data: 'minecraft:air' });
    expect('R16-16:a-thing-too-far-to-show-from-where-it-is-shows-from-near-its-holder', beyond.length === 1 && Math.abs(beyond[0] - 984.5) < .6 && backIn.length === 1 && Math.abs(backIn[0] - 6.5) <= .5, { beyond, backIn });
    expect('R16-15:whoever-crouches-is-on-no-bar', onBar.length === 1 && Math.abs(onBar[0] - 2.5) < .5 && crouched === 0 && again.dots === 0 && !again.rests, { onBar, crouched, again });
  });
  await scenario('r16-window', async () => {
    // The test client's own numbers for the blocks it is shown (minecraft-data for the version it speaks).
    // Changed 2026-12-28 with the design, after a review and before the next run: what the holder's game is shown is the game's unseen block and not glass, and only walls that are open on some side.
    const ids = require(path.join(modules, 'minecraft-data'))('26.1').blocksByName, UNSEEN = ids.barrier.defaultState, STONE = ids.stone.defaultState;
    const key = b => b.x + ',' + b.y + ',' + b.z, since = (p, from) => p.blocks.slice(from).filter(b => b.x >= 0 && b.x <= 13 && b.y >= 63 && b.y <= 67 && Math.abs(b.z) <= 2);
    const last = list => { const now = new Map(); for (const b of list) now.set(key(b), b.type); return now; }, first = (list, x, type) => list.find(b => b.x === x && b.type === type)?.at ?? null;
    // A wall of stone four thick, with a furnace, packed ice and soul sand in it: three blocks that are no wall to see through. Three more have a wall on every side, the floor counting: those stay too.
    const build = async () => { await request('wall', { from: 3, to: 6, data: 'minecraft:stone' }); await request('at', { x: 4, y: 65, z: 0, data: 'minecraft:furnace' });
      await request('at', { x: 3, y: 64, z: 1, data: 'minecraft:packed_ice' }); await request('at', { x: 3, y: 64, z: -1, data: 'minecraft:soul_sand' }); };
    const spared = ['4,65,0', '3,64,1', '3,64,-1'], walledIn = ['5,65,0', '4,64,0', '5,64,0'];
    await place(.5, 30.5); await build(); await feat('walls', 'on_sneak tell holder.do-window-6-wide-5'); await sleep(900);
    let fromA = A.blocks.length, fromB = B.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); let s = await request('snapshot');
    let seen = since(A, fromA), now = last(seen); const gone = [...now].filter(([, type]) => type === UNSEEN).map(([at]) => at);
    expect('R16-20:the-walls-before-the-holder-are-not-seen-by-them', gone.length === 30 && now.size === 30 && !spared.some(at => now.has(at)) && gone.every(at => { const x = Number(at.split(',')[0]); return x >= 3 && x <= 6; }) && rests(s, 'walls'),
      { unseen: gone.length, shown: now.size, spared: spared.filter(at => now.has(at)), kinds: [...new Set(now.values())], rests: rests(s, 'walls') });
    expect('R16-21:and-to-nobody-else-and-nothing-in-the-world-changes', since(B, fromB).length === 0 && s.lane.STONE === 33 && s.lane.FURNACE === 1 && s.lane.PACKED_ICE === 1 && s.lane.SOUL_SAND === 1 && !('BARRIER' in s.lane), { other: since(B, fromB).length, lane: s.lane });
    const opened = [3, 4, 5, 6].map(x => first(seen, x, UNSEEN));
    expect('R16-22:it-opens-outward-from-their-eyes', opened.every(at => at !== null) && opened[0] <= opened[1] && opened[1] <= opened[2] && opened[2] <= opened[3] && opened[3] - opened[0] >= 100, { opened: opened.map(at => at - opened[0]) });
    // R16-30, added 2026-12-28 after a review, before its first run on the build with the fixes: a block with a wall on every side is one a server that hides ore tells no game the truth of. Those three are left alone.
    expect('R16-30:a-block-walled-in-on-every-side-is-left-alone', !walledIn.some(at => now.has(at)) && now.has('3,65,0') && now.has('6,65,0') && now.has('4,66,0'), { walledIn: walledIn.filter(at => now.has(at)), shown: now.size });
    // Five seconds on every block is itself again, the farthest first.
    await sleep(4800); seen = since(A, fromA); now = last(seen); const closed = [3, 4, 5, 6].map(x => seen.filter(b => b.x === x && b.type === STONE).at(-1)?.at ?? null);
    expect('R16-23:it-closes-back-toward-them-and-every-block-is-itself-again', now.size === 30 && [...now.values()].every(type => type === STONE) && closed.every(at => at !== null) && closed[3] <= closed[2] && closed[2] <= closed[1] && closed[1] <= closed[0] && closed[0] - closed[3] >= 100
      && since(B, fromB).length === 0, { shown: now.size, kinds: [...new Set(now.values())], closed: closed.map(at => at - closed[3]), other: since(B, fromB).length });
    // The moment the holder begins to break a block of it, every block is itself again, and the block is not broken.
    await request('case', { role: 'r16-window-dig' }); await place(.5, 30.5); await build(); await feat('digger', 'on_sneak tell holder.do-window-6-wide-8'); await sleep(900);
    fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); const open = [...last(since(A, fromA)).values()].filter(type => type === UNSEEN).length;
    const dug = A.blocks.length; await A.dig(3, 65, 0); A.client.write('block_dig', { status: 1, location: { x: 3, y: 65, z: 0 }, face: 1, sequence: ++A.sequence }); await sleep(300); s = await request('snapshot');
    now = last(since(A, fromA));
    expect('R16-24:beginning-to-break-a-block-of-it-ends-it-at-once', open === 30 && now.size === 30 && [...now.values()].every(type => type === STONE) && since(A, dug).length >= 30 && s.lane.STONE === 33, { open, kinds: [...new Set(now.values())], after: since(A, dug).length, lane: s.lane });
    // One at a time: the item is rested after four and a half seconds, the window lasts eight. A second is not begun and costs nothing.
    await request('case', { role: 'r16-window-one' }); await place(.5, 30.5); await build(); await feat('twice', 'on_sneak tell holder.do-window-6-wide-8'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(5200); fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(500); s = await request('snapshot');
    expect('R16-25:one-at-a-time', since(A, fromA).length === 0 && !rests(s, 'twice'), { shown: since(A, fromA).length, rests: rests(s, 'twice') });
    await sleep(3500);
    // Where no wall is before them there is nothing to see through: nothing is shown and nothing is spent.
    // Corrected 2026-12-28 after the first whole run: an earlier scenario (the remembered place) leaves a stone block at x -7, one block outside the ground every case resets, and six blocks behind the holder is where
    // this window ends. The plugin rightly found that wall, the item rested, and the check after this one was refused its window. The block is taken away first, and everything the holder's game is shown counts, not
    // only what is in the lane.
    await request('case', { role: 'r16-window-open' }); await request('at', { x: -7, z: 0, data: 'minecraft:air' }); await request('goto', { player: A.name, x: .5, yaw: 90 }); await sleep(700);
    await feat('idle', 'on_sneak tell holder.do-window-6-wide-5'); await sleep(900);
    fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(700); s = await request('snapshot');
    // Corrected 2026-12-30, after the whole run of round 24 on files: one block of the world had changed in that second, and the check did not say which. This window reaches six blocks along the look and five to the sides,
    // so what counts is all within sixteen of the holder; what lies further is the world's own (the ground is 120 blocks below the lane), and is printed.
    const told = A.blocks.slice(fromA), far = b => b.x === null ? 0 : Math.hypot(b.x + .5 - me(s).x, b.y - 65, b.z);
    expect('R16-26:where-there-is-no-wall-nothing-is-begun-and-nothing-spent', !told.some(b => far(b) <= 16) && !rests(s, 'idle'), { shown: told.filter(b => far(b) <= 16), elsewhere: told.filter(b => far(b) > 16), rests: rests(s, 'idle') });
    // Toward a thing the item found in the face of the wall: the walls behind it are not seen, level with it, and the thing stays what it is.
    // Corrected 2026-12-28 after the first run, with the design: the thing stood inside the wall, where no item finds it (an item finds what its holder could see), and the act was to open the walls between.
    // Changed again that day with the design, after a review: the line goes through the middle of the thing and not through its foot, so the row behind it at its own height opens to the back of the wall.
    await request('case', { role: 'r16-window-found' }); await place(.5, 30.5); await build(); await request('at', { x: 3, y: 65, z: 0, data: 'minecraft:gold_block' });
    await feat('seeker', 'on_sneak tell holder/near:gold_block[]:8.do-window-9-wide-5'); await sleep(900); fromA = A.blocks.length; fromB = B.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    now = last(since(A, fromA));
    expect('R16-27:the-walls-behind-a-found-thing-are-not-seen', now.size === 29 && [...now.values()].every(type => type === UNSEEN) && now.has('3,64,0') && now.has('6,65,0') && now.has('6,66,0') && !now.has('3,65,0') && !now.has('4,65,0') && !now.has('5,65,0')
      && ![...now.keys()].some(at => at.split(',')[1] === '63') && since(B, fromB).length === 0 && s.lane.GOLD_BLOCK === 1 && rests(s, 'seeker'),
      { shown: now.size, kinds: [...new Set(now.values())], at: [...now.keys()].sort(), other: since(B, fromB).length, lane: s.lane, rests: rests(s, 'seeker') });
    // A peephole is the line's own blocks: of the wall four thick, the one in its face and the one in its back, level with the holder's eyes; the two between are a furnace and a block walled in.
    await sleep(5500); await request('case', { role: 'r16-window-narrow' }); await place(.5, 30.5); await build(); await feat('peep', 'on_sneak tell holder.do-window-8-narrow-3'); await sleep(900);
    fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); now = last(since(A, fromA));
    expect('R16-31:a-peephole-is-the-lines-own-blocks', now.size === 2 && now.get('3,65,0') === UNSEEN && now.get('6,65,0') === UNSEEN, { at: [...now.keys()].sort(), kinds: [...new Set(now.values())] });
    // R16-32, added 2026-12-28 after a second review, before its first run on the build with its fix: the block over a walled-in one is a double slab. A slab is no wall by its kind, but a double one closes that side
    // as stone does (a server that hides ore counts it so), so the block under it is still walled in and is left alone. The slab itself is no wall to see through.
    await sleep(3500); await request('case', { role: 'r16-window-slab' }); await place(.5, 30.5); await build(); await request('at', { x: 5, y: 66, z: 0, data: 'minecraft:smooth_stone_slab[type=double]' });
    await feat('slab', 'on_sneak tell holder.do-window-6-wide-3'); await sleep(900); fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); now = last(since(A, fromA));
    expect('R16-32:a-double-slab-closes-a-side-as-stone-does', now.size === 29 && !now.has('5,65,0') && !now.has('5,66,0') && now.has('4,66,0'), { shown: now.size, under: now.get('5,65,0') ?? null, slab: now.get('5,66,0') ?? null });
    // R16-29, added 2026-12-28 after a review, before its first run on the build with the fixes: the holder is breaking a block of the wall when the window opens. That block stays what it is, and the window is open about it.
    await sleep(3500); await request('case', { role: 'r16-window-digging' }); await place(.5, 30.5); await build(); await feat('miner', 'on_sneak tell holder.do-window-6-wide-5'); await sleep(900);
    fromA = A.blocks.length; await A.dig(3, 65, 0); await A.sneak(true); await A.sneak(false); await sleep(900); now = last(since(A, fromA)); s = await request('snapshot');
    A.client.write('block_dig', { status: 1, location: { x: 3, y: 65, z: 0 }, face: 1, sequence: ++A.sequence }); await sleep(300);
    expect('R16-29:a-block-the-holder-is-breaking-stays-what-it-is', now.size === 29 && !now.has('3,65,0') && [...now.values()].every(type => type === UNSEEN) && rests(s, 'miner'), { shown: now.size, kinds: [...new Set(now.values())], dug: now.get('3,65,0') ?? null, rests: rests(s, 'miner') });
    // Whoever dies sees every block as itself at once.
    await sleep(5500); await request('case', { role: 'r16-window-dies' }); await place(.5, 30.5); await build(); await request('state', { health: 20 }); await feat('last', 'on_sneak tell holder.do-window-6-wide-8'); await sleep(900);
    fromA = A.blocks.length; await A.sneak(true); await A.sneak(false); await sleep(900); const deaths = A.deaths; await request('hurt', { type: 'generic', amount: 1000 }); await sleep(600); now = last(since(A, fromA));
    expect('R16-28:whoever-dies-sees-every-block-as-itself', A.deaths === deaths + 1 && now.size === 30 && [...now.values()].every(type => type === STONE), { deaths: A.deaths - deaths, shown: now.size, kinds: [...new Set(now.values())] });
    await sleep(2500); await request('case', { role: 'r16-window' });
  });
  // Round 17 (2026-12-28): three more acts. Every check here is new, written before its first run.
  await scenario('r17-stride', async () => {
    const strides = from => A.measured.slice(from).filter(m => m.kind === 'stride' && m.entityId === A.entityId).map(m => m.amount);
    // What the holder's own game was last told of how high they step, and whether anything of the plugin's is still on it.
    // Corrected 2026-12-28 after the first run (a mistake of this script; the plugin is unchanged): the game names its measures to this client by number, not by word, so a search
    // for "step_height" among them found nothing and the two checks that use this failed with nothing to look at. The measure is now the one the plugin's own change was seen on.
    const game = () => { const key = A.measured.findLast(m => m.kind === 'stride' && m.entityId === A.entityId)?.key, a = key === undefined ? null : A.attributes[key];
      return a ? { value: a.value, ours: JSON.stringify(a.modifiers || [], (k, v) => typeof v === 'bigint' ? String(v) : v).includes('obtuseloot:stride') } : null; };
    await place(.5, 4.5); await feat('goat', 'on_sneak tell holder.do-stride-2-6'); await sleep(900);
    let s = await request('snapshot'); const own = { holder: me(s).attributes.step_height, other: s.players.OLBeta.attributes.step_height };
    let from = A.measured.length; await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot'); let heard = strides(from);
    expect('R17-1:the-holder-steps-two-blocks-high-and-their-own-game-is-told-so-as-it-eases-there', near(own.holder, .6) && near(me(s).attributes.step_height, 2.1) && heard.length > 2 && near(heard.at(-1), 1.5)
      && heard.every((v, i) => i === 0 || v >= heard[i - 1] - 1e-9) && game()?.ours === true && rests(s, 'goat'), { own, now: me(s).attributes.step_height, heard, game: game(), rests: rests(s, 'goat') });
    expect('R17-2:it-is-said-ahead-as-a-change-of-moving-and-nobody-else-steps-higher', me(s).markedFor > 0 && near(s.players.OLBeta.attributes.step_height, .6) && s.players.OLBeta.markedFor === 0,
      { markedFor: me(s).markedFor, other: s.players.OLBeta.attributes.step_height, otherMarked: s.players.OLBeta.markedFor });
    await sleep(6000); s = await request('snapshot');
    expect('R17-3:six-seconds-on-their-step-is-their-own-again-and-their-game-knows', near(me(s).attributes.step_height, .6) && game()?.ours === false, { now: me(s).attributes.step_height, game: game() });
    // Whoever leaves while it lasts comes back with their own step.
    await request('case', { role: 'r17-stride-leaves' }); await place(.5, 4.5); await feat('ibex', 'on_sneak tell holder.do-stride-1-30'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); const before = me(await request('snapshot')).attributes.step_height;
    await A.leave(); await sleep(400); await A.join(); await sleep(900); s = await request('snapshot');
    expect('R17-4:whoever-leaves-while-it-lasts-comes-back-with-their-own-step', near(before, 1.1) && near(me(s).attributes.step_height, .6), { before, back: me(s).attributes.step_height });
    // A creature the holder struck steps higher for a while, and then as it did.
    await request('case', { role: 'r17-stride-cow' }); await place(.5, 4.5); const cow = await cowAt({ x: 2.5 }); await feat('drover', 'on_strike tell target.do-stride-1-6'); await sleep(900);
    const calf = (await request('snapshot')).mobs.cow.step; await A.attack(cow); await sleep(1200); s = await request('snapshot'); const high = s.mobs.cow.step, mine = me(s).attributes.step_height;
    await sleep(6000); s = await request('snapshot');
    expect('R17-5:a-struck-creature-steps-higher-for-a-while-and-then-as-it-did', near(calf, .6) && near(high, 1.1) && near(mine, .6) && near(s.mobs.cow.step, .6), { calf, high, mine, after: s.mobs.cow.step });
  });
  await scenario('r17-hush', async () => {
    // The sculk sensor's own state, as the server has it: inactive, active for a second and a half after it heard something, then cooling down.
    const phase = async (x = 3, y = 64) => /sculk_sensor_phase=(\w+)/.exec((await request('look', { x, y, z: 0 })).notes.look)?.[1] ?? null;
    const quiet = async (x = 3, y = 64) => { for (let i = 0; i < 40 && await phase(x, y) !== 'inactive'; i++) await sleep(150); return phase(x, y); };
    const hears = async (x = 3, y = 64) => { const seen = []; for (let i = 0; i < 5; i++) { await sleep(150); seen.push(await phase(x, y)); } return seen; };
    // Corrected 2026-12-28 after the first run (a mistake of this script; the plugin is unchanged): this client is told a sound by its number, not its name, so a search for
    // "wool" found nothing. The number is the one this client's data has for the sound, less one: so the bench's own sound arrived in that run (1838 for 1839, the trapdoor that opens).
    const WOOL = JSON.stringify({ soundId: require(path.join(modules, 'minecraft-data'))('26.1').soundsByName['block.wool.place'].id - 1 });
    const wool = (p, from) => p.notes.slice(from).filter(n => n[3] === WOOL && n[1] === .6).length;
    await place(.5, 6.5); await request('state', { health: 20 }); await request('state', { player: 'OLBeta', health: 20 }); await feat('hushed', 'on_sneak tell holder.do-hush-6'); await sleep(900);
    await request('at', { x: 3, y: 64, z: 0, data: 'minecraft:sculk_sensor' }); await sleep(400); const still = await quiet();
    // First without it: the sensor three blocks off hears the holder being hurt. Without this the checks below would show nothing.
    await request('hurt', { type: 'generic', amount: 1 }); const loud = await hears();
    expect('R17-10:sculk-hears-a-player-being-hurt', still === 'inactive' && loud.includes('active'), { still, loud });
    await quiet(); const tonesA = A.notes.length, tonesB = B.notes.length; const began = Date.now(); await A.sneak(true); await A.sneak(false); await sleep(500);
    let s = await request('snapshot'); const health = me(s).health; await request('hurt', { type: 'generic', amount: 1 }); const hushed = await hears(); s = await request('snapshot');
    expect('R17-11:a-hushed-holder-is-hurt-as-always-and-sculk-does-not-hear-it', hushed.every(p => p === 'inactive') && me(s).health < health && rests(s, 'hushed'), { hushed, health: [health, me(s).health], rests: rests(s, 'hushed') });
    expect('R17-12:its-beginning-is-shown-and-sounded-to-whoever-is-near', wool(A, tonesA) >= 1 && wool(B, tonesB) >= 1, { holder: wool(A, tonesA), other: wool(B, tonesB) });
    await request('hurt', { player: 'OLBeta', type: 'generic', amount: 1 }); const other = await hears();
    expect('R17-13:whoever-else-is-near-is-heard-as-always', other.includes('active'), { other });
    await quiet(); await sleep(Math.max(0, 7000 - (Date.now() - began))); await request('hurt', { type: 'generic', amount: 1 }); const again = await hears();
    expect('R17-14:six-seconds-on-the-holder-is-heard-again', again.includes('active'), { again, after: Date.now() - began });
    // Sculk also feels a step on itself, which it is told of by another way than what it hears. The sensor lies in the floor and the holder walks across it.
    await request('case', { role: 'r17-hush-walk' }); await place(.5, 30.5); await feat('tread', 'on_sneak tell holder.do-hush-10'); await sleep(900);
    await request('at', { x: 3, y: 63, z: 0, data: 'minecraft:sculk_sensor' }); await sleep(400); const first = await quiet(3, 63);
    await A.walk(4); const felt = await phase(3, 63); await quiet(3, 63);
    await A.sneak(true); await A.sneak(false); await sleep(500); await A.walk(-4); const unfelt = [await phase(3, 63), ...await hears(3, 63)]; s = await request('snapshot');
    expect('R17-15:a-walk-across-sculk-is-felt-and-heard-and-a-hushed-walk-is-neither', first === 'inactive' && felt !== 'inactive' && felt !== null && unfelt.every(p => p === 'inactive') && rests(s, 'tread') && near(me(s).x, .5),
      { first, felt, unfelt, x: me(s).x, rests: rests(s, 'tread') });
    // Worn: for as long as it is worn, and heard again when it is taken off.
    await request('case', { role: 'r17-hush-worn' }); await place(.5, 30.5); await request('state', { health: 20 }); await request('at', { x: 3, y: 64, z: 0, data: 'minecraft:sculk_sensor' });
    await feat('slippers', 'on_worn tell holder.do-hush-5', { slot: 'FEET' }); await sleep(1500); await quiet();
    await request('hurt', { type: 'generic', amount: 1 }); const worn = await hears(); await sleep(7000); await request('hurt', { type: 'generic', amount: 1 }); const still2 = await hears();
    await request('clear', { slot: 'FEET' }); await sleep(1200); await request('hurt', { type: 'generic', amount: 1 }); const bare = await hears();
    expect('R17-16:worn-it-lasts-as-long-as-it-is-worn-and-no-longer', worn.every(p => p === 'inactive') && still2.every(p => p === 'inactive') && bare.includes('active'), { worn, later: still2, bare });
  });
  await scenario('r17-bench', async () => {
    await place(.5, 30.5); await feat('loom', 'on_block_inspect tell holder.do-bench-loom'); await sleep(900);
    A.window = null; B.window = null; const tones = A.notes.length; await A.click(2, 63, 0); await sleep(600); let s = await request('snapshot');
    expect('R17-20:a-click-with-the-item-opens-a-loom-before-the-holder-alone', me(s).open === 'LOOM' && A.window !== null && s.players.OLBeta.open === 'CRAFTING' && B.window === null && rests(s, 'loom'),
      { open: me(s).open, shown: A.window?.type ?? null, other: s.players.OLBeta.open, otherShown: B.window?.type ?? null, rests: rests(s, 'loom'), sounds: A.notes.slice(tones).map(n => n[3]) });
    await A.close(); await sleep(300); s = await request('snapshot');
    expect('R17-21:closed-it-is-closed', me(s).open === 'CRAFTING', { open: me(s).open });
    // A workbench: what is laid on it stays while the holder walks ten blocks, which no bench that stands somewhere allows, and comes back to them when it closes.
    await request('case', { role: 'r17-bench-walk' }); await place(.5, 30.5); await feat('table', 'on_block_inspect tell holder.do-bench-workbench'); await sleep(900);
    A.window = null; await A.click(2, 63, 0); await sleep(600); const opened = me(await request('snapshot')).open; await request('grid', { type: 'STICK', amount: 3 });
    await A.walk(10); s = await request('snapshot'); const far = { open: me(s).open, x: me(s).x, sticks: has(s, 'OLAlpha', 'STICK') };
    await A.close(); await sleep(400); s = await request('snapshot');
    expect('R17-22:a-workbench-goes-along-with-the-holder', opened === 'WORKBENCH' && far.open === 'WORKBENCH' && near(far.x, 10.5) && far.sticks === 0, { opened, far });
    expect('R17-23:what-lay-on-it-comes-back-to-them-when-it-closes', me(s).open === 'CRAFTING' && has(s, 'OLAlpha', 'STICK') === 3 && has(s, 'ground', 'STICK') === 0, { open: me(s).open, carried: has(s, 'OLAlpha', 'STICK'), ground: has(s, 'ground', 'STICK') });
    // Never by itself: the same act in an ability that answers a sneak does nothing and costs nothing.
    await request('case', { role: 'r17-bench-unasked' }); await place(.5, 30.5); await feat('pushy', 'on_sneak tell holder.do-bench-loom'); await sleep(900);
    A.window = null; await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot');
    expect('R17-24:it-never-opens-by-itself', me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'pushy'), { open: me(s).open, shown: A.window?.type ?? null, rests: rests(s, 'pushy') });
    // A click on a block that opens something of its own opens that, and the bench neither takes its place nor costs anything.
    await request('case', { role: 'r17-bench-chest' }); await place(.5, 30.5); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:chest' }); await feat('polite', 'on_block_inspect tell holder.do-bench-loom'); await sleep(900);
    await A.click(2, 64, 0); await sleep(600); s = await request('snapshot'); const chest = { open: me(s).open, rests: rests(s, 'polite') }; await A.close(); await sleep(300);
    expect('R17-25:a-chest-that-was-clicked-opens-and-no-bench-over-it', chest.open === 'CHEST' && !chest.rests, chest);
    // Whoever is denied the act: nothing opens and nothing is paid.
    await request('case', { role: 'r17-bench-barred' }); await place(.5, 30.5); await feat('barred-bench', 'on_block_inspect tell holder.do-bench-loom'); await request('permit', { node: 'obtuseloot.verb.bench', value: 'false' }); await sleep(1200);
    A.window = null; await A.click(2, 63, 0); await sleep(600); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.bench', value: 'true' });
    expect('R17-26:whoever-is-denied-the-act-gets-no-bench', me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'barred-bench'), { open: me(s).open, rests: rests(s, 'barred-bench') });
  });
  // Round 17, after its review (2026-12-28). Each check here was added after a review found the fault it is about, and was first
  // run on the build from before the fixes, where it has to fail; R17-47 and R17-48 are the exception, said at each.
  await scenario('r17-reviewed', async () => {
    const data = require(path.join(modules, 'minecraft-data'))('26.1');
    const sound = name => JSON.stringify({ soundId: data.soundsByName[name].id - 1 });
    const heard = (p, from, name, pitch) => p.notes.slice(from).filter(n => n[3] === sound(name) && n[1] === pitch).length;
    const block = async (x, y) => (await request('look', { x, y, z: 0 })).notes.look;
    const phase = async (x = 3, y = 64) => /sculk_sensor_phase=(\w+)/.exec(await block(x, y))?.[1] ?? null;
    const quiet = async (x = 3, y = 64) => { for (let i = 0; i < 40 && await phase(x, y) !== 'inactive'; i++) await sleep(150); return phase(x, y); };
    const hears = async (x = 3, y = 64, looks = 8) => { const seen = []; for (let i = 0; i < looks; i++) { await sleep(150); seen.push(await phase(x, y)); } return seen; };
    // R17-30: a lever stands where the holder clicks. The click throws the lever; it did not ask for a bench.
    await place(.5, 30.5); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:lever[face=floor,facing=north,powered=false]' }); await feat('lever', 'on_block_inspect tell holder.do-bench-loom'); await sleep(900);
    A.window = null; await A.click(2, 64, 0); await sleep(600); let s = await request('snapshot'); const lever = await block(2, 64);
    expect('R17-30:a-click-that-throws-a-lever-opens-no-bench', /powered=true/.test(lever) && me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'lever'), { lever, open: me(s).open, rests: rests(s, 'lever') });
    // R17-31 and R17-32: a torch in the other hand. The click that places it opens no bench; the same click again, where no torch can go any more, opens one.
    await request('case', { role: 'r17-bench-torch' }); await place(.5, 30.5); await feat('miner', 'on_block_inspect tell holder.do-bench-workbench'); await request('offhand', { type: 'TORCH', amount: 4 }); await sleep(900);
    // As a player's own game sends it: the click for the one hand and, since that did nothing, at once the click for the other.
    const both = async () => { for (const hand of ['main_hand', 'off_hand']) A.client.write('block_place', { hand, location: { x: 2, y: 63, z: 0 }, direction: 1, cursorX: .5, cursorY: 1, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++A.sequence }); await sleep(900); };
    A.window = null; await both(); s = await request('snapshot'); const torch = await block(2, 64);
    expect('R17-31:a-click-that-places-what-the-other-hand-holds-opens-no-bench', /torch/.test(torch) && has(s, 'OLAlpha', 'TORCH') === 3 && me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'miner'),
      { torch, torches: has(s, 'OLAlpha', 'TORCH'), open: me(s).open, rests: rests(s, 'miner') });
    await both(); s = await request('snapshot');
    expect('R17-32:the-same-click-where-no-torch-can-go-opens-one', has(s, 'OLAlpha', 'TORCH') === 3 && me(s).open === 'WORKBENCH' && rests(s, 'miner'), { torches: has(s, 'OLAlpha', 'TORCH'), open: me(s).open, rests: rests(s, 'miner') });
    await A.close(); await sleep(300);
    // R17-33: another plugin lets the holder open no screen. Nothing opens, and nothing is shown or sounded as if it had.
    await request('case', { role: 'r17-bench-refused' }); await place(.5, 30.5); await feat('refused', 'on_block_inspect tell holder.do-bench-loom'); await request('refuse'); await sleep(900);
    A.window = null; let tones = A.notes.length; await A.click(2, 63, 0); await sleep(700); s = await request('snapshot'); await request('refuse', { on: false });
    // Changed 2026-12-28 after the second review, before its next run: it also asks that the item rests, as every run so far recorded.
    // Whether a screen will be let open cannot be asked without opening it, so a refused one costs the rest; this keeps that choice in sight.
    expect('R17-33:a-bench-another-plugin-refused-is-not-shown-or-sounded-as-opened', me(s).open === 'CRAFTING' && A.window === null && heard(A, tones, 'block.wooden_trapdoor.open', 1.2) === 0 && rests(s, 'refused'),
      { open: me(s).open, sounded: heard(A, tones, 'block.wooden_trapdoor.open', 1.2), rests: rests(s, 'refused') });
    // R17-34: a grindstone stays where it was opened: five blocks on it is open, ten blocks on it has closed.
    await request('case', { role: 'r17-bench-grindstone' }); await place(.5, 30.5); await feat('whet', 'on_block_inspect tell holder.do-bench-grindstone'); await sleep(900);
    await A.click(2, 63, 0); await sleep(600); const ground = me(await request('snapshot')).open; await A.walk(5); const near5 = me(await request('snapshot')).open; await A.walk(5); s = await request('snapshot');
    expect('R17-34:a-grindstone-stays-where-it-was-opened', ground === 'GRINDSTONE' && near5 === 'GRINDSTONE' && me(s).open === 'CRAFTING' && near(me(s).x, 10.5), { opened: ground, fiveOn: near5, tenOn: me(s).open, x: me(s).x });
    // R17-35: an ability that names two benches opens the first and rests as long as one that names one.
    await request('case', { role: 'r17-bench-twice' }); await place(.5, 30.5); await feat('one', 'on_block_inspect tell holder.do-bench-stonecutter'); await sleep(900);
    await A.click(2, 63, 0); await sleep(600); s = await request('snapshot'); const single = { open: me(s).open, rest: s.items.one.readyAt - s.tick }; await A.close(); await sleep(300);
    await request('case', { role: 'r17-bench-twice-2' }); await place(.5, 30.5); await feat('two', 'on_block_inspect tell holder.do-bench-stonecutter + holder.do-bench-loom'); await sleep(900);
    await A.click(2, 63, 0); await sleep(600); s = await request('snapshot'); const double = { open: me(s).open, rest: s.items.two.readyAt - s.tick }; await A.close(); await sleep(300);
    expect('R17-35:two-benches-in-one-ability-open-one-and-cost-one', single.open === 'STONECUTTER' && double.open === 'STONECUTTER' && single.rest > 50 && Math.abs(double.rest - single.rest) <= 30, { single, double });
    // R17-36: whoever crouches steps as they always did, and strides again when they stand up.
    await request('case', { role: 'r17-stride-crouch' }); await place(.5, 4.5); await feat('edge', 'on_sneak tell holder.do-stride-2-20'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); const up = me(await request('snapshot')).attributes.step_height;
    await A.sneak(true); await sleep(300); const crouched = me(await request('snapshot')).attributes.step_height; await sleep(1500); const still = me(await request('snapshot')).attributes.step_height;
    await A.sneak(false); await sleep(1200); s = await request('snapshot');
    expect('R17-36:whoever-crouches-steps-as-they-always-did-and-strides-again-standing', near(up, 2.1) && near(crouched, .6) && near(still, .6) && near(me(s).attributes.step_height, 2.1), { up, crouched, still, standing: me(s).attributes.step_height });
    // R17-37: nothing that hunts players is helped over a wall. A struck zombie steps as it did, and the item has not rested.
    await request('case', { role: 'r17-stride-zombie' }); await place(.5, 4.5); const zombie = (await request('mob', { type: 'ZOMBIE', name: 'zombie', x: 2.5, health: 100 })).notes['mob:zombie'];
    await feat('herder', 'on_strike tell target.do-stride-2-10'); await sleep(900); await A.attack(zombie); await sleep(1200); s = await request('snapshot');
    expect('R17-37:a-struck-zombie-steps-no-higher', near(s.mobs.zombie.step, .6) && s.mobs.zombie.health < 100 && !rests(s, 'herder'), { step: s.mobs.zombie.step, health: s.mobs.zombie.health, rests: rests(s, 'herder') });
    // R17-38 and R17-39: what a hushed holder lets fall. First the test of the test: sculk hears a dropped stick land.
    await request('case', { role: 'r17-hush-drop' }); await place(.5, 30.5); await request('at', { x: 3, y: 64, z: 0, data: 'minecraft:sculk_sensor' }); await feat('dropper', 'on_sneak tell holder.do-hush-10'); await sleep(900);
    await quiet(); await request('drop', { type: 'STICK' }); const landed = await hears();
    expect('R17-38:sculk-hears-what-a-player-lets-fall', landed.includes('active'), { landed });
    // Corrected 2026-12-28 after its fourth run (a mistake of this script; the plugin is unchanged): the stick of the check before was left
    // lying, and in one run of four the sensor was active a moment after the hushed drop, too soon for that stick to have landed and at
    // about the time the holder began to crouch, when they were not hushed yet. The run did not record where the sticks lay, so what stirred
    // it is not shown. The likely cause, from the game's code: a thing lying on a sensor steps on it again every fourth tick (ItemEntity.tick
    // moves a resting item then, and Entity.move tells the block under it), and the first stick, let fall by somebody who was heard then,
    // lay on it. That stick is not what the hush is about. The hushed drop now has a ground of its own.
    await request('case', { role: 'r17-hush-drop-2' }); await place(.5, 30.5); await request('at', { x: 3, y: 64, z: 0, data: 'minecraft:sculk_sensor' }); await feat('dropper-2', 'on_sneak tell holder.do-hush-10'); await sleep(900);
    await quiet(); await A.sneak(true); await A.sneak(false); await sleep(500); const ready = await phase(); await request('drop', { type: 'STICK' }); const unheard = await hears(); s = await request('snapshot');
    expect('R17-39:what-a-hushed-holder-lets-fall-is-not-heard', ready === 'inactive' && unheard.every(p => p === 'inactive') && has(s, 'ground', 'STICK') === 1, { ready, unheard, sticks: has(s, 'ground', 'STICK') });
    // R17-40: the game's telling of what a hushed holder does is called off for nobody else: other plugins hear of it as always.
    await request('case', { role: 'r17-hush-told' }); await place(.5, 30.5); await request('state', { health: 20 }); await request('at', { x: 3, y: 64, z: 0, data: 'minecraft:sculk_sensor' }); await feat('polite-hush', 'on_sneak tell holder.do-hush-5'); await sleep(900);
    await quiet(); await A.sneak(true); await A.sneak(false); await sleep(500); await request('hurt', { type: 'generic', amount: 1 }); const hushed = await hears(3, 64, 5); s = await request('snapshot');
    expect('R17-40:nothing-is-called-off-for-anybody-but-sculk-and-wardens', hushed.every(p => p === 'inactive') && s.silenced === 0, { hushed, silenced: s.silenced });
    // R17-41 to R17-44: after the second review (2026-12-28), written before their first run; each is first run on the build from before
    // those fixes and has to fail there.
    // R17-41: crouching with the item in hand, a click on a chest is for the item, as the game itself has it: the chest stays shut and
    // the bench opens. Before, every block that answers clicks at all took the click, whether the game let it answer or not.
    await request('case', { role: 'r17-bench-crouch' }); await place(.5, 30.5); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:chest' }); await feat('crouch', 'on_block_inspect tell holder.do-bench-loom'); await sleep(900);
    await A.sneak(true); await A.click(2, 64, 0); await sleep(600); s = await request('snapshot'); const crouching = { open: me(s).open, rests: rests(s, 'crouch') }; if (A.window) await A.close(); await A.sneak(false); await sleep(300);
    expect('R17-41:crouching-a-click-on-a-chest-is-the-items-and-opens-the-bench', crouching.open === 'LOOM' && crouching.rests, crouching);
    // R17-42: a fishing rod in the other hand. The click casts it, which uses nothing up and wears nothing; it opens no bench.
    // As a player's own game sends it: for each hand the click on the block and, since that did nothing, the use of what the hand holds.
    await request('case', { role: 'r17-bench-rod' }); await place(.5, 30.5); await feat('angler', 'on_block_inspect tell holder.do-bench-workbench'); await request('offhand', { type: 'FISHING_ROD' }); await sleep(900);
    A.window = null;
    for (const hand of ['main_hand', 'off_hand']) {
      A.client.write('block_place', { hand, location: { x: 2, y: 63, z: 0 }, direction: 1, cursorX: .5, cursorY: 1, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++A.sequence });
      A.client.write('use_item', { hand, sequence: ++A.sequence, rotation: { x: 0, y: 0 } });
    }
    await sleep(900); s = await request('snapshot');
    expect('R17-42:a-click-that-casts-the-rod-in-the-other-hand-opens-no-bench', me(s).hook === true && me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'angler'), { hook: me(s).hook, open: me(s).open, rests: rests(s, 'angler') });
    if (A.window) await A.close(); await sleep(300);
    // R17-43: a stride is done to no player but its holder. The other player is struck, and steps as they did.
    await request('case', { role: 'r17-stride-other' }); await place(.5, 2.5); await request('state', { player: 'OLBeta', health: 20 }); await feat('shover', 'on_strike tell target.do-stride-2-10'); await sleep(900);
    await A.attack(B.entityId); await sleep(700); s = await request('snapshot');
    expect('R17-43:a-struck-player-is-given-no-stride', near(s.players.OLBeta.attributes.step_height, .6) && s.players.OLBeta.health < 20 && !rests(s, 'shover'),
      { step: s.players.OLBeta.attributes.step_height, health: s.players.OLBeta.health, rests: rests(s, 'shover') });
    // R17-44: a crouch while a stride lasts is no end of it and is sounded to nobody. The other player hears it begin, which shows that
    // they would hear the rest, and then hears nothing through three crouches.
    await request('case', { role: 'r17-stride-taps' }); await place(.5, 4.5); await feat('tapper', 'on_sneak tell holder.do-stride-2-20'); await sleep(900);
    tones = B.notes.length; await A.sneak(true); await A.sneak(false); await sleep(1200); const begun = heard(B, tones, 'entity.horse.step', 1.3), strode = me(await request('snapshot')).attributes.step_height;
    tones = B.notes.length; for (let tap = 0; tap < 3; tap++) { await A.sneak(true); await A.sneak(false); } await sleep(900); s = await request('snapshot');
    const taps = { begun, strode, back: heard(B, tones, 'entity.horse.land', .9), again: heard(B, tones, 'entity.horse.step', 1.3), after: me(s).attributes.step_height };
    expect('R17-44:a-crouch-during-a-stride-is-sounded-to-nobody', begun === 1 && near(strode, 2.1) && taps.back === 0 && taps.again === 0 && near(taps.after, 2.1), taps);
    // R17-47 and R17-48: a warden. New with the fixes and written before its first run; no control, because the build before heard nothing
    // of a hushed player at all (R17-48 has since been made to ask that the sound was offered to the warden and called off, which the
    // build before never did). What it shows is that the narrower way still reaches a warden, which hears from its head and stands in
    // no block of sculk. Ten blocks off, which is further than a warden smells.
    // Corrected 2026-12-28 after its first runs (a mistake of this script; the plugin is unchanged): the hush of the check before ran for
    // ten seconds and a new case does not end one, so the holder was still hushed here and the warden rightly heard nothing: the probe
    // showed the sound offered to the warden at its head and called off. The hush before is now five seconds, and this waits it out.
    // Corrected 2026-12-28 once more (a mistake of this script; the plugin is unchanged): these four checks asked that the sound be
    // offered in the very block the warden was made in. A warden that minds its surroundings may take a step in the second and a half
    // before the hurt, and once in some ten runs it did (a control run on an older build: offered at 9,66,0, called off, anger nothing,
    // and counted as failed). Where the warden stands is not what is asked; the block beside is as good.
    await request('case', { role: 'r17-hush-warden' }); await place(.5, 30.5); await request('state', { health: 20 }); await sleep(5500); await request('mob', { type: 'WARDEN', name: 'warden', x: 10.5, aware: true }); await sleep(1500);
    const calm = (await request('snapshot')).mobs.warden.anger; await request('hurt', { type: 'generic', amount: 1 }); await sleep(2000); const roused = (await request('snapshot')).mobs.warden.anger;
    const loud = (await request('snapshot')).offered;
    expect('R17-47:a-warden-hears-a-player-being-hurt', calm === 0 && roused > 0 && loud.some(o => /^entity_damage by OLAlpha at (9|10|11),6\d,(-1|0|1) /.test(o) && !/called off$/.test(o)), { calm, roused, offered: loud });
    await request('case', { role: 'r17-hush-warden-2' }); await place(.5, 30.5); await request('state', { health: 20 }); await feat('tiptoe', 'on_sneak tell holder.do-hush-10'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(500); await request('mob', { type: 'WARDEN', name: 'warden', x: 10.5, aware: true }); await sleep(1500);
    const before = (await request('snapshot')).mobs.warden.anger; await request('hurt', { type: 'generic', amount: 1 }); await sleep(2000); s = await request('snapshot');
    expect('R17-48:a-warden-does-not-hear-a-hushed-holder-being-hurt', before === 0 && s.mobs.warden.anger === 0 && me(s).health < 20 && s.offered.some(o => /^entity_damage by OLAlpha at (9|10|11),6\d,(-1|0|1) .*called off$/.test(o)),
      { before, after: s.mobs.warden.anger, health: me(s).health, offered: s.offered });
    // R17-45 and R17-49 to R17-52: after the third review (2026-12-28), written before their first run. R17-45 and R17-52 are for what
    // that review found and are first run on the build from before its fixes, where they have to fail. R17-50 and R17-51 are for two
    // fixes of the second review that no check held (a warden smaller than usual, a crouch another plugin calls off); the build from
    // before those fixes is the one from before the second review, and they have to fail there.
    // R17-49 and R17-50: a warden at half its size. It hears from where its head was when it was made, which is now above it, so nothing
    // of it stands in the block the game names. First the test: unhushed, it hears. The hush of R17-48 is waited out as above.
    await request('case', { role: 'r17-hush-small-warden' }); await place(.5, 30.5); await request('state', { health: 20 }); await sleep(7000); await request('mob', { type: 'WARDEN', name: 'warden', x: 10.5, aware: true, scale: .5 }); await sleep(1500);
    const smallCalm = (await request('snapshot')).mobs.warden.anger; await request('hurt', { type: 'generic', amount: 1 }); await sleep(2000); s = await request('snapshot');
    expect('R17-49:a-warden-at-half-its-size-hears-a-player-being-hurt', smallCalm === 0 && s.mobs.warden.anger > 0 && s.offered.some(o => /^entity_damage by OLAlpha at (9|10|11),6\d,(-1|0|1) /.test(o) && !/called off$/.test(o)),
      { calm: smallCalm, roused: s.mobs.warden.anger, offered: s.offered });
    await request('case', { role: 'r17-hush-small-warden-2' }); await place(.5, 30.5); await request('state', { health: 20 }); await feat('tiptoe2', 'on_sneak tell holder.do-hush-10'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(500); await request('mob', { type: 'WARDEN', name: 'warden', x: 10.5, aware: true, scale: .5 }); await sleep(1500);
    const smallBefore = (await request('snapshot')).mobs.warden.anger; await request('hurt', { type: 'generic', amount: 1 }); await sleep(2000); s = await request('snapshot');
    expect('R17-50:a-warden-at-half-its-size-does-not-hear-a-hushed-holder', smallBefore === 0 && s.mobs.warden.anger === 0 && me(s).health < 20 && s.offered.some(o => /^entity_damage by OLAlpha at (9|10|11),6\d,(-1|0|1) .*called off$/.test(o)),
      { before: smallBefore, after: s.mobs.warden.anger, health: me(s).health, offered: s.offered });
    // R17-45: a click on one's own wolf tells it to sit, and that is all the click is for. First the test: a clicked cow opens the bench.
    await request('case', { role: 'r17-bench-cow' }); await place(.5, 30.5); const calf = await cowAt({ x: 2.5 }); await feat('petter', 'on_entity_inspect tell holder.do-bench-loom'); await sleep(900);
    A.window = null; await A.touch(calf); await sleep(700); const overCow = me(await request('snapshot')).open; if (A.window) await A.close(); await sleep(300);
    await request('case', { role: 'r17-bench-pet' }); await place(.5, 30.5); const pet = (await request('mob', { type: 'WOLF', name: 'pet', owned: true, aware: true, x: 2.5 })).notes['mob:pet'];
    await feat('petter2', 'on_entity_inspect tell holder.do-bench-loom'); await sleep(900); const stood = (await request('snapshot')).mobs.pet.sitting;
    A.window = null; await A.touch(pet); await sleep(900); s = await request('snapshot');
    expect('R17-45:a-click-that-seats-ones-own-wolf-opens-no-bench', overCow === 'LOOM' && stood === false && s.mobs.pet.sitting === true && me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'petter2'),
      { overCow, stood, sitting: s.mobs.pet.sitting, open: me(s).open, rests: rests(s, 'petter2') });
    if (A.window) await A.close();
    // R17-52: a wolf that is after nobody is struck. It turns on whoever struck it only after the blow, when the stride is already its
    // own; from the moment it takes a player for its mark it strides no more. (Written before its first run. As first written, the same
    // day, it asked that the wolf be refused the stride outright, for being a creature the game gives a measure of harm. That rule was
    // dropped before this check ever passed or failed for the right reason: the first run on the new build showed that this server
    // gives a cow the same measure (R17-5 failed), so the plugin now ends the stride when the creature turns, and the check asks that.)
    await request('case', { role: 'r17-stride-wolf' }); await place(.5, 4.5); const wild = (await request('mob', { type: 'WOLF', name: 'wild', x: 2.5, health: 100, aware: true, difficulty: 'easy' })).notes['mob:wild'];
    await feat('houndsman', 'on_strike tell target.do-stride-2-10'); await sleep(900); await A.attack(wild); await sleep(1800); s = await request('snapshot');
    expect('R17-52:a-struck-wolf-that-turns-on-the-holder-strides-no-more', near(s.mobs.wild.step, .6) && s.mobs.wild.target === 'OLAlpha' && s.mobs.wild.health < 100 && rests(s, 'houndsman'),
      { step: s.mobs.wild.step, target: s.mobs.wild.target, health: s.mobs.wild.health, rests: rests(s, 'houndsman') });
    // R17-51: another plugin calls the crouch off (the probe does, as a lobby plugin would). The holder's own game crouches all the same
    // and holds them at an edge by the step it knows, so the step is their own for as long as their game says they crouch.
    await request('case', { role: 'r17-stride-crouch-called-off' }); await place(.5, 4.5); await feat('edge2', 'on_sneak tell holder.do-stride-2-20'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1200); const strode2 = me(await request('snapshot')).attributes.step_height;
    await request('upright', { on: true }); await A.sneak(true); await sleep(400); s = await request('snapshot'); const calledOff = { strode: strode2, sneaking: me(s).sneaking, step: me(s).attributes.step_height };
    await A.sneak(false); await request('upright', { on: false }); await sleep(1200); calledOff.standing = me(await request('snapshot')).attributes.step_height;
    expect('R17-51:a-crouch-another-plugin-calls-off-still-gives-the-holder-their-own-step', near(calledOff.strode, 2.1) && calledOff.sneaking === false && near(calledOff.step, .6) && near(calledOff.standing, 2.1), calledOff);
    // R17-53 and R17-54: after a fourth review (2026-12-28), written before their first run; each is first run on the build before its
    // fix and has to fail there.
    // R17-53: a cow that follows the wheat in the holder's other hand is after nobody, though the game announces it as it announces a
    // wolf that turns on somebody. Its stride lasts. The build before took it away at the first step toward the wheat.
    await request('case', { role: 'r17-stride-tempted' }); await place(.5, 30.5); const herd = await cowAt({ x: 2.5, aware: true }); await feat('drover', 'on_entity_inspect tell target.do-stride-1-20');
    await request('offhand', { type: 'WHEAT', amount: 8 }); await sleep(900); const tempted = { before: (await request('snapshot')).mobs.cow.step }; await A.touch(herd); await sleep(2500);
    s = await request('snapshot'); tempted.after = s.mobs.cow.step; tempted.x = s.mobs.cow.x; tempted.rests = rests(s, 'drover');
    expect('R17-53:a-cow-that-follows-wheat-keeps-its-stride', near(tempted.before, .6) && near(tempted.after, 1.1) && tempted.rests, tempted);
    // R17-54: a cow on the holder's lead, the holder crouching with the bench item in one hand and a lead in the other, and a click on a
    // fence post: the cow is tied to the post, and that is what the click was for. Nothing else shows it a tick later: the lead is in the
    // hand as before and the post is the post. Sent as a player's game sends it, for each hand the click and then the use of what it holds.
    await request('case', { role: 'r17-bench-lead' }); await place(.5, 30.5); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:oak_fence' }); await cowAt({ x: 1.5, z: 2.5, led: true });
    await feat('hitcher', 'on_block_inspect tell holder.do-bench-loom'); await request('offhand', { type: 'LEAD' }); await sleep(900); const led = (await request('snapshot')).mobs.cow.leash;
    await A.sneak(true); A.window = null;
    for (const hand of ['main_hand', 'off_hand']) {
      A.client.write('block_place', { hand, location: { x: 2, y: 64, z: 0 }, direction: 4, cursorX: 0, cursorY: .5, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++A.sequence });
      A.client.write('use_item', { hand, sequence: ++A.sequence, rotation: { x: 0, y: 0 } });
    }
    await sleep(900); s = await request('snapshot'); const hitched = { led, tied: s.mobs.cow.leash, open: me(s).open, rests: rests(s, 'hitcher') }; if (A.window) await A.close(); await A.sneak(false);
    expect('R17-54:a-click-that-ties-a-led-cow-to-a-fence-post-opens-no-bench', hitched.led === 'PLAYER' && hitched.tied === 'LEASH_KNOT' && hitched.open === 'CRAFTING' && !hitched.rests, hitched);
    await request('case', { role: 'r17-done' });
  });
  // ---- round 18: a view from further back, a creature's health as a bar, fires put out. R18-1 to R18-10, added 2026-12-28 before their first run (README). ----
  await scenario('r18-vantage', async () => {
    // The game's own measure of where a player's view from behind stands is four blocks, and their game is told of every change to it.
    await request('case', { role: 'r18-vantage' }); await place(.5, 30.5); let s = await request('snapshot'); const own = me(s).attributes.camera_distance;
    const fromA = A.measured.length; await feat('nest', 'on_worn tell holder.do-vantage-4-60', { slot: 'HEAD' }); await sleep(1500); s = await request('snapshot');
    const worn = { view: me(s).attributes.camera_distance, other: s.players.OLBeta.attributes.camera_distance, weight: me(s).attributes.gravity }, heard = measuredAs(A, A.entityId, 'view', fromA);
    expect('R18-1:worn-their-view-from-behind-stands-four-blocks-further-back-and-theirs-alone', near(own, 4) && near(worn.view, 8) && near(worn.other, 4) && near(worn.weight, .08) && new Set(heard).size >= 5 && rises(heard) && near(heard.at(-1), 4), { own, worn, heard });
    // One that runs out and stands further back has its way for its time, and what is worn is still there afterwards. A nearer one is not begun and costs nothing.
    await feat('far', 'on_sneak tell holder.do-vantage-10-10'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(1500); s = await request('snapshot');
    const during = me(s).attributes.camera_distance, cost = rests(s, 'far'); await sleep(10500); s = await request('snapshot'); const later = me(s).attributes.camera_distance;
    expect('R18-2:a-further-one-has-its-way-for-its-time-and-what-is-worn-is-still-there-after', near(during, 14) && cost && near(later, 8), { during, cost, later });
    await feat('near', 'on_sneak tell holder.do-vantage-2-10'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(1200); s = await request('snapshot');
    expect('R18-3:a-nearer-one-is-not-begun-and-costs-nothing', near(me(s).attributes.camera_distance, 8) && !rests(s, 'near'), { view: me(s).attributes.camera_distance, rests: rests(s, 'near') });
    await request('clear', { slot: 'HEAD' }); await sleep(1500); s = await request('snapshot');
    expect('R18-4:taken-off-their-view-is-their-own-again', near(me(s).attributes.camera_distance, 4), { view: me(s).attributes.camera_distance });
    await request('case', { role: 'r18-vantage' });
  });
  await scenario('r18-gauge', async () => {
    // What a game is told of the bars at the top of its screen. Colours by number: 2 red, 3 green, 4 yellow. Green above half, yellow above a fifth, red below.
    const since = (p, from) => p.bars.slice(from), shown = (p, from) => since(p, from).filter(b => b.action === 0), gone = (p, from) => since(p, from).filter(b => b.action === 1);
    const fill = (p, from) => since(p, from).filter(b => b.action === 0 || b.action === 2).at(-1)?.health, hue = (p, from) => since(p, from).filter(b => b.action === 0 || b.action === 4).at(-1)?.color;
    const due = share => share > .5 ? 3 : share > .2 ? 4 : 2, about = (v, w) => Math.abs(v - w) < 1e-3;
    await request('case', { role: 'r18-gauge' }); await place(.5, 30.5); await feat('eye', 'on_strike tell target.do-gauge-10');
    // The bar appears with the blow: as full as the creature was before it or as it is after it, whichever the server had when the blow was answered.
    let id = await cowAt({ health: 10 }); await sleep(900); const fromA = A.bars.length, fromB = B.bars.length, struck = Date.now(); await A.attack(id); await sleep(600); let s = await request('snapshot');
    const first = shown(A, fromA), once = s.mobs.cow.health / 10, read = { fill: fill(A, fromA), hue: hue(A, fromA) };
    expect('R18-5:a-struck-creatures-health-stands-as-a-bar-at-the-top-of-the-holders-screen-and-theirs-alone', first.length === 1 && /cow/i.test(first[0].title) && (about(first[0].health, 1) || about(first[0].health, once)) && first[0].color === due(first[0].health) && first[0].dividers === 2
      && once < 1 && about(read.fill, once) && read.hue === due(once) && since(B, fromB).length === 0 && rests(s, 'eye'), { first, once, read, all: since(A, fromA), other: since(B, fromB), rests: rests(s, 'eye') });
    // Struck again while the item rests: nothing new is begun, and the same bar follows the creature down.
    await sleep(400); await A.attack(id); await sleep(600); s = await request('snapshot'); const twice = s.mobs.cow.health / 10, again = { fill: fill(A, fromA), hue: hue(A, fromA) };
    expect('R18-6:the-same-bar-follows-the-creatures-health', twice < once && shown(A, fromA).length === 1 && about(again.fill, twice) && again.hue === due(twice) && gone(A, fromA).length === 0, { once, twice, again, all: since(A, fromA) });
    // Its ten seconds are up: the bar goes, and the creature is as it was.
    await sleep(Math.max(0, struck + 11500 - Date.now())); s = await request('snapshot'); const over = gone(A, fromA);
    expect('R18-7:its-time-up-the-bar-goes', over.length === 1 && over[0].id === first[0]?.id && over[0].at - struck > 9000 && near(s.mobs.cow.health / 10, twice), { over, struck, health: s.mobs.cow.health });
    // A creature that dies of the blow: the bar is there, empties, stands a moment and goes.
    await request('case', { role: 'r18-gauge' }); await place(.5, 30.5); await feat('eye', 'on_strike tell target.do-gauge-60'); id = await cowAt({ health: 1 }); await sleep(900);
    const from = A.bars.length; await A.attack(id); await sleep(3500); s = await request('snapshot'); const died = since(A, from), emptied = died.find(b => b.action === 2 && b.health === 0), went = died.find(b => b.action === 1);
    expect('R18-8:a-creature-that-dies-empties-its-bar-which-stands-a-moment-and-goes', s.mobs.cow?.valid === false && shown(A, from).length === 1 && !!emptied && !!went && went.at - emptied.at > 1000 && went.at - emptied.at < 2500, { died, cow: s.mobs.cow ?? null });
    await request('case', { role: 'r18-gauge' });
  });
  await scenario('r18-douse', async () => {
    // Fires that do not go out by themselves: on netherrack, and soul fire on soul soil. The holder stands at block 24; the fourth fire is five blocks off.
    const look = async (x, y, z) => (await request('look', { x, y, z })).notes.look, fires = async () => [await look(22, 65, 0), await look(27, 65, 0), await look(24, 65, 2), await look(29, 65, 0)];
    const hearth = async (x, z, soul = false) => { await request('at', { x, y: 64, z, data: soul ? 'minecraft:soul_soil' : 'minecraft:netherrack' }); await request('at', { x, y: 65, z, data: soul ? 'minecraft:soul_fire' : 'minecraft:fire' }); };
    await request('case', { role: 'r18-douse' }); await place(24.5, -4.5);
    await hearth(22, 0); await hearth(27, 0); await hearth(24, 2, true); await hearth(29, 0); await request('at', { x: 25, y: 64, z: -2, data: 'minecraft:campfire[lit=true]' });
    await feat('snuff', 'on_sneak tell holder.do-douse-3'); await sleep(900); const before = await fires();
    await A.sneak(true); await A.sneak(false); await sleep(900); let s = await request('snapshot'); const after = await fires(), camp = await look(25, 64, -2);
    expect('R18-9:fires-within-three-blocks-of-the-holder-go-out-and-none-further-off-and-no-campfire', before.every(b => /fire/.test(b)) && after.slice(0, 3).every(b => b === 'minecraft:air') && /minecraft:fire/.test(after[3]) && /lit=true/.test(camp) && rests(s, 'snuff'),
      { before, after, camp, rests: rests(s, 'snuff') });
    // Nothing burns within reach any more: another is not begun and costs nothing, and the fire further off burns on.
    await feat('again', 'on_sneak tell holder.do-douse-3'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const still = await look(29, 65, 0);
    expect('R18-10:where-nothing-burns-within-reach-nothing-is-done-or-spent', !rests(s, 'again') && /minecraft:fire/.test(still), { rests: rests(s, 'again'), still });
    for (const [x, z] of [[22, 0], [27, 0], [24, 2], [29, 0]]) for (const y of [65, 64]) await request('at', { x, y, z, data: 'minecraft:air' });
    await request('at', { x: 25, y: 64, z: -2, data: 'minecraft:air' }); await request('case', { role: 'r18-douse' });
  });
  // Round 18 after its second review (2026-12-28). R18-11 to R18-14 were added with the fixes and each was first run on the build before them, where it has to fail (README).
  await scenario('r18-reviewed', async () => {
    const look = async (x, y, z) => (await request('look', { x, y, z })).notes.look;
    const hearth = async x => { await request('at', { x, y: 64, z: 0, data: 'minecraft:netherrack' }); await request('at', { x, y: 65, z: 0, data: 'minecraft:fire' }); };
    // A fire put out is asked about as a block broken by the holder, once for each fire, and never as a fire placed: asked that way a claim plugin answers whether the holder may light one.
    await request('case', { role: 'r18-reviewed' }); await place(24.5, -4.5); await hearth(22); await hearth(27);
    await feat('snuff', 'on_sneak tell holder.do-douse-3'); await sleep(900); await request('watch'); await A.sneak(true); await A.sneak(false); await sleep(900);
    let s = await request('snapshot'); const asked = s.notes.watch[A.name] || {}, out = [await look(22, 65, 0), await look(27, 65, 0)];
    expect('R18-11:a-fire-put-out-is-asked-about-as-a-block-broken-and-not-as-a-fire-placed', asked['asked:break'] === 2 && !asked['asked:place'] && !asked['real:break'] && !asked['watcher:break'] && !asked['watcher-saw-question:break']
      && out.every(b => b === 'minecraft:air') && rests(s, 'snuff'), { asked, out, rests: rests(s, 'snuff') });
    // In adventure mode a hand breaks nothing, and neither does an ability: the fire burns on and nothing is spent. Back in survival it goes out.
    await request('case', { role: 'r18-reviewed' }); await place(24.5, -4.5); await hearth(22); await feat('tame', 'on_sneak tell holder.do-douse-3'); await request('mode', { mode: 'ADVENTURE' }); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const kept = await look(22, 65, 0), spent = rests(s, 'tame');
    await request('mode', { mode: 'SURVIVAL' }); await sleep(400); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const then = await look(22, 65, 0);
    expect('R18-12:in-adventure-mode-no-fire-is-put-out-and-nothing-is-spent', /minecraft:fire/.test(kept) && !spent && then === 'minecraft:air' && rests(s, 'tame'), { kept, spent, then, rests: rests(s, 'tame') });
    for (const x of [22, 27]) for (const y of [65, 64]) await request('at', { x, y, z: 0, data: 'minecraft:air' });
    // An ability that names a view twice sets the first and leaves the second: before, both were paid for and the second alone stood.
    await request('case', { role: 'r18-reviewed' }); await place(.5, 30.5); await feat('both', 'on_sneak tell holder.do-vantage-12-10 + holder.do-vantage-2-10'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(1800); s = await request('snapshot'); const view = me(s).attributes.camera_distance; await sleep(10500); s = await request('snapshot');
    expect('R18-13:an-ability-that-names-a-view-twice-sets-the-first', near(view, 16) && near(me(s).attributes.camera_distance, 4), { view, later: me(s).attributes.camera_distance });
    // And one that names a bar twice shows the first for its time: the bar still stands seven seconds on, where the second would have taken it down after five.
    await request('case', { role: 'r18-reviewed' }); await place(.5, 30.5); await feat('eyes', 'on_strike tell target.do-gauge-20 + target.do-gauge-5'); const id = await cowAt({ health: 40 }); await sleep(900);
    const from = A.bars.length; await A.attack(id); await sleep(7000); const bars = A.bars.slice(from);
    expect('R18-14:an-ability-that-names-a-bar-twice-shows-the-first-for-its-time', bars.filter(b => b.action === 0).length === 1 && bars.filter(b => b.action === 1).length === 0, { bars });
    // R18-15, added 2026-12-28 after the third review: an act that changes no block and only asks whose ground it is still works in adventure mode. A likeness is set down for a holder who is hurt.
    await request('case', { role: 'r18-reviewed' }); await place(.5, 30.5); await request('state', { health: 7 }); await feat('skin', 'on_hurt when holder.health below 8 tell holder.do-lure-8', { slot: 'CHEST' });
    await request('mode', { mode: 'ADVENTURE' }); await sleep(900); s = await request('snapshot'); const none = s.likeness.length; await request('hurt', { type: 'generic', amount: 1 }); await sleep(500); s = await request('snapshot');
    expect('R18-15:in-adventure-mode-a-likeness-is-still-set-down', none === 0 && s.likeness.length === 1 && rests(s, 'skin'), { none, likeness: s.likeness.length, rests: rests(s, 'skin') });
    await request('mode', { mode: 'SURVIVAL' }); await request('case', { role: 'r18-reviewed' }); await sleep(2500);
  });
  // ---- round 19 (2026-12-28): dry farmland watered, a creature dyed, a camp to wake at. R19-1 to R19-19, added before their first run (README). A review read them before that run and found three
  // that could not pass as written (R19-5 read a field that was gone, R19-18 met the camp R19-17 had left, G16 put its sheep outside the guarded ground); they were put right before the run. ----
  await scenario('r19-soak', async () => {
    // Farmland in the floor of the lane. Nothing wets or dries it by itself here: the kit's world has no random ticks. The holder stands at block 24; the fourth dry plot is five blocks off.
    const look = async (x, z) => (await request('look', { x, y: 63, z })).notes.look, wet = b => /farmland/.test(b) ? Number(/moisture=(\d)/.exec(b)[1]) : -1;
    const PLOTS = [[22, 0], [26, 0], [24, 2], [29, 0]], field = async () => { const got = []; for (const [x, z] of PLOTS) got.push(wet(await look(x, z))); return got; };
    const dry = async () => { for (const [x, z] of PLOTS) await request('at', { x, y: 63, z, data: 'minecraft:farmland[moisture=0]' }); }, splashes = () => A.kinds.splash || 0;
    await request('case', { role: 'r19-soak' }); await place(24.5, -4.5); await dry(); await request('at', { x: 23, y: 63, z: 0, data: 'minecraft:farmland[moisture=7]' });
    await feat('dew', 'on_sneak tell holder.do-soak-2'); await sleep(900); const before = await field(); let seen = splashes(), from = mark(A);
    await A.sneak(true); await A.sneak(false); await sleep(900); let s = await request('snapshot'); const after = await field();
    expect('R19-1:dry-farmland-within-two-blocks-of-the-holder-is-watered-and-none-further-off', before.every(m => m === 0) && after.slice(0, 3).every(m => m === 7) && after[3] === 0 && rests(s, 'dew') && s.wetted === 3,
      { before, after, rests: rests(s, 'dew'), announced: s.wetted });
    expect('R19-2:it-is-seen-and-not-told', splashes() - seen >= 3 && quiet(A, from).length === 0, { splashes: splashes() - seen, kinds: A.kinds, said: quiet(A, from) });
    // Nothing is dry within reach any more: another is not begun and costs nothing, and the plot further off stays dry.
    await feat('again', 'on_sneak tell holder.do-soak-2'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const still = wet(await look(29, 0));
    expect('R19-3:where-nothing-is-dry-within-reach-nothing-is-done-or-spent', !rests(s, 'again') && still === 0 && s.wetted === 3, { rests: rests(s, 'again'), still, announced: s.wetted });
    // Another plugin lets no farmland get wet: the plots stay dry and nothing is shown. (The act was weighed before that plugin was heard, and is paid for: a known limit.)
    await request('case', { role: 'r19-soak-refused' }); await place(24.5, -4.5); await dry(); await request('unwetted', { value: 'true' }); await feat('barred', 'on_sneak tell holder.do-soak-2'); await sleep(900); seen = splashes();
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const refused = await field();
    expect('R19-4:what-another-plugin-would-not-have-wet-stays-dry-and-nothing-is-shown', refused.every(m => m === 0) && s.wetted === 0 && splashes() === seen, { refused, announced: s.wetted, splashes: splashes() - seen, paid: rests(s, 'barred') });
    // Whoever is denied the act: nothing is watered and nothing is paid.
    await request('case', { role: 'r19-soak-denied' }); await place(24.5, -4.5); await dry(); await feat('denied', 'on_sneak tell holder.do-soak-2'); await request('permit', { node: 'obtuseloot.verb.soak', value: 'false' }); await sleep(1200);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); const denied = await field(); await request('permit', { node: 'obtuseloot.verb.soak', value: 'true' });
    expect('R19-5:whoever-is-denied-the-act-waters-nothing', denied.every(m => m === 0) && !rests(s, 'denied'), { denied, rests: rests(s, 'denied') });
    for (const [x, z] of [...PLOTS, [23, 0]]) await request('at', { x, y: 63, z, data: 'minecraft:stone' }); await request('case', { role: 'r19-soak' });
  });
  // Round 20 (2026-12-29), added before its first run.
  await scenario('r20-peal', async () => {
    // Bells stand on the floor of the lane. The holder stands at block 24: three bells are within four blocks and one is seven blocks off.
    const BELLS = [22, 26, 28, 31], hang = async () => { for (const x of BELLS) await request('at', { x, y: 64, z: 2, data: 'minecraft:bell[attachment=floor,facing=north]' }); }, notes = p => p.kinds.note || 0;
    await request('case', { role: 'r20-peal' }); await place(24.5, 20.5); await hang(); await feat('tocsin', 'on_sneak tell holder.do-peal-4'); await sleep(900);
    let seen = [notes(A), notes(B)], from = mark(A); await A.sneak(true); await A.sneak(false); await sleep(900); let s = await request('snapshot');
    expect('R20-1:the-bells-within-reach-of-the-holder-ring-as-by-their-hand-and-none-further-off', JSON.stringify([...s.rung].sort()) === JSON.stringify(['22:' + A.name, '26:' + A.name, '28:' + A.name]) && rests(s, 'tocsin'),
      { rung: s.rung, rests: rests(s, 'tocsin') });
    expect('R20-2:it-is-seen-by-those-near-and-not-told', notes(A) > seen[0] && notes(B) > seen[1] && quiet(A, from).length === 0, { notes: [notes(A) - seen[0], notes(B) - seen[1]], kinds: A.kinds, said: quiet(A, from) });
    // No bell within reach: nothing is done or spent, and the bell further off hangs still.
    await request('case', { role: 'r20-peal-none' }); await place(24.5, -4.5); await request('at', { x: 31, y: 64, z: 2, data: 'minecraft:bell[attachment=floor,facing=north]' });
    await feat('far', 'on_sneak tell holder.do-peal-4'); await sleep(900); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R20-3:where-no-bell-hangs-within-reach-nothing-is-done-or-spent', !rests(s, 'far') && s.rung.length === 0, { rests: rests(s, 'far'), rung: s.rung });
    // Another plugin lets no bell be rung: none rings and nothing is shown. (The act was weighed before that plugin was heard, and is paid for: a known limit.)
    await request('case', { role: 'r20-peal-refused' }); await place(24.5, -4.5); await hang(); await request('unrung', { value: 'true' }); await feat('barred', 'on_sneak tell holder.do-peal-4'); await sleep(900); seen = [notes(A), notes(B)];
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R20-4:what-another-plugin-would-not-have-rung-does-not-ring-and-nothing-is-shown', s.rung.length === 3 && s.rung.every(r => r.startsWith('refused:')) && notes(A) === seen[0], { rung: s.rung, notes: notes(A) - seen[0], paid: rests(s, 'barred') });
    // Whoever is denied the act rings nothing and pays nothing.
    await request('case', { role: 'r20-peal-denied' }); await place(24.5, -4.5); await hang(); await feat('denied', 'on_sneak tell holder.do-peal-4'); await request('permit', { node: 'obtuseloot.verb.peal', value: 'false' }); await sleep(1200);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.peal', value: 'true' });
    expect('R20-5:whoever-is-denied-the-act-rings-nothing', s.rung.length === 0 && !rests(s, 'denied'), { rung: s.rung, rests: rests(s, 'denied') });
    // Added after a review, before the first run. A bell that swings already is being rung: the holder rings the only bell in reach by hand, on a side it can be rung from, and asks at once. A bell swings for fifty ticks.
    await request('case', { role: 'r20-peal-swinging' }); await place(24.5, -4.5); await request('at', { x: 26, y: 64, z: 2, data: 'minecraft:bell[attachment=floor,facing=north]' }); await feat('twice', 'on_sneak tell holder.do-peal-4'); await sleep(900);
    await A.click(26, 64, 2, 2); await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R20-21:a-bell-that-swings-already-is-left-alone-and-nothing-is-spent', JSON.stringify(s.rung) === JSON.stringify(['26:' + A.name]) && !rests(s, 'twice'), { rung: s.rung, rests: rests(s, 'twice') });
    await request('case', { role: 'r20-peal' });
  });
  await scenario('r20-rest', async () => {
    // The game counts how long a player has gone without sleep, a tick at a time; a night is 24,000. The count goes on while the checks run, so each is read within a few hundred ticks.
    const NIGHT = 24000, ash = p => p.kinds.white_ash || 0, awake = s => me(s).awake, about = (got, want) => got >= want && got < want + 400;
    await request('case', { role: 'r20-rest' }); await place(.5, 30.5); await request('awake', { ticks: 80000 }); await feat('nightcap', 'on_sneak tell holder.do-rest-1'); await sleep(900);
    let seen = ash(A), from = mark(A); await A.sneak(true); await A.sneak(false); await sleep(900); let s = await request('snapshot');
    expect('R20-6:a-sleepless-night-is-taken-off-the-holder', about(awake(s), 80000 - NIGHT) && rests(s, 'nightcap'), { awake: awake(s), rests: rests(s, 'nightcap') });
    expect('R20-7:it-is-seen-and-not-told', ash(A) > seen && quiet(A, from).length === 0, { ash: ash(A) - seen, kinds: A.kinds, said: quiet(A, from) });
    // More nights than they have been awake: to none, never below.
    await request('case', { role: 'r20-rest-all' }); await place(.5, 30.5); await request('awake', { ticks: 30000 }); await feat('deep', 'on_sneak tell holder.do-rest-3'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R20-8:more-nights-than-they-were-awake-leaves-none-and-never-less', about(awake(s), 0) && rests(s, 'deep'), { awake: awake(s), rests: rests(s, 'deep') });
    // Awake for less than a day: nothing is done or spent.
    await request('case', { role: 'r20-rest-fresh' }); await place(.5, 30.5); await request('awake', { ticks: 20000 }); await feat('fresh', 'on_sneak tell holder.do-rest-1'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot');
    expect('R20-9:whoever-has-been-awake-for-less-than-a-day-has-nothing-taken-and-pays-nothing', about(awake(s), 20000) && !rests(s, 'fresh'), { awake: awake(s), rests: rests(s, 'fresh') });
    await request('case', { role: 'r20-rest-denied' }); await place(.5, 30.5); await request('awake', { ticks: 80000 }); await feat('denied', 'on_sneak tell holder.do-rest-1'); await request('permit', { node: 'obtuseloot.verb.rest', value: 'false' }); await sleep(1200);
    await A.sneak(true); await A.sneak(false); await sleep(900); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.rest', value: 'true' });
    expect('R20-10:whoever-is-denied-the-act-keeps-their-sleeplessness', about(awake(s), 80000) && !rests(s, 'denied'), { awake: awake(s), rests: rests(s, 'denied') });
    await request('awake', { ticks: 0 }); await request('case', { role: 'r20-rest' });
  });
  await scenario('r20-perch', async () => {
    // The holder stands at 20.5 on the floor of the lane, whose top is at 64, and clicks the floor two blocks on.
    const poof = p => p.kinds.poof || 0, at = (v, w) => Math.abs(v - w) < .05, sit = async () => { await A.click(22, 63, 0); await sleep(600); return request('snapshot'); };
    await request('case', { role: 'r20-perch' }); await place(20.5, 18.5); await feat('stool', 'on_block_inspect tell holder.do-perch-30'); await sleep(900);
    let seen = [poof(A), poof(B)], from = mark(A), s = await sit();
    expect('R20-11:a-click-with-the-item-sits-the-holder-down-where-they-stand', me(s).vehicle === 'BLOCK_DISPLAY' && at(me(s).seatY, 64) && at(me(s).x, 20.5) && rests(s, 'stool') && s.seats === 1 && JSON.stringify(s.mounts) === JSON.stringify([A.name]),
      { vehicle: me(s).vehicle, seatY: me(s).seatY, x: me(s).x, y: me(s).y, rests: rests(s, 'stool'), seats: s.seats, mounts: s.mounts });
    expect('R20-12:it-is-seen-by-those-near-and-not-told', poof(A) > seen[0] && poof(B) > seen[1] && quiet(A, from).length === 0, { poof: [poof(A) - seen[0], poof(B) - seen[1]], said: quiet(A, from) });
    // They get up as off any seat, by sneaking: they stand where they sat and the seat is gone.
    await sleep(1500); const still = me(await request('snapshot')).vehicle; await A.sneak(true); await sleep(300); await A.sneak(false); await sleep(600); s = await request('snapshot');
    expect('R20-13:a-sneak-gets-them-up-where-they-sat-and-the-seat-is-gone', still === 'BLOCK_DISPLAY' && me(s).vehicle === null && at(me(s).x, 20.5) && at(me(s).y, 64) && s.seats === 0,
      { still, vehicle: me(s).vehicle, x: me(s).x, y: me(s).y, seats: s.seats });
    // Something hurts them: they are on their feet at once.
    await request('case', { role: 'r20-perch-hurt' }); await place(20.5, 18.5); await feat('stool', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); s = await sit(); const sat = me(s).vehicle;
    await request('hurt', { type: 'generic', amount: 1 }); await sleep(500); s = await request('snapshot');
    expect('R20-14:whoever-is-hurt-is-on-their-feet-and-the-seat-is-gone', sat === 'BLOCK_DISPLAY' && me(s).vehicle === null && at(me(s).y, 64) && s.seats === 0, { sat, vehicle: me(s).vehicle, y: me(s).y, seats: s.seats });
    // The time is up after thirty seconds, and not before.
    await request('case', { role: 'r20-perch-time' }); await place(20.5, 18.5); await feat('stool', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); s = await sit(); await sleep(26000);
    const late = me(await request('snapshot')).vehicle; await sleep(6000); s = await request('snapshot');
    expect('R20-15:the-seat-lasts-its-time-and-no-longer', late === 'BLOCK_DISPLAY' && me(s).vehicle === null && at(me(s).y, 64) && s.seats === 0, { late, vehicle: me(s).vehicle, y: me(s).y, seats: s.seats });
    // Taken elsewhere by another plugin: the seat does not stay behind.
    await request('case', { role: 'r20-perch-taken' }); await place(20.5, 18.5); await feat('stool', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); s = await sit(); const before = me(s).vehicle;
    await request('goto', { player: A.name, x: 10.5 }); await sleep(600); s = await request('snapshot');
    expect('R20-16:whoever-is-taken-elsewhere-leaves-no-seat-behind', before === 'BLOCK_DISPLAY' && me(s).vehicle === null && at(me(s).x, 10.5) && s.seats === 0, { before, vehicle: me(s).vehicle, x: me(s).x, seats: s.seats });
    // They die on it: the seat is gone, and they wake as anybody does.
    await request('case', { role: 'r20-perch-death' }); await place(20.5, 18.5); await feat('stool', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); s = await sit(); const alive = me(s).vehicle;
    await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); s = await request('snapshot');
    expect('R20-17:whoever-dies-on-it-leaves-no-seat-behind', alive === 'BLOCK_DISPLAY' && me(s).vehicle === null && s.seats === 0 && me(s).health > 0, { alive, vehicle: me(s).vehicle, seats: s.seats, health: me(s).health });
    // Another plugin will have nobody seated so: nobody sits and nothing is left behind. (The act was weighed before that plugin was heard, and is paid for: a known limit.)
    await request('case', { role: 'r20-perch-refused' }); await place(20.5, 18.5); await request('unseated', { value: 'true' }); await feat('barred', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); seen = [poof(A), poof(B)]; s = await sit();
    expect('R20-18:where-another-plugin-will-not-have-them-seated-nobody-sits-and-nothing-is-left', me(s).vehicle === null && s.seats === 0 && JSON.stringify(s.mounts) === JSON.stringify(['refused:' + A.name]) && poof(A) === seen[0],
      { vehicle: me(s).vehicle, seats: s.seats, mounts: s.mounts, poof: poof(A) - seen[0], paid: rests(s, 'barred') });
    // Asked for while sneaking, which would have them up at once: not done, not paid for and nothing said (corrected after a review, before the first run: only a guard's refusal is told).
    await request('case', { role: 'r20-perch-sneaking' }); await place(20.5, 18.5); await feat('crouch', 'on_block_inspect tell holder.do-perch-30'); await sleep(900); await A.sneak(true); await sleep(300); from = mark(A); s = await sit(); await A.sneak(false);
    expect('R20-19:whoever-sneaks-is-not-sat-down-and-pays-nothing', me(s).vehicle === null && s.seats === 0 && !rests(s, 'crouch') && s.mounts.length === 0 && quiet(A, from).length === 0, { vehicle: me(s).vehicle, seats: s.seats, rests: rests(s, 'crouch'), mounts: s.mounts, said: quiet(A, from) });
    await request('case', { role: 'r20-perch-denied' }); await place(20.5, 18.5); await feat('denied', 'on_block_inspect tell holder.do-perch-30'); await request('permit', { node: 'obtuseloot.verb.perch', value: 'false' }); await sleep(1200);
    s = await sit(); await request('permit', { node: 'obtuseloot.verb.perch', value: 'true' });
    expect('R20-20:whoever-is-denied-the-act-is-not-sat-down', me(s).vehicle === null && s.seats === 0 && !rests(s, 'denied'), { vehicle: me(s).vehicle, seats: s.seats, rests: rests(s, 'denied') });
    await request('case', { role: 'r20-perch' });
  });
  // Round 21, added 2026-12-29 before its first run: a young creature kept young, the holder's own ender chest wherever they stand, and the way they came marked behind them.
  await scenario('r21-keep', async () => {
    const creature = async (type, name, extra = {}) => (await request('mob', { type, health: 100, name, ...extra })).notes['mob:' + name];
    // The calf is made loose: the probe pins every other creature it makes to the world, and this check is about who pins it.
    await request('case', { role: 'r21-keep' }); await place(.5, 30.5); await feat('flower', 'on_entity_inspect tell target.do-keep-either'); let id = await creature('COW', 'calf', { baby: 'true', loose: 'true' }); await sleep(900);
    let from = mark(A), wax = A.kinds.wax_on || 0, loose = !(await request('snapshot')).mobs.calf.stays; await A.touch(id); await sleep(600); let s = await request('snapshot');
    expect('R21-1:a-young-creature-clicked-with-the-item-is-kept-young-as-if-by-the-games-flower', loose && s.mobs.calf.young && s.mobs.calf.kept && s.mobs.calf.stays && rests(s, 'flower') && s.aged.length === 1 && s.aged[0] === 'COW:young:OLAlpha'
      && (A.kinds.wax_on || 0) > wax && quiet(A, from).length === 0,
      { loose, young: s.mobs.calf.young, kept: s.mobs.calf.kept, stays: s.mobs.calf.stays, rests: rests(s, 'flower'), announced: s.aged, shown: (A.kinds.wax_on || 0) - wax, said: quiet(A, from) });
    // Two seconds from grown, and it does not grow.
    await request('age', { name: 'calf', ticks: -40 }); await sleep(3500); s = await request('snapshot');
    expect('R21-2:kept-young-it-does-not-grow-up', s.mobs.calf.young && s.mobs.calf.kept && s.mobs.calf.age === -40, { young: s.mobs.calf.young, kept: s.mobs.calf.kept, age: s.mobs.calf.age });
    // The same touch from another item lets it grow again with its youth begun again, as the flower does; and two seconds from grown, it grows up.
    await feat('again', 'on_entity_inspect tell target.do-keep-either'); await sleep(900); await A.touch(id); await sleep(600); s = await request('snapshot'); const let_go = { kept: s.mobs.calf.kept, age: s.mobs.calf.age, rests: rests(s, 'again'), announced: s.aged };
    await request('age', { name: 'calf', ticks: -40 }); await sleep(3500); s = await request('snapshot');
    expect('R21-3:touched-again-it-grows-on-from-the-beginning-of-its-youth-and-grows-up', !let_go.kept && let_go.rests && let_go.announced.length === 2 && let_go.announced[1] === 'COW:grows:OLAlpha' && let_go.age < -23000 && !s.mobs.calf.young, { let_go, young: s.mobs.calf.young });
    // Nothing the flower would do: a grown cow, a young villager, a young zombie, and (by an item that only lets grow) a calf that grows already.
    await request('case', { role: 'r21-keep-not' }); await place(.5, 30.5); await feat('flower', 'on_entity_inspect tell target.do-keep-either'); const cow = await cowAt(); const child = await creature('VILLAGER', 'child', { baby: 'true', x: 2.5, z: 1.5 });
    const imp = await creature('ZOMBIE', 'imp', { baby: 'true', x: 1.5, z: -1.5 }); await sleep(900);
    await A.touch(cow); await sleep(500); await A.touch(child); await sleep(500); await A.touch(imp); await sleep(600); s = await request('snapshot'); const either = { child: s.mobs.child.kept, imp: s.mobs.imp.young, rests: rests(s, 'flower'), announced: s.aged, open: me(s).open };
    await feat('season', 'on_entity_inspect tell target.do-keep-grow'); id = await creature('COW', 'calf', { baby: 'true', x: 2.5, z: -.5 }); await sleep(900); await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R21-4:a-grown-cow-a-young-villager-a-young-zombie-and-a-calf-that-grows-already-are-left-and-nothing-is-spent', !either.child && either.imp && !either.rests && either.announced.length === 0 && !s.mobs.calf.kept && !rests(s, 'season') && s.aged.length === 0,
      { either, calf: s.mobs.calf.kept, rests: rests(s, 'season'), announced: s.aged });
    // Only young: by an item that only keeps young, a calf kept young already is left.
    await request('case', { role: 'r21-keep-kept' }); await place(.5, 30.5); await feat('youth', 'on_entity_inspect tell target.do-keep-young'); id = await creature('COW', 'calf', { baby: 'true', kept: 'true' }); await sleep(900);
    await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R21-5:one-kept-young-already-is-left-by-an-item-that-only-keeps-young', s.mobs.calf.kept && !rests(s, 'youth') && s.aged.length === 0, { kept: s.mobs.calf.kept, rests: rests(s, 'youth'), announced: s.aged });
    // Another plugin lets nothing be kept young: the calf (loose, as in R21-1) grows as before and the world may still let go of it. (Paid for, as R19-4.)
    await request('case', { role: 'r21-keep-refused' }); await place(.5, 30.5); await request('unkept', { value: 'true' }); await feat('flower', 'on_entity_inspect tell target.do-keep-either'); id = await creature('COW', 'calf', { baby: 'true', loose: 'true' }); await sleep(900);
    const sparks = A.kinds.wax_on || 0; await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R21-6:what-another-plugin-would-not-have-kept-young-grows-as-before-and-nothing-is-shown', !s.mobs.calf.kept && !s.mobs.calf.stays && s.aged.length === 1 && s.aged[0] === 'refused:COW:young:OLAlpha' && (A.kinds.wax_on || 0) === sparks,
      { kept: s.mobs.calf.kept, stays: s.mobs.calf.stays, announced: s.aged, shown: (A.kinds.wax_on || 0) - sparks, paid: rests(s, 'flower') });
    await request('case', { role: 'r21-keep-denied' }); await place(.5, 30.5); await feat('denied', 'on_entity_inspect tell target.do-keep-either'); id = await creature('COW', 'calf', { baby: 'true' }); await request('permit', { node: 'obtuseloot.verb.keep', value: 'false' }); await sleep(1200);
    await A.touch(id); await sleep(600); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.keep', value: 'true' });
    expect('R21-7:whoever-is-denied-the-act-keeps-nothing-young', !s.mobs.calf.kept && !rests(s, 'denied') && s.aged.length === 0, { kept: s.mobs.calf.kept, rests: rests(s, 'denied'), announced: s.aged });
    // R21-8 and R21-9, added 2026-12-29 after the review of round 21, before any run. The other young the game's flower keeps: a tadpole (kept its own way) and a young hoglin.
    await request('case', { role: 'r21-keep-others' }); await place(.5, 30.5); await feat('flower', 'on_entity_inspect tell target.do-keep-either'); id = await creature('TADPOLE', 'tadpole'); await sleep(900);
    await A.touch(id); await sleep(600); s = await request('snapshot'); const tadpole = { kept: s.mobs.tadpole.kept, rests: rests(s, 'flower'), announced: s.aged };
    await request('case', { role: 'r21-keep-hoglin' }); await place(.5, 30.5); await feat('flower', 'on_entity_inspect tell target.do-keep-either'); id = await creature('HOGLIN', 'piglet', { baby: 'true', difficulty: 'easy' }); await sleep(900);
    await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R21-8:a-tadpole-and-a-young-hoglin-are-kept-young-as-the-flower-keeps-them', tadpole.kept && tadpole.rests && tadpole.announced.length === 1 && tadpole.announced[0] === 'TADPOLE:young:OLAlpha' && s.mobs.piglet.kept && rests(s, 'flower') && s.aged.length === 1 && s.aged[0] === 'HOGLIN:young:OLAlpha',
      { tadpole, piglet: s.mobs.piglet.kept, rests: rests(s, 'flower'), announced: s.aged });
    // The game's flower in the other hand at the same click: the game uses it and keeps the calf young, and the ability does not undo that a tick later (the game takes no second use for two seconds).
    await request('case', { role: 'r21-keep-flower' }); await place(.5, 30.5); await feat('either', 'on_entity_inspect tell target.do-keep-either'); await request('offhand', { type: 'GOLDEN_DANDELION' }); id = await creature('COW', 'calf', { baby: 'true' }); await sleep(900);
    // Both hands' clicks go out together, as a game sends them when the first hand's item does nothing to the creature.
    for (const hand of ['main_hand', 'off_hand']) A.client.write('use_entity', { target: id, hand, location: { x: 0, y: .7, z: 0 }, sneaking: false });
    await sleep(1000); s = await request('snapshot');
    expect('R21-9:a-flower-in-the-other-hand-at-the-same-click-is-not-undone-by-the-ability', s.mobs.calf.kept && s.aged.length === 1 && s.aged[0] === 'COW:young:OLAlpha' && !rests(s, 'either'), { kept: s.mobs.calf.kept, announced: s.aged, rests: rests(s, 'either'), flowers: has(s, 'OLAlpha', 'GOLDEN_DANDELION') });
    await request('case', { role: 'r21-keep' });
  });
  await scenario('r21-stash', async () => {
    await request('case', { role: 'r21-stash' }); await place(.5, 30.5); await feat('pocket', 'on_block_inspect tell holder.do-stash'); await sleep(900);
    A.window = null; B.window = null; let from = mark(A), ring = A.kinds.portal || 0; await A.click(2, 63, 0); await sleep(600); let s = await request('snapshot');
    expect('R21-10:a-click-with-the-item-opens-the-holders-ender-chest-before-them-alone', me(s).open === 'ENDER_CHEST' && A.window !== null && s.players.OLBeta.open === 'CRAFTING' && B.window === null && rests(s, 'pocket') && (A.kinds.portal || 0) > ring && quiet(A, from).length === 0,
      { open: me(s).open, shown: A.window?.type ?? null, other: s.players.OLBeta.open, otherShown: B.window?.type ?? null, rests: rests(s, 'pocket'), ring: (A.kinds.portal || 0) - ring, said: quiet(A, from) });
    // It is their own chest: what is laid in it lies in their ender chest when it is closed, and nowhere else.
    await request('grid', { type: 'STICK', amount: 3 }); await A.close(); await sleep(400); s = await request('snapshot');
    expect('R21-11:what-is-laid-in-it-lies-in-their-own-ender-chest', me(s).open === 'CRAFTING' && me(s).ender.length === 1 && me(s).ender[0] === 'STICK:3' && s.players.OLBeta.ender.length === 0 && has(s, 'OLAlpha', 'STICK') === 0 && has(s, 'ground', 'STICK') === 0,
      { open: me(s).open, ender: me(s).ender, other: s.players.OLBeta.ender, carried: has(s, 'OLAlpha', 'STICK'), ground: has(s, 'ground', 'STICK') });
    // Never by itself: the same act in an ability that answers a sneak does nothing and costs nothing.
    await request('case', { role: 'r21-stash-unasked' }); await place(.5, 30.5); await feat('pushy', 'on_sneak tell holder.do-stash'); await sleep(900);
    A.window = null; await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot');
    expect('R21-12:it-never-opens-by-itself', me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'pushy'), { open: me(s).open, shown: A.window?.type ?? null, rests: rests(s, 'pushy') });
    // A click on a block that opens something of its own opens that, and the ender chest neither takes its place nor costs anything.
    await request('case', { role: 'r21-stash-chest' }); await place(.5, 30.5); await request('at', { x: 2, y: 64, z: 0, data: 'minecraft:chest' }); await feat('polite', 'on_block_inspect tell holder.do-stash'); await sleep(900);
    await A.click(2, 64, 0); await sleep(600); s = await request('snapshot'); const chest = { open: me(s).open, rests: rests(s, 'polite') }; await A.close(); await sleep(300);
    expect('R21-13:a-chest-that-was-clicked-opens-and-no-ender-chest-over-it', chest.open === 'CHEST' && !chest.rests, chest);
    // Another plugin lets the holder open nothing: nothing opens and nothing is shown to have opened. (Paid for, as a refused bench is.)
    await request('case', { role: 'r21-stash-refused' }); await place(.5, 30.5); await feat('pocket', 'on_block_inspect tell holder.do-stash'); await request('refuse'); await sleep(900);
    A.window = null; const rings = A.kinds.portal || 0; await A.click(2, 63, 0); await sleep(600); s = await request('snapshot'); await request('refuse', { on: 'false' });
    expect('R21-14:what-another-plugin-would-not-have-opened-stays-shut-and-nothing-is-shown', me(s).open === 'CRAFTING' && A.window === null && (A.kinds.portal || 0) === rings, { open: me(s).open, window: A.window?.type ?? null, shown: (A.kinds.portal || 0) - rings, paid: rests(s, 'pocket') });
    await request('case', { role: 'r21-stash-barred' }); await place(.5, 30.5); await feat('barred-pocket', 'on_block_inspect tell holder.do-stash'); await request('permit', { node: 'obtuseloot.verb.stash', value: 'false' }); await sleep(1200);
    A.window = null; await A.click(2, 63, 0); await sleep(600); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.stash', value: 'true' });
    expect('R21-15:whoever-is-denied-the-act-gets-no-ender-chest', me(s).open === 'CRAFTING' && A.window === null && !rests(s, 'barred-pocket'), { open: me(s).open, rests: rests(s, 'barred-pocket') });
    await request('case', { role: 'r21-stash' });
  });
  await scenario('r21-trail', async () => {
    const dust = (p, from) => p.motes.slice(from).filter(m => m[0] === 'dust'), bright = (p, from) => p.motes.slice(from).filter(m => m[0] === 'end_rod');
    // Boots that mark the way for as long as they are worn. The other player stands by the way and is shown none of it.
    await request('case', { role: 'r21-trail' }); await place(.5, 20.5); await feat('thread', 'on_worn tell holder.do-trail-32-60', { slot: 'FEET' }); await sleep(1500);
    let a = A.motes.length, b = B.motes.length; await A.walk(16); await sleep(1500); let s = await request('snapshot');
    const lights = dust(A, a), ahead = lights.filter(m => m[1] > me(s).x - 2), off = lights.filter(m => Math.abs(m[2] - 64.35) > .01 || Math.abs(m[3] - .5) > .3);
    expect('R21-20:the-way-the-holder-came-is-marked-behind-them-for-their-eyes-alone', near(me(s).x, 16.5) && lights.length >= 6 && bright(A, a).length >= 1 && dust(B, b).length === 0,
      { x: me(s).x, lights: lights.length, bright: bright(A, a).length, other: dust(B, b).length, first: lights.slice(0, 4) });
    expect('R21-21:the-lights-lie-on-the-way-and-none-under-their-feet', lights.length >= 6 && ahead.length === 0 && off.length === 0 && Math.min(...lights.map(m => m[1])) < 3, { ahead, off, from: Math.min(...lights.map(m => m[1])), to: Math.max(...lights.map(m => m[1])) });
    // Taken off, it is over: no light more.
    await request('clear', { slot: 'FEET' }); await sleep(1200); a = A.motes.length; await sleep(1500);
    expect('R21-22:taken-off-it-is-over', dust(A, a).length === 0, { lights: dust(A, a).length });
    // Asked for by a sneak, it is paid for, and it ends with a death: nothing marks the way after it.
    await request('case', { role: 'r21-trail-death' }); await place(.5, 20.5); await feat('crumbs', 'on_sneak tell holder.do-trail-32-60'); await sleep(900);
    await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot'); const paid = rests(s, 'crumbs');
    a = A.motes.length; await A.walk(12); await sleep(1200); const before = dust(A, a).length;
    await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); await place(.5, 20.5); a = A.motes.length; await A.walk(12); await sleep(1200);
    expect('R21-23:one-asked-for-is-paid-for-and-ends-with-a-death', paid && before >= 3 && dust(A, a).length === 0, { paid, before, after: dust(A, a).length });
    await request('case', { role: 'r21-trail-denied' }); await place(.5, 20.5); await request('permit', { node: 'obtuseloot.verb.trail', value: 'false' }); await feat('denied', 'on_sneak tell holder.do-trail-32-60'); await sleep(1200);
    await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot'); a = A.motes.length; await A.walk(12); await sleep(1200); await request('permit', { node: 'obtuseloot.verb.trail', value: 'true' });
    expect('R21-24:whoever-is-denied-the-act-has-no-way-marked', !rests(s, 'denied') && dust(A, a).length === 0, { rests: rests(s, 'denied'), lights: dust(A, a).length });
    await request('case', { role: 'r21-trail' });
  });
  // R22-1, added 2026-12-29 before its first run (README): the game tells of a landing before it marks the shot as landed, so a ride begun there would be paid for and over at once.
  await scenario('r22-landing', async () => {
    // 2026-12-29: the first run stood the other test player in the line of the shot, which struck them and never landed (script mistake).
    await request('case', { role: 'r22-landing' }); await place(14.5, -4.5); await request('state', { health: 20 }); await feat('late', 'on_projectile_land tell target.do-hitch-10', { type: 'bow' }); await request('stock', { type: 'ARROW', amount: 16, slot: 'OFF_HAND' }); await sleep(900);
    let s = await request('snapshot'); const from = me(s).x; await shoot(A); const on = []; for (let i = 0; i < 25; i++) { on.push(me(await request('snapshot')).vehicle); await sleep(80); }
    s = await request('snapshot'); const landed = s.notes.landed;
    expect('R22-1:nobody-gets-on-a-shot-that-is-landing-and-nothing-is-paid', !!landed && landed.block && landed.listens && landed.x > from + 4 && !rests(s, 'late') && on.every(v => v === null) && near(me(s).x, from), { landed, from, x: me(s).x, readyAt: s.items.late.readyAt, tick: s.tick, on: on.filter(v => v !== null).length });
    await request('case', { role: 'r22-landing' });
  });
  // R22-2, added 2026-12-29 before its first run (README): the game ends a flight on the ground at once, so whoever stands there is not hung in the air and nothing is paid; in the air the same crouch hangs them.
  await scenario('r22-halt', async () => {
    const climb = async blocks => { A.jumping = true; for (let i = 0; i < blocks * 2; i++) { A.y += .5; await sleep(50); } }, crouch = async () => { A.client.write('player_input', { inputs: { shift: true } }); await sleep(150); A.client.write('player_input', { inputs: { shift: false } }); await sleep(600); };
    await request('case', { role: 'r22-halt' }); await place(.5, 4.5); await request('state', { health: 20 }); await feat('halt', 'on_sneak tell holder.do-hold-2'); await sleep(900);
    await crouch(); let s = await request('snapshot'); const below = { rests: rests(s, 'halt'), flying: me(s).flying, ground: me(s).y };
    await climb(3); await crouch(); s = await request('snapshot'); const above = { rests: rests(s, 'halt'), flying: me(s).flying, speed: me(s).flySpeed, y: me(s).y };
    await sleep(2200); s = await request('snapshot'); const after = me(s).flying; await A.fall(64);
    expect('R22-2:nobody-is-hung-up-from-the-ground-and-nothing-is-paid-but-in-the-air-they-are', !below.rests && !below.flying && above.rests && above.flying === true && above.speed === 0 && after === false, { below, above, after });
    await request('case', { role: 'r22-halt' });
  });
  // Round 23, added 2026-12-29 before its first run (README): an animal put in the mood as if fed, a boat under whoever swims, and armor stands that strike the item's own pose.
  await scenario('r23-court', async () => {
    const creature = async (type, name, extra = {}) => (await request('mob', { type, health: 100, name, ...extra })).notes['mob:' + name], leaves = () => A.kinds.cherry_leaves || 0, hearts = () => A.loves;
    // Two cows that decide for themselves: put in the mood together, they find each other.
    await request('case', { role: 'r23-court' }); await place(.5, 30.5); await feat('match', 'on_entity_inspect tell target.do-court-2'); let id = await creature('COW', 'one', { aware: 'true' }); await creature('COW', 'two', { aware: 'true', z: 2.5 }); await sleep(900);
    let from = mark(A), shown = [leaves(), hearts()]; await A.touch(id); await sleep(500); let s = await request('snapshot');
    expect('R23-1:a-cow-clicked-with-the-item-and-the-nearest-other-are-in-the-mood-as-if-fed', s.mobs.one.love > 0 && s.mobs.two.love > 0 && s.mobs.one.love <= 600 && s.loved.length === 2 && s.loved.every(l => l === 'COW:OLAlpha:600') && rests(s, 'match')
      && leaves() > shown[0] && hearts() > shown[1] && quiet(A, from).length === 0, { one: s.mobs.one.love, two: s.mobs.two.love, announced: s.loved, rests: rests(s, 'match'), leaves: leaves() - shown[0], hearts: hearts() - shown[1], said: quiet(A, from) });
    for (let i = 0; i < 30 && !s.bred.length; i++) { await sleep(400); s = await request('snapshot'); }
    expect('R23-2:they-have-a-calf-and-the-holder-is-who-bred-them', s.bred.length === 1 && s.bred[0] === 'COW:OLAlpha' && s.young.length === 1 && s.mobs.one.age > 0 && s.mobs.two.age > 0, { bred: s.bred, young: s.young, one: s.mobs.one.age, two: s.mobs.two.age });
    // Both have just had young: food would do nothing for them now, and neither does the item, nor does it cost anything.
    // (Cows walk about: this one is set before the holder again, and one that has had none is clicked at the same place after it, to show that such a click arrives.)
    // Corrected 2026-12-30, after the whole run of round 24 on MySQL: the cow stood half a block from where it was set, and so once before. Its calf was left where it was born, beside its mother, and whoever stands in another's place is
    // pushed out of it. The calf is taken away as the other cow is.
    await feat('again', 'on_entity_inspect tell target.do-court-1'); await sleep(900); await request('minds', { name: 'one', value: 'false' }); await request('shift', { name: 'calves', x: 24.5 }); await request('shift', { name: 'two', x: 20.5 }); await request('shift', { name: 'one', x: 2.5 }); await sleep(300); await A.touch(id); await sleep(500);
    s = await request('snapshot'); const had = { love: s.mobs.one.love, x: s.mobs.one.x, age: s.mobs.one.age, announced: s.loved.length, rests: rests(s, 'again') };
    await request('shift', { name: 'one', x: 20.5 }); id = await creature('COW', 'three'); await sleep(600); await A.touch(id); await sleep(500); s = await request('snapshot');
    expect('R23-3:who-has-just-had-young-is-left-and-nothing-is-spent-and-another-in-its-place-is-not', had.love === 0 && had.age > 0 && Math.abs(had.x - 2.5) < .5 && had.announced === 2 && !had.rests && s.mobs.three.love > 0 && s.loved.length === 3 && rests(s, 'again'), { had, three: s.mobs.three.love, announced: s.loved, rests: rests(s, 'again') });
    // Nothing that food would do this for: a calf, a villager, a zombie, a wild wolf (food tames that one), and the holder's own wolf that is hurt (food heals it). Nor the holder's own wolf that stands: the click tells it to sit, and
    // whoever sits finds no partner. The same wolf, well, and sitting before the click, gets up for it, and food would. (Corrected after a review, before the first run: the wolves were the other player's, whose pets no click of the holder's does anything to.)
    await request('case', { role: 'r23-court-not' }); await place(.5, 30.5); await feat('match', 'on_entity_inspect tell target.do-court-1'); const not = {}, said = {};
    for (const [type, name, extra] of [['COW', 'calf', { baby: 'true' }], ['VILLAGER', 'villager', {}], ['ZOMBIE', 'zombie', {}], ['POLAR_BEAR', 'bear', {}], ['WOLF', 'wild', {}], ['WOLF', 'hurt', { owned: 'true', sits: 'true', wounded: 5 }], ['WOLF', 'stands', { owned: 'true' }]]) {
      id = await creature(type, name, extra); await sleep(600); await A.touch(id); await sleep(500); s = await request('snapshot'); not[name] = s.mobs[name].love; if (name === 'hurt') said.health = s.mobs.hurt.health;
      if (me(s).open !== 'CRAFTING') { said[name] = me(s).open; await A.close(); } await request('shift', { name, x: 20.5 });
    }
    s = await request('snapshot'); const left = { rests: rests(s, 'match'), announced: s.loved }; id = await creature('WOLF', 'well', { owned: 'true', sits: 'true' }); await sleep(600); await A.touch(id); await sleep(500); s = await request('snapshot');
    expect('R23-4:who-food-would-do-nothing-for-is-left-and-nothing-is-spent-nor-on-a-pet-the-click-tells-to-sit-and-one-that-gets-up-is-not-left', Object.keys(not).length === 7 && Object.values(not).every(love => love === 0) && said.health > 0 && left.announced.length === 0 && !left.rests
      && s.mobs.well.love > 0 && rests(s, 'match') && s.loved.length === 1 && s.loved[0] === 'WOLF:OLAlpha:600', { not, ...said, left, well: s.mobs.well.love, health: s.mobs.well.health, announced: s.loved, rests: rests(s, 'match') });
    // A pair or nothing: one alone, with a calf and a sheep beside it, is left by an item that needs two, and not by one that needs one.
    await request('case', { role: 'r23-court-alone' }); await place(.5, 30.5); await feat('match', 'on_entity_inspect tell target.do-court-2'); id = await creature('COW', 'one'); await creature('COW', 'calf', { baby: 'true', z: 2.5 }); await creature('SHEEP', 'sheep', { z: -1.5 }); await sleep(900);
    await A.touch(id); await sleep(500); s = await request('snapshot'); const alone = { love: s.mobs.one.love, sheep: s.mobs.sheep.love, rests: rests(s, 'match'), announced: s.loved };
    await feat('single', 'on_entity_inspect tell target.do-court-1'); await sleep(900); await A.touch(id); await sleep(500); s = await request('snapshot');
    expect('R23-5:where-there-is-no-other-an-item-that-needs-two-does-nothing-and-one-that-needs-one-does', alone.love === 0 && alone.sheep === 0 && !alone.rests && alone.announced.length === 0 && s.mobs.one.love > 0 && rests(s, 'single') && s.loved.length === 1,
      { alone, one: s.mobs.one.love, rests: rests(s, 'single'), announced: s.loved });
    // Another plugin lets no animal be put in the mood: neither is, and nothing is shown. (Paid for, as R19-4.)
    await request('case', { role: 'r23-court-refused' }); await place(.5, 30.5); await request('unloved', { value: 'true' }); await feat('match', 'on_entity_inspect tell target.do-court-1'); id = await creature('COW', 'one'); await sleep(900);
    shown = [leaves(), hearts()]; await A.touch(id); await sleep(500); s = await request('snapshot');
    expect('R23-6:what-another-plugin-would-not-have-in-the-mood-is-not-and-nothing-is-shown', rests(s, 'match') && s.mobs.one.love === 0 && s.loved.length === 1 && s.loved[0] === 'refused:COW:OLAlpha:600' && leaves() === shown[0] && hearts() === shown[1],
      { love: s.mobs.one.love, announced: s.loved, leaves: leaves() - shown[0], hearts: hearts() - shown[1], paid: rests(s, 'match') });
    await request('case', { role: 'r23-court-denied' }); await place(.5, 30.5); await feat('denied', 'on_entity_inspect tell target.do-court-1'); await request('permit', { node: 'obtuseloot.verb.court', value: 'false' }); id = await creature('COW', 'one'); await sleep(1200);
    await A.touch(id); await sleep(500); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.court', value: 'true' });
    expect('R23-7:whoever-is-denied-the-act-puts-nothing-in-the-mood', s.mobs.one.love === 0 && !rests(s, 'denied') && s.loved.length === 0, { love: s.mobs.one.love, rests: rests(s, 'denied'), announced: s.loved });
    // Added 2026-12-29 after a fourth review. A plugin that listens only for a hand at a spot on something, which is what every click on a creature is, guards the fellow: an item that needs two does nothing. With nobody guarding it both are in the mood.
    await request('case', { role: 'r23-court-spot' }); await place(.5, 30.5); await feat('match', 'on_entity_inspect tell target.do-court-2'); id = await creature('COW', 'one'); await creature('COW', 'two', { z: 2.5 }); await request('untouched', { mob: 'two', value: 'true' }); await sleep(900);
    await A.touch(id); await sleep(500); s = await request('snapshot'); const spot = { one: s.mobs.one.love, two: s.mobs.two.love, rests: rests(s, 'match'), announced: s.loved };
    await request('untouched', { mob: 'two', value: 'false' }); await sleep(600); await A.touch(id); await sleep(500); s = await request('snapshot');
    expect('R23-8:a-fellow-guarded-by-a-plugin-that-hears-only-a-hand-at-a-spot-is-left', spot.one === 0 && spot.two === 0 && !spot.rests && spot.announced.length === 0 && s.mobs.one.love > 0 && s.mobs.two.love > 0 && rests(s, 'match'), { spot, one: s.mobs.one.love, two: s.mobs.two.love, rests: rests(s, 'match') });
    await request('case', { role: 'r23-court' });
  });
  await scenario('r23-skiff', async () => {
    // A pool from 2 to 10, five blocks deep, its water's edge just under the floor of the lane. Whoever swims there has their feet a block under it; the test player says where they are, as a game does.
    const drops = () => A.kinds.splash || 0, swim = async (x, y = 62.9) => { A.jumping = true; await request('goto', { player: A.name, x, y }); A.x = x; A.y = y; await sleep(400); }, ashore = async () => { A.jumping = false; await place(.5, 1.5); };
    const fresh = async role => { await request('case', { role }); await request('pool', { from: 2, to: 10 }); await ashore(); }, crouch = async () => { await A.sneak(true); await A.sneak(false); }, none = s => me(s).vehicle === null && s.boats.length === 0;
    try {
      await fresh('r23-skiff'); await feat('shell', 'on_sneak tell holder.do-skiff-cherry'); await sleep(900);
      await crouch(); await sleep(500); let s = await request('snapshot'); const dry = { none: none(s), wet: me(s).wet, rests: rests(s, 'shell') };
      await swim(5.5, 60.2); await crouch(); await sleep(500); s = await request('snapshot'); const deep = { none: none(s), wet: me(s).wet, rests: rests(s, 'shell'), y: me(s).y };
      expect('R23-10:no-boat-on-dry-land-nor-for-whoever-dives-and-nothing-is-spent', dry.none && !dry.wet && !dry.rests && deep.none && deep.wet && !deep.rests && deep.y < 61, { dry, deep });
      // At the top of the water. Nobody can sit in a boat and crouch, so it comes when they let go of the crouch that asked for it, and they stay in it. In the game a crouch in water is the way down, a fifth of a block with every tick
      // (put right after the third review: the test player did not sink, and nothing showed that whoever holds the crouch a while still gets their boat, at the top).
      await swim(3.5); let from = mark(A), wet = drops(); await A.sneak(true); for (let i = 0; i < 18; i++) { A.y -= .2; await sleep(50); } s = await request('snapshot'); const held = { none: none(s), y: me(s).y, sneaking: me(s).sneaking, wet: me(s).wet, rests: rests(s, 'shell') };
      await A.sneak(false); await sleep(300); s = await request('snapshot'); const came = me(s).vehicle; await sleep(900); s = await request('snapshot');
      expect('R23-11:whoever-swims-and-crouches-is-in-a-boat-of-the-items-wood-once-they-let-go-and-stays-in-it', held.none && held.sneaking && held.wet && held.y < 59.6 && held.rests && s.boats[0]?.y > 63 && came === 'CHERRY_BOAT' && me(s).vehicle === 'CHERRY_BOAT' && s.boats.length === 1 && !s.boats[0].kept
        && JSON.stringify(s.boats[0].riders) === JSON.stringify([A.name]) && s.launched.length === 1 && s.launched[0] === 'CHERRY_BOAT:' + A.name + ':WATER' && drops() > wet && quiet(A, from).length === 0, { held, came, then: me(s).vehicle, boats: s.boats, announced: s.launched, shown: drops() - wet, said: quiet(A, from) });
      // It is steered as any boat: the player's game says where it goes. And nobody beside it gets a boat out of it by breaking it.
      const boat = s.boats[0] || { x: 3.5, y: 63.8, id: -1 }; for (let i = 1; i <= 12; i++) { A.client.write('vehicle_move', { x: boat.x + i * .2, y: boat.y, z: .5, yaw: -90, pitch: 0, onGround: false }); await sleep(50); } await sleep(300); s = await request('snapshot'); const went = { boat: (s.boats[0]?.x ?? boat.x) - boat.x, holder: me(s).x - boat.x };
      for (let i = 1; i <= 12; i++) { A.client.write('vehicle_move', { x: boat.x + 2.4 - i * .2, y: boat.y, z: .5, yaw: -90, pitch: 0, onGround: false }); await sleep(50); }
      if (boat.id >= 0) for (let i = 0; i < 8; i++) await B.attack(boat.id); s = await request('snapshot');
      expect('R23-12:the-holder-steers-it-and-nobody-breaks-a-boat-out-of-it', went.boat > 2 && went.holder > 1.5 && s.blows >= 6 && s.boats.length === 1 && me(s).vehicle === 'CHERRY_BOAT' && has(s, 'ground', 'CHERRY_BOAT') === 0, { went, blows: s.blows, boats: s.boats, vehicle: me(s).vehicle, items: has(s, 'ground', 'CHERRY_BOAT') });
      // The next crouch gets them out, and the boat is gone with that.
      // (Corrected 2026-12-29 after its first run and a fourth review: that they were in one until then was not asked, and it passed where nobody had stayed in it.)
      const until = me(s).vehicle; await crouch(); await sleep(600); s = await request('snapshot');
      expect('R23-13:the-next-crouch-gets-them-out-and-the-boat-is-gone', until === 'CHERRY_BOAT' && none(s) && has(s, 'ground', 'CHERRY_BOAT') === 0 && s.boarded.length === 1, { until, vehicle: me(s).vehicle, boats: s.boats, boarded: s.boarded });
      // Another plugin has no boat set down there, or lets nobody get in: none is left lying there and nothing is shown. (Paid for, as a refused seat is.) And whoever is out of the water before they let go has none either.
      const over = {};
      for (const [how, heard] of [['unplaced', s => s.launched.length === 1 && s.launched[0].startsWith('refused:OAK_BOAT') && s.boarded.length === 0], ['unseated', s => s.launched.length === 1 && s.boarded.length === 1 && s.boarded[0] === 'refused:OAK_BOAT:' + A.name]]) {
        await fresh('r23-skiff-' + how); await request(how, { value: 'true' }); await feat('shell', 'on_sneak tell holder.do-skiff-oak'); await swim(5.5); await sleep(700); wet = drops(); await crouch(); await sleep(500); s = await request('snapshot');
        over[how] = { none: none(s), heard: heard(s), wet: me(s).wet, shown: drops() - wet, paid: rests(s, 'shell') };
      }
      expect('R23-14:where-another-plugin-has-no-boat-there-or-lets-nobody-get-in-none-is-left-and-nothing-is-shown', Object.values(over).every(o => o.none && o.heard && o.wet && o.shown === 0 && o.paid), over);
      await fresh('r23-skiff-left'); await feat('shell', 'on_sneak tell holder.do-skiff-oak'); await swim(3.5); await sleep(700); await A.sneak(true); await sleep(300); await ashore(); await A.sneak(false); await sleep(500); s = await request('snapshot'); const landed = { none: none(s), paid: rests(s, 'shell'), wet: me(s).wet };
      await swim(5.5); await sleep(600); s = await request('snapshot');
      expect('R23-18:whoever-is-out-of-the-water-when-they-let-go-has-no-boat-then-or-later', landed.none && landed.paid && !landed.wet && none(s) && me(s).wet && s.launched.length === 0, { landed, later: s.boats, announced: s.launched });
      // Whoever dies in it leaves none behind.
      await fresh('r23-skiff-death'); await feat('shell', 'on_sneak tell holder.do-skiff-bamboo'); await swim(5.5); await sleep(700); await crouch(); await sleep(500); s = await request('snapshot'); const raft = me(s).vehicle;
      await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); s = await request('snapshot');
      expect('R23-15:whoever-dies-in-it-leaves-none-behind', raft === 'BAMBOO_RAFT' && s.boats.length === 0, { raft, boats: s.boats });
      await fresh('r23-skiff-denied'); await request('permit', { node: 'obtuseloot.verb.skiff', value: 'false' }); await feat('denied', 'on_sneak tell holder.do-skiff-oak'); await swim(5.5); await sleep(1200); await crouch(); await sleep(500); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.skiff', value: 'true' });
      expect('R23-16:whoever-is-denied-the-act-has-no-boat', none(s) && me(s).wet && !rests(s, 'denied'), { vehicle: me(s).vehicle, boats: s.boats, wet: me(s).wet, rests: rests(s, 'denied') });
      // A boat with the plugin's mark that it did not just make, as a portal leaves one, is gone at once; anybody else's stays. Then the portal itself (it fills the block from three eighths to three quarters of its height): the boat, a little deeper in the water, is steered into one, its holder is in the other world and out of any boat, and there is none in either.
      await fresh('r23-skiff-stray'); await request('stray', { x: 12.5 }); await request('stray', { x: 14.5, marked: 'true' }); await sleep(400); s = await request('snapshot');
      expect('R23-19:a-marked-boat-nobody-is-given-is-taken-away-and-anybody-elses-is-not', s.boats.length === 1 && Math.abs(s.boats[0].x - 12.5) < .5, { boats: s.boats }); await request('unstray');
      await fresh('r23-skiff-portal'); await request('gate', { x: 8 }); await feat('shell', 'on_sneak tell holder.do-skiff-oak'); await swim(4.5); await sleep(700); await crouch(); await sleep(500); s = await request('snapshot'); const before = me(s).vehicle, start = s.boats[0];
      if (start) for (let i = 1; i <= 25 && me(s).world === 'NORMAL'; i++) { A.client.write('vehicle_move', { x: start.x + i * .15, y: start.y - .3, z: .5, yaw: -90, pitch: 0, onGround: false }); await sleep(50); s = await request('snapshot'); }
      await sleep(1500); s = await request('snapshot'); const beyond = { world: me(s).world, vehicle: me(s).vehicle, boats: s.boats };
      await request('gate', { x: 8, gone: 'true' }); await ashore(); await sleep(1500); s = await request('snapshot');
      expect('R23-27:a-boat-steered-through-a-portal-is-left-in-neither-world', before === 'OAK_BOAT' && beyond.world === 'THE_END' && beyond.vehicle === null && beyond.boats.length === 0 && me(s).world === 'NORMAL' && s.boats.length === 0, { before, beyond, back: me(s).world, boats: s.boats });
    } finally { A.jumping = false; await request('unstray'); await request('pool', { from: 2, to: 10, gone: 'true' }); await request('case', { role: 'r23-skiff' }); await place(.5, 30.5); }
  });
  // R23-17: Pack Order, a hand-made ability from before. The server gives a pet the order to sit though another plugin will not have it sit. The pet decides nothing for itself until that plugin objects no more (corrected after a review, before the first run:
  // one that does so meets the objection once more at once, and stands there with its order from then on, which nothing here could see): with the order left on it, it sits down then.
  await scenario('r23-pack', async () => {
    const wolf = async (name, extra) => (await request('mob', { type: 'WOLF', name, owned: 'true', ...extra })).notes['mob:' + name];
    await request('case', { role: 'r23-pack' }); await place(.5, 30.5); await deed('social.pack_order'); const told = await wolf('told', { x: 2.5 }); await wolf('other', { x: 3.5, z: 2.5 }); await sleep(900);
    await request('unsettled', { value: 'true' }); await A.touch(told); await sleep(600); let s = await request('snapshot'); const refused = s.toggled.filter(t => t === 'refused:WOLF:sits').length; await request('unsettled', { value: 'false' }); await request('minds', { name: 'other', value: 'true' });
    const later = []; for (let i = 0; i < 6; i++) { await sleep(300); s = await request('snapshot'); later.push(s.mobs.other.sitting); }
    await request('case', { role: 'r23-pack-heard' }); await place(.5, 30.5); await deed('social.pack_order'); const again = await wolf('told', { x: 2.5 }); await wolf('other', { x: 3.5, z: 2.5 }); await sleep(900); await A.touch(again); await sleep(600); await request('minds', { name: 'other', value: 'true' }); await sleep(1500); s = await request('snapshot');
    expect('R23-17:a-pet-another-plugin-would-not-have-sit-is-left-with-no-order-and-one-nobody-objects-to-sits', refused > 0 && later.every(x => !x) && s.mobs.other.sitting, { later, refused, unhindered: s.mobs.other.sitting });
    await request('case', { role: 'r23-pack' });
  });
  // R23-28, added with the corrections after the first two reviews. A look from elsewhere that a crouch asked for was over a tick later, by that very crouch: the server marks a crouch only after it has told of it. An old fault of the act (round 6b), found by reading.
  await scenario('r23-view', async () => {
    await request('case', { role: 'r23-view' }); await place(.5, 30.5); await request('at', { x: 5, y: 64, z: 0, data: 'minecraft:gold_block' }); await feat('peek', 'on_sneak tell holder/near:gold_block[]:8.do-view-6'); await sleep(900);
    await A.sneak(true); await sleep(900); let s = await request('snapshot'); const held = { mode: me(s).mode, rests: rests(s, 'peek') }; await A.sneak(false); await sleep(300); s = await request('snapshot'); const letGo = me(s).mode;
    await A.sneak(true); await sleep(500); s = await request('snapshot'); const again = me(s).mode; await A.sneak(false);
    expect('R23-28:the-crouch-that-asks-for-a-view-does-not-end-it-and-the-next-one-does', held.mode === 'SPECTATOR' && held.rests && letGo === 'SPECTATOR' && again === 'SURVIVAL', { held, letGo, again });
    await request('at', { x: 5, y: 64, z: 0, data: 'minecraft:air' }); await sleep(1500); await request('case', { role: 'r23-view' });
  });
  // R23-29, added after the third review: what is written on somebody who hung in the air when the server was killed. The repair of another act had taken over the call that gives back how they flew.
  await scenario('r23-hung', async () => {
    await request('case', { role: 'r23-hung' }); await place(.5, 30.5); await request('hung'); let s = await request('snapshot'); const before = { speed: me(s).flySpeed, note: me(s).hungNote };
    await A.leave(); await sleep(400); await A.join(); await sleep(900); s = await request('snapshot'); const after = { speed: Math.round(me(s).flySpeed * 1000) / 1000, note: me(s).hungNote, allowed: me(s).allowFlight, flying: me(s).flying };
    expect('R23-29:whoever-hung-in-the-air-when-the-server-was-killed-is-let-down-once-they-are-back', before.speed === 0 && before.note && after.speed === .1 && !after.note && !after.allowed && !after.flying, { before, after });
    await request('case', { role: 'r23-hung' });
  });
  await scenario('r23-pose', async () => {
    const EASE = [0, 0, 0, 0, 0, 0, -10, 0, -10, -15, 0, 10, -1, 0, -1, 1, 0, 1], BOWED = [30, ...EASE.slice(1)], STATUE = [0, -30, 0, 0, 12, 0, -15, 0, -20, -10, 0, 170, -20, 0, -6, 20, 0, 6], WHO = 'on_block_inspect tell holder.do-pose-4-3-3-1-5-3';
    const like = (row, angles) => !!row && row.angles.every((v, i) => Math.abs(v - angles[i]) < .05), fresh = async role => { await request('unstand'); await request('case', { role }); await place(.5, 30.5); }, brief = row => row && { angles: row.angles, arms: row.arms, holds: row.holds };
    await fresh('r23-pose'); await feat('statue', WHO); await request('stand', { name: 'plain', x: 2.5, z: 2.5 }); await request('stand', { name: 'bowed', x: .5, z: -2.5, bows: 30, arms: 'true' }); await request('stand', { name: 'far', x: 7.5, z: .5 }); await sleep(900);
    let from = mark(A), lit = A.kinds.wax_on || 0; A.client.write('block_place', { hand: 'main_hand', location: { x: 2, y: 63, z: 0 }, direction: 1, cursorX: .5, cursorY: 1, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++A.sequence });
    const turns = []; for (let i = 0; i < 12; i++) { turns.push((await request('snapshot')).poses.plain.angles[1]); await sleep(40); } await sleep(500); let s = await request('snapshot');
    expect('R23-20:a-click-with-the-item-and-the-armor-stands-nearby-strike-its-pose', like(s.poses.plain, STATUE) && like(s.poses.bowed, STATUE) && s.poses.plain.arms && like(s.poses.far, EASE) && !s.poses.far.arms && rests(s, 'statue') && (A.kinds.wax_on || 0) > lit && quiet(A, from).length === 0,
      { plain: brief(s.poses.plain), bowed: brief(s.poses.bowed), far: brief(s.poses.far), rests: rests(s, 'statue'), shown: (A.kinds.wax_on || 0) - lit, said: quiet(A, from) });
    expect('R23-21:they-turn-into-it-before-everybodys-eyes', turns.some(v => v < -.5 && v > -29.5) && turns.every((v, i) => !i || v <= turns[i - 1] + .01), { turns });
    // Where all of them have the pose they stand as each did before, and the arms one of them was given are gone; nothing of the plugin's stays with them.
    await feat('second', WHO); await sleep(900); await A.click(2, 63, 0); await sleep(900); s = await request('snapshot');
    expect('R23-22:where-all-have-it-each-stands-as-it-did-before', like(s.poses.plain, EASE) && like(s.poses.bowed, BOWED) && !s.poses.plain.arms && s.poses.bowed.arms && s.poses.plain.marked.length === 0 && s.poses.bowed.marked.length === 0 && rests(s, 'second'),
      { plain: brief(s.poses.plain), bowed: brief(s.poses.bowed), marked: [s.poses.plain.marked, s.poses.bowed.marked], rests: rests(s, 'second') });
    // Another item's pose over the first, one arranged by somebody else in between, and one that was given something to hold: each goes back to how it stood when no item's pose was on it, and what is held is never dropped.
    await fresh('r23-pose-over'); await request('stand', { name: 'bowed', x: .5, z: -2.5, bows: 30 }); await request('stand', { name: 'moved', x: 2.5, z: 2.5 }); await feat('first', WHO); await sleep(900); await A.click(2, 63, 0); await sleep(900);
    await request('arrange', { name: 'moved', bows: -20 }); await request('arrange', { name: 'bowed', holds: 'STICK' }); const OTHER = 'on_block_inspect tell holder.do-pose-4-0-0-3-3-7';
    await feat('other', OTHER); await sleep(900); await A.click(2, 63, 0); await sleep(900); s = await request('snapshot'); const over = [s.poses.bowed, s.poses.moved].map(brief), alike = JSON.stringify(over[0].angles) === JSON.stringify(over[1].angles);
    await feat('third', OTHER); await sleep(900); await A.click(2, 63, 0); await sleep(900); s = await request('snapshot'); const back = { bowed: brief(s.poses.bowed), moved: brief(s.poses.moved) };
    const MOVED = [-20, 0, 0, ...STATUE.slice(3)];
    expect('R23-23:after-two-items-poses-each-stands-as-it-did-before-either-or-as-somebody-arranged-it-since', alike && Math.abs(over[0].angles[0] - 35) < .05 && like(s.poses.bowed, BOWED) && like(s.poses.moved, MOVED), { over, back });
    expect('R23-24:a-stand-that-holds-something-keeps-its-arms-and-what-it-holds', back.bowed.arms && back.bowed.holds === 'STICK' && !back.moved.arms, back);
    // Somebody's machinery: hidden, a marker, not to be hurt. And nothing in adventure mode.
    await fresh('r23-pose-not'); await feat('statue', WHO); await request('stand', { name: 'unseen', x: 2.5, z: 2.5, unseen: 'true' }); await request('stand', { name: 'marker', x: .5, z: -2.5, marker: 'true' }); await request('stand', { name: 'unhurt', x: -1.5, z: 1.5, unhurt: 'true' }); await sleep(900);
    await A.click(2, 63, 0); await sleep(900); s = await request('snapshot'); const machines = { stay: ['unseen', 'marker', 'unhurt'].every(n => like(s.poses[n], EASE) && !s.poses[n].arms), rests: rests(s, 'statue') };
    await request('stand', { name: 'plain', x: 2.5, z: -2.5 }); await request('mode', { mode: 'ADVENTURE' }); await sleep(400); await A.click(2, 63, 0); await sleep(900); s = await request('snapshot'); const adventure = { stays: like(s.poses.plain, EASE), rests: rests(s, 'statue') };
    await request('mode', { mode: 'SURVIVAL' }); await sleep(400); await A.click(2, 63, 0); await sleep(900); s = await request('snapshot');
    expect('R23-25:hidden-ones-markers-and-those-not-to-be-hurt-are-left-and-whoever-is-in-adventure-mode-poses-none', machines.stay && !machines.rests && adventure.stays && !adventure.rests && like(s.poses.plain, STATUE) && rests(s, 'statue'),
      { machines, adventure, then: brief(s.poses.plain), rests: rests(s, 'statue') });
    await fresh('r23-pose-denied'); await request('stand', { name: 'plain', x: 2.5, z: 2.5 }); await feat('denied', WHO); await request('permit', { node: 'obtuseloot.verb.pose', value: 'false' }); await sleep(1200);
    await A.click(2, 63, 0); await sleep(900); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.pose', value: 'true' });
    expect('R23-26:whoever-is-denied-the-act-poses-none', like(s.poses.plain, EASE) && !s.poses.plain.arms && !rests(s, 'denied'), { plain: brief(s.poses.plain), rests: rests(s, 'denied') });
    // Added 2026-12-29 after a fourth review: a stand is refused by the event alone, with no guard there that is asked directly. The other one strikes the pose.
    await fresh('r23-pose-spot'); await request('stand', { name: 'guarded', x: 2.5, z: 2.5 }); await request('stand', { name: 'free', x: .5, z: -2.5 }); await request('untouched', { stand: 'guarded', value: 'true' }); await feat('statue', WHO); await sleep(900);
    await A.click(2, 63, 0); await sleep(900); s = await request('snapshot');
    expect('R23-30:a-stand-that-a-plugin-guards-by-the-event-alone-is-left-and-the-other-strikes-the-pose', like(s.poses.guarded, EASE) && !s.poses.guarded.arms && like(s.poses.free, STATUE) && rests(s, 'statue'), { guarded: brief(s.poses.guarded), free: brief(s.poses.free), rests: rests(s, 'statue') });
    await request('unstand'); await request('case', { role: 'r23-pose' });
  });
  // Round 24, added 2026-12-30 before its first run (README): a ghost that goes the holder's last way again, the land as a small model, and small images of blocks that were lost.
  await scenario('r24-ghost', async () => {
    const heads = s => s.images.filter(i => i.kind === 'ITEM_DISPLAY'), brief = i => i && { look: i.look, of: i.of, at: i.at, kept: i.kept, seen: i.seen }, crouch = async () => { await A.sneak(true); await A.sneak(false); };
    const follow = async most => { const seen = []; for (let i = 0; i < most; i++) { const s = await request('snapshot'), one = heads(s)[0]; if (!one && seen.length) break; if (one) seen.push([s.tick, one.at[0], one.at[1], one.id]); await sleep(60); } return seen; };
    // Whoever has gone nowhere has no way to go over, and nothing is spent.
    await request('case', { role: 'r24-ghost' }); await place(.5, 12.5); await feat('pace', 'on_sneak tell holder.do-ghost-20'); await sleep(1500); await crouch(); await sleep(300); let s = await request('snapshot');
    expect('R24-1:whoever-has-stood-still-has-no-ghost-and-nothing-is-spent', heads(s).length === 0 && !rests(s, 'pace'), { shown: heads(s).map(brief), rests: rests(s, 'pace') });
    // Ten blocks along the lane, two seconds of it; the other player stands beside the way.
    await A.walk(10); let from = mark(A); const souls = [A.motes.length, B.motes.length]; A.client.write('player_input', { inputs: { shift: true } }); await sleep(120); const first = heads(await request('snapshot'))[0]; A.client.write('player_input', { inputs: { shift: false } });
    const seen = await follow(120), xs = seen.map(v => v[1]); s = await request('snapshot');
    expect('R24-2:the-holders-head-goes-their-way-again-from-where-they-set-out-to-where-they-are', first?.look === 'PLAYER_HEAD' && first.of === 'OLAlpha' && first.kept === false && xs.length > 5 && xs.every((x, i) => !i || x >= xs[i - 1] - 1e-6) && xs[0] < 3 && xs.at(-1) > 9.5 && xs.at(-1) <= 10.6
      && seen.every(v => Math.abs(v[2] - 65.62) < .3) && heads(s).length === 0 && rests(s, 'pace') && quiet(A, from).length === 0, { first: brief(first), from: xs[0], to: xs.at(-1), looks: xs.length, height: seen[0]?.[2], left: heads(s).length, rests: rests(s, 'pace'), said: quiet(A, from) });
    // The rings about the holder at its start and its end are of the same small lights: counted are those well behind them.
    const took = seen.length ? seen.at(-1)[0] - seen[0][0] : 0, wisps = [A, B].map((p, i) => p.motes.slice(souls[i]).filter(m => m[0] === 'soul' && m[1] > 1 && m[1] < 8).length);
    expect('R24-3:as-fast-as-they-went-it-and-for-their-eyes-alone', took >= 28 && took <= 60 && JSON.stringify(first?.seen) === '["OLAlpha"]' && A.made.has(first?.id) && A.gone.has(first?.id) && !B.made.has(first?.id) && wisps[0] >= 8 && wisps[1] === 0,
      { ticks: took, seen: first?.seen, told: [A.made.has(first?.id), B.made.has(first?.id)], wisps });
    // Who was put somewhere has just arrived there: twenty blocks by the server's hand are no way they went.
    await request('case', { role: 'r24-ghost-moved' }); await place(.5, 12.5); await feat('pace', 'on_sneak tell holder.do-ghost-20'); await sleep(1500); await request('goto', { player: A.name, x: 25.5 }); await sleep(900); await crouch(); await sleep(300); s = await request('snapshot');
    expect('R24-4:to-be-put-elsewhere-is-no-way-one-went', me(s).x === 25.5 && heads(s).length === 0 && !rests(s, 'pace'), { x: me(s).x, shown: heads(s).map(brief), rests: rests(s, 'pace') });
    await A.walk(-6); await A.sneak(true); await sleep(100); s = await request('snapshot'); const going = heads(s).length; await A.sneak(false); await request('hurt', { type: 'generic', amount: 1000 }); await sleep(300); s = await request('snapshot'); await sleep(2500);
    expect('R24-5:a-ghost-is-gone-with-its-holders-life', going === 1 && heads(s).length === 0, { going, after: heads(s).length });
    await request('case', { role: 'r24-ghost-denied' }); await place(.5, 12.5); await request('permit', { node: 'obtuseloot.verb.ghost', value: 'false' }); await feat('pace', 'on_sneak tell holder.do-ghost-20'); await sleep(1500); await A.walk(6); await crouch(); await sleep(300); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.ghost', value: 'true' });
    expect('R24-6:whoever-is-denied-the-act-has-no-ghost', heads(s).length === 0 && !rests(s, 'pace'), { shown: heads(s).length, rests: rests(s, 'pace') });
    await request('case', { role: 'r24-ghost' });
  });
  await scenario('r24-model', async () => {
    const blocks = s => s.images.filter(i => i.kind === 'BLOCK_DISPLAY'), heads = s => s.images.filter(i => i.kind === 'ITEM_DISPLAY'), sum = (list, of) => list.reduce((n, i) => n + of(i), 0), gold = s => blocks(s).filter(i => i.look === 'minecraft:gold_block');
    // Within sixteen blocks each column of the model is two blocks of land, and a block is a twentieth of a block on it. The land looked at is that of every odd x and z. The lane hangs high over the ground of this world, so grass is laid about it for this. A gold wall three high stands at x 5, from z -1 to 1: two columns side by side, alike.
    await request('case', { role: 'r24-model' }); await request('plain'); await request('wall', { from: 5, to: 5, data: 'minecraft:gold_block' });
    // And things that lie under something: a block of diamond under a slab, one of emerald under a carpet, a hole two deep under powder snow. And a fence joined on all four sides, a trapdoor level with the top of its block, and water in a barrier.
    for (const [x, y, data, z = 3] of [[-3, 64, 'diamond_block'], [-3, 65, 'oak_slab'], [-5, 64, 'emerald_block'], [-5, 65, 'red_carpet'], [-1, 66, 'powder_snow'], [-3, 64, 'oak_fence[east=true,north=true,south=true,west=true]', -3], [-1, 64, 'spruce_trapdoor[half=top]', -3], [1, 65, 'barrier[waterlogged=true]']]) await request('at', { x, y, z, data: 'minecraft:' + data });
    await place(.5, 8.5); await feat('land', 'on_block_inspect tell holder.do-model-16-10'); await sleep(900); let from = mark(A);
    A.client.write('block_place', { hand: 'main_hand', location: { x: 1, y: 63, z: 0 }, direction: 1, cursorX: .5, cursorY: 1, cursorZ: .5, insideBlock: false, worldBorderHit: false, sequence: ++A.sequence }); const began = Date.now(); await sleep(2000); let s = await request('snapshot'); const all = blocks(s), wall = gold(s), floor = all.filter(i => i.look === 'minecraft:stone' && Math.abs(i.beside[0] + .3) < .001 && Math.abs(i.beside[2] + .2) < .001); // the lane begins at x -5 of those looked at, and at z -3
    expect('R24-10:the-land-stands-before-the-holder-as-a-small-model', all.length > 3 && all.every(i => near(i.at[0], 2.4) && near(i.at[1], 64.7) && near(i.at[2], .5) && i.yaw === 0 && !i.kept && i.beside[1] === 0) && Math.abs(sum(all, i => i.big[0] * i.big[2]) - 2.56) < .001 && Math.max(...all.map(i => i.big[1])) <= 1.601
      && rests(s, 'land') && quiet(A, from).length === 0, { pieces: all.length, covers: sum(all, i => i.big[0] * i.big[2]), tallest: Math.max(...all.map(i => i.big[1])), at: all[0]?.at, rests: rests(s, 'land'), said: quiet(A, from) });
    expect('R24-11:a-wall-on-the-land-is-a-wall-on-the-model-where-it-stands-and-as-high', wall.length === 1 && Math.abs(wall[0].beside[0] - .2) < .001 && Math.abs(wall[0].beside[2] + .1) < .001 && Math.abs(wall[0].big[0] - .1) < .001 && Math.abs(wall[0].big[2] - .2) < .001 && floor.length > 0 && Math.abs(wall[0].big[1] - floor[0].big[1] - .15) < .001,
      { wall: wall[0] && [wall[0].beside, wall[0].big], floor: floor[0] && [floor[0].beside, floor[0].big] });
    const born = s.births.filter(b => b[0] === 'BLOCK_DISPLAY').map(b => b[1]), covered = look => blocks(s).filter(i => i.look === 'minecraft:' + look).map(i => [i.beside[0], i.beside[2], i.big[1]].map(v => Math.round(v * 1000) / 1000));
    expect('R24-12:it-is-laid-flat-first-and-then-rises', born.length === all.length && born.every(v => v < .002) && all.every(i => i.big[1] > .05), { born: born.length, tallest: Math.max(...born), pieces: all.length, least: Math.min(...all.map(i => i.big[1])) });
    const under = { planks: covered('oak_planks'), wool: covered('red_wool'), diamond: covered('diamond_block'), emerald: covered('emerald_block'), snow: covered('snow_block'), fence: covered('oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]'), hatch: covered('spruce_planks'), water: covered('blue_ice') }; under.planks.sort((a, b) => a[1] - b[1]);
    expect('R24-19:what-lies-under-something-is-nobodys-to-see-and-a-fence-is-no-lone-post', JSON.stringify(under) === JSON.stringify({ planks: [[-.2, -.2, .15], [-.2, .1, .2]], wool: [[-.3, .1, .15]], diamond: [], emerald: [], snow: [[-.1, .1, .25]], fence: [], hatch: [[-.1, -.2, .15]], water: [[0, .1, .2]] }), under);
    const head = heads(s)[0], ids = [...all, head].filter(Boolean).map(i => i.id); await A.walk(-4); await sleep(700); s = await request('snapshot'); const later = heads(s)[0];
    expect('R24-13:the-holders-small-head-goes-where-they-go-on-it', heads(s).length === 1 && head?.look === 'PLAYER_HEAD' && head.of === 'OLAlpha' && Math.abs(head.beside[0]) < .001 && Math.abs(head.big[0] - .18) < .001 && later.id === head.id && Math.abs(later.beside[0] + .2) < .001, { x: me(s).x, head: head && [head.beside, head.big, head.of], later: later?.beside });
    const told = [A.changes.get(head?.id) || 0, B.changes.get(head?.id) || 0]; await sleep(1200); const still = [A.changes.get(head?.id) || 0, B.changes.get(head?.id) || 0];
    expect('R24-9:while-they-stand-still-nobody-is-told-anything-more-of-it', told[0] > 1 && told[1] > 1 && still[0] === told[0] && still[1] === told[1], { told, still });
    const near2 = ids.filter(id => B.made.has(id) && !B.gone.has(id)).length; await request('hide', { player: B.name, other: A.name }); await sleep(900); s = await request('snapshot'); const hidden = ids.filter(id => !B.gone.has(id)).length, holder = ids.filter(id => A.made.has(id) && !A.gone.has(id)).length;
    expect('R24-14:whoever-is-near-sees-it-but-nobody-who-may-not-know-the-holder-is-there', near2 === ids.length && hidden === 0 && holder === ids.length && blocks(s).every(i => JSON.stringify(i.seen) === '["OLAlpha"]'), { pieces: ids.length, other: near2, hidden, holder });
    for (let i = 0; i < 120 && s.images.length; i++) { await sleep(100); s = await request('snapshot'); } const lasted = Date.now() - began; await sleep(200);
    expect('R24-15:it-is-gone-when-its-time-is-up', s.images.length === 0 && lasted > 9500 && lasted < 13500 && ids.every(id => A.gone.has(id)), { left: s.images.length, after: lasted });
    // Without the grass the lane is a cliff of a hundred and twenty-four blocks: the model is then as tall as it is wide, and no taller.
    // Something stands where it would: none is set up, and nothing is spent. The same item a step further back does it. Whoever walks off leaves it behind.
    await request('plain', { gone: 'true' }); await request('case', { role: 'r24-model-wall' }); await request('wall', { from: 2, to: 2, data: 'minecraft:stone' }); await place(.5, 30.5); await feat('land', 'on_block_inspect tell holder.do-model-16-60'); await sleep(900); await A.click(1, 63, 0); s = await request('snapshot'); const shut = { shown: s.images.length, rests: rests(s, 'land') };
    // A wall one block thick right before them, and a click on it: behind it the place is free, where they would not see what stands there.
    await request('wall', { from: 2, to: 2, data: 'minecraft:air' }); await request('wall', { from: 1, to: 1, data: 'minecraft:stone' }); await sleep(300); await A.click(1, 64, 0, 4); s = await request('snapshot');
    expect('R24-18:nor-behind-a-wall-they-stand-at', s.images.length === 0 && !rests(s, 'land'), { shown: s.images.length, rests: rests(s, 'land') });
    // Half slabs that hang over the place at the height of the holder's head: a model would stand in them.
    await request('case', { role: 'r24-model-low' }); for (const x of [1, 2, 3]) for (const z of [-1, 0, 1]) await request('at', { x, y: 65, z, data: 'minecraft:oak_slab' });
    await place(.5, 30.5); await feat('low', 'on_block_inspect tell holder.do-model-16-10'); await sleep(900); await A.click(1, 63, 0); await sleep(600); s = await request('snapshot');
    expect('R24-32:nor-where-something-hangs-low', s.images.length === 0 && !rests(s, 'low'), { shown: s.images.length, rests: rests(s, 'low') });
    for (let i = 0; i < 120 && s.images.length; i++) { await sleep(100); s = await request('snapshot'); }
    // A room with a carpet, two blocks high: the carpet is no step, and the model stands as high as anywhere.
    await request('case', { role: 'r24-model-room' }); for (const x of [0, 1, 2, 3]) for (const z of [-1, 0, 1]) { await request('at', { x, z, data: 'minecraft:red_carpet' }); await request('at', { x, y: 66, z, data: 'minecraft:stone' }); }
    await place(.5, 30.5); await feat('room', 'on_block_inspect tell holder.do-model-16-10'); await sleep(900); await A.click(1, 64, 0); await sleep(600); s = await request('snapshot'); const room = blocks(s).map(i => i.at[1]), feet = me(s).y;
    expect('R24-31:on-a-carpet-it-stands-as-high-as-anywhere', room.length > 0 && room.every(y => near(y, feet + .7)) && feet < 64.1 && rests(s, 'room'), { pieces: room.length, at: room[0], feet, rests: rests(s, 'room') });
    for (let i = 0; i < 120 && s.images.length; i++) { await sleep(100); s = await request('snapshot'); }
    await request('case', { role: 'r24-model-hill' }); await place(.5, 30.5);
    // Uphill: the ground is a block higher from the next block on. It stands on that.
    await request('wall', { from: 1, to: 1, data: 'minecraft:air' }); for (const x of [1, 2, 3]) for (const z of [-1, 0, 1]) await request('at', { x, z, data: 'minecraft:stone' }); await sleep(300); await feat('hill', 'on_block_inspect tell holder.do-model-16-10'); await sleep(900); await A.click(1, 64, 0, 4); await sleep(600); s = await request('snapshot'); const hill = blocks(s).map(i => i.at[1]);
    expect('R24-30:uphill-it-stands-on-the-ground-there', hill.length > 3 && hill.every(y => near(y, 65.1)) && rests(s, 'hill'), { pieces: hill.length, at: hill[0], rests: rests(s, 'hill') });
    for (let i = 0; i < 120 && s.images.length; i++) { await sleep(100); s = await request('snapshot'); }
    for (const x of [1, 2, 3]) for (const z of [-1, 0, 1]) await request('at', { x, z, data: 'minecraft:air' }); await feat('land', 'on_block_inspect tell holder.do-model-16-60'); await sleep(900); await A.click(1, 63, 0); await sleep(1500); s = await request('snapshot'); const open = { shown: s.images.length, rests: rests(s, 'land'), tallest: Math.max(0, ...blocks(s).map(i => i.big[1])) }; await A.walk(19); await sleep(900); s = await request('snapshot');
    expect('R24-16:none-in-a-wall-and-one-that-its-holder-walks-off-from-is-taken-away', shut.shown === 0 && !shut.rests && open.shown > 3 && open.rests && Math.abs(open.tallest - 1.6) < .001 && me(s).x > 18.9 && s.images.length === 0, { shut, open, x: me(s).x, after: s.images.length });
    await request('case', { role: 'r24-model-denied' }); await place(.5, 30.5); await request('permit', { node: 'obtuseloot.verb.model', value: 'false' }); await feat('land', 'on_block_inspect tell holder.do-model-16-10'); await sleep(900); await A.click(1, 63, 0); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.model', value: 'true' });
    expect('R24-17:whoever-is-denied-the-act-has-no-model', s.images.length === 0 && !rests(s, 'land'), { shown: s.images.length, rests: rests(s, 'land') });
    await request('plain', { gone: 'true' }); await request('case', { role: 'r24-model' });
  });
  await scenario('r24-ruins', async () => {
    const images = s => s.images.map(i => [i.look, ...i.at]).sort((a, b) => a[1] - b[1] || a[2] - b[2] || a[3] - b[3]), crouch = async () => { await A.sneak(true); await A.sneak(false); await sleep(300); }, WHO = 'on_sneak tell holder.do-ruins-8-60', at = (x, data, z = 0) => request('at', { x, z, data: 'minecraft:' + data });
    // Three blocks, one laid on its side, and a flower. The other player breaks one of them, the holder the rest.
    await request('case', { role: 'r24-ruins' }); await place(.5, 6.5); await feat('mason', WHO); await request('stock', { player: B.name, type: 'IRON_PICKAXE' }); await at(2, 'dirt'); await at(3, 'quartz_pillar[axis=x]'); await at(4, 'dirt'); await at(1, 'poppy', 1); await sleep(900);
    await crouch(); let s = await request('snapshot'); const none = { shown: s.images.length, rests: rests(s, 'mason') };
    await A.mine(2, 64, 0); await A.mine(3, 64, 0); await A.dig(1, 64, 1); await B.mine(4, 64, 0);
    const gone = []; for (const [x, z] of [[2, 0], [3, 0], [4, 0], [1, 1]]) gone.push((await request('look', { x, z })).notes.look);
    let from = mark(A); await crouch(); await sleep(600); s = await request('snapshot'); const shown = s.images;
    expect('R24-20:nothing-missing-nothing-spent', none.shown === 0 && !none.rests, none);
    expect('R24-21:what-the-holder-broke-shows-itself-where-it-stood-turned-as-it-was', gone.every(v => v === 'minecraft:air') && JSON.stringify(images(s)) === JSON.stringify([['minecraft:dirt', 2, 64, 0], ['minecraft:quartz_pillar[axis=x]', 3, 64, 0]]) && shown.every(i => i.big.every(v => Math.abs(v - .5) < .001) && i.beside.every(v => Math.abs(v - .25) < .001) && !i.kept)
      && rests(s, 'mason') && quiet(A, from).length === 0, { gone, images: images(s), big: shown[0]?.big, beside: shown[0]?.beside, rests: rests(s, 'mason'), said: quiet(A, from) });
    expect('R24-22:for-the-holders-eyes-alone', shown.length === 2 && shown.every(i => JSON.stringify(i.seen) === '["OLAlpha"]' && A.made.has(i.id) && !B.made.has(i.id)), { seen: shown.map(i => i.seen) });
    // One is set there again, with another kind: its image goes and the other stays; with the second it is over, long before its minute.
    await at(2, 'stone'); await sleep(900); s = await request('snapshot'); const one = images(s); await at(3, 'quartz_pillar'); await sleep(1400); s = await request('snapshot');
    expect('R24-23:where-a-block-stands-again-its-image-goes-and-with-the-last-it-is-over', one.length === 1 && one[0][1] === 3 && s.images.length === 0, { one, left: s.images.length });
    // Whoever leaves the server has forgotten: the two places are empty again, and shown; come back, they are not, and nothing is spent.
    await request('case', { role: 'r24-ruins-left' }); await place(.5, 6.5); await feat('second', WHO); await sleep(900); await crouch(); await sleep(600); s = await request('snapshot'); const here = s.images.length; await A.leave(); s = await request('snapshot'); const left = s.images.length;
    await A.join(); await request('case', { role: 'r24-ruins-back' }); await place(.5, 6.5); await feat('third', WHO); await sleep(900); await crouch(); await sleep(600); s = await request('snapshot');
    expect('R24-28:whoever-leaves-the-server-takes-them-along-and-has-forgotten', here === 2 && left === 0 && s.images.length === 0 && !rests(s, 'third'), { here, left, back: s.images.length, rests: rests(s, 'third') });
    // A creeper's hole, or here TNT's: what is shown is what stood there and is gone, for whoever was near, who broke none of it. They die, and it is over; and it is remembered.
    await request('case', { role: 'r24-ruins-blast' }); await place(.5, 30.5); await request('wall', { from: 5, to: 6, data: 'minecraft:cobblestone' }); await feat('mason', WHO); await sleep(900); await request('blast', { x: 7.9, tnt: 'true' }); await sleep(900); await request('state', { health: 20 }); await crouch(); await sleep(600);
    s = await request('snapshot'); const hole = s.images, walls = []; for (const i of hole) walls.push((await request('look', { x: i.at[0], y: i.at[1], z: i.at[2] })).notes.look);
    expect('R24-24:what-a-blast-took-shows-itself-to-who-was-near', hole.length > 2 && hole.some(i => i.at[1] < 64) && hole.some(i => i.look === 'minecraft:cobblestone' && i.at[1] >= 64 && [5, 6].includes(i.at[0])) && hole.every(i => i.at[1] >= 64 ? i.look === 'minecraft:cobblestone' && [5, 6].includes(i.at[0]) : true) && walls.every(v => /^minecraft:(cave_)?air$/.test(v)) && new Set(hole.map(i => i.at.join())).size === hole.length && rests(s, 'mason'),
      { images: hole.length, wall: hole.filter(i => i.look === 'minecraft:cobblestone').length, stands: walls.filter(v => !/^minecraft:(cave_)?air$/.test(v)), rests: rests(s, 'mason') });
    await request('hurt', { type: 'generic', amount: 1000 }); await sleep(300); s = await request('snapshot'); const dead = s.images.length; await sleep(2500); await place(.5, 30.5); await feat('again', WHO); await sleep(900); await crouch(); await sleep(600); s = await request('snapshot');
    expect('R24-25:it-is-over-with-the-holders-life-and-a-death-makes-nobody-forget', dead === 0 && s.images.length === hole.length && rests(s, 'again'), { dead, after: s.images.length, before: hole.length });
    await request('goto', { player: A.name, x: 26.5 }); await sleep(900); s = await request('snapshot'); expect('R24-29:whoever-goes-far-off-leaves-them-behind', s.images.length === 0, { x: me(s).x, left: s.images.length });
    // A blast no thing makes. Glass stands now where the cobblestone stood, and of two that stood in one place the last is shown.
    await request('heal'); await request('case', { role: 'r24-ruins-bed' }); await place(.5, 30.5); await request('wall', { from: 5, to: 6, data: 'minecraft:glass' }); await feat('mason', WHO); await sleep(900); await request('blast', { x: 7.9 }); await sleep(900); await request('state', { health: 20 }); await crouch(); await sleep(600); s = await request('snapshot');
    expect('R24-26:nor-does-it-matter-what-made-the-blast', s.images.some(i => i.look === 'minecraft:glass') && !s.images.some(i => i.look === 'minecraft:cobblestone') && new Set(s.images.map(i => i.at.join())).size === s.images.length, { images: s.images.length, glass: s.images.filter(i => i.look === 'minecraft:glass').length });
    await request('goto', { player: A.name, x: 26.5 }); await sleep(900); await request('heal'); await request('case', { role: 'r24-ruins-denied' }); await place(.5, 30.5); await request('permit', { node: 'obtuseloot.verb.ruins', value: 'false' }); await feat('mason', WHO); await at(2, 'dirt'); await sleep(900); await A.mine(2, 64, 0); await crouch(); s = await request('snapshot'); const broken = (await request('look', { x: 2 })).notes.look; await request('permit', { node: 'obtuseloot.verb.ruins', value: 'true' });
    expect('R24-27:whoever-is-denied-the-act-is-shown-nothing', broken === 'minecraft:air' && s.images.length === 0 && !rests(s, 'mason'), { broken, shown: s.images.length, rests: rests(s, 'mason') });
    await request('case', { role: 'r24-ruins' });
  });
  await scenario('r19-dye', async () => {
    const creature = async (type, name, extra = {}) => (await request('mob', { type, health: 100, name, ...extra })).notes['mob:' + name];
    await request('case', { role: 'r19-dye' }); await place(.5, 30.5); await feat('brush', 'on_entity_inspect tell target.do-dye-red'); let id = await creature('SHEEP', 'sheep', { colour: 'WHITE' }); await sleep(900);
    let from = mark(A); await A.touch(id); await sleep(600); let s = await request('snapshot');
    expect('R19-6:a-sheep-clicked-with-the-item-takes-the-colour-as-if-dyed-by-hand', s.mobs.sheep.colour === 'RED' && rests(s, 'brush') && s.dyed.length === 1 && s.dyed[0] === 'SHEEP:RED:OLAlpha:SheepDyeWoolEvent' && quiet(A, from).length === 0,
      { colour: s.mobs.sheep.colour, rests: rests(s, 'brush'), announced: s.dyed, said: quiet(A, from) });
    // Red already: another is not begun and costs nothing.
    await feat('again', 'on_entity_inspect tell target.do-dye-red'); await sleep(900); await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R19-7:what-has-the-colour-already-is-left-and-nothing-is-spent', s.mobs.sheep.colour === 'RED' && !rests(s, 'again') && s.dyed.length === 1, { colour: s.mobs.sheep.colour, rests: rests(s, 'again'), announced: s.dyed });
    // Nothing a dye would take on: a cow, and a sheep that is shorn.
    await request('case', { role: 'r19-dye-not' }); await place(.5, 30.5); await feat('brush', 'on_entity_inspect tell target.do-dye-red'); const cow = await cowAt(); const shorn = await creature('SHEEP', 'shorn', { colour: 'WHITE', shorn: 'true', x: 2.5, z: 1.5 }); await sleep(900);
    await A.touch(cow); await sleep(500); await A.touch(shorn); await sleep(600); s = await request('snapshot');
    expect('R19-8:a-cow-and-a-shorn-sheep-take-no-colour-and-nothing-is-spent', s.mobs.shorn.colour === 'WHITE' && !rests(s, 'brush') && s.dyed.length === 0, { shorn: s.mobs.shorn.colour, rests: rests(s, 'brush'), announced: s.dyed });
    // The collar of the holder's own wolf, and not the collar of somebody else's.
    await request('case', { role: 'r19-dye-collar' }); await place(.5, 4.5); await feat('brush', 'on_entity_inspect tell target.do-dye-lime'); const theirs = await creature('WOLF', 'theirs', { owned: 'true', player: B.name, x: 2.5, z: 1.5 }); await sleep(900);
    await A.touch(theirs); await sleep(600); s = await request('snapshot'); const other = { colour: s.mobs.theirs.colour, rests: rests(s, 'brush'), announced: s.dyed };
    const mine = await creature('WOLF', 'mine', { owned: 'true' }); await sleep(600); await A.touch(mine); await sleep(600); s = await request('snapshot');
    expect('R19-9:the-collar-of-the-holders-own-wolf-takes-the-colour-and-no-other-wolfs', other.colour === 'RED' && !other.rests && other.announced.length === 0 && s.mobs.mine.colour === 'LIME' && s.mobs.theirs.colour === 'RED' && rests(s, 'brush')
      && s.dyed.length === 1 && s.dyed[0] === 'WOLF:LIME:OLAlpha:EntityDyeEvent', { other, mine: s.mobs.mine.colour, theirs: s.mobs.theirs.colour, rests: rests(s, 'brush'), announced: s.dyed });
    // Another plugin lets nothing be dyed: the sheep keeps its colour. (Paid for, as R19-4.)
    await request('case', { role: 'r19-dye-refused' }); await place(.5, 30.5); await request('undyed', { value: 'true' }); await feat('brush', 'on_entity_inspect tell target.do-dye-red'); id = await creature('SHEEP', 'sheep', { colour: 'WHITE' }); await sleep(900);
    await A.touch(id); await sleep(600); s = await request('snapshot');
    expect('R19-10:what-another-plugin-would-not-have-dyed-keeps-its-colour', s.mobs.sheep.colour === 'WHITE' && s.dyed.length === 1 && s.dyed[0].startsWith('refused:SHEEP:RED'), { colour: s.mobs.sheep.colour, announced: s.dyed, paid: rests(s, 'brush') });
    // Whoever is denied the act: nothing is dyed and nothing is paid.
    await request('case', { role: 'r19-dye-denied' }); await place(.5, 30.5); await feat('brush', 'on_entity_inspect tell target.do-dye-red'); await request('permit', { node: 'obtuseloot.verb.dye', value: 'false' }); id = await creature('SHEEP', 'sheep', { colour: 'WHITE' }); await sleep(1200);
    await A.touch(id); await sleep(600); s = await request('snapshot'); await request('permit', { node: 'obtuseloot.verb.dye', value: 'true' });
    expect('R19-11:whoever-is-denied-the-act-dyes-nothing', s.mobs.sheep.colour === 'WHITE' && !rests(s, 'brush') && s.dyed.length === 0, { colour: s.mobs.sheep.colour, rests: rests(s, 'brush'), announced: s.dyed });
    await request('case', { role: 'r19-dye' });
  });
  await scenario('r19-camp', async () => {
    // The holder has a place of their own to wake at, at block 2, as a bed would give them. Camp is made at 20.5; they die somewhere else.
    const smoke = p => p.kinds.campfire_cosy_smoke || 0, die = async () => { const deaths = A.deaths; await request('hurt', { type: 'generic', amount: 1000 }); await sleep(2500); const s = await request('snapshot'); return { s, died: A.deaths - deaths, x: me(s).x, health: me(s).health, bed: me(s).bed }; };
    const BED = '[2,64,0]', at = (v, w) => Math.abs(v - w) < .01, bedside = x => Math.abs(x - 2.5) < 1.6;
    await request('case', { role: 'r19-camp' }); await place(20.5, 18.5); await request('bed', { x: 2 }); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900);
    let seen = [smoke(A), smoke(B)], from = mark(A); await A.click(22, 63, 0); await sleep(600); let s = await request('snapshot');
    expect('R19-12:a-click-with-the-item-makes-camp-which-is-seen-and-not-told', rests(s, 'tent') && smoke(A) > seen[0] && smoke(B) > seen[1] && quiet(A, from).length === 0 && JSON.stringify(me(s).bed) === BED,
      { rests: rests(s, 'tent'), smoke: [smoke(A) - seen[0], smoke(B) - seen[1]], said: quiet(A, from), bed: me(s).bed });
    // Its holder sees where it is from then on, and nobody else does.
    seen = [smoke(A), smoke(B)]; await sleep(6500); const wisps = [smoke(A) - seen[0], smoke(B) - seen[1]];
    expect('R19-13:the-camp-shows-itself-to-its-holder-alone', wisps[0] >= 2 && wisps[0] <= 5 && wisps[1] === 0, { wisps });
    // They die fourteen blocks off: they wake at the camp, with their own place to wake what it was.
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); let woke = await die();
    expect('R19-14:whoever-dies-wakes-at-their-camp-and-their-own-bed-is-what-it-was', woke.died === 1 && at(woke.x, 20.5) && woke.health === 20 && JSON.stringify(woke.bed) === BED, { ...woke, s: undefined });
    // Once: the next death is the game's own.
    await request('goto', { player: A.name, x: 12.5 }); await sleep(500); woke = await die();
    expect('R19-15:once', woke.died === 1 && bedside(woke.x), { ...woke, s: undefined });
    // Another plugin has its own place for the dead: they wake there, and the camp is not used up by it.
    await request('case', { role: 'r19-camp-elsewhere' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900); await A.click(22, 63, 0); await sleep(600);
    await request('elsewhere', { x: 10.5 }); await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const sent = await die();
    await request('elsewhere', {}); await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const then = await die();
    expect('R19-16:a-plugin-with-its-own-place-for-the-dead-is-obeyed-and-the-camp-is-kept', sent.died === 1 && at(sent.x, 10.5) && then.died === 1 && at(then.x, 20.5), { sent: { ...sent, s: undefined }, then: { ...then, s: undefined } });
    // The ground of the camp is no place to wake at any more (a cobweb where they would stand): the game's own place, and nobody is put in the web.
    await request('case', { role: 'r19-camp-spoiled' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900); await A.click(22, 63, 0); await sleep(600);
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); await request('at', { x: 20, y: 64, z: 0, data: 'minecraft:cobweb' }); const spoiled = await die(); await request('at', { x: 20, y: 64, z: 0, data: 'minecraft:air' });
    // It was not used up: with the web gone it is a place to wake at again, and the next death wakes there.
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const mended = await die();
    expect('R19-17:a-camp-that-is-no-place-to-wake-at-is-not-woken-at-and-is-kept-for-when-it-is', spoiled.died === 1 && bedside(spoiled.x) && mended.died === 1 && at(mended.x, 20.5), { spoiled: { ...spoiled, s: undefined }, mended: { ...mended, s: undefined } });
    // No camp where waking would hurt, and none that was not asked for by a click: nothing is made and nothing is paid.
    await request('case', { role: 'r19-camp-not' }); await place(20.5, -4.5); await request('at', { x: 20, y: 64, z: 0, data: 'minecraft:cobweb' }); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900);
    seen = [smoke(A)]; await A.click(22, 63, 0); await sleep(600); s = await request('snapshot'); const web = { rests: rests(s, 'tent'), smoke: smoke(A) - seen[0] }; await request('at', { x: 20, y: 64, z: 0, data: 'minecraft:air' });
    await feat('pushy', 'on_sneak tell holder.do-camp-5'); await sleep(900); seen = [smoke(A)]; await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot'); const unasked = { rests: rests(s, 'pushy'), smoke: smoke(A) - seen[0] };
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const none = await die();
    expect('R19-18:no-camp-where-waking-would-hurt-and-none-by-itself', !web.rests && web.smoke === 0 && !unasked.rests && unasked.smoke === 0 && none.died === 1 && bedside(none.x), { web, unasked, none: { ...none, s: undefined } });
    // Whoever is denied the act: no camp and nothing paid.
    await request('case', { role: 'r19-camp-denied' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await request('permit', { node: 'obtuseloot.verb.camp', value: 'false' }); await sleep(1200);
    await A.click(22, 63, 0); await sleep(600); s = await request('snapshot'); const barred = { rests: rests(s, 'tent') }; await request('permit', { node: 'obtuseloot.verb.camp', value: 'true' });
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const denied = await die();
    expect('R19-19:whoever-is-denied-the-act-has-no-camp', !barred.rests && denied.died === 1 && bedside(denied.x), { barred, denied: { ...denied, s: undefined } });
    // R19-20 to R19-22, added 2026-12-28 with the fixes a review asked for; each is first run on the build before them, where it has to fail (README).
    // A plugin that chose its place for the dead before this one was heard (at the ordinary priority, as an arena does) is obeyed too, and the camp is kept.
    await request('case', { role: 'r19-camp-earlier' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900); await A.click(22, 63, 0); await sleep(600);
    await request('elsewhere', { x: 10.5, early: 'true' }); await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const early = await die();
    await request('elsewhere', { early: 'true' }); await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const after = await die();
    expect('R19-20:a-plugin-that-chose-its-place-before-is-obeyed-as-well-and-the-camp-is-kept', early.died === 1 && at(early.x, 10.5) && after.died === 1 && at(after.x, 20.5), { early: { ...early, s: undefined }, after: { ...after, s: undefined } });
    // A plugin does the respawning for somebody dead (as one that skips the death screen): they wake at the camp all the same.
    await request('case', { role: 'r19-camp-respawned' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await sleep(900); await A.click(22, 63, 0); await sleep(600);
    await request('goto', { player: A.name, x: 6.5 }); await sleep(500); await request('respawns', { value: 'true' }); A.stays = true; let raised;
    try { raised = await die(); } finally { A.stays = false; await request('respawns', { value: 'false' }); }
    // Corrected 2026-12-28 after its first run (README): the check counted the death by the health the player's game is told of, and the server tells of health once a tick, by which time the plugin has respawned
    // them: no game is ever told of this death. That it took place is shown by the reason of the respawn, which the server gives only for somebody dead, and by where they stand: they died at 6.5.
    expect('R19-21:whoever-a-plugin-respawns-wakes-at-their-camp', at(raised.x, 20.5) && raised.health === 20 && raised.s.notes.respawned === 'PLUGIN', { ...raised, s: undefined, reason: raised.s.notes.respawned });
    // In adventure mode no camp is made, and whoever dies in adventure mode wakes where the game says, their camp kept.
    await request('case', { role: 'r19-camp-adventure' }); await place(20.5, -4.5); await feat('tent', 'on_block_inspect tell holder.do-camp-5'); await request('mode', { mode: 'ADVENTURE' }); await sleep(900);
    seen = [smoke(A)]; await A.click(22, 63, 0); await sleep(600); s = await request('snapshot'); const adventure = { rests: rests(s, 'tent'), smoke: smoke(A) - seen[0], mode: me(s).mode };
    await request('mode', { mode: 'SURVIVAL' }); await sleep(300); await A.click(22, 63, 0); await sleep(600); s = await request('snapshot'); const made = rests(s, 'tent');
    await request('goto', { player: A.name, x: 6.5 }); await request('mode', { mode: 'ADVENTURE' }); await sleep(500); const bound = await die();
    await request('mode', { mode: 'SURVIVAL' }); await request('goto', { player: A.name, x: 6.5 }); await sleep(500); const free = await die();
    expect('R19-22:no-camp-in-adventure-mode-and-none-woken-at-from-it', adventure.mode === 'ADVENTURE' && !adventure.rests && adventure.smoke === 0 && made && bound.died === 1 && bedside(bound.x) && free.died === 1 && at(free.x, 20.5),
      { adventure, made, bound: { ...bound, s: undefined }, free: { ...free, s: undefined } });
    await request('bed', {}); await request('case', { role: 'r19-camp' });
  });
  await scenario('r25-nearby', async () => {
    await request('case', { role: 'r25-led' }); await place(14.5, 60.5); await poppy(); await feat('leader', 'on_world_scan tell holder/near:poppy[]:8.where'); await sleep(400);
    const got = await crossing(), key = (await request('snapshot')).items.leader.key, used = async () => (await request('in-use')).notes.inUse[key] || [];
    const before = await used(); await A.dig(19, 64, 3); const after = await used();
    expect('R25-1:what-led-its-holder-somewhere-is-in-use-there', got.top.length === 1 && got.top[0].includes('poppy') && before.length === 0 && after.length === 1 && after[0].startsWith('perception.sense#'), { got, before, after });
    // Added after the review of 6115c0a: one ability of B's item only reads the mark that A's left on the ore, the next marks the ore anew, and only then is noted what the first found.
    await request('case', { role: 'r25-marks' }); await place(20.5, 24.5); await request('at', { x: 22, z: 0, data: 'minecraft:diamond_ore' }); await request('at', { x: 26, z: 0, data: 'minecraft:stone' });
    await request('sense', { item: 'first-marker', program: 'on_block_inspect tell target.remember' });
    await request('sense', { player: B.name, item: 'both', program: 'on_block_inspect holds 2 by clock tell target/near:mark_of_diamond_ore[]:6.where;on_block_inspect tell target/near:diamond_ore[]:6.remember' }); await sleep(400);
    await A.click(22, 64, 0); await settle('first-marker'); const from = B.chat.length; await B.click(26, 64, 0); await settle('both'); const heard = B.chat.slice(from).map(strip), marker = (await request('snapshot')).items['first-marker'].key;
    const thanks = async () => (await request('in-use')).notes.inUse[marker] || []; const early = await thanks(); await B.mine(22, 64, 0); const late = await thanks();
    expect('R25-3:whoever-left-the-mark-that-was-read-is-thanked', heard.length === 2 && /mark of diamond ore 2 blocks west$/.test(heard[0]) && /diamond ore marked$/.test(heard[1]) && early.length === 0 && late.length === 1, { heard, early, late });
    await request('clear'); await request('case', { role: 'r25-nearby' });
  });
  await scenario('r26-crouch', async () => {
    await request('case', { role: 'r26-crouch' }); await place(16.5, 60.5); await poppy(); await feat('minded', 'on_sneak tell holder/near:poppy[]:8.where + holder/near:poppy[]:8.do-view-4'); await sleep(900);
    const key = (await request('snapshot')).items.minded.key, used = async () => (await request('in-use')).notes.inUse[key] || [], mode = async () => { const s = await request('snapshot'); return s.players[A.name].mode; };
    const crouch = async () => { await A.sneak(true); await sleep(300); await A.sneak(false); await sleep(1500); return mode(); };
    // Looked through to its end and followed up: of use once. Then the next one is crouched out of.
    const first = await crouch(); await sleep(5500); const over = await mode(); await A.dig(19, 64, 3); const kept = await used();
    await settle('minded'); await poppy(); await sleep(400); const second = await crouch(); await A.sneak(true); await sleep(500); await A.sneak(false); const left = await mode(), refused = await used();
    expect('R26-1:crouching-out-of-a-view-nobody-asked-for-counts-against-it', first === 'SPECTATOR' && over === 'SURVIVAL' && kept.length === 1 && second === 'SPECTATOR' && left === 'SURVIVAL' && refused.length === 0, { first, over, kept, second, left, refused });
    await request('clear');
  });
  await scenario('r26-away', async () => {
    await request('trial', { 'one-in': 1000000 });
    try {
      // The same occasion twice: once with a view of four seconds, once with a deed that leaves its holder where they are. Seven seconds after, the five are over for one and not for the other.
      const watch = async (item, program) => {
        await request('case', { role: 'r26-away-' + item }); await place(16.5, 60.5); await poppy(); await feat(item, program); await sleep(900);
        const idle = (await request('watched')).notes.watched; await A.sneak(true); await sleep(300); await A.sneak(false); await sleep(1200);
        const mode = (await request('snapshot')).players[A.name].mode, early = (await request('watched')).notes.watched; await sleep(5500); const late = (await request('watched')).notes.watched, back = (await request('snapshot')).players[A.name].mode;
        await sleep(4500); return { idle, mode, early, late, back, last: (await request('watched')).notes.watched }; };
      const stays = await watch('stayer', 'on_sneak tell holder.do-weight-quarter-3'), looks = await watch('looker', 'on_sneak tell holder/near:poppy[]:8.do-view-4');
      expect('R26-2:the-five-seconds-stand-still-while-the-holder-looks-on-from-elsewhere', stays.idle === 0 && stays.mode === 'SURVIVAL' && stays.early === 1 && stays.late === 0 && looks.idle === 0 && looks.mode === 'SPECTATOR' && looks.early === 1 && looks.back === 'SURVIVAL' && looks.late === 1 && looks.last === 0, { stays, looks });
      // A blow on the body left behind fetches its owner back and strikes them: in the game, so it counts.
      await request('case', { role: 'r26-away-struck' }); await place(16.5, 18.5); await poppy(); await feat('struck', 'on_sneak tell holder/near:poppy[]:8.do-view-8'); await sleep(900);
      await A.sneak(true); await sleep(300); await A.sneak(false); await sleep(1500); const seen = await request('snapshot'), away = seen.players[A.name].mode, whole = seen.players[A.name].health;
      if (seen.likeness.length) await hit(B, seen.likeness[0]); await sleep(400); const now = await request('snapshot'), stood = (await request('watched')).notes.stood;
      expect('R26-3:the-blow-that-ends-a-view-is-counted', away === 'SPECTATOR' && now.players[A.name].mode === 'SURVIVAL' && whole === 20 && stood === 20, { away, back: now.players[A.name].mode, whole, stood, health: now.players[A.name].health });
    } finally { await request('trial', { 'one-in': 0 }); await request('clear'); }
  });
  // Round 30, added 2027-01-02 before its first run, and run first on the build before the fixes, where all four have to fail (README).
  await scenario('r30-audit', async () => {
    await request('case', { role: 'r30-effects' }); await place(.5, 30.5); await request('state', { health: 20 }); await feat('thin-skin', 'on_hurt tell holder.do-weight-quarter-3', { slot: 'CHEST' }); await sleep(900);
    await request('effect', { type: 'speed' }); await sleep(600); let s = await request('snapshot'); const good = rests(s, 'thin-skin');
    await settle('thin-skin'); await request('effect', { type: 'slowness' }); await sleep(600); s = await request('snapshot'); const bad = rests(s, 'thin-skin');
    expect('R30-1:an-effect-that-does-good-is-no-hurt', !good && bad && me(s).health === 20, { good, bad, health: me(s).health }); await settle('thin-skin'); await sleep(3000);
    await request('case', { role: 'r30-view' }); await place(16.5, 60.5); await poppy(); await feat('looker', 'on_sneak tell holder/near:poppy[]:8.do-view-8'); await sleep(900);
    await A.sneak(true); await sleep(300); await A.sneak(false); await sleep(1500); const away = me(await request('snapshot'));
    await request('unsent', { value: true }); await request('goto', { player: A.name, x: 4.5 }); await sleep(600); await request('unsent', { value: false }); const still = me(await request('snapshot'));
    await A.sneak(true); await sleep(600); await A.sneak(false); await sleep(400); const back = me(await request('snapshot'));
    expect('R30-2:a-refused-teleport-does-not-end-the-view', away.mode === 'SPECTATOR' && still.mode === 'SPECTATOR' && back.mode === 'SURVIVAL' && Math.abs(back.x - 16.5) < .1 && near(back.y, 64), { away: [away.mode, away.x, away.y], still: [still.mode, still.x, still.y], back: [back.mode, back.x, back.y] });
    await request('case', { role: 'r30-revived' }); await place(.5, 30.5); await request('state', { health: 20 }); await feat('kept', 'on_sneak tell holder.do-weight-quarter-3'); await sleep(900);
    await request('revived', { value: true }); await request('hurt', { type: 'generic', amount: 1000 }); await sleep(1200); await request('revived', { value: false });
    await A.sneak(true); await A.sneak(false); await sleep(600); s = await request('snapshot'); const lives = { health: me(s).health, answered: rests(s, 'kept') };
    expect('R30-3:whoever-is-revived-at-the-last-moment-keeps-their-abilities', lives.health === 10 && lives.answered, lives);
    const said = (await request('restart-only', { 'one-in': 7, reloads: 2 })).notes.restartOnly;
    expect('R30-4:every-reload-names-what-waits-for-a-restart', said.length === 3 && said[0].join() === 'ecology.unasked-pass-one-in' && said[1].join() === said[0].join() && said[2].length === 0, said);
    await request('state', { health: 20 }); await request('clear'); await request('case', { role: 'r30-audit' });
  });
  await scenario('before-restart', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'kept' }); await request('fixture', { abilities: 'mobility.fleetfoot', item: 'kept-boots', slot: 'FEET' }); await sleep(400);
    await request('sense', { item: 'kept-sense', program: 'on_block_inspect when holder.food above 3 tell target/near:poppy[]:8.where + target.kind' }); await sleep(400); const senseInfo = await A.command('ol info'); await request('at', { x: 24, z: 0, data: 'minecraft:diamond_ore' }); await request('goto', { player: A.name, x: 22.5 }); await request('sense', { item: 'kept-marker', program: 'on_block_inspect tell target.remember' }); await sleep(700); await A.click(24, 64, 0); await settle('kept-marker'); await place(.5, 30.5);
    await request('give', { item: 'kept' }); await request('sense', { item: 'kept-small', slot: 'HEAD', program: 'on_worn tell holder.do-size-2-5' }); await sleep(400); const info = await A.command('ol info'), s = await request('snapshot');
    const leader = s.items.leader?.key; fs.writeFileSync(path.join(root, 'kept.json'), JSON.stringify({ leader, used: leader && (await request('in-use')).notes.inUse[leader], marker: s.items['kept-marker'].key, info, senseInfo, sense: s.items['kept-sense'].abilities, key: s.players.OLAlpha.key, speed: s.players.OLAlpha.speed }));
    const odd = s.warnings.filter(w => !w.text.startsWith("Duplicated artifact '")); expect('R2:warnings', odd.length === 0 && (process.env.ONLY ? s.warnings.length <= 2 : s.warnings.length === 2), s.warnings);
  });
  await request('finish');
}
// Real fights: hits, jumps and arrows go through the server's own rules. Expectations N1 to N5.
const FIGHTERS = [
  { p: A, weapon: 'DIAMOND_SWORD', kind: 'sword', count: 4, critical: .35, walk: 2, pause: 650, armor: true },
  { p: B, weapon: 'NETHERITE_AXE', kind: 'axe', count: 4, critical: .3, walk: 2, pause: 1020, armor: false },
  { p: new Player('OLGamma'), weapon: 'IRON_SWORD', kind: 'sword', count: 5, critical: .1, walk: 3, pause: 650, armor: true },
  { p: new Player('OLDelta'), weapon: 'BOW', kind: 'bow', count: 3, critical: 0, walk: 0, near: 6, armor: true }];
let turn = Promise.resolve(); const ask = (...a) => (turn = turn.catch(() => {}).then(() => request(...a)));
const alive = (p, ids) => ids.filter(id => !p.gone.has(id));
async function strike(f, target) { // one swing, sometimes a falling one, which is what makes a hit critical
  const p = f.p; if (Math.random() < f.critical) { p.jumping = true; for (const y of [64.42, 64.75, 65, 65.17, 65.25, 65.24, 65.16, 65]) { p.y = y; await sleep(50); } }
  p.struck.clear(); p.client.write('attack', { entityId: target }); p.client.write('arm_animation', { hand: 'main_hand' }); await sleep(120); const hit = p.struck.has(target) || p.gone.has(target);
  if (p.jumping) { for (const y of [64.7, 64.3]) { p.y = y; await sleep(50); } p.y = 64; p.jumping = false; } return hit;
}
async function shoot(p, pitch = 2) { // a full draw along the lane, or up
  p.client.write('look', { yaw: -90, pitch, flags: { onGround: true, hasHorizontalCollision: false } }); p.client.write('use_item', { hand: 'main_hand', sequence: ++p.sequence, rotation: { x: -90, y: pitch } }); await sleep(1100);
  p.client.write('block_dig', { status: 5, location: { x: 0, y: 0, z: 0 }, face: 0, sequence: 0 }); await sleep(250);
}
async function fight(f, home, extra) {
  const p = f.p; p.fallen = false; if (f.weapon === 'BOW') await ask('goto', { player: p.name, x: home - 6, yaw: -90 }); const ids = (await ask('wave', { player: p.name, count: f.count, near: f.near ?? 4, ...extra })).notes['wave:' + p.name];
  const end = Date.now() + 60000; let way = 1; f.swings ??= 0; f.hits ??= 0;
  while (alive(p, ids).length && Date.now() < end && !p.fallen) {
    if (f.weapon === 'BOW') { await shoot(p); f.swings++; continue; }
    let hit = false; for (const id of alive(p, ids)) { f.swings++; if (hit = await strike(f, id)) break; } if (hit) f.hits++; const until = Date.now() + (hit ? f.pause - 120 : 100);
    for (let gone = 0; gone < f.walk && Date.now() < until && !extra; gone += .2) { if (Math.abs(p.x + way * .2 - home) > 8) way = -way; p.x += way * .2; await sleep(50); } way = -way; await sleep(Math.max(0, until - Date.now()));
  }
  const left = alive(p, ids).length; if (p.fallen) { await sleep(1000); await ask('wave', { player: p.name, count: 0 }); await sleep(500); } f.fights = (f.fights ?? 0) + 1; return left === 0;
}
async function changed(f, verb, before, from) { // N3
  const p = f.p; await sleep(1200); const now = (await ask('snapshot')).players[p.name], heard = p.chat.slice(from).map(strip), said = heard.filter(l => l.includes(' ' + verb + ': ')), at = heard.indexOf(said[0]);
  expect(`N3:${verb}:${p.name}:told`, said.length === 1 && new RegExp(`^Your ${f.kind} ${verb}: [A-Z][A-Za-z' ]+$`).test(said[0]) && /^[A-Z][^<_]*[.!?]$/.test(heard[at + 1]), heard.slice(Math.max(0, at), at + 3));
  expect(`N3:${verb}:${p.name}:same-item`, ['held', 'key', 'enchants'].every(k => now[k] === before[k]), [now.held, now.key, now.enchants]);
  const info = await p.command('ol info'); expect(`N3:${verb}:${p.name}:text`, loreFaults(now.lore).length === 0 && JSON.stringify(readable(info)) === JSON.stringify(readable([now.name, ...now.lore])), { info: readable(info), item: readable([now.name, ...now.lore]) });
}
async function fights() {
  const start = Date.now(), limit = start + 60000 * (process.env.MINUTES || 12), minutes = () => +((Date.now() - start) / 60000).toFixed(1); for (const f of FIGHTERS) await f.p.join();
  await Promise.all(FIGHTERS.map(async (f, lane) => {
    const p = f.p, home = .5 + 64 * lane; await ask('arena', { player: p.name, x: home, weapon: f.weapon, armor: f.armor }); await sleep(1500); f.converted = await p.command('ol convert'); await ask('own', { player: p.name });
    let state = (await ask('snapshot')).players[p.name], from = p.chat.length; f.first = state; let bosses = 0;
    while (Date.now() < limit && state.awakening === 'dormant') {
      from = p.chat.length; const won = await fight(f, home); const now = (await ask('snapshot')).players[p.name];
      if (now.awakening !== 'dormant') { f.awakened = { path: now.awakening, minutes: minutes(), fights: f.fights, progress: now.progress }; expect(`N1:${p.name}:after-kills`, now.progress.kills > 0, f.awakened); expect(`N2:${p.name}:waits`, now.convergence === 'none' && now.progress.bossKills === 0, now.convergence); await changed(f, 'awakened', state, from); }
      else if (f.fights % 5 === 1) console.log('NOTE', minutes() + ' min', p.name, won, f.swings + ' swings', f.hits + ' hits', p.deaths + ' deaths', JSON.stringify(now.progress));
      state = now; await sleep(11000);
    }
    while (state.awakening !== 'dormant' && state.convergence === 'none' && ++bosses <= 3) {
      from = p.chat.length; await ask('goto', { player: p.name, x: home, yaw: -90 }); await fight(f, home, { boss: f.weapon === 'BOW' ? 'WARDEN' : 'WITHER' }); const now = (await ask('snapshot')).players[p.name];
      if (now.convergence !== 'none') { f.converged = { path: now.convergence, minutes: minutes(), bosses: now.progress.bossKills }; expect(`N2:${p.name}:after-boss`, now.progress.bossKills > 0, f.converged); await changed(f, 'converged', state, from); }
      state = now; if (state.convergence === 'none') { await sleep(11000); await fight(f, home); state = (await ask('snapshot')).players[p.name]; await sleep(11000); }
    }
    console.log('FIGHTER', JSON.stringify({ name: p.name, weapon: f.weapon, fights: f.fights, swings: f.swings, hits: f.hits, deaths: p.deaths, awakened: f.awakened, converged: f.converged, before: readable(f.first.lore), after: readable(state.lore), progress: state.progress }));
  }));
  expect('N1:awakened', FIGHTERS.filter(f => f.awakened).length >= 2, FIGHTERS.map(f => [f.p.name, f.awakened?.path, f.awakened?.minutes])); expect('N2:converged', FIGHTERS.some(f => f.converged), FIGHTERS.map(f => [f.p.name, f.converged?.path]));
  const info = {}; for (const f of FIGHTERS) info[f.p.name] = await f.p.command('ol info'); fs.writeFileSync(path.join(root, 'kept.json'), JSON.stringify(info)); const s = await ask('snapshot'); expect('N5:warnings', s.warnings.length === 0, s.warnings); await ask('finish');
}
const own = lines => lines.filter(l => !l.startsWith('<')); // without the game's own messages, such as a player joining
async function afterFights() {
  const kept = JSON.parse(fs.readFileSync(path.join(root, 'kept.json'))); for (const f of FIGHTERS) { await f.p.join(); const info = await f.p.command('ol info'); expect('N4:' + f.p.name, JSON.stringify(own(info)) === JSON.stringify(own(kept[f.p.name])) && own(info).length > 5, { before: kept[f.p.name], after: info }); }
  const s = await request('snapshot'); expect('N5:restart-warnings', s.warnings.length === 0, s.warnings); await request('finish');
}
async function restart() {
  await A.join(); const kept = JSON.parse(fs.readFileSync(path.join(root, 'kept.json'))); const info = await A.command('ol info'); await sleep(1400); const small = (await request('snapshot')).players.OLAlpha.scale; await request('clear', { slot: 'HEAD' }); await sleep(1400); let s = await request('snapshot');
  expect('F12:small-again', Math.abs(small - 1 / 1.8) < .001 && Math.abs(s.players.OLAlpha.scale - 1) < 1e-6, [small, s.players.OLAlpha.scale]);
  expect('R1:same-item', s.players.OLAlpha.key === kept.key && JSON.stringify(own(info)) === JSON.stringify(own(kept.info)), { before: kept.info, after: info }); expect('R1:boots', Math.abs(kept.speed - .105) < 1e-6 && Math.abs(s.players.OLAlpha.speed - .105) < 1e-6, [kept.speed, s.players.OLAlpha.speed]);
  await request('clear', { slot: 'FEET' }); await sleep(300); s = await request('snapshot'); expect('R1:speed', Math.abs(s.players.OLAlpha.speed - .1) < 1e-6, s.players.OLAlpha.speed);
  await request('goto', { player: A.name, x: .5 }); await request('block', { data: 'minecraft:stone' }); await sleep(400); const from = A.chat.length; await A.click(2, 64, 0); expect('R1:works', told(A, from, 'Material Insight: ').length === 1, told(A, from, 'Material Insight: '));
  await request('give', { item: 'kept-sense' }); await sleep(500); const senseInfo = await A.command('ol info'); s = await request('snapshot');
  expect('E6:kept', s.items['kept-sense'].abilities === kept.sense && JSON.stringify(senseInfo) === JSON.stringify(kept.senseInfo) && kept.sense.includes('perception.sense#'), { before: kept.senseInfo, after: senseInfo, sense: kept.sense });
  await request('sense', { item: 'finder', program: 'on_block_inspect tell target/near:mark_of_diamond_ore[]:6.where' }); await sleep(400); const asked = A.chat.length; await A.click(2, 64, 0); await sleep(300); const way = A.chat.slice(asked).map(strip);
  await request('goto', { player: A.name, x: 22.5 }); await sleep(700); await A.mine(24, 64, 0); s = await request('parents');
  expect('R3:mark', way.length === 1 && /^Diamond Ore Mark Sense: mark of diamond ore 24 blocks east$/.test(way[0]) && s.notes.parents.includes(kept.marker) && s.notes.parents.includes(s.items.finder.key), { way, parents: s.notes.parents, marker: kept.marker, finder: s.items.finder.key });
  if (kept.leader) { const still = (await request('in-use')).notes.inUse[kept.leader]; expect('R25-2:and-still-after-a-restart', still?.length === 1 && JSON.stringify(still) === JSON.stringify(kept.used), { before: kept.used, after: still }); }
  s = await request('snapshot'); expect('R2:restart-warnings', s.warnings.length === 0, s.warnings); await request('finish');
}
(process.env.FIGHTS ? (phase === 'restart' ? afterFights() : fights()) : phase === 'restart' ? restart() : play()).catch(e => { console.error(e.stack); results.push({ id: 'client', passed: false, detail: e.stack.slice(0, 600) }); })
  .finally(async () => {
    const failed = results.filter(r => !r.passed); fs.writeFileSync(path.join(root, `client-${phase}.json`), JSON.stringify({ passed: failed.length === 0, checks: results.length, failed: failed.map(r => r.id), results }, null, 2));
    fs.writeFileSync(path.join(root, `look-${phase}.json`), JSON.stringify({ items: [...seenLooks.items.values()], chat: [...seenLooks.chat.values()], actionbar: [...seenLooks.actionbar.values()], bossbar: [...seenLooks.bossbar.values()] }, null, 1));
    // Added 2026-12-30: which blocks far off the lane the first player's game was told of. No check reads it; it says what else goes on in the world while they run.
    fs.writeFileSync(path.join(root, `elsewhere-${phase}.json`), JSON.stringify(A.blocks.filter(b => b.y !== null && (b.y < 40 || Math.abs(b.z) > 40 || b.x < -40 || b.x > 80)).slice(-2000)));
    fs.writeFileSync(path.join(root, `said-${phase}.json`), JSON.stringify({ ...Object.fromEntries(FIGHTERS.map(f => [f.p.name, f.p.chat])), bar: [...A.bar, ...B.bar] }, null, 1)); console.log('SUMMARY', phase, results.length - failed.length + '/' + results.length, failed.map(r => r.id).join(' ')); process.exitCode = failed.length ? 1 : 0;
    for (const { p } of FIGHTERS) { clearInterval(p.loop); p.client?.end(); } setTimeout(() => process.exit(), 1500).unref();
  });
