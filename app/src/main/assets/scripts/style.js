(function () {
  if (new URLSearchParams(location.search).get('filter[format]') === 'physical') document.documentElement.classList.add('deku-boxes');
  var style = document.createElement('style');
  style.textContent = '.nav-area .navbar-1,.nav-area .navbar-15,.nav-area .navbar-2,.ad-unit,[data-nudge-for],body > footer,[id^="google_ads_iframe"],ins.adsbygoogle,.search-header > .ml-auto,.search-left,.mobile-search-form{display:none !important}.browse-cards .watch-details.rating,.browse-cards .rating-input:not(.dropdown-menu .rating-input){display:none !important}html{padding-top:var(--deku-top,0px) !important}.modal{top:var(--deku-top,0px) !important;bottom:var(--deku-bottom,0px) !important;height:auto !important}.browse-cards.view-grid .img-wrapper{aspect-ratio:7/10 !important;background:none !important;padding:0 !important;box-shadow:none !important;border:0 !important}.browse-cards.view-grid .img-wrapper img{width:100% !important;height:100% !important;object-fit:contain !important}html.deku-boxes .browse-cards.view-grid .row{margin-left:-6px !important;margin-right:-6px !important}html.deku-boxes .browse-cards.view-grid .row > .col{flex:0 0 33.3333% !important;max-width:33.3333% !important;padding:0 6px !important;margin-bottom:18px}html.deku-boxes .browse-cards.view-grid .row > div:not(.col):not(:has(a[href])){display:none !important}html.deku-boxes .browse-cards.view-grid .col > .h-100{position:relative}html.deku-boxes .browse-cards.view-grid .img-wrapper{aspect-ratio:540/874 !important;height:auto !important;justify-content:flex-end !important;overflow:visible !important}html.deku-boxes .browse-cards.view-grid .img-wrapper img{width:100% !important;height:auto !important;max-height:100% !important;border-radius:5px;box-shadow:0 1px 2px rgba(0,0,0,.25),0 4px 10px rgba(0,0,0,.25)}html.deku-boxes .browse-cards.view-grid h6{font-size:13px;line-height:17px;height:34px;margin-top:8px !important;overflow:hidden;display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2}html.deku-boxes .browse-cards.view-grid .text-tight{gap:1px 5px !important;font-size:12px;line-height:17px}html.deku-boxes .browse-cards.view-grid .text-tight strong{font-size:14px}html.deku-boxes .browse-cards.view-grid .text-tight s{order:3;flex-basis:100%}html.deku-boxes .browse-cards.view-grid .badge{font-size:10px;padding:3px 4px !important;white-space:normal;text-align:left}html.deku-boxes .browse-cards.view-grid .flex-column > .badge{order:2}html.deku-boxes .browse-cards.view-grid .flex-column > :has(.badge):not(.text-tight):not(:has(.text-tight,h6)){order:2}html.deku-boxes .browse-cards.view-grid .text-tight .badge:not(.badge-danger){order:4}html.deku-boxes .browse-cards.view-grid .text-responsive{font-size:12px}html.deku-boxes .browse-cards.view-grid .add-dropdown{position:absolute !important;top:0;left:0;right:0;aspect-ratio:540/874;display:flex;align-items:flex-end;justify-content:flex-end;pointer-events:none;z-index:2}html.deku-boxes .browse-cards.view-grid .add-dropdown:has(.dropdown-menu.show){z-index:20}html.deku-boxes .browse-cards.view-grid .add-dropdown-toggle{width:auto !important;padding:12px 5px 5px 12px;pointer-events:auto}html.deku-boxes .browse-cards.view-grid .add-dropdown .dropdown-menu{pointer-events:auto;transform:none !important;top:100% !important;left:0 !important;right:auto !important}html.deku-boxes .browse-cards.view-grid .add-dropdown .dropdown-menu[x-placement^=top]{top:auto !important;bottom:42px !important}html.deku-boxes .browse-cards.view-grid .row > :nth-child(3n+2 of .col) .add-dropdown .dropdown-menu{left:50% !important;translate:-50% 0}html.deku-boxes .browse-cards.view-grid .row > :nth-child(3n of .col) .add-dropdown .dropdown-menu{left:auto !important;right:0 !important}html.deku-boxes .browse-cards.view-grid .add-dropdown .text-responsive.watch-button{font-size:15px}html.deku-boxes .browse-cards.view-grid .add-button{width:30px;height:30px;padding:0 !important;border:0 !important;border-radius:50% !important;font-size:0 !important;background:rgba(20,20,20,.72) !important;color:#fff !important;box-shadow:0 0 0 1px rgba(255,255,255,.45) !important;display:flex;align-items:center;justify-content:center}html.deku-boxes .browse-cards.view-grid .add-button:before{content:"+";font-size:22px;line-height:28px;font-weight:500}html.deku-boxes .browse-cards.view-grid .add-button:after{display:none !important}';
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
