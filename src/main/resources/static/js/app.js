/* SOA Achat & Stock - interactions UI */
(function () {
  'use strict';

  function ready(fn) {
    if (document.readyState !== 'loading') fn();
    else document.addEventListener('DOMContentLoaded', fn);
  }

  window.toggleSidebar = function () {
    const sidebar = document.querySelector('.sidebar');
    if (!sidebar) return;
    sidebar.classList.toggle('open');
    let backdrop = document.querySelector('.sidebar-backdrop');
    if (!backdrop) {
      backdrop = document.createElement('div');
      backdrop.className = 'sidebar-backdrop';
      backdrop.addEventListener('click', window.toggleSidebar);
      document.body.appendChild(backdrop);
    }
    backdrop.classList.toggle('show', sidebar.classList.contains('open'));
    document.body.classList.toggle('sidebar-open', sidebar.classList.contains('open'));
  };

  ready(function () {
    // Alertes : fermeture manuelle + auto-masquage des succès
    document.querySelectorAll('.alert').forEach(function (alert) {
      if (!alert.querySelector('.alert-close') && !alert.classList.contains('alert-permanent')) {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'alert-close';
        btn.setAttribute('aria-label', 'Fermer');
        btn.innerHTML = '&times;';
        btn.addEventListener('click', function () { dismissAlert(alert); });
        alert.appendChild(btn);
      }
      if (alert.classList.contains('alert-success')) {
        setTimeout(function () { dismissAlert(alert); }, 6500);
      }
    });

    function dismissAlert(alert) {
      alert.classList.add('alert-hiding');
      setTimeout(function () { alert.remove(); }, 250);
    }

    // Résumé d'erreur : focus pour annonce lecteur d'écran / clavier
    const erreur = document.querySelector('.alert-error');
    if (erreur) {
      erreur.setAttribute('tabindex', '-1');
      erreur.focus({ preventScroll: false });
    }

    // État de chargement sur les boutons de soumission
    document.querySelectorAll('form').forEach(function (form) {
      form.addEventListener('submit', function () {
        const btn = form.querySelector('button[type="submit"]:not([disabled])');
        if (btn) {
          btn.classList.add('is-loading');
          btn.setAttribute('aria-busy', 'true');
          // Laisser le navigateur envoyer le formulaire, puis désactiver visuellement
          setTimeout(function () { btn.disabled = true; }, 0);
        }
      });
    });
    window.addEventListener('pageshow', function () {
      document.querySelectorAll('button.is-loading').forEach(function (b) {
        b.classList.remove('is-loading');
        b.disabled = false;
        b.removeAttribute('aria-busy');
      });
    });

    // Fermer les menus déroulants d'export au clic extérieur
    document.addEventListener('click', function (e) {
      document.querySelectorAll('details.export-menu[open]').forEach(function (d) {
        if (!d.contains(e.target)) d.removeAttribute('open');
      });
    });

    // Échap : fermer sidebar mobile / menus
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape') {
        const sidebar = document.querySelector('.sidebar.open');
        if (sidebar) window.toggleSidebar();
        document.querySelectorAll('details.export-menu[open]').forEach(function (d) { d.removeAttribute('open'); });
      }
    });
  });
})();
