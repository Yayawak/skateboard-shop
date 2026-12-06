// Global client glue: CSRF for HTMX, toast auto-dismiss, bag drawer events. Keep this file tiny (ADR-001).
(function () {
  const csrf = document.querySelector('meta[name="_csrf"]');
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]');

  document.body.addEventListener('htmx:configRequest', (e) => {
    if (csrf && csrfHeader) e.detail.headers[csrfHeader.content] = csrf.content;
  });

  // 422 business errors come back as a toast fragment: let HTMX swap them instead of ignoring.
  document.body.addEventListener('htmx:beforeSwap', (e) => {
    if (e.detail.xhr.status === 422) {
      e.detail.shouldSwap = true;
      e.detail.isError = false;
    }
  });

  // Toasts disappear by themselves.
  const autoDismiss = (root) => {
    root.querySelectorAll('[data-toast]').forEach((el) => {
      if (el.dataset.bound) return;
      el.dataset.bound = '1';
      setTimeout(() => {
        el.classList.add('opacity-0', 'translate-y-2');
        setTimeout(() => el.remove(), 300);
      }, 4500);
    });
  };
  autoDismiss(document);
  document.body.addEventListener('htmx:afterSettle', (e) => autoDismiss(e.target));

  // Copy-to-clipboard buttons: <button data-copy="text">
  document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-copy]');
    if (!btn) return;
    navigator.clipboard?.writeText(btn.dataset.copy).then(() => {
      const original = btn.innerHTML;
      btn.innerHTML = 'คัดลอกแล้ว ✓';
      setTimeout(() => (btn.innerHTML = original), 1500);
    });
  });
})();
