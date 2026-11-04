(function () {
  var promos = '[data-promo-name],[data-promo-slot],.supporter-cta,.supporter-cta-banner,[data-nudge-for],.ad-unit';
  var sweep = function () { document.querySelectorAll(promos).forEach(function (el) { el.remove(); }); };
  new MutationObserver(sweep).observe(document.documentElement, { childList: true, subtree: true });
})();
