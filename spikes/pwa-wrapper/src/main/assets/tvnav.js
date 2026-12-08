// Best-effort D-pad navigation for web pages that were not built for a TV remote.
// Spec: docs/BACKLOG.md "Navigation fallback".
//  - Items: exactly what Tab would select (focusable, visible, not disabled, tabIndex >= 0).
//  - Arrows: nearest such item in the pressed direction.
//  - Fallback: Tab order (Down/Right = next, Up/Left = previous), then plain scrolling.
//  - OK: clicks items that Enter would not activate natively.
//  - Stays out of the way when the page handles the key itself (event.defaultPrevented).
(function () {
  if (window.top !== window || window.__dijoTvNav) return;
  window.__dijoTvNav = true;

  var SELECTOR = [
    'a[href]', 'area[href]', 'button', 'input:not([type="hidden"])', 'select', 'textarea',
    'summary', 'iframe', '[tabindex]', '[contenteditable=""]', '[contenteditable="true"]',
    'audio[controls]', 'video[controls]'
  ].join(',');
  var NATIVE_ENTER = /^(A|AREA|BUTTON|INPUT|SELECT|TEXTAREA|SUMMARY)$/;
  var TEXT_INPUT = /^(text|search|email|url|password|number|tel)$/i;
  var DIRS = { ArrowUp: 'up', ArrowDown: 'down', ArrowLeft: 'left', ArrowRight: 'right' };

  function addStyle() {
    if (document.getElementById('__dijo-tv-style')) return;
    var s = document.createElement('style');
    s.id = '__dijo-tv-style';
    s.textContent =
      ':focus{outline:4px solid #4da3ff !important;outline-offset:2px !important;' +
      'box-shadow:0 0 0 8px rgba(0,0,0,.55) !important;}';
    (document.head || document.documentElement).appendChild(s);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', addStyle);
  else addStyle();

  function isCandidate(el) {
    if (el.disabled || el.tabIndex < 0 || el.closest('[inert]')) return false;
    var r = el.getBoundingClientRect();
    if (r.width < 1 || r.height < 1) return false;
    var cs = getComputedStyle(el);
    return cs.visibility !== 'hidden' && cs.display !== 'none';
  }

  function candidates() {
    return Array.prototype.filter.call(document.querySelectorAll(SELECTOR), isCandidate);
  }

  // Sequential order, as Tab would walk it: positive tabindex first (ascending), then DOM order.
  function tabOrder(list) {
    var positive = list.filter(function (e) { return e.tabIndex > 0; })
      .sort(function (a, b) { return a.tabIndex - b.tabIndex; });
    return positive.concat(list.filter(function (e) { return e.tabIndex === 0; }));
  }

  function gap(a1, a2, b1, b2) { return b1 > a2 ? b1 - a2 : (a1 > b2 ? a1 - b2 : 0); }

  function score(dir, a, b) {
    var acx = (a.left + a.right) / 2, acy = (a.top + a.bottom) / 2;
    var bcx = (b.left + b.right) / 2, bcy = (b.top + b.bottom) / 2;
    var main, cross, drift;
    if (dir === 'down') {
      if (!(bcy > acy && b.top > a.top)) return Infinity;
      main = Math.max(0, b.top - a.bottom); cross = gap(a.left, a.right, b.left, b.right); drift = Math.abs(bcx - acx);
    } else if (dir === 'up') {
      if (!(bcy < acy && b.bottom < a.bottom)) return Infinity;
      main = Math.max(0, a.top - b.bottom); cross = gap(a.left, a.right, b.left, b.right); drift = Math.abs(bcx - acx);
    } else if (dir === 'right') {
      if (!(bcx > acx && b.left > a.left)) return Infinity;
      main = Math.max(0, b.left - a.right); cross = gap(a.top, a.bottom, b.top, b.bottom); drift = Math.abs(bcy - acy);
    } else {
      if (!(bcx < acx && b.right < a.right)) return Infinity;
      main = Math.max(0, a.left - b.right); cross = gap(a.top, a.bottom, b.top, b.bottom); drift = Math.abs(bcy - acy);
    }
    return main + cross * 3 + drift * 0.1;
  }

  function firstInView(list) {
    var vh = window.innerHeight;
    var inView = list.filter(function (e) { var r = e.getBoundingClientRect(); return r.bottom > 0 && r.top < vh; });
    return tabOrder(inView.length ? inView : list)[0] || null;
  }

  var leftFrame = null; // the iframe Back just left; arrows continue from there

  function next(dir) {
    var list = candidates();
    var cur = document.activeElement;
    if ((!cur || cur === document.body) && leftFrame && list.indexOf(leftFrame) >= 0) cur = leftFrame;
    leftFrame = null;
    if (!cur || cur === document.body || list.indexOf(cur) < 0) return firstInView(list);

    var a = cur.getBoundingClientRect(), best = null, bestScore = Infinity;
    list.forEach(function (el) {
      if (el === cur || el.contains(cur) || cur.contains(el)) return;
      var s = score(dir, a, el.getBoundingClientRect());
      if (s < bestScore) { bestScore = s; best = el; }
    });
    if (best) return best;

    var order = tabOrder(list), i = order.indexOf(cur);
    var forward = dir === 'down' || dir === 'right';
    return order[forward ? i + 1 : i - 1] || null;
  }

  function move(el) {
    el.focus({ preventScroll: true });
    el.scrollIntoView({ block: 'nearest', inline: 'nearest' });
  }

  window.addEventListener('keydown', function (e) {
    if (e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey) return;
    var t = document.activeElement;

    if (e.key === 'Enter') {
      if (t && t !== document.body && !NATIVE_ENTER.test(t.tagName)) { e.preventDefault(); t.click(); }
      return;
    }

    var dir = DIRS[e.key];
    if (!dir) return;
    if (t && (dir === 'left' || dir === 'right') &&
        (t.tagName === 'TEXTAREA' || t.isContentEditable || (t.tagName === 'INPUT' && TEXT_INPUT.test(t.type || 'text')))) {
      return; // let the caret move
    }

    e.preventDefault();
    var target = next(dir);
    if (target) { move(target); return; }
    var step = window.innerHeight * 0.5;
    window.scrollBy(0, dir === 'down' ? step : dir === 'up' ? -step : 0);
  }, false);

  // Called by the app on Back: leave a focused iframe (e.g. a video player) instead of leaving the page.
  window.__dijoTvBack = function () {
    var t = document.activeElement;
    if (t && t.tagName === 'IFRAME') { leftFrame = t; t.blur(); window.focus(); return true; }
    return false;
  };
})();
