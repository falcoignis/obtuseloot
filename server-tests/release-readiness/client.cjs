// Two protocol clients for the empty loopback-only server. Expectations are the ones registered in README.md.
const fs = require('fs'), path = require('path');
const modules = process.argv[3], mc = require(path.join(modules, 'minecraft-protocol')), nbt = require(path.join(modules, 'prismarine-nbt'));
const root = process.argv[2], phase = process.argv[4], only = new RegExp(process.env.ONLY || '.');
const sleep = ms => new Promise(r => setTimeout(r, ms));
const plain = v => typeof v === 'string' ? v : Array.isArray(v) ? v.map(plain).join('') : v && typeof v === 'object'
  ? plain(v.text ?? v[''] ?? '') + (v.translate ? `<${v.translate}>` : '') + plain(v.extra ?? '') : ''; // <key> marks a message of the game itself
const text = tag => plain(tag && typeof tag === 'object' && 'type' in tag && 'value' in tag ? nbt.simplify(tag) : tag);

class Player {
  constructor(name) { Object.assign(this, { name, chat: [], bar: [], particles: 0, gone: new Set(), struck: new Set(), deaths: 0, window: null, slots: {}, attributes: {}, x: .5, y: 64, z: .5, sequence: 0 }); }
  async join() {
    const c = this.client = mc.createClient({ host: '127.0.0.1', port: 25598, username: this.name, auth: 'offline', version: '26.1' });
    c.on('position', p => { this.x = p.x; this.y = p.y; this.z = p.z; c.write('teleport_confirm', { teleportId: p.teleportId }); });
    c.on('chunk_batch_finished', () => c.write('chunk_batch_received', { chunksPerTick: 20 }));
    c.on('login', p => { this.entityId = p.entityId; });
    c.on('system_chat', p => (p.isActionBar ? this.bar : this.chat).push(text(p.content)));
    c.on('action_bar', p => this.bar.push(text(p.text)));
    c.on('world_particles', () => { this.particles++; });
    c.on('open_window', p => { this.window = { id: p.windowId, items: [] }; });
    c.on('window_items', p => { if (this.window && p.windowId === this.window.id) Object.assign(this.window, { items: p.items.map(slotText), stateId: p.stateId }); });
    c.on('set_slot', p => { if (this.window && p.windowId === this.window.id) { this.window.items[p.slot] = slotText(p.item); this.window.stateId = p.stateId; } });
    c.on('entity_update_attributes', p => { if (p.entityId === this.entityId) for (const a of p.properties) this.attributes[a.key] = a; });
    c.on('damage_event', p => { this.struck.add(p.entityId); });
    c.on('entity_status', p => { if (p.entityStatus === 3) this.gone.add(p.entityId); });
    c.on('entity_destroy', p => p.entityIds.forEach(id => this.gone.add(id)));
    c.on('update_health', p => { if (p.health <= 0) { this.fallen = true; this.deaths++; c.write('client_command', { actionId: 'perform_respawn' }); } });
    c.on('respawn', () => c.write('player_loaded', {}));
    c.on('tab_complete', p => { this.offers = p.matches.map(m => m.match); });
    c.on('error', e => console.error('CLIENT_ERROR', this.name, e.message.slice(0, 300)));
    c.on('kick_disconnect', p => console.error('KICK', this.name, text(p.reason)));
    for (let i = 0; i < 400 && c.state !== 'play'; i++) await sleep(50);
    if (c.state !== 'play') throw Error('login failed ' + this.name);
    c.write('player_loaded', {});
    this.loop = setInterval(() => { if (c.state === 'play') { c.write('position', { x: this.x, y: this.y, z: this.z, flags: { onGround: this.y === 64 || !this.jumping, hasHorizontalCollision: false } }); c.write('tick_end', {}); } }, 50);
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
  async sneak(on) { this.client.write('player_input', { inputs: { shift: on } }); await sleep(300); }
  async touch(target) { this.client.write('use_entity', { target, hand: 'main_hand', location: { x: 0, y: .7, z: 0 }, sneaking: false }); await sleep(500); }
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
    if (fs.existsSync(path.join(root, 'snapshot.json'))) { const value = JSON.parse(fs.readFileSync(path.join(root, 'snapshot.json'))); if (value.id === id) return value; }
    await sleep(20);
  }
  throw Error('request timeout ' + action);
}
const settle = async item => { for (let i = 0; i < 400; i++) { const s = await request('snapshot'); if (s.tick >= s.items[item].readyAt) return s; await sleep(60); } throw Error('recovery never ended ' + item); };
const results = [];
// Every expectation is recorded; a failure never stops the later cases.
const expect = (id, ok, detail) => { results.push({ id, passed: !!ok, detail }); console.log(ok ? 'PASS' : 'FAIL', id, JSON.stringify(detail) ?? ''); };
async function scenario(name, body) {
  if (!only.test(name) && name !== 'before-restart') return;
  try { await request('case', { role: name }); await sleep(300); await body(); }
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
  const crossing = async () => { await request('goto', { player: A.name, x: 14.5 }); await sleep(500); const chat = A.chat.length, bar = A.bar.length; await A.walk(3); return { bar: A.bar.slice(bar).map(strip), chat: A.chat.slice(chat).map(strip) }; };
  const parent = async item => { const s = await request('parents'); return s.notes.parents.includes(s.items[item].key); };
  const poppy = async (wall = 'air') => { await request('at', { x: 19, y: 63, z: 3, data: 'minecraft:grass_block' }); await request('at', { x: 19, z: 3, data: 'minecraft:poppy' }); for (let z = 0; z <= 5; z++) for (const y of [64, 65, 66]) await request('at', { x: 18, y, z, data: 'minecraft:' + wall }); };
  await scenario('sense-travel', async () => {
    await place(14.5, 60.5); await poppy('stone'); await request('sense', { item: 'poppies', program: 'on_world_scan tell holder/near:poppy[]:8.where' }); await sleep(400);
    let got = await crossing(); expect('E2:walled', got.bar.length === 0 && got.chat.length === 0, got);
    await poppy(); got = await crossing(); expect('E1:told', got.bar.length === 1 && /^Poppy Sense: poppy [45] blocks south-east$/.test(got.bar[0]) && got.chat.length === 0, got);
    const before = await parent('poppies'); await A.click(17, 63, 1); const other = await parent('poppies'); await A.dig(19, 64, 3); const after = await parent('poppies'), left = (await request('snapshot')).drops;
    expect('E3:credit', !before && !other && after, { before, other, after, left });
    const s = await request('offspring'), kin = s.notes.offspring, own = s.items.poppies; const same = kin.filter(k => k.abilities.includes(own.abilities.slice(1, -1))).length;
    expect('E5:descend', kin.every(k => k.parent === own.key) && same > 0 && same < kin.length && kin.every(k => k.abilities !== '[]'), { own: own.abilities, same, abilities: kin.map(k => k.abilities) });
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
  await scenario('sense-cost', async () => { await place(15.5, 60.5); await request('crossings'); await sleep(9500); const s = await request('snapshot'); console.log('COST', JSON.stringify({ crossing: s.notes.crossings })); results.push({ id: 'sense-cost', passed: !!s.notes.crossings, detail: s.notes.crossings }); });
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
  await scenario('before-restart', async () => {
    await place(.5, 30.5); await request('fixture', { ...INSIGHT, item: 'kept' }); await request('fixture', { abilities: 'mobility.fleetfoot', item: 'kept-boots', slot: 'FEET' }); await sleep(400);
    await request('sense', { item: 'kept-sense', program: 'on_block_inspect when holder.food above 3 tell target/near:poppy[]:8.where + target.kind' }); await sleep(400); const senseInfo = await A.command('ol info'); await request('at', { x: 24, z: 0, data: 'minecraft:diamond_ore' }); await request('goto', { player: A.name, x: 22.5 }); await request('sense', { item: 'kept-marker', program: 'on_block_inspect tell target.remember' }); await sleep(700); await A.click(24, 64, 0); await settle('kept-marker'); await place(.5, 30.5);
    await request('give', { item: 'kept' }); await sleep(400); const info = await A.command('ol info'), s = await request('snapshot');
    fs.writeFileSync(path.join(root, 'kept.json'), JSON.stringify({ marker: s.items['kept-marker'].key, info, senseInfo, sense: s.items['kept-sense'].abilities, key: s.players.OLAlpha.key, speed: s.players.OLAlpha.speed }));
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
async function shoot(p) { // a full draw along the lane
  p.client.write('look', { yaw: -90, pitch: 2, flags: { onGround: true, hasHorizontalCollision: false } }); p.client.write('use_item', { hand: 'main_hand', sequence: ++p.sequence, rotation: { x: -90, y: 2 } }); await sleep(1100);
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
  await A.join(); const kept = JSON.parse(fs.readFileSync(path.join(root, 'kept.json'))); const info = await A.command('ol info'); let s = await request('snapshot');
  expect('R1:same-item', s.players.OLAlpha.key === kept.key && JSON.stringify(own(info)) === JSON.stringify(own(kept.info)), { before: kept.info, after: info }); expect('R1:boots', Math.abs(kept.speed - .105) < 1e-6 && Math.abs(s.players.OLAlpha.speed - .105) < 1e-6, [kept.speed, s.players.OLAlpha.speed]);
  await request('clear', { slot: 'FEET' }); await sleep(300); s = await request('snapshot'); expect('R1:speed', Math.abs(s.players.OLAlpha.speed - .1) < 1e-6, s.players.OLAlpha.speed);
  await request('goto', { player: A.name, x: .5 }); await request('block', { data: 'minecraft:stone' }); await sleep(400); const from = A.chat.length; await A.click(2, 64, 0); expect('R1:works', told(A, from, 'Material Insight: ').length === 1, told(A, from, 'Material Insight: '));
  await request('give', { item: 'kept-sense' }); await sleep(500); const senseInfo = await A.command('ol info'); s = await request('snapshot');
  expect('E6:kept', s.items['kept-sense'].abilities === kept.sense && JSON.stringify(senseInfo) === JSON.stringify(kept.senseInfo) && kept.sense.includes('perception.sense#'), { before: kept.senseInfo, after: senseInfo, sense: kept.sense });
  await request('sense', { item: 'finder', program: 'on_block_inspect tell target/near:mark_of_diamond_ore[]:6.where' }); await sleep(400); const asked = A.chat.length; await A.click(2, 64, 0); await sleep(300); const way = A.chat.slice(asked).map(strip);
  await request('goto', { player: A.name, x: 22.5 }); await sleep(700); await A.mine(24, 64, 0); s = await request('parents');
  expect('R3:mark', way.length === 1 && /^Diamond Ore Mark Sense: mark of diamond ore 24 blocks east$/.test(way[0]) && s.notes.parents.includes(kept.marker) && s.notes.parents.includes(s.items.finder.key), { way, parents: s.notes.parents, marker: kept.marker, finder: s.items.finder.key });
  s = await request('snapshot'); expect('R2:restart-warnings', s.warnings.length === 0, s.warnings); await request('finish');
}
(process.env.FIGHTS ? (phase === 'restart' ? afterFights() : fights()) : phase === 'restart' ? restart() : play()).catch(e => { console.error(e.stack); results.push({ id: 'client', passed: false, detail: e.stack.slice(0, 600) }); })
  .finally(async () => {
    const failed = results.filter(r => !r.passed); fs.writeFileSync(path.join(root, `client-${phase}.json`), JSON.stringify({ passed: failed.length === 0, checks: results.length, failed: failed.map(r => r.id), results }, null, 2));
    fs.writeFileSync(path.join(root, `said-${phase}.json`), JSON.stringify({ ...Object.fromEntries(FIGHTERS.map(f => [f.p.name, f.p.chat])), bar: [...A.bar, ...B.bar] }, null, 1)); console.log('SUMMARY', phase, results.length - failed.length + '/' + results.length, failed.map(r => r.id).join(' ')); process.exitCode = failed.length ? 1 : 0;
    for (const { p } of FIGHTERS) { clearInterval(p.loop); p.client?.end(); } setTimeout(() => process.exit(), 1500).unref();
  });
