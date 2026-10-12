(function () {
  if (window.dekuOfferCheck) return;
  window.dekuOfferCheck = true;
  if (['/games', '/search', '/items'].indexOf(location.pathname) < 0) return;
  var params = new URLSearchParams(location.search);
  var physical = params.get('deku_physical') === '1';
  var several = (params.get('deku_stores') || '').split(',').filter(Boolean);
  // A single store and a digital filter are done by the site; only check what it can't do.
  if (!physical && !several.length) return;
  var format = physical ? 'physical' : (params.get('filter[format]') === 'digital' ? 'digital' : null);
  var allNames = __STORE_NAMES__;
  var keys = several.length ? several : (params.get('filter[store]') ? [params.get('filter[store]')] : []);
  var storeNames = keys.map(function (k) { return allNames[k] || k; });

  var css = document.createElement('style');
  css.textContent = '.deku-checking{opacity:.35}.deku-no-offer{display:none !important}' +
    '#deku-offer-note{margin:0 0 12px;opacity:.75;font-size:.9em}';
  document.head.appendChild(css);

  // Results kept on the device: shown at once, re-checked in the background after FRESH,
  // dropped after KEEP. One store per combination of format and stores.
  var FRESH = 30 * 60 * 1000, KEEP = 6 * 60 * 60 * 1000, MAX_ENTRIES = 2000;
  var cacheKey = 'dekuOffers3:' + (format || 'all') + ':' + keys.slice().sort().join(',');
  var cache = {};
  try { cache = JSON.parse(localStorage.getItem(cacheKey) || '{}'); } catch (e) {}
  var now = Date.now();
  Object.keys(cache).forEach(function (k) { if (!cache[k] || now - cache[k].t > KEEP) delete cache[k]; });
  var saveTimer;
  function save() {
    clearTimeout(saveTimer);
    saveTimer = setTimeout(function () {
      var entries = Object.keys(cache);
      if (entries.length > MAX_ENTRIES) {
        entries.sort(function (a, b) { return cache[a].t - cache[b].t; })
          .slice(0, entries.length - MAX_ENTRIES).forEach(function (k) { delete cache[k]; });
      }
      try { localStorage.setItem(cacheKey, JSON.stringify(cache)); } catch (e) {}
    }, 500);
  }

  function cards() {
    var list = [];
    document.querySelectorAll('.browse-cards a.main-link[href^="/items/"]').forEach(function (a) {
      var card = a.closest('.col');
      if (card && list.indexOf(card) < 0) list.push(card);
    });
    return list;
  }

  // Reads a game page only up to the end of its first price table, then stops the download.
  function fetchPriceTable(url) {
    return fetch(url, { credentials: 'same-origin' }).then(function (r) {
      if (!r.ok) return Promise.reject(r.status);
      if (!r.body || !window.TextDecoder) return r.text();
      var reader = r.body.getReader();
      var decoder = new TextDecoder();
      var html = '';
      function read() {
        return reader.read().then(function (chunk) {
          if (chunk.done) return html;
          html += decoder.decode(chunk.value, { stream: true });
          var start = html.indexOf('item-price-table');
          if (start >= 0 && html.indexOf('</table>', start) >= 0) {
            reader.cancel().catch(function () {});
            return html;
          }
          return read();
        });
      }
      return read();
    });
  }

  // Best matching offer on a game's page: { any, price, badge, store }.
  function lookup(path) {
    return fetchPriceTable(path + (format ? '?format=' + format : ''))
      .then(function (html) {
        var doc = new DOMParser().parseFromString(html, 'text/html');
        var table = doc.querySelector('table.item-price-table');
        var res = { any: false, price: null, badge: null, store: null };
        var best = null;
        (table ? table.querySelectorAll('tr') : []).forEach(function (tr) {
          var v = tr.querySelector('td.version');
          if (!v) return;
          if (format && v.textContent.toLowerCase().indexOf(format) < 0) return;
          var img = tr.querySelector('img[alt]');
          var store = img ? img.getAttribute('alt') : null;
          if (storeNames.length && storeNames.indexOf(store) < 0) return;
          // Only offers with a price count; "Unavailable" (out of stock) does not.
          var btn = tr.querySelector('.btn');
          var m = btn && btn.textContent.match(/\$([\d,]+\.\d\d)/);
          if (!m) return;
          res.any = true;
          var value = parseFloat(m[1].replace(/,/g, ''));
          if (best === null || value < best) {
            best = value;
            res.price = '$' + m[1];
            var b = btn.querySelector('.badge');
            res.badge = b ? b.textContent.trim() : null;
            res.store = store;
          }
        });
        cache[path] = { res: res, t: Date.now() };
        save();
        return res;
      });
  }

  function show(card, res) {
    card.classList.remove('deku-checking');
    card.classList.toggle('deku-no-offer', !res.any);
    if (!res.any) return;
    card.querySelectorAll('.badge-warning').forEach(function (e) { e.remove(); });
    card.querySelectorAll('small').forEach(function (e) {
      if (/Sale ends/.test(e.textContent)) e.remove();
    });
    var box = card.querySelector('.deku-price') ||
      (card.querySelector('strong') ? card.querySelector('strong').parentElement : null);
    if (!box) return;
    box.classList.add('deku-price');
    box.textContent = '';
    var price = document.createElement('strong');
    price.textContent = res.price;
    box.appendChild(price);
    if (res.badge) {
      var badge = document.createElement('span');
      badge.className = 'badge badge-danger p-1';
      badge.textContent = res.badge;
      box.appendChild(badge);
    }
    var label = document.createElement('small');
    label.className = 'text-muted';
    label.textContent = [format, storeNames.length > 1 ? res.store : null].filter(Boolean).join(' · ');
    if (label.textContent) box.appendChild(label);
  }

  var what = format ? format + ' copies' : 'offers';
  var where = '';
  if (storeNames.length === 1) where = ' at ' + storeNames[0];
  if (storeNames.length > 1) where = ' at ' + storeNames.slice(0, -1).join(', ') + ' or ' + storeNames[storeNames.length - 1];
  var queue = [], running = 0, all = [], results = [];

  function counts() {
    var done = 0, kept = 0;
    all.forEach(function (card, i) {
      if (results[i]) { done++; if (results[i].any) kept++; }
    });
    return { total: all.length, done: done, kept: kept };
  }

  function note() {
    var host = document.querySelector('.browse-cards');
    if (!host) return;
    var el = document.getElementById('deku-offer-note');
    if (!el) {
      el = document.createElement('p');
      el.id = 'deku-offer-note';
      host.insertBefore(el, host.firstChild);
    }
    var c = counts();
    var text = c.done < c.total
      ? 'Checking ' + what + where + ' as you scroll: ' + c.done + ' of ' + c.total + ' checked, ' + c.kept + ' found.'
      : c.kept + ' of ' + c.total + ' games on this page have ' + what + ' available' + where + '.' +
        (c.kept === 0 ? ' Try the next page.' : '');
    if (el.textContent !== text) el.textContent = text;
  }

  function record(card, res) {
    results[all.indexOf(card)] = res;
    show(card, res);
    note();
  }

  // A card near the screen: use a remembered result if there is one, and check the site when the
  // result is missing or older than FRESH.
  function want(card) {
    var path = card.querySelector('a.main-link').getAttribute('href').split('?')[0];
    var hit = cache[path];
    if (hit) record(card, hit.res);
    if (!hit || Date.now() - hit.t > FRESH) {
      queue.push({ card: card, path: path, refresh: !!hit });
      pump();
    }
  }

  var lastStart = 0;
  var gap = 350; // ms between request starts
  function pump() {
    if (running >= 2 || !queue.length) return;
    // New checks before background refreshes.
    var next = queue.findIndex(function (job) { return !job.refresh; });
    var wait = Math.max(0, lastStart + gap - Date.now());
    if (wait > 0) { setTimeout(pump, wait); return; }
    var job = queue.splice(next >= 0 ? next : 0, 1)[0];
    lastStart = Date.now();
    running++;
    lookup(job.path).then(function (res) {
      record(job.card, res);
    }, function () {
      // Could not check: keep the game visible (or as last known) rather than hide it.
      if (!job.refresh) { results[all.indexOf(job.card)] = { any: true }; note(); }
      job.card.classList.remove('deku-checking');
    }).then(function () {
      running--;
      pump();
    });
    pump();
  }

  // Start on a card once it comes within a couple of screens.
  var nearScreen = new IntersectionObserver(function (entries) {
    entries.forEach(function (entry) {
      if (!entry.isIntersecting) return;
      nearScreen.unobserve(entry.target);
      want(entry.target);
    });
  }, { rootMargin: '2000px 0px' });

  function scan() {
    cards().forEach(function (card) {
      if (card.dataset.dekuOffer) return;
      card.dataset.dekuOffer = '1';
      card.classList.add('deku-checking');
      all.push(card);
      nearScreen.observe(card);
    });
    if (all.length) note();
  }

  scan();
  var timer;
  new MutationObserver(function () {
    clearTimeout(timer);
    timer = setTimeout(scan, 200);
  }).observe(document.body, { childList: true, subtree: true });
})();
