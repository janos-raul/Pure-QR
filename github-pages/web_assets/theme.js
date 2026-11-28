/* Pure-QR site theme: dark by default, remembered in localStorage.
   Loaded in <head> so the class is set before the page paints (no flash). */
(function () {
  var root = document.documentElement;
  function saved() { try { return localStorage.getItem('theme'); } catch (e) { return null; } }
  function apply(t) {
    root.classList.toggle('dark', t !== 'light');
    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', t === 'light' ? '#4f46e5' : '#0d0f16');
    var label = t === 'light' ? 'Switch to dark theme' : 'Switch to light theme';
    document.querySelectorAll('[data-theme-toggle]').forEach(function (b) {
      b.setAttribute('aria-label', label);
      b.setAttribute('title', label);
    });
  }
  var theme = saved() === 'light' ? 'light' : 'dark';
  apply(theme);
  document.addEventListener('DOMContentLoaded', function () {
    apply(theme);
    document.querySelectorAll('[data-theme-toggle]').forEach(function (b) {
      b.addEventListener('click', function () {
        theme = root.classList.contains('dark') ? 'light' : 'dark';
        try { localStorage.setItem('theme', theme); } catch (e) {}
        apply(theme);
      });
    });
  });
})();
