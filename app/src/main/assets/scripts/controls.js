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
  var current = 0, last = 0, atLeast = false;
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

  // Several platforms, stores or genres at once (the site's filter takes one): the app passes the other combinations (each
  // a set of filter values), and the same page of each of their lists is brought in and merged with this one. Sorts
  // the cards show (name, price, scores, dates) are merged by that; the others (hottest, most wanted) go by the site's own
  // order without those filters, as far as it is worth asking for. A game in more than one of the lists shows once.
  window.dekuMerge = function (variants) {
    merging = true;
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
    // What a card says besides its name, which can have numbers and years of its own.
    var facts = function (c) {
      var h = c.querySelector('h6');
      return clean(h ? c.textContent.replace(h.textContent, ' ') : c.textContent);
    };
    // The two scores, the first deciding and the second settling ties; "tbd" comes after every score.
    var scores = function (c) {
      var m = /Metacritic:\s*(tbd|\d+)\s*(tbd|\d+\.\d+)?/i.exec(facts(c));
      return m && { critic: parseFloat(m[1]) || 0, user: parseFloat(m[2]) || 0 };
    };
    var day = 86400000, now = Date.now();
    var key = {
      // As the site orders names: punctuation counts as a space, and accents don't count.
      name: function (c) {
        var h = c.querySelector('h6');
        return h ? h.textContent.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f'’]/g, '').replace(/[^\p{L}\p{N}]+/gu, ' ').trim() : null;
      },
      metacritic: function (c) { var s = scores(c); return s && s.critic * 100 + s.user; },
      metacritic_user: function (c) { var s = scores(c); return s && s.user * 1000 + s.critic; },
      // The site weighs the rating by its votes; this formula, fitted to its lists, comes close to its order.
      community_rating: function (c) {
        var m = /(\d\.\d)[^\d(]*\(([\d.,]+)(K?)\)/.exec(facts(c));
        if (!m) return null;
        var votes = parseFloat(m[2].replace(/,/g, '')) * (m[3] ? 1000 : 1);
        return (25 * 3.8 + votes * m[1]) / (25 + votes);
      },
      // "1½ – 2 hours", "<1 hour": the shorter time, then the longer.
      game_length: function (c) {
        var m = /(<?[\d,]+½?)(?:\s*–\s*(<?[\d,]+½?))?\s*hours?/.exec(facts(c).replace(/Sale ends in\s+\S+\s+hours?/i, ' '));
        if (!m) return null;
        var hours = function (t) { return t.charAt(0) === '<' ? 0 : parseFloat(t.replace(/,/g, '')) + (/½/.test(t) ? 0.5 : 0); };
        return hours(m[1]) * 10000 + hours(m[2] || m[1]);
      },
      // "Sale ends in 15 hours", "Sale ends January 4" (this year's, or next year's once it is well past).
      ends_at: function (c) {
        var text = facts(c), soon = /Sale ends in\s+(\d+)\s+(minute|hour|day)/i.exec(text);
        if (soon) return now + soon[1] * { minute: 60000, hour: 3600000, day: day }[soon[2].toLowerCase()];
        var m = /Sale ends\s+([A-Z][a-z]+ \d{1,2})(?:, (\d{4}))?/.exec(text);
        if (!m) return null;
        var year = new Date().getFullYear(), at = Date.parse(m[1] + ', ' + (m[2] || year));
        if (!m[2] && at < now - 60 * day) at = Date.parse(m[1] + ', ' + (year + 1));
        return isNaN(at) ? null : at;
      },
      // "May 13, 2027"; a month or a year alone counts as its end, as on the site.
      release_date: function (c) {
        var m = /(?:\b([A-Z][a-z]+) (?:(\d{1,2}), )?)?\b((?:19|20)\d\d)\b/.exec(facts(c));
        if (!m) return null;
        var first = m[1] ? Date.parse(m[1] + ' 1, ' + m[3]) : NaN;
        if (isNaN(first)) return Date.UTC(+m[3], 11, 31, 23);
        var month = new Date(first).getMonth();
        return m[2] ? Date.UTC(+m[3], month, +m[2]) : Date.UTC(+m[3], month + 1, 0, 12);
      },
      price: function (c) { return money(c.querySelector('strong')); },
      discount: function (c) { var b = c.querySelector('.badge-danger'); var m = b && /(\d+)\s*%/.exec(b.textContent); return m ? +m[1] : null; },
      discount_amount: function (c) {
        var was = money(c.querySelector('s')), now = money(c.querySelector('strong'));
        return was !== null && now !== null ? was - now : null;
      }
    }[sort];
    // The sorts that run from the least up, for when the lists don't show it.
    var rises = ['name', 'price', 'ends_at', 'game_length'].indexOf(sort) >= 0;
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
    var remembered = function (href) {
      var u = new URL(href);
      u.searchParams.delete('page');
      return 'deku-pages:' + u.href;
    };
    var knownPages = function (href) {
      try { return parseInt(sessionStorage.getItem(remembered(href)), 10) || 0; } catch (e) { return 0; }
    };
    // The page selector shows the pages known so far ("Page 1 of 97+"); the lists' last pages are looked for only
    // when its menu asks, since that takes a dozen or more requests.
    var countLater = function (hrefs) {
      var unknown = hrefs.filter(function (href) {
        var n = knownPages(href);
        if (n > last) last = n;
        return !n;
      });
      atLeast = unknown.length > 0;
      window.dekuCountPages = function () {
        window.dekuCountPages = null;
        Promise.all(unknown.map(countPages)).then(function (counts) {
          counts.forEach(function (n) { if (n > last) last = n; });
          atLeast = counts.some(function (n) { return !n; });
          if (atLeast) window.dekuCountPages = function () { countLater(hrefs); window.dekuCountPages(); };
          window.dekuSendControls();
        });
      };
    };
    var countPages = function (href) {
      var base = new URL(href);
      base.searchParams.delete('page');
      var known = knownPages(href);
      if (known) return Promise.resolve(known);
      var has = function (n) {
        var u = new URL(base.href);
        u.searchParams.set('page', String(n));
        return fetch(u.href, { credentials: 'include', cache: 'no-store' }).then(function (r) { return r.text(); }).then(function (html) {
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
        try { sessionStorage.setItem(remembered(href), String(n)); } catch (e) {}
        return n;
      }).catch(function () { return 0; });
    };
    // Puts the merged games on the page; a page with no list of its own gets its frame from another list's page.
    var place = function (merged, sourceDoc) {
    if (!list) {
      if (!sourceDoc) return false;
      // The other list's frame, emptied, where the site's "No items matched" message is.
      var frame = document.importNode(sourceDoc.querySelector('.browse-cards'), true);
      list = holder(frame);
      while (list.firstChild) list.removeChild(list.firstChild);
      var empty = all(document, 'body *').filter(function (el) {
        return !el.children.length && /^\s*No items matched/i.test(el.textContent);
      })[0];
      var anchor = empty || document.getElementById('deku-controls');
      if (!anchor) return false;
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
    return true;
    };
    var idOf = function (c) {
      var a = c.querySelector("a[href*='/items/']");
      return a ? new URL(a.getAttribute('href'), location.href).pathname : null;
    };
    // The games run in one order through every page: the lists are read side by side, always taking the next game in
    // order, 36 to a page. Where each page ended is remembered, so the next one carries on from there
    // and only a few pages are asked for. A page far past the ones seen would take too many, so it is null here
    // and gets the simple merge below.
    var inOrder = function () {
      var size = 36, furthest = 10;
      var here = new URL(location.href), base = new URL(location.href);
      var number = parseInt(here.searchParams.get('page'), 10) || 1;
      base.searchParams.delete('page');
      var store = 'deku-order:' + base.href + '|' + tag, saved = { ends: {}, ids: {} };
      if (number > 1) try { saved = JSON.parse(sessionStorage.getItem(store)) || saved; } catch (e) {}
      var from = number - 1;
      while (from > 0 && !saved.ends[from]) from--;
      if (number - from > furthest) return Promise.resolve(null);
      var seen = {}, sourceDoc = null, up = saved.up === undefined ? null : saved.up;
      for (var n = 1; n <= from; n++) saved.ids[n].forEach(function (id) { seen[id] = true; });
      var streams = [{}].concat(variants).map(function (variant, i) {
        return { variant: variant, own: i === 0, page: from ? saved.ends[from][i] : 1, cards: null, at: 0, done: false };
      });
      // The site turns requests away when many come at once: asked again twice, a little later.
      var ask = function (href, tries) {
        return fetch(href, { credentials: 'include', cache: 'no-store' }).then(function (r) {
          // The site answers "not found" past the end of a list; anything else wrong is a failure.
          if (r.status === 404) return null;
          if (r.ok) return r.text();
          if (!tries) throw new Error('status ' + r.status);
          return new Promise(function (done) { setTimeout(done, (3 - tries) * 1500); }).then(function () { return ask(href, tries - 1); });
        }).then(function (html) { return typeof html === 'string' ? new DOMParser().parseFromString(html, 'text/html') : html; });
      };
      // For sorts the cards don't show, the site's own order comes from the same list without the filters being
      // merged, which has all of their games among others: a few of its pages, as far as this page needs.
      var guide = key ? null : { page: (from && saved.guide && saved.guide[from]) || 1, rank: {}, asked: 0, done: false };
      if (guide) guide.end = guide.last = (guide.page - 1) * size;
      var guideMore = function (count) {
        var asks = [];
        for (var i = 0; i < count; i++) {
          var u = new URL(base.href);
          variants.forEach(function (v) { Object.keys(v).forEach(function (k) {
            if (v[k] !== base.searchParams.get(k)) u.searchParams.delete(k);
          }); });
          if (guide.page > 1) u.searchParams.set('page', String(guide.page));
          guide.page++;
          guide.asked++;
          asks.push(ask(u.href, 0));
        }
        return Promise.all(asks).then(function (docs) {
          docs.forEach(function (doc) {
            var ids = doc ? cardsOf(doc).map(idOf).filter(Boolean) : [];
            ids.forEach(function (id) { if (!(id in guide.rank)) guide.rank[id] = guide.end; guide.end++; });
            if (ids.length < size) guide.done = true;
          });
        }).catch(function () { guide.done = true; });
      };
      // Where a list's next game is in the site's order: known from the guide, or judged from how thinly its list's
      // games are spread there. Without a guide, its place in its own list.
      var placeOf = function (s) {
        var before = (s.page - 1) * size, at = before + s.at + 1;
        if (!guide || !guide.end) return at;
        var known = guide.rank[s.ids[s.at]];
        if (known !== undefined) return known;
        var spreadOf = function (t) {
          for (var j = t.ids.length - 1; j >= 0; j--) {
            if (guide.rank[t.ids[j]] !== undefined) return (guide.rank[t.ids[j]] + 1) / ((t.page - 1) * size + j + 1);
          }
          return null;
        };
        var spread = spreadOf(s);
        if (spread !== null) return Math.max(guide.end, at * spread);
        // Without a platform chosen the site leaves out the ones not set in the account: those lists are mixed in evenly.
        var platformOf = function (t) { return t.variant['filter[platform]'] || base.searchParams.get('filter[platform]'); };
        var spreads = [], covered = false;
        streams.forEach(function (t) {
          var known = t.ids ? spreadOf(t) : null;
          if (known === null) return;
          spreads.push(known);
          if (platformOf(t) === platformOf(s)) covered = true;
        });
        return covered || !spreads.length ? Math.max(guide.end, at * guide.end / (before + 0.5)) : at * Math.min.apply(null, spreads);
      };
      var load = function (s) {
        var got = function (cards) {
          s.cards = cards.filter(idOf);
          s.ids = s.cards.map(idOf);
          s.keys = s.cards.map(function (c) { return key ? key(c) : null; });
          s.where = {};
          s.ids.forEach(function (id, i) { s.where[id] = i; });
        };
        if (s.own && s.page === number && mine.length) { got(mine); s.last = false; return Promise.resolve(); }
        var u = new URL(base.href);
        Object.keys(s.variant).forEach(function (k) { u.searchParams.set(k, s.variant[k]); });
        if (s.page > 1) u.searchParams.set('page', String(s.page));
        return ask(u.href, 2).then(function (doc) {
          got(doc ? cardsOf(doc) : []);
          s.last = s.cards.length < size;
          if (s.cards.length && !sourceDoc) sourceDoc = doc;
        });
      };
      // Moves a list on to its next game not shown yet, asking for its next page when this one is used up.
      var ready = function (s) {
        if (s.done) return Promise.resolve();
        if (!s.cards) return load(s).then(function () { s.at = 0; return ready(s); });
        while (s.at < s.cards.length && seen[s.ids[s.at]]) s.at++;
        if (s.at < s.cards.length) return Promise.resolve();
        if (s.last || !s.cards.length) { s.done = true; return Promise.resolve(); }
        s.page++;
        s.cards = null;
        return ready(s);
      };
      var allReady = function () { return Promise.all(streams.map(ready)); };
      // Whether one list's next game goes ahead of another's: by what the sort goes by, else by its place.
      var before = function (s, t) {
        var x = s.keys[s.at], y = t.keys[t.at];
        if (x !== y && (x === null || y === null)) return y === null;
        if (x !== y) return (x < y) === up;
        return placeOf(s) < placeOf(t);
      };
      // A game further down in another list comes after the games above it there, unless the guide has its place.
      var waits = function (s) {
        var id = s.ids[s.at];
        if (guide && guide.rank[id] !== undefined) return false;
        return streams.some(function (t) { return t !== s && !t.done && t.where[id] > t.at; });
      };
      var fill = function (out) {
        return allReady().then(function () {
          if (up === null) {
            streams.forEach(function (s) {
              if (up !== null || !s.cards || s.cards.length < 2) return;
              var a = s.keys[0], b = s.keys[s.keys.length - 1];
              if (a !== null && b !== null && a !== b) up = a < b;
            });
            if (up === null) up = rises;
          }
          // As many games as the pages in hand allow; then the used-up list gets its next page.
          while (out.length < size) {
            var going = streams.filter(function (s) { return !s.done; });
            for (var i = 0; i < going.length; i++) {
              var s = going[i];
              while (s.at < s.cards.length && seen[s.ids[s.at]]) s.at++;
              if (s.at >= s.cards.length) return fill(out);
            }
            if (!going.length) break;
            var free = going.filter(function (s) { return !waits(s); });
            var best = (free.length ? free : going).reduce(function (a, b) { return before(b, a) ? b : a; });
            var id = best.ids[best.at];
            if (guide && guide.rank[id] === undefined && !guide.done && guide.asked < 6) return guideMore(2).then(function () { return fill(out); });
            if (guide && guide.rank[id] !== undefined) guide.last = guide.rank[id];
            seen[id] = true;
            out.push(best.cards[best.at++]);
          }
          return out;
        });
      };
      var page = from;
      var next = function () {
        return fill([]).then(function (out) {
          page++;
          return allReady().then(function () {
            saved.ids[page] = out.map(idOf);
            saved.ends[page] = streams.map(function (s) { return s.page; });
            if (guide) (saved.guide = saved.guide || {})[page] = Math.floor(guide.last / size) + 1;
            if (page < number) return next();
            saved.up = up;
            try { sessionStorage.setItem(store, JSON.stringify(saved)); } catch (e) {}
            return { cards: out, doc: sourceDoc, more: streams.some(function (s) { return !s.done; }) };
          });
        });
      };
      return guide ? Promise.all([allReady(), guideMore(2)]).then(next) : next();
    };
    // The simple merge: the same page of each list, put together.
    var samePage = function () {
    Promise.all(variants.map(function (variant) {
      var u = new URL(location.href);
      Object.keys(variant).forEach(function (k) { u.searchParams.set(k, variant[k]); });
      return fetch(u.href, { credentials: 'include', cache: 'no-store' }).then(function (r) { return r.text(); }).then(function (html) {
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
        if (up === null) up = rises;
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
      if (!place(merged, (results.filter(function (r) { return r.cards.length; })[0] || {}).doc)) return;
      results.forEach(function (r) { if (r.pages > last) last = r.pages; });
      if (!current) current = parseInt(new URL(location.href).searchParams.get('page'), 10) || 1;
      if (last < current) last = current;
      // Until the counts are in, a list with more to come allows at least the next page.
      results.forEach(function (r) { if (r.next && last <= current) last = current + 1; });
      countLater(results.filter(function (r) { return !r.pages && r.next; }).map(function (r) { return r.url; }));
      window.dekuSendControls();
    });
    };
    inOrder().then(function (result) {
      if (!result) { samePage(); return; }
      if (!result.cards.length || !place(result.cards, result.doc)) return;
      current = parseInt(new URL(location.href).searchParams.get('page'), 10) || 1;
      // There are at least as many pages as the longest list has; the last one is known once every list is used up.
      last = result.more ? Math.max(last, current + 1) : current;
      atLeast = false;
      if (result.more) countLater(variants.map(function (variant) {
        var u = new URL(location.href);
        Object.keys(variant).forEach(function (k) { u.searchParams.set(k, variant[k]); });
        return u.href;
      }));
      window.dekuSendControls();
    }).catch(function () { samePage(); });
  };

  // The next page of a list is asked for a moment after this one shows, so going to it only swaps the games in this
  // page (a request in the background gets the games but none of the list's controls, which stay as they are).
  // Merged lists put their pages together themselves and load the usual way.
  var merging = false, early = null, shownPages = {};
  var games = function (root) { return root.querySelector('.browse-cards .row') || root.querySelector('.browse-cards'); };
  var pageURL = function (n) {
    var u = new URL(location.href);
    u.searchParams.set('page', String(n));
    return u.href;
  };
  var listOf = function (href) {
    var u = new URL(href);
    u.searchParams.delete('page');
    u.hash = '';
    return u.href;
  };
  var thisList = listOf(location.href);
  var loadEarly = function () {
    var n = current + 1;
    if (merging || !current || n > last || !games(document) || (early && early.page === n)) return;
    var asked = early = { page: n, cards: null, at: Date.now() };
    // Not kept by the browser, which would show this copy without its controls when going back to the page.
    fetch(pageURL(n), { credentials: 'include', cache: 'no-store' }).then(function (r) {
      if (!r.ok || r.redirected) throw new Error('status ' + r.status);
      return r.text();
    }).then(function (html) {
      var found = games(new DOMParser().parseFromString(html, 'text/html'));
      if (found && found.querySelector("a[href*='/items/']")) asked.cards = Array.prototype.slice.call(found.children);
    }).catch(function () {});
  };
  var show = function (n, cards, top) {
    var list = games(document);
    shownPages[current] = { cards: Array.prototype.slice.call(list.children), top: shownPages[current] ? shownPages[current].top : 0 };
    while (list.firstChild) list.removeChild(list.firstChild);
    cards.forEach(function (c) { list.appendChild(document.adoptNode(c)); });
    current = n;
    window.scrollTo(0, top);
    window.dekuSendControls();
    setTimeout(loadEarly, 1000);
  };
  // Shows a page that is already here; false when it has to be loaded.
  window.dekuGoTo = function (n) {
    if (merging || !early || early.page !== n || !early.cards || Date.now() - early.at > 300000) return false;
    var cards = early.cards;
    shownPages[current] = { cards: [], top: window.scrollY };
    history.pushState(null, '', pageURL(n));
    show(n, cards, 0);
    return true;
  };
  // Going back or forward between pages shown this way.
  window.addEventListener('popstate', function () {
    if (merging || listOf(location.href) !== thisList) return;
    var n = parseInt(new URL(location.href).searchParams.get('page'), 10) || 1;
    if (n === current) return;
    var seen = shownPages[n];
    if (seen) show(n, seen.cards, seen.top); else location.reload();
  });
  setTimeout(loadEarly, 1000);

  // Sent again whenever the app asks: a page restored by going back doesn't run this script a second time.
  window.dekuSendControls = function () {
    handlers.listControls.postMessage(JSON.stringify({ sortTitle: sortTitle, sorts: sorts, chips: chips, facets: facets, takesFormat: takesFormat, storeSale: storeSale,
      page: current, pages: last, atLeast: atLeast, layout: other ? { title: other.title, href: other.href } : null }));
  };
  window.dekuSendControls();
  // Going back to this page restores it as it was without running this script again: send the controls then too.
  window.addEventListener('pageshow', function (e) { if (e.persisted) window.dekuSendControls(); });
})();
