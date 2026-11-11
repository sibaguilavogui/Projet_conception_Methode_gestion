/* =====================================================================
   LAG Inc. – comportements communs à toutes les pages
   ===================================================================== */
(function () {
  'use strict';

  /* Menu latéral sur petit écran */
  document.querySelectorAll('[data-toggle-sidebar]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      document.getElementById('sidebar').classList.toggle('ouvert');
    });
  });

  /* Les listes de filtre se soumettent dès qu'on change la valeur */
  document.querySelectorAll('[data-auto-submit]').forEach(function (el) {
    el.addEventListener('change', function () { if (el.form) el.form.submit(); });
  });

  /* Afficher / masquer un mot de passe */
  document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var champ = document.querySelector(btn.getAttribute('data-toggle-password'));
      var visible = champ.type === 'text';
      champ.type = visible ? 'password' : 'text';
      btn.querySelector('i').className = visible ? 'bi bi-eye' : 'bi bi-eye-slash';
      btn.setAttribute('aria-label', visible ? 'Afficher le mot de passe' : 'Masquer le mot de passe');
    });
  });

  /* Filtre instantané d'une liste (ex. employés à assigner) */
  document.querySelectorAll('[data-filtre-liste]').forEach(function (champ) {
    var liste = document.querySelector(champ.getAttribute('data-filtre-liste'));
    champ.addEventListener('input', function () {
      var t = champ.value.trim().toLowerCase();
      liste.querySelectorAll('[data-filtre]').forEach(function (item) {
        item.hidden = t !== '' && item.getAttribute('data-filtre').indexOf(t) === -1;
      });
    });
  });

  /* Fenêtre d'approbation / de rejet (US-17) */
  var modalDecision = document.getElementById('modalDecision');
  if (modalDecision) {
    modalDecision.addEventListener('show.bs.modal', function (e) {
      var b = e.relatedTarget;
      var approuver = b.getAttribute('data-decision') === 'approuver';
      modalDecision.querySelector('form').action = b.getAttribute('data-action');
      modalDecision.querySelector('.modal-title').textContent = approuver ? 'Approuver la feuille' : 'Rejeter la feuille';
      modalDecision.querySelectorAll('[data-employe]').forEach(function (s) { s.textContent = b.getAttribute('data-employe'); });
      modalDecision.querySelectorAll('[data-total]').forEach(function (s) { s.textContent = b.getAttribute('data-total'); });
      modalDecision.querySelector('[data-texte-approuver]').classList.toggle('d-none', !approuver);
      modalDecision.querySelector('[data-texte-rejeter]').classList.toggle('d-none', approuver);
      var bouton = modalDecision.querySelector('[data-bouton-decision]');
      bouton.textContent = approuver ? 'Approuver et verrouiller' : 'Rejeter la feuille';
      bouton.className = approuver ? 'btn btn-success' : 'btn btn-danger';
    });
  }

  /* Créer un projet à partir d'un modèle (US-15) */
  var modalInstancier = document.getElementById('modalInstancier');
  if (modalInstancier) {
    modalInstancier.addEventListener('show.bs.modal', function (e) {
      var b = e.relatedTarget;
      modalInstancier.querySelector('form').action = b.getAttribute('data-action');
      modalInstancier.querySelector('[data-nom-modele]').textContent = b.getAttribute('data-modele');
    });
  }

  /* Suppression d'un modèle avec confirmation stricte (US-16) :
     le bouton ne s'active que si le code tapé est identique au code du modèle. */
  var modalSuppr = document.getElementById('modalSupprimerModele');
  if (modalSuppr) {
    var champ = modalSuppr.querySelector('[data-confirmation-stricte]');
    var bouton = modalSuppr.querySelector('[data-bouton-suppression]');
    var attendu = '';
    modalSuppr.addEventListener('show.bs.modal', function (e) {
      var b = e.relatedTarget;
      attendu = b.getAttribute('data-code');
      modalSuppr.querySelector('form').action = b.getAttribute('data-action');
      modalSuppr.querySelector('[data-code-attendu]').textContent = attendu;
      champ.value = '';
      bouton.disabled = true;
    });
    modalSuppr.addEventListener('shown.bs.modal', function () { champ.focus(); });
    champ.addEventListener('input', function () { bouton.disabled = champ.value.trim() !== attendu; });
  }

  /* Ajouter / modifier un utilisateur (US-19) */
  var modalUtil = document.getElementById('modalUtilisateur');
  if (modalUtil) {
    modalUtil.addEventListener('show.bs.modal', function (e) {
      var b = e.relatedTarget;
      var modifier = b.getAttribute('data-mode') === 'modifier';
      var f = modalUtil.querySelector('form');
      f.action = b.getAttribute('data-action');
      modalUtil.querySelector('.modal-title').textContent = modifier ? 'Modifier l’utilisateur' : 'Ajouter un utilisateur';
      f.prenom.value = modifier ? b.getAttribute('data-prenom') : '';
      f.nom.value = modifier ? b.getAttribute('data-nom') : '';
      f.courriel.value = modifier ? b.getAttribute('data-courriel') : '';
      f.role.value = modifier ? b.getAttribute('data-role') : 'EMPLOYE';
      f.motDePasse.value = '';
      f.motDePasse.required = !modifier;
      modalUtil.querySelector('[data-mdp-requis]').hidden = modifier;
      modalUtil.querySelector('[data-mdp-aide]').textContent = modifier
        ? 'Laissez vide pour conserver le mot de passe actuel.'
        : '8 caractères minimum. Il est enregistré sous forme hachée.';
    });
  }
})();
