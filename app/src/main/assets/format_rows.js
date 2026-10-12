(function () {
  if (window.dekuFormatRows) return;
  window.dekuFormatRows = true;
  if (!/^\/items\/[^\/]+\/?$/.test(location.pathname)) return;
  var format = new URLSearchParams(location.search).get('format');
  if (format !== 'physical' && format !== 'digital') return;
  var other = format === 'physical' ? 'digital' : 'physical';
  function apply() {
    document.querySelectorAll('table.item-price-table').forEach(function (table) {
      var show = true;
      table.querySelectorAll('tr').forEach(function (tr) {
        var v = tr.querySelector('td.version');
        if (v) {
          var text = v.textContent.toLowerCase();
          show = !(text.indexOf(other) >= 0 && text.indexOf(format) < 0);
        }
        if (!show && tr.style.display !== 'none') tr.style.display = 'none';
      });
    });
  }
  apply();
  var timer;
  new MutationObserver(function () {
    clearTimeout(timer);
    timer = setTimeout(apply, 200);
  }).observe(document.body, { childList: true, subtree: true });
})();
