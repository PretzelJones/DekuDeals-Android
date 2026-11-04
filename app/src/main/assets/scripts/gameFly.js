(function () {
  if (!/^\/items\/[^\/]+\/?$/.test(location.pathname)) return;
  var handler = window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.gamefly;
  if (!handler || new URLSearchParams(location.search).get('format') === 'digital') return;
  var meta = document.querySelector('meta[property="og:title"]');
  var title = meta ? meta.getAttribute('content').replace(/\s*\|\s*Deku Deals\s*$/, '') : '';
  var platforms = {};
  document.querySelectorAll('table.item-price-table td.version .text-muted').forEach(function (s) {
    platforms[s.textContent.trim()] = true;
  });
  if (!title || !Object.keys(platforms).length) return;
  window.dekuGameFly = function (rows) {
    var table = document.querySelector('table.item-price-table');
    if (!rows.length || !table || document.getElementById('deku-gamefly')) return;
    var box = document.createElement('div');
    box.id = 'deku-gamefly';
    box.style.cssText = 'margin:4px 0 20px';
    var head = document.createElement('h4');
    head.textContent = 'GameFly';
    box.appendChild(head);
    rows.forEach(function (row) {
      var a = document.createElement('a');
      a.href = row.url;
      a.style.cssText = 'display:flex;align-items:center;justify-content:space-between;gap:12px;padding:10px 4px;'
        + 'border-top:1px solid rgba(128,128,128,.3);color:inherit;text-decoration:none';
      var left = document.createElement('div');
      left.innerHTML = '<div style="opacity:.65;font-size:.9em"></div><div></div>';
      left.firstChild.textContent = row.platform;
      left.lastChild.textContent = row.label === 'Rent' ? 'Available to rent' : row.label;
      var button = document.createElement('div');
      button.style.cssText = 'background:#f26522;color:#fff;border-radius:6px;padding:8px 14px;font-weight:600;white-space:nowrap';
      button.textContent = row.price || 'Rent';
      a.appendChild(left);
      a.appendChild(button);
      box.appendChild(a);
    });
    table.insertAdjacentElement('afterend', box);
  };
  handler.postMessage(JSON.stringify({ title: title, platforms: Object.keys(platforms) }));
})();
