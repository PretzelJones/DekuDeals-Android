(function () {
  var promos = '[data-promo-name],[data-promo-slot],.supporter-cta,.supporter-cta-banner,[data-nudge-for],.ad-unit';
  var sweep = function () { document.querySelectorAll(promos).forEach(function (el) { el.remove(); }); };
  var pending = false;
  var soon = function () {
    if (pending) return;
    pending = true;
    requestAnimationFrame(function () { pending = false; sweep(); });
  };
  new MutationObserver(soon).observe(document.documentElement, { childList: true, subtree: true });
})();
