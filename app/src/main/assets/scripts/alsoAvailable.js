(function () {
  if (!/^\/items\/[^\/]+\/?$/.test(location.pathname)) return;
  function hide() {
    var table = document.querySelector('table.item-price-table');
    if (!table) return;
    var hiding = false;
    Array.from(table.parentElement.children).forEach(function (el) {
      var heading = el.tagName === 'DIV' ? el.querySelector('h1, h2, h3, h4, h5, h6') : null;
      if (heading) hiding = /^\s*Also available at/i.test(heading.textContent);
      if (hiding) el.style.display = 'none';
    });
    // The heading on its own too, wherever the page puts it.
    document.querySelectorAll('h1, h2, h3, h4, h5, h6').forEach(function (h) {
      if (/^\s*Also available at/i.test(h.textContent)) (h.parentElement.tagName === 'DIV' ? h.parentElement : h).style.display = 'none';
    });
  }
  hide();
  var pending = false;
  var soon = function () {
    if (pending) return;
    pending = true;
    requestAnimationFrame(function () { pending = false; hide(); });
  };
  new MutationObserver(soon).observe(document.body, { childList: true, subtree: true });
})();
