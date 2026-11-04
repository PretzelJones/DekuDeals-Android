(function () {
  var header = document.querySelector('.search-header');
  var handlers = window.webkit && window.webkit.messageHandlers;
  if (!header || !handlers || !handlers.listControls) return;
  // Icon-font glyphs in the site's text mean nothing outside its pages (they show as boxes).
  var clean = function (s) { return (s || '').replace(/[\uE000-\uF8FF]/g, '').replace(/\s+/g, ' ').trim(); };
  var all = function (root, sel) { return Array.prototype.slice.call(root.querySelectorAll(sel)); };

  // The site's "Metacritic" scores are called critic and user scores here.
  var rename = function (t) {
    return t.replace(/^Metacritic \(metascore\)$/i, 'Critic score').replace(/^Metacritic \(user score\)$/i, 'User score')
      .replace(/^Metacritic score$/i, 'Critic score');
  };
  var sorts = all(header, '.search_sort a.dropdown-item').map(function (a) {
    return { title: rename(clean(a.textContent)), href: a.href, active: a.classList.contains('active') };
  });
  var sortButton = document.getElementById('sort-dropdown');
  var sortTitle = rename(clean(sortButton && sortButton.textContent).replace(/^Sort by:\s*/i, ''));

  var views = [], seenView = {};
  all(header, 'ul.pagination a[title$=" view"]').forEach(function (a) {
    var title = a.getAttribute('title');
    if (seenView[title]) return;
    seenView[title] = true;
    views.push({ title: title, href: a.href, active: !!(a.parentElement && a.parentElement.classList.contains('active')) });
  });

  var chips = all(document, '.search-left a.search-left-item').map(function (a) {
    var strong = a.querySelector('strong');
    var label = clean(strong && strong.textContent);
    var value = clean(clean(a.textContent).slice(label.length).replace(/^\s*:/, ''));
    return { label: label, value: value, href: a.href };
  }).filter(function (c) { return c.label && c.label !== 'Format'; });

  // The one setting a facet link changes, so a choice can be rebuilt on whatever the address is by then.
  var current = new URLSearchParams(location.search);
  var change = function (a) {
    var found = null;
    new URL(a.href).searchParams.forEach(function (value, key) {
      if (key !== 'page' && current.get(key) !== value) found = { key: key, value: value };
    });
    return found;
  };
  var forms = [];
  var facets = all(document, '.search-left .search-facet.card').map(function (card) {
    var head = card.querySelector('.card-header');
    var items = all(card, 'a.search-facet-item').map(function (a) {
      var c = change(a);
      return { title: clean(a.textContent), href: a.href, key: c && c.key, value: c && c.value };
    });
    // Type keeps to software: no hardware, gift cards or amiibo, and Game + DLC (the site's bundles) is always
    // offered.
    if (items.some(function (i) { return i.key === 'filter[type]'; })) {
      items = items.filter(function (i) { return !(i.key === 'filter[type]' && /^(hardware|amiibo|gift)/i.test(i.value || '')); });
      if (!items.some(function (i) { return i.key === 'filter[type]' && i.value === 'bundle'; })) {
        var bundle = new URL(location.href);
        bundle.searchParams.set('filter[type]', 'bundle');
        bundle.searchParams.delete('page');
        items.push({ title: 'Game + DLC', href: bundle.href, key: 'filter[type]', value: 'bundle' });
      }
    }
    var form = card.querySelector('form'), fields = [], index = -1;
    if (form) {
      index = forms.push(form) - 1;
      all(form, 'input').forEach(function (input) {
        if (input.type === 'hidden' || !input.name) return;
        fields.push({ name: input.name, placeholder: input.placeholder || '' });
      });
    }
    return { title: rename(clean(head && head.textContent)), items: items, fields: fields, form: index };
  }).filter(function (f) { return f.title && f.title !== 'Format' && f.title !== 'Store' && (f.items.length || f.fields.length); });

  // A field facet's form, with the typed values, as the site would send it (keeping the other filters).
  window.dekuApplyForm = function (index, values) {
    var form = forms[index];
    if (!form) return;
    var params = new URLSearchParams();
    Array.prototype.forEach.call(form.elements, function (el) {
      if (!el.name || el.tagName === 'BUTTON' || el.type === 'submit') return;
      var value = el.type === 'hidden' ? el.value : (values[el.name] || '');
      if (value !== '') params.append(el.name, value);
    });
    location.replace(location.pathname + '?' + params.toString());
  };

  // The row of Sort / Filters / Format / layout is drawn by the app in its top bar; this empty, hidden one
  // marks lists that have it.
  var row = document.getElementById('deku-controls');
  if (row) row.remove();
  row = document.createElement('div');
  row.id = 'deku-controls';
  row.style.display = 'none';
  header.insertAdjacentElement('afterend', row);
  var other = views.filter(function (v) { return !v.active; })[0];

  // The page number and count, for the app's page selector (which replaces the site's own page links).
  var current = 0, last = 0;
  var pager = document.querySelector('.pagination_controls');
  if (pager) {
    var activeItem = pager.querySelector('.page-item.active');
    current = activeItem ? parseInt(clean(activeItem.textContent), 10) || 1 : 1;
    last = current;
    pager.querySelectorAll('.page-link').forEach(function (a) {
      var n = parseInt(clean(a.textContent), 10);
      if (n > last) last = n;
    });
    document.querySelectorAll('.pagination_controls').forEach(function (el) { el.style.display = 'none'; });
  }

  // Sent again whenever the app asks: a page restored by going back doesn't run this script a second time.
  window.dekuSendControls = function () {
    handlers.listControls.postMessage(JSON.stringify({ sortTitle: sortTitle, sorts: sorts, chips: chips, facets: facets,
      page: current, pages: last, layout: other ? { title: other.title, href: other.href } : null }));
  };
  window.dekuSendControls();
})();
