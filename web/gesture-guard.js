// Gesture guard: the page must not scroll / pan / pinch-zoom / drag / select
// outside text fields. Text inputs (and [data-allow-touch]) stay fully usable.
(function () {
  'use strict';
  var TEXT_SEL = 'input, textarea, select, option, [contenteditable=""], [contenteditable="true"], [contenteditable="plaintext-only"], [data-allow-touch]';
  var SCROLL_SEL = '#log, [data-allow-scroll]';

  function matches(e, sel) {
    var t = e.target;
    if (!t) return false;
    while (t && t !== document && t.nodeType === 1) {
      if (t.closest) return !!t.closest(sel);
      t = t.parentNode;
    }
    return false;
  }
  function isText(e) { return matches(e, TEXT_SEL); }

  // Stop every touchmove that would pan/scroll/zoom the page (except inside fields).
  window.addEventListener('touchmove', function (e) {
    if (isText(e) || matches(e, SCROLL_SEL)) return;
    e.preventDefault();
  }, { passive: false, capture: true });

  // Safari pinch / rotate gestures.
  ['gesturestart', 'gesturechange', 'gestureend'].forEach(function (n) {
    window.addEventListener(n, function (e) {
      if (isText(e)) return;
      e.preventDefault();
    }, { passive: false, capture: true });
  });

  // Double-tap zoom + text selection + native image dragging.
  window.addEventListener('dblclick', function (e) { if (!isText(e)) e.preventDefault(); }, { passive: false });
  window.addEventListener('selectstart', function (e) { if (!isText(e)) e.preventDefault(); }, { passive: false });
  window.addEventListener('dragstart', function (e) { if (!isText(e)) e.preventDefault(); }, { passive: false });

  // Ctrl+wheel zoom on desktop (canvas wheel is handled in runtime.js).
  window.addEventListener('wheel', function (e) {
    if (e.ctrlKey && !isText(e)) e.preventDefault();
  }, { passive: false, capture: true });

  // Long-press context menu outside fields.
  window.addEventListener('contextmenu', function (e) {
    if (isText(e)) return;
    e.preventDefault();
  }, { passive: false, capture: true });
})();
