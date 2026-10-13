(function () {
  if (window.dekuScrollRestore) return;
  window.dekuScrollRestore = true;
  if (['/games', '/search', '/items'].indexOf(location.pathname) < 0) return;
  try { history.scrollRestoration = 'manual'; } catch (e) {}
  var key = 'dekuScroll:' + location.pathname + location.search;

  // Save the position as you scroll and when leaving the page.
  var saveTimer;
  function save() {
    clearTimeout(saveTimer);
    saveTimer = setTimeout(function () {
      try { sessionStorage.setItem(key, String(Math.round(window.scrollY))); } catch (e) {}
    }, 100);
  }
  window.addEventListener('scroll', save, { passive: true });
  window.addEventListener('pagehide', function () {
    try { sessionStorage.setItem(key, String(Math.round(window.scrollY))); } catch (e) {}
  });

  // Restore only when arriving by back/forward, never on a fresh visit. A page shown again from the
  // browser's memory (pageshow with persisted) does not run this script again, so it restores there too.
  function restore() {
    var target = 0;
    try { target = parseInt(sessionStorage.getItem(key) || '0', 10) || 0; } catch (e) {}
    if (target < 50) return;
    var userMoved = false;
    ['touchstart', 'wheel', 'keydown', 'mousedown'].forEach(function (name) {
      window.addEventListener(name, function () { userMoved = true; }, { passive: true, once: true });
    });
    var started = Date.now(), stableSince = 0, lastHeight = 0;
    (function step() {
      if (userMoved || Date.now() - started > 8000) return;
      var height = document.documentElement.scrollHeight;
      var reachable = height >= target + window.innerHeight - 2;
      if (reachable && Math.abs(window.scrollY - target) > 2) window.scrollTo(0, target);
      // Done once the page height has stayed put for a second and we are at the target.
      if (height === lastHeight && Math.abs(window.scrollY - target) <= 2) {
        if (!stableSince) stableSince = Date.now();
        if (Date.now() - stableSince > 1000) return;
      } else {
        stableSince = 0;
      }
      lastHeight = height;
      setTimeout(step, 120);
    })();
  }
  var nav = performance.getEntriesByType && performance.getEntriesByType('navigation')[0];
  if (nav && nav.type === 'back_forward') restore();
  window.addEventListener('pageshow', function (event) { if (event.persisted) restore(); });
})();
