(function () {
  if (window.dekuImagePreload || !window.IntersectionObserver) return;
  window.dekuImagePreload = true;
  var near = new IntersectionObserver(function (entries) {
    entries.forEach(function (entry) {
      if (!entry.isIntersecting) return;
      near.unobserve(entry.target);
      entry.target.querySelectorAll('img[loading="lazy"]').forEach(function (img) { img.loading = 'eager'; });
    });
  }, { rootMargin: '1500px 0px' });
  function scan() {
    document.querySelectorAll('.browse-cards .col').forEach(function (card) {
      if (card.dataset.dekuImages) return;
      card.dataset.dekuImages = '1';
      near.observe(card);
    });
  }
  scan();
  var timer;
  new MutationObserver(function () {
    clearTimeout(timer);
    timer = setTimeout(scan, 200);
  }).observe(document.body, { childList: true, subtree: true });
})();
