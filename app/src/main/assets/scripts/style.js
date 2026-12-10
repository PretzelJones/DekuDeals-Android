(function () {
  var style = document.createElement('style');
  style.textContent = '.nav-area .navbar-1,.nav-area .navbar-15,.nav-area .navbar-2,.ad-unit,[data-nudge-for],body > footer,[id^="google_ads_iframe"],ins.adsbygoogle,.search-header > .ml-auto,.search-left,.mobile-search-form{display:none !important}html{padding-top:var(--deku-top,0px) !important}.modal{top:var(--deku-top,0px) !important;bottom:var(--deku-bottom,0px) !important;height:auto !important}.browse-cards.view-grid .img-wrapper{aspect-ratio:7/10 !important;background:none !important;padding:0 !important;box-shadow:none !important;border:0 !important}.browse-cards.view-grid .img-wrapper img{width:100% !important;height:100% !important;object-fit:contain !important}';
  (document.head || document.documentElement).appendChild(style);
  // The app shows the new page once the site has built it (or enough of it) and drawn something (and again for a page
  // restored by going back).
  var painted = false, built = document.readyState !== 'loading', sent = false;
  var ready = function () {
    if (sent || !painted || !built) return;
    sent = true;
    requestAnimationFrame(function () {
      setTimeout(function () { window.webkit.messageHandlers.ready.postMessage(1); }, 50);
    });
  };
  document.addEventListener('DOMContentLoaded', function () {
    built = true; watch.disconnect(); ready();
    // The whole page is in: the app drops list controls the page didn't send.
    setTimeout(function () { window.webkit.messageHandlers.ready.postMessage(2); }, 0);
  });
  // Lists and game pages don't wait for the whole page: a list is ready once its first two rows of games are
  // in with their pictures (or a moment after they arrive), a game's page once its prices are.
  var cardsSince = 0;
  var enough = function () {
    var cards = document.querySelectorAll('.browse-cards .col');
    if (cards.length >= 5) {
      if (!cardsSince) { cardsSince = Date.now(); setTimeout(check, 500); }
      var waiting = 0;
      for (var i = 0; i < 4; i++) {
        var img = cards[i].querySelector('img');
        if (img && !img.complete) { waiting++; img.addEventListener('load', check, { once: true }); }
      }
      return waiting === 0 || Date.now() - cardsSince >= 500;
    }
    var table = document.querySelector('table.item-price-table');
    return !!(table && table.nextElementSibling);
  };
  var watch = new MutationObserver(function () { check(); });
  var check = function () {
    if (built || !enough()) return;
    built = true;
    watch.disconnect();
    ready();
  };
  if (!built) watch.observe(document.documentElement, { childList: true, subtree: true });
  try {
    new PerformanceObserver(function (list, observer) {
      if (list.getEntriesByName('first-contentful-paint').length) { observer.disconnect(); painted = true; ready(); }
    }).observe({ type: 'paint', buffered: true });
  } catch (e) { painted = true; }
  // No paint report (or none ever comes): a moment after the page is built.
  setTimeout(function () { painted = true; ready(); }, 1200);
  window.addEventListener('pageshow', function (e) { if (e.persisted) window.webkit.messageHandlers.ready.postMessage(1); });
})();
