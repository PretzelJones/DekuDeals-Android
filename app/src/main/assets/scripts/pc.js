(function () {
  var steamIcon = 'M124.805 12.5c62';
  var gone = {};
  var sweep = function () {
    // Price tables: the rows labelled Steam, with the notes that belong to them (which can arrive later).
    document.querySelectorAll('table tr').forEach(function (row) {
      var link = row.querySelector('[data-out-analytics-id]');
      var id = link && link.getAttribute('data-out-analytics-id');
      var label = row.querySelector('td.version .text-muted');
      var first = row.firstElementChild;
      if ((label && label.textContent.trim() === 'Steam') ||
          (first && !first.querySelector('*') && first.textContent.trim() === 'Steam')) {
        if (id) gone[id] = true;
        row.remove();
      } else if (id && gone[id]) {
        row.remove();
      }
    });
    // Release dates, "Platforms: ..." and the platform filter.
    document.querySelectorAll('li').forEach(function (li) {
      var strong = li.firstElementChild;
      if (strong && strong.tagName === 'STRONG' && strong.textContent.trim() === 'Steam' && li.parentElement.tagName === 'UL') li.remove();
    });
    document.querySelectorAll('li a[href="?platform=all"]').forEach(function (a) {
      if (/Steam/.test(a.textContent)) a.textContent = a.textContent.replace(/,\s*Steam|Steam,\s*/, '');
    });
    document.querySelectorAll('a.search-facet-item').forEach(function (a) {
      if (/filter(\[|%5B)(platform|store)(\]|%5D)=(steam|[a-z_]+_us)\b/.test(a.getAttribute('href') || '') &&
          a.textContent.replace(/\s+/g, ' ').trim().replace(/\s*\d+$/, '') === 'Steam') a.remove();
    });
    // A PC-only game's page: its price history and all-time low are Steam's.
    var history = document.getElementById('price_history_data');
    if (history && !history.dataset.dekuChecked && history.nextSibling) {
      history.dataset.dekuChecked = '1';
      try {
        var headers = JSON.parse(history.textContent).headers || [];
        var pc = /^(Steam|Green Man Gaming|GOG|Epic Games|Humble|Fanatical)\b|\((Steam|PC)\b/;
        if (headers.length && headers.every(function (h) { return pc.test(h); })) document.documentElement.classList.add('deku-pc-only');
      } catch (e) { delete history.dataset.dekuChecked; }
    }
    if (document.documentElement.classList.contains('deku-pc-only')) {
      document.querySelectorAll('h3').forEach(function (h) {
        if (/^\s*Price history/i.test(h.textContent) && h.parentElement) h.parentElement.style.display = 'none';
      });
    }
    // Lists: a game whose platform icons are all Steam's.
    document.querySelectorAll('.browse-cards .col').forEach(function (card) {
      var icons = card.querySelectorAll('.platform-family-icon');
      if (!icons.length) return;
      var pcOnly = Array.prototype.every.call(icons, function (icon) {
        var path = icon.querySelector('path');
        return path && (path.getAttribute('d') || '').indexOf(steamIcon) === 0;
      });
      if (pcOnly) card.remove();
    });
  };
  sweep();
  var pending = false;
  var soon = function () {
    if (pending) return;
    pending = true;
    requestAnimationFrame(function () { pending = false; sweep(); });
  };
  new MutationObserver(soon).observe(document.documentElement, { childList: true, subtree: true });
})();
