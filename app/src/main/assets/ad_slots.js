(function () {
  if (window.dekuAdSlots) return;
  window.dekuAdSlots = true;
  var style = document.createElement('style');
  style.textContent = '.ad-unit.deku-empty-ad,[data-nudge-for],body > footer{display:none !important}';
  document.head.appendChild(style);
  function check() {
    document.querySelectorAll('.ad-unit').forEach(function (slot) {
      var filled = !!slot.querySelector('iframe, img, video, ins');
      slot.classList.toggle('deku-empty-ad', !filled);
    });
  }
  check();
  var timer;
  new MutationObserver(function () {
    clearTimeout(timer);
    timer = setTimeout(check, 200);
  }).observe(document.documentElement, { childList: true, subtree: true });
})();
