(function () {
  var style = document.createElement('style');
  style.textContent = '.deku-backdrop-frame{position:relative !important;overflow:hidden !important;isolation:isolate}'
    + '.deku-backdrop{position:absolute;inset:0;z-index:-1;background-size:cover;background-position:center;'
    + 'filter:blur(12px) saturate(1.1);transform:scale(1.25);pointer-events:none}';
  (document.head || document.documentElement).appendChild(style);
  // Physical lists show the cases without a frame.
  if (document.documentElement.classList.contains('deku-boxes')) return;
  var check = function (img) {
    var wrapper = img.closest('.img-wrapper');
    if (!wrapper || !img.naturalWidth || !img.naturalHeight) return;
    var source = img.currentSrc || img.src;
    var old = wrapper.querySelector(':scope > .deku-backdrop');
    if (img.naturalWidth / img.naturalHeight >= 0.68 || !source) {
      if (old) old.remove();
      wrapper.classList.remove('deku-backdrop-frame');
      return;
    }
    if (old && old.getAttribute('data-src') === source) return;
    var backdrop = old || document.createElement('div');
    backdrop.className = 'deku-backdrop';
    backdrop.setAttribute('data-src', source);
    backdrop.style.backgroundImage = 'url(' + JSON.stringify(source) + ')';
    if (!old) wrapper.insertBefore(backdrop, wrapper.firstChild);
    wrapper.classList.add('deku-backdrop-frame');
  };
  // Cards are copied when platform lists merge, which drops per-image listeners, so loads are caught for the
  // whole page and every card is looked at again when the list changes.
  document.addEventListener('load', function (e) {
    if (e.target.tagName === 'IMG' && e.target.closest('.browse-cards.view-grid')) check(e.target);
  }, true);
  var scan = function () {
    document.querySelectorAll('.browse-cards.view-grid .img-wrapper img').forEach(function (img) {
      if (img.complete) check(img);
    });
  };
  var pending = false;
  var start = function () {
    scan();
    new MutationObserver(function (records) {
      // Only the app's own backdrop changes: nothing to look at.
      if (pending || records.every(function (r) {
        return [].every.call(r.addedNodes, function (n) { return n.className === 'deku-backdrop'; })
          && [].every.call(r.removedNodes, function (n) { return n.className === 'deku-backdrop'; });
      })) return;
      pending = true;
      requestAnimationFrame(function () { pending = false; scan(); });
    }).observe(document.body, { childList: true, subtree: true });
  };
  if (document.body) start(); else document.addEventListener('DOMContentLoaded', start);
})();
