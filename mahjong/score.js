/* Singapore mahjong scoring. Pure functions, shared by the page and test.js. */
(function (root) {
  const WINDS = ['east', 'south', 'west', 'north'], DRAGONS = ['red', 'green', 'white'];
  // m = characters (wan), s = bamboo, p = circles
  const SUITED = ['m', 's', 'p'].flatMap(x => [1, 2, 3, 4, 5, 6, 7, 8, 9].map(n => n + x));
  const TILES = [...SUITED, ...WINDS, ...DRAGONS];
  const FLOWERS = ['plum', 'orchid', 'chrysanthemum', 'bamboo'], SEASONS = ['spring', 'summer', 'autumn', 'winter'];
  const ANIMALS = ['cat', 'mouse', 'rooster', 'centipede'];
  const BONUS = [...FLOWERS, ...SEASONS, ...ANIMALS];
  const ix = Object.fromEntries(TILES.map((t, i) => [t, i]));

  // tai values; 'limit' items always pay the maximum
  const DEFAULTS = {
    min: 1, max: 5, unit: 10, shooterAll: false,
    animal: 1, animalSet: 1, flower: 1, flowerSet: 1,
    dragon: 1, seat: 1, round: 1, pinghu: 4, chouPinghu: 1, pong: 2, half: 2, full: 4,
    smallDragons: 1, mixedTerminals: 2, concealed: 1, selfdraw: 0,
    replacement: 1, robbing: 1, last: 1, sevenPairs: 0,
  };

  const isHonour = i => i >= 27, isTerminal = i => i < 27 && (i % 9 === 0 || i % 9 === 8);

  // Every way to split counts into `kongs` fours, chows, pongs and one pair.
  function splits(c, sets, kongs) {
    const out = [], cur = [];
    (function go(i, pair, k) {
      while (i < 34 && !c[i]) i++;
      if (i === 34) { if (pair != null && k === 0 && cur.length === sets) out.push({ pair, sets: cur.slice() }); return; }
      if (cur.length < sets) {
        for (const [n, type] of [[4, 'kong'], [3, 'pong']]) {
          if (c[i] >= n && (n === 3 || k > 0)) {
            c[i] -= n; cur.push({ type, i }); go(i, pair, n === 4 ? k - 1 : k); cur.pop(); c[i] += n;
          }
        }
        if (i < 27 && i % 9 < 7 && c[i + 1] && c[i + 2]) {
          c[i]--; c[i + 1]--; c[i + 2]--; cur.push({ type: 'chow', i }); go(i, pair, k); cur.pop(); c[i]++; c[i + 1]++; c[i + 2]++;
        }
      }
      if (pair == null && c[i] >= 2) { c[i] -= 2; go(i, i, k); c[i] += 2; }
    })(0, null, kongs);
    return out;
  }

  /* ctx: seat 0-3, round 0-3, selfdraw, concealed, twoSided, replacement, robbing, last, heavenly
     -> {ok, tai, limit, items:[{name,tai}], sets, pair, canPinghu, problem} */
  function score(tiles, bonus, ctx, rules) {
    const r = { ...DEFAULTS, ...rules }, c = Array(34).fill(0), bonusItems = [], circ = [];
    tiles.forEach(t => c[ix[t]]++);
    const n = tiles.length, over = c.findIndex(x => x > 4);
    if (over >= 0) return { ok: false, problem: 'More than four of the same tile' };
    if (bonus.filter(b => FLOWERS.includes(b) || SEASONS.includes(b)).length === 8)
      return finish([], [{ name: 'All eight flowers', limit: true }], {});
    if (n < 14) return { ok: false, problem: `${14 - n} more tile${n === 13 ? '' : 's'} needed for a full hand` };
    if (n > 18) return { ok: false, problem: `${n - 18} tile${n === 19 ? '' : 's'} too many` };

    const add = (a, name, tai) => { if (tai > 0) a.push({ name, tai }); };
    bonus.filter(b => ANIMALS.includes(b)).forEach(b => add(bonusItems, cap(b), r.animal));
    if (ANIMALS.every(a => bonus.includes(a))) add(bonusItems, 'All four animals', r.animalSet);
    for (const [g, word] of [[FLOWERS, 'flower'], [SEASONS, 'season']]) {
      if (bonus.includes(g[ctx.seat])) add(bonusItems, `Own ${word}, ${g[ctx.seat]}`, r.flower);
      if (g.every(f => bonus.includes(f))) add(bonusItems, `All four ${word}s`, r.flowerSet);
    }
    if (ctx.concealed) add(circ, 'Fully concealed', r.concealed);
    if (ctx.selfdraw) add(circ, 'Self-draw', r.selfdraw);
    if (ctx.selfdraw && ctx.replacement) add(circ, 'Won on replacement tile', r.replacement);
    if (!ctx.selfdraw && ctx.robbing) add(circ, 'Robbing the kong', r.robbing);
    if (ctx.last) add(circ, 'Last tile', r.last);
    const heaven = ctx.heavenly ? [{ name: 'Heavenly, earthly or human hand', limit: true }] : [];

    const used = c.map((x, i) => x ? i : -1).filter(i => i >= 0);
    const suits = new Set(used.filter(i => i < 27).map(i => i / 9 | 0)), honours = used.some(isHonour);
    const flush = a => {
      if (suits.size === 1) honours ? add(a, 'Half flush', r.half) : add(a, 'Full flush', r.full);
    };
    const results = [];

    if (n === 14 && used.length === 13 && used.every(i => isHonour(i) || isTerminal(i)))
      results.push(finish([], [{ name: 'Thirteen wonders', limit: true }], {}));

    for (const d of splits(c, 4, n - 14)) {
      const items = [], limits = [...heaven];
      const trip = d.sets.filter(s => s.type !== 'chow'), has = i => trip.some(s => s.i === i);
      const dr = [31, 32, 33].filter(has).length, wi = [27, 28, 29, 30].filter(has).length;
      const lim = name => limits.push({ name, limit: true });
      const scoringPair = d.pair >= 31 || d.pair === 27 + ctx.seat || d.pair === 27 + ctx.round;
      const canPinghu = !trip.length && !scoringPair;

      if (dr === 3) lim('Big three dragons');
      if (wi === 4) lim('Big four winds');
      if (wi === 3 && d.pair >= 27 && d.pair < 31) lim('Small four winds');
      if (!suits.size) lim('All honours');
      if (!honours && used.every(isTerminal)) lim('All terminals');
      if (trip.length === 4 && trip.every(s => s.type === 'kong')) lim('Eighteen arhats');
      if (trip.length === 4 && ctx.concealed && ctx.selfdraw) lim('Hidden treasure');
      if (n === 14 && ctx.concealed && suits.size === 1 && !honours) {
        const b = used[0] - used[0] % 9;
        if ([3, 1, 1, 1, 1, 1, 1, 1, 3].every((q, k) => c[b + k] >= q)) lim('Nine gates');
      }

      [31, 32, 33].forEach((i, k) => has(i) && add(items, `${cap(DRAGONS[k])} dragon`, r.dragon));
      if (dr === 2 && d.pair >= 31) add(items, 'Small three dragons', r.smallDragons);
      if (has(27 + ctx.seat)) add(items, `Seat wind, ${WINDS[ctx.seat]}`, r.seat);
      if (has(27 + ctx.round)) add(items, `Prevailing wind, ${WINDS[ctx.round]}`, r.round);
      if (trip.length === 4) add(items, 'Pong pong hu', r.pong);
      if (trip.length === 4 && honours && suits.size && used.every(i => isHonour(i) || isTerminal(i)))
        add(items, 'Mixed terminals', r.mixedTerminals);
      if (canPinghu && ctx.twoSided) bonus.length ? add(items, 'Chou ping hu', r.chouPinghu) : add(items, 'Ping hu', r.pinghu);
      flush(items);
      results.push(finish(items, limits, { sets: d.sets, pair: d.pair, canPinghu }));
    }
    if (n === 14 && r.sevenPairs > 0 && used.length === 7 && used.every(i => c[i] === 2)) {
      const items = []; add(items, 'Seven pairs', r.sevenPairs); flush(items);
      results.push(finish(items, heaven, {}));
    }
    if (!results.length) return { ok: false, problem: 'These tiles don’t make four sets and a pair' };
    const best = results.sort((a, b) => b.tai - a.tai || b.raw - a.raw)[0];
    best.canPinghu = results.some(x => x.canPinghu);
    return best;

    function finish(items, limits, extra) {
      const all = limits.length ? limits : [...items, ...bonusItems, ...circ];
      const raw = limits.length ? r.max : all.reduce((s, x) => s + x.tai, 0);
      const res = { ok: true, items: all, raw, tai: Math.min(raw, r.max), limit: !!limits.length, ...extra };
      if (raw < r.min) { res.ok = false; res.problem = `Only ${raw} tai, and your table needs ${r.min} to win`; }
      return res;
    }
  }

  /* Cents each loser pays. One unit = what a non-shooter pays at 1 tai. Shooter and self-draw pay double. */
  function payments(tai, { winner, shooter, selfdraw }, rules) {
    const r = { ...DEFAULTS, ...rules }, b = r.unit * 2 ** (Math.max(tai, 1) - 1);
    return [0, 1, 2, 3].map(p => {
      if (p === winner) return 0;
      if (selfdraw) return 2 * b;
      if (r.shooterAll) return p === shooter ? 4 * b : 0;
      return p === shooter ? 2 * b : b;
    });
  }

  const cap = s => s[0].toUpperCase() + s.slice(1);
  const api = { WINDS, DRAGONS, TILES, FLOWERS, SEASONS, ANIMALS, BONUS, DEFAULTS, score, payments };
  if (typeof module !== 'undefined') module.exports = api; else root.MJ = api;
})(this);
