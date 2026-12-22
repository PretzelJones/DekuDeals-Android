(function () {
  var root = document.documentElement;
  var style = document.createElement('style');
  style.textContent = 'html.deku-no-gamepass .deku-gamepass,html.deku-no-psplus .deku-psplus{display:none !important}'
    + '.deku-gamepass .badge{background:#107c10;color:#fff}';
  (document.head || root).appendChild(style);
  var handler = window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.gamepass;
  // The app's switches as they were when this tab was made, or as changed since.
  var on = { gamePass: GAMEPASS, psPlus: PSPLUS };
  try { on = JSON.parse(localStorage.getItem('deku-subscriptions')) || on; } catch (e) {}
  var known = {}, waiting = {};
  var label = function (text) {
    var row = document.createElement('div');
    row.className = 'd-flex deku-gamepass';
    row.innerHTML = '<div class="badge p-1"></div>';
    row.firstChild.textContent = text;
    return row;
  };
  var place = function (title, spot) {
    if (known[title]) spot(label(known[title]));
    return known[title] !== undefined;
  };
  var scan = function () {
    document.querySelectorAll('.badge:not([data-deku-seen])').forEach(function (b) {
      b.setAttribute('data-deku-seen', '1');
      if (!/^\s*(PlayStation|PS) ?Plus/i.test(b.textContent)) return;
      var row = b.parentElement;
      (row.children.length === 1 && row.textContent.trim() === b.textContent.trim() ? row : b).classList.add('deku-psplus');
    });
    if (!on.gamePass || !handler) return;
    var ask = [];
    var want = function (title, el, spot) {
      if (!title || el.hasAttribute('data-deku-gamepass')) return;
      if (place(title, spot)) el.setAttribute('data-deku-gamepass', '1');
      else if (!waiting[title]) { waiting[title] = true; ask.push(title); }
    };
    document.querySelectorAll('a.main-link').forEach(function (a) {
      // Only inside the game's own card: "similar games" on a game's page have their price in `card-badge`, lists in
      // `text-tight`. Anything else (a game's DLC, named without the game) gets no label.
      var card = a.closest('.col.cell'), price = card && card.querySelector('.card-badge');
      if (!price) {
        card = a.closest('.flex-column');
        price = card && card.querySelector('.text-tight');
      }
      if (!price || card.querySelectorAll('a.main-link').length !== 1) return;
      want((a.querySelector('h6,.name') || a).textContent.trim(), a, function (row) { price.insertAdjacentElement('beforebegin', row); });
    });
    var table = /^\/items\/[^\/]+\/?$/.test(location.pathname) && document.querySelector('table.item-price-table');
    if (table) {
      var meta = document.querySelector('meta[property="og:title"]');
      want(meta ? meta.getAttribute('content').replace(/\s*\|\s*Deku Deals\s*$/, '') : '', table, function (row) {
        row.style.margin = '0 0 10px';
        table.insertAdjacentElement('beforebegin', row);
      });
    }
    if (ask.length) handler.postMessage(JSON.stringify(ask));
  };
  var queued = false;
  var later = function () {
    if (queued) return;
    queued = true;
    requestAnimationFrame(function () { queued = false; scan(); });
  };
  window.dekuGamePass = function (asked, found) {
    asked.forEach(function (t) { known[t] = found[t] || ''; delete waiting[t]; });
    scan();
  };
  window.dekuSubscriptions = function (gamePass, psPlus) {
    // Games looked up while the switch was off have no answer yet.
    if (gamePass && !on.gamePass) known = {};
    on = { gamePass: gamePass, psPlus: psPlus };
    try { localStorage.setItem('deku-subscriptions', JSON.stringify(on)); } catch (e) {}
    root.classList.toggle('deku-no-gamepass', !gamePass);
    root.classList.toggle('deku-no-psplus', !psPlus);
    scan();
  };
  root.classList.toggle('deku-no-gamepass', !on.gamePass);
  root.classList.toggle('deku-no-psplus', !on.psPlus);
  scan();
  new MutationObserver(later).observe(document.body, { childList: true, subtree: true });
})();
