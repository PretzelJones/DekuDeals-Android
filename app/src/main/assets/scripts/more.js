(function () {
  // The Supporter promos ("Support your deal-hunting community", "Go ad-free", ...) are taken out of the page;
  // the site's styles outrank any hiding rule, and pages load more of them as they go.
  var promos = '[data-promo-name],[data-promo-slot],.supporter-cta,.supporter-cta-banner,[data-nudge-for],.ad-unit';
  var sweep = function () { document.querySelectorAll(promos).forEach(function (el) { el.remove(); }); };
  sweep();
  new MutationObserver(sweep).observe(document.documentElement, { childList: true, subtree: true });
  var links = document.querySelectorAll('.view-all');
  if (!links.length) return;
  if (!document.getElementById('deku-more-style')) {
    var style = document.createElement('style');
    style.id = 'deku-more-style';
    style.textContent = '.view-all{display:inline-flex !important;align-items:center;gap:6px;margin-top:6px;padding:7px 8px 7px 16px;'
      + 'border-radius:999px;background:#1aa6dc;color:#fff !important;font-size:15px;font-weight:600;line-height:1.2}'
      + '.view-all.d-none{display:none !important}'
      + '@media (min-width:992px){.view-all.d-lg-inline{display:inline-flex !important}.view-all.d-lg-none{display:none !important}}'
      + '.view-all:after{content:"";width:8px;height:8px;margin:0 8px 0 2px;border:solid #fff;border-width:2.5px 2.5px 0 0;'
      + 'transform:rotate(45deg)}';
    document.head.appendChild(style);
  }
  links.forEach(function (el) { el.textContent = el.textContent.replace(/[\s\u00a0>\u00bb]+$/, '').trim(); });
})();
