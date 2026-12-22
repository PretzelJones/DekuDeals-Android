(function () {
  var key = function (path) { return 'deku-stores:' + path; };
  // The site's store names (as its price table shows them), by filter value, from any Store filter seen.
  // Names compare by their letters and digits only (the site's chips carry an icon after the name).
  var norm = function (s) { return (s || '').toLowerCase().replace(/[^a-z0-9]/g, ''); };
  var names = { amazon: 'amazoncom', bestbuy: 'bestbuy', gamestop: 'gamestop', target: 'target', walmart: 'walmart',
                 eshop: 'nintendoeshop', playstation_us: 'playstationstore', microsoft_us: 'microsoftstore',
                 ps_direct: 'playstationdirect', my_nintendo_store_us: 'nintendostore', limitedrun: 'limitedrungames' };
  try {
    var saved = JSON.parse(sessionStorage.getItem('deku-store-names') || '{}');
    Object.keys(saved).forEach(function (k) { if (norm(saved[k])) names[k] = norm(saved[k]); });
  } catch (e) {}
  var text = function (el) { return el.textContent.replace(/\s+/g, ' ').trim(); };
  var learn = function () {
    var changed = false;
    var note = function (value, name) {
      name = norm(name);
      if (value && name && names[value] !== name) { names[value] = name; changed = true; }
    };
    // The Store filter's choices (shown while no store is chosen).
    document.querySelectorAll('.search-left .search-facet.card').forEach(function (card) {
      var head = card.querySelector('.card-header');
      if (!head || text(head) !== 'Store') return;
      card.querySelectorAll('a.search-facet-item').forEach(function (a) {
        note(new URL(a.href, location.href).searchParams.get('filter[store]'), text(a).replace(/\s*\d[\d,]*$/, ''));
      });
    });
    // The chosen store, from its "Store: ..." chip.
    document.querySelectorAll('.search-left a.search-left-item').forEach(function (a) {
      var m = /^Store:\s*([^-]+)/.exec(text(a));
      if (m) note(new URLSearchParams(location.search).get('filter[store]'), m[1].trim());
    });
    if (changed) try { sessionStorage.setItem('deku-store-names', JSON.stringify(names)); } catch (e) {}
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', learn); else learn();
  document.addEventListener('click', function (e) {
    var a = e.target.closest && e.target.closest("a[href*='/items/']");
    if (!a) return;
    var path = new URL(a.getAttribute('href'), location.href).pathname;
    if (!/^\/items\/[^\/]+\/?$/.test(path)) return;
    learn();
    var here = new URLSearchParams(location.search).get('filter[store]');
    var stores = (here ? [here] : []).concat(window.dekuMergeStores || []);
    var chosen = stores.map(function (v) { return names[v]; }).filter(Boolean);
    try {
      if (chosen.length) sessionStorage.setItem(key(path), JSON.stringify(chosen));
      else sessionStorage.removeItem(key(path));
    } catch (err) {}
  }, true);
  if (!/^\/items\/[^\/]+\/?$/.test(location.pathname)) return;
  var chosen;
  try { chosen = JSON.parse(sessionStorage.getItem(key(location.pathname)) || 'null'); } catch (e) {}
  if (!chosen || !chosen.length) return;
  chosen = chosen.map(norm);
  var at = function (row) {
    return Array.prototype.some.call(row.querySelectorAll('img'), function (img) { return chosen.indexOf(norm(img.alt)) >= 0; });
  };
  var apply = function () {
    var table = document.querySelector('table.item-price-table');
    if (!table) return;
    var rows = Array.prototype.slice.call(table.rows);
    if (!rows.some(function (r) { return r.cells.length >= 3 && at(r); })) return;
    // A store's row and the notes under it (one-cell rows) go together.
    var keep = true;
    rows.forEach(function (r) {
      if (r.cells.length >= 3) keep = at(r);
      var display = keep ? '' : 'none';
      if (r.style.display !== display) r.style.display = display;
    });
  };
  var start = function () {
    apply();
    var pending = false;
    new MutationObserver(function () {
      if (pending) return;
      pending = true;
      requestAnimationFrame(function () { pending = false; apply(); });
    }).observe(document.body, { childList: true, subtree: true });
  };
  if (document.body) start(); else document.addEventListener('DOMContentLoaded', start);
})();
