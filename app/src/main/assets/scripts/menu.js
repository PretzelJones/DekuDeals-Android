(function () {
  var area = document.querySelector('.nav-area');
  if (!area || !window.webkit || !window.webkit.messageHandlers.menu) return;
  var clean = function (s) { return (s || '').replace(/\s+/g, ' ').trim(); };
  var sections = [], seen = {};
  area.querySelectorAll('.nav-item.dropdown').forEach(function (li) {
    var menu = li.querySelector('.dropdown-menu');
    if (!menu || menu.classList.contains('country-select')) return;
    var toggle = li.querySelector('.dropdown-toggle');
    var title = clean(toggle && toggle.textContent);
    if (!title || seen[title]) return;
    var items = [];
    menu.querySelectorAll('a.dropdown-item[href]').forEach(function (a) {
      if (a.classList.contains('dropdown-toggle') || a.getAttribute('data-method')) return;
      var text = clean(a.textContent);
      if (text) items.push([text, a.href]);
    });
    if (items.length) { seen[title] = true; sections.push({ title: title, items: items }); }
  });
  var top = [], topSeen = {};
  area.querySelectorAll('a.nav-link[href]').forEach(function (a) {
    if (a.closest('.dropdown-menu') || a.classList.contains('dropdown-toggle') || a.getAttribute('data-method')) return;
    var text = clean(a.textContent), href = a.getAttribute('href');
    if (!text || !href || href === '#' || topSeen[text]) return;
    topSeen[text] = true;
    top.push([text, a.href]);
  });
  window.webkit.messageHandlers.menu.postMessage(JSON.stringify({ sections: sections, top: top }));
})();
