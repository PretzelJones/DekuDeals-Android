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
  // Remembered for this list's pages that come without them (see dekuMerge).
  if (sorts.length) {
    try {
      sessionStorage.setItem('deku-sorts:' + location.pathname, JSON.stringify(sorts.map(function (o) {
        return { title: o.title, value: new URL(o.href).searchParams.get('sort'), active: o.active };
      }).filter(function (o) { return o.value; })));
    } catch (e) {}
  }
  var sortButton = document.getElementById('sort-dropdown');
  var sortTitle = rename(clean(sortButton && sortButton.textContent).replace(/^Sort by:\s*/i, ''));

  var views = [], seenView = {};
  all(header, 'ul.pagination a[title$=" view"]').forEach(function (a) {
    var title = a.getAttribute('title');
    if (seenView[title]) return;
    seenView[title] = true;
    views.push({ title: title, href: a.href, active: !!(a.parentElement && a.parentElement.classList.contains('active')) });
  });

  // Every list page with controls takes the app's format, whether or not the site draws its own Format filter
  // there (Recommended for you, ...). Search is the exception (the app keeps it to every format).
  var takesFormat = !/^\/search/.test(location.pathname);
  // A store's own sales (eShop Sales, PlayStation Store and Xbox deals, from the home page or the Browse menu): the
  // store is set, so the app leaves out the Store filter (unless several stores are chosen). So does any page whose
  // Store filter offers just one store.
  var here = new URLSearchParams(location.search);
  var storeCard = all(document, '.search-left .search-facet.card').filter(function (card) {
    var head = card.querySelector('.card-header');
    return head && clean(head.textContent) === 'Store';
  })[0];
  var storeSale = /^\/(eshop-sales|ps-deals|xbox-deals)(\/|$)/.test(location.pathname) ||
    (/^(eshop|playstation_us|microsoft_us)$/.test(here.get('filter[store]') || '') && here.get('filter[discount]') === 'discounted') ||
    (!!storeCard && storeCard.querySelectorAll('a.search-facet-item').length <= 1);
  var chips = all(document, '.search-left a.search-left-item').map(function (a) {
    var strong = a.querySelector('strong');
    var label = clean(strong && strong.textContent);
    var value = clean(clean(a.textContent).slice(label.length).replace(/^\s*:/, ''));
    return { label: rename(label), value: value, href: a.href };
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
    // The app keeps to the account's consoles, so the site's "Other platforms" switch has no place.
    items = items.filter(function (i) { return i.key !== 'include[all_platforms]'; });
    var form = card.querySelector('form'), fields = [], index = -1;
    if (form) {
      index = forms.push(form) - 1;
      all(form, 'input').forEach(function (input) {
        if (input.type === 'hidden' || !input.name) return;
        fields.push({ name: input.name, placeholder: input.placeholder || '' });
      });
    }
    return { title: rename(clean(head && head.textContent)), items: items, fields: fields, form: index };
  }).filter(function (f) { return f.title && f.title !== 'Format' && (f.items.length || f.fields.length); });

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

  // Several platforms or stores at once (the site's filter takes one): the app passes the other combinations (each
  // a set of filter values), and the same page of each of their lists is brought in and merged with this one. Sorts
  // the cards show (name, price, discount) are merged in order; the others take each list's games in turn, best
  // first. A game in more than one of the lists shows once.
  window.dekuMerge = function (variants) {
    var holder = function (root) { return root.querySelector('.browse-cards .row') || root.querySelector('.browse-cards'); };
    var list = holder(document);
    var tag = JSON.stringify(variants);
    // The stores chosen besides this page's own, for the games opened from it (see storeFocusScript).
    window.dekuMergeStores = variants.map(function (v) { return v['filter[store]']; }).filter(function (v, i, a) {
      return v && a.indexOf(v) === i;
    });
    // A page past the end of this platform's list has no list at all (just "No items matched"): the other
    // platforms' lists fill it.
    var mark = list || document.documentElement;
    if (mark.dataset.dekuMerged === tag) return;
    mark.dataset.dekuMerged = tag;
    var cardsOf = function (root) { var l = holder(root); return l ? Array.prototype.slice.call(l.children) : []; };
    var active = sorts.filter(function (s) { return s.active; })[0];
    var sort = new URL(location.href).searchParams.get('sort') || (active ? new URL(active.href).searchParams.get('sort') : '');
    var money = function (el) {
      if (!el) return null;
      if (/^\s*free\s*$/i.test(el.textContent)) return 0;
      var m = /\$([\d,]+(?:\.\d+)?)/.exec(el.textContent);
      return m ? parseFloat(m[1].replace(/,/g, '')) : null;
    };
    var key = {
      name: function (c) { var h = c.querySelector('h6'); return h ? clean(h.textContent).toLowerCase() : null; },
      price: function (c) { return money(c.querySelector('strong')); },
      discount: function (c) { var b = c.querySelector('.badge-danger'); var m = b && /(\d+)\s*%/.exec(b.textContent); return m ? +m[1] : null; },
      discount_amount: function (c) {
        var was = money(c.querySelector('s')), now = money(c.querySelector('strong'));
        return was !== null && now !== null ? was - now : null;
      }
    }[sort];
    var mine = cardsOf(document);
    // The last page number in a page's page links (0 when it has none).
    var pagesIn = function (root) {
      var pages = 0;
      root.querySelectorAll('.pagination_controls .page-link').forEach(function (a) {
        var n = parseInt(clean(a.textContent), 10);
        if (n > pages) pages = n;
      });
      return pages;
    };
    // A list asked for in the background gets only a "next" link, with no count of pages (and the site can't be
    // framed), so the last page is found by trying page numbers: doubling until a page is empty, then halving
    // the gap. Once per list, remembered for its other pages.
    var countPages = function (href) {
      var base = new URL(href);
      base.searchParams.delete('page');
      var remembered = 'deku-pages:' + base.href;
      try { var known = parseInt(sessionStorage.getItem(remembered), 10); if (known) return Promise.resolve(known); } catch (e) {}
      var has = function (n) {
        var u = new URL(base.href);
        u.searchParams.set('page', String(n));
        return fetch(u.href, { credentials: 'include' }).then(function (r) { return r.text(); }).then(function (html) {
          return cardsOf(new DOMParser().parseFromString(html, 'text/html')).length > 0;
        });
      };
      var grow = function (lo, n) { return has(n).then(function (ok) { return ok ? grow(n, n * 2) : narrow(lo, n); }); };
      var narrow = function (lo, hi) {
        if (hi - lo <= 1) return Promise.resolve(lo);
        var mid = Math.floor((lo + hi) / 2);
        return has(mid).then(function (ok) { return ok ? narrow(mid, hi) : narrow(lo, mid); });
      };
      return grow(1, 2).then(function (n) {
        try { sessionStorage.setItem(remembered, String(n)); } catch (e) {}
        return n;
      }).catch(function () { return 0; });
    };
    Promise.all(variants.map(function (variant) {
      var u = new URL(location.href);
      Object.keys(variant).forEach(function (k) { u.searchParams.set(k, variant[k]); });
      return fetch(u.href, { credentials: 'include' }).then(function (r) { return r.text(); }).then(function (html) {
        var doc = new DOMParser().parseFromString(html, 'text/html');
        var next = !!doc.querySelector('.pagination_controls a.page-link[href*="page="]');
        return { cards: cardsOf(doc), pages: pagesIn(doc), next: next, url: u.href, doc: doc };
      }).catch(function () { return { cards: [], pages: 0, next: false }; });
    })).then(function (results) {
      var lists = [mine].concat(results.map(function (r) { return r.cards; }));
      var merged = [];
      if (key) {
        // Which way the sort runs, from the lists themselves.
        var up = null;
        lists.forEach(function (l) {
          if (up !== null || l.length < 2) return;
          var a = key(l[0]), b = key(l[l.length - 1]);
          if (a !== null && b !== null && a !== b) up = a < b;
        });
        if (up === null) up = sort === 'name' || sort === 'price';
        var entries = [];
        lists.forEach(function (l, li) { l.forEach(function (c, i) { entries.push({ c: c, k: key(c), li: li, i: i }); }); });
        entries.sort(function (x, y) {
          if (x.k === null || y.k === null) return x.k === y.k ? x.i - y.i || x.li - y.li : x.k === null ? 1 : -1;
          if (x.k !== y.k) return (x.k < y.k) === up ? -1 : 1;
          return x.i - y.i || x.li - y.li;
        });
        merged = entries.map(function (e) { return e.c; });
      } else {
        var longest = Math.max.apply(null, lists.map(function (l) { return l.length; }));
        for (var i = 0; i < longest; i++) lists.forEach(function (l) { if (l[i]) merged.push(l[i]); });
      }
      var shown = {};
      merged = merged.filter(function (c) {
        var a = c.querySelector("a[href*='/items/']");
        var id = a ? new URL(a.getAttribute('href'), location.href).pathname : null;
        if (!id) return true;
        if (shown[id]) return false;
        return (shown[id] = true);
      });
      if (!list) {
        var source = results.filter(function (r) { return r.cards.length; })[0];
        if (!source) return;
        // The other list's frame, emptied, where the site's "No items matched" message is.
        var frame = document.importNode(source.doc.querySelector('.browse-cards'), true);
        list = holder(frame);
        while (list.firstChild) list.removeChild(list.firstChild);
        var empty = all(document, 'body *').filter(function (el) {
          return !el.children.length && /^\s*No items matched/i.test(el.textContent);
        })[0];
        var anchor = empty || document.getElementById('deku-controls');
        if (!anchor) return;
        anchor.insertAdjacentElement('afterend', frame);
        if (empty) empty.style.display = 'none';
        list.dataset.dekuMerged = tag;
        // The site leaves out its sort menu too (and so does every list asked for in the background): the one
        // remembered from this list's other pages, set on this page's address.
        if (!sorts.length) {
          try {
            var saved = JSON.parse(sessionStorage.getItem('deku-sorts:' + location.pathname) || '[]');
            var chosen = new URL(location.href).searchParams.get('sort');
            sorts = saved.map(function (o) {
              var u = new URL(location.href);
              u.searchParams.set('sort', o.value);
              u.searchParams.delete('page');
              return { title: o.title, href: u.href, active: chosen ? o.value === chosen : !!o.active };
            });
            var on = sorts.filter(function (o) { return o.active; })[0];
            if (on) sortTitle = on.title;
          } catch (e) {}
        }
      }
      while (list.firstChild) list.removeChild(list.firstChild);
      merged.forEach(function (c) { list.appendChild(document.importNode(c, true)); });
      results.forEach(function (r) { if (r.pages > last) last = r.pages; });
      if (!current) current = parseInt(new URL(location.href).searchParams.get('page'), 10) || 1;
      if (last < current) last = current;
      // Until the counts are in, a list with more to come allows at least the next page.
      results.forEach(function (r) { if (r.next && last <= current) last = current + 1; });
      window.dekuSendControls();
      Promise.all(results.filter(function (r) { return !r.pages && r.next; }).map(function (r) { return countPages(r.url); }))
        .then(function (counts) {
          var before = last;
          counts.forEach(function (n) { if (n > last) last = n; });
          if (last !== before) window.dekuSendControls();
        });
    });
  };

  // Sent again whenever the app asks: a page restored by going back doesn't run this script a second time.
  window.dekuSendControls = function () {
    handlers.listControls.postMessage(JSON.stringify({ sortTitle: sortTitle, sorts: sorts, chips: chips, facets: facets, takesFormat: takesFormat, storeSale: storeSale,
      page: current, pages: last, layout: other ? { title: other.title, href: other.href } : null }));
  };
  window.dekuSendControls();
  // Going back to this page restores it as it was without running this script again: send the controls then too.
  window.addEventListener('pageshow', function (e) { if (e.persisted) window.dekuSendControls(); });
})();
