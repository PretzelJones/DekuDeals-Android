(function () {
  // Lay pages out at least MIN_WIDTH CSS px wide (the iPhone's width) and let the web view scale them to
  // fit, so narrow Android screens look like the iOS app instead of zoomed in. Runs at document start and
  // rewrites the site's viewport tag as soon as it is parsed.
  var MIN_WIDTH = 402;
  if (window.dekuViewport || screen.width >= MIN_WIDTH) return;
  window.dekuViewport = true;
  function fix() {
    var meta = document.querySelector('meta[name="viewport"]');
    if (meta && meta.getAttribute('data-deku') !== '1') {
      meta.setAttribute('data-deku', '1');
      meta.setAttribute('content', 'width=' + MIN_WIDTH);
      return true;
    }
    return false;
  }
  if (fix()) return;
  var observer = new MutationObserver(function () { if (fix()) observer.disconnect(); });
  observer.observe(document, { childList: true, subtree: true });
  document.addEventListener('DOMContentLoaded', function () { fix(); observer.disconnect(); });
})();
