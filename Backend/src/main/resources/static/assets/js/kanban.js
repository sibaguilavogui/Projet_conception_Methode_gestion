/* US-04 et US-13 : déplacer une carte change le statut de la tâche.
   Si le serveur refuse, la carte revient à sa place. */
(function () {
  'use strict';

  var kanban = document.getElementById('kanban');
  if (!kanban || typeof Sortable === 'undefined') return;

  var script = document.getElementById('scriptKanban');
  var baseUrl = script ? script.getAttribute('data-base-url') : '/gestionnaire/taches/';
  var modifiable = kanban.getAttribute('data-modifiable') !== 'false';
  var zoneErreur = document.getElementById('erreurKanban');
  var csrfToken = (document.querySelector('meta[name="_csrf"]') || {}).content;
  var csrfHeader = (document.querySelector('meta[name="_csrf_header"]') || {}).content;

  /* Compteurs par colonne seulement : l'avancement vient du serveur,
     pondéré par les heures. Compter les cartes donnerait un autre chiffre. */
  function majCompteurs() {
    kanban.querySelectorAll('.kanban-col').forEach(function (col) {
      col.querySelector('.count').textContent = col.querySelectorAll('.kanban-card').length;
    });
  }

  function afficherErreur(message) {
    if (!zoneErreur) return;
    zoneErreur.innerHTML = '<i class="bi bi-exclamation-octagon-fill me-2"></i>' + message;
    zoneErreur.classList.remove('d-none');
    clearTimeout(afficherErreur.t);
    afficherErreur.t = setTimeout(function () { zoneErreur.classList.add('d-none'); }, 6000);
  }

  function enregistrer(evt) {
    var carte = evt.item;
    var statut = evt.to.getAttribute('data-statut');
    var corps = new URLSearchParams({ statut: statut });
    var entetes = { 'Content-Type': 'application/x-www-form-urlencoded', 'Accept': 'text/plain' };
    if (csrfHeader && csrfToken) entetes[csrfHeader] = csrfToken;

    majCompteurs();
    fetch(baseUrl + carte.getAttribute('data-id') + '/statut', { method: 'POST', headers: entetes, body: corps })
      .then(function (rep) {
        /* on recharge : la barre d'avancement est calculée par le serveur */
        if (rep.ok) { window.location.reload(); return; }
        var texte = (rep.headers.get('Content-Type') || '').indexOf('text/plain') === 0;
        return rep.text().then(function (txt) {
          /* messages courts en texte brut seulement, pas une page d'erreur HTML */
          throw new Error(texte && txt && txt.length < 200 ? txt : 'Le changement de statut a été refusé (code ' + rep.status + ').');
        });
      })
      .catch(function (err) {
        /* la carte retourne à sa position d'origine */
        var ref = evt.from.children[evt.oldIndex] || null;
        evt.from.insertBefore(carte, ref);
        majCompteurs();
        afficherErreur(err.message && err.message !== 'Failed to fetch' ? err.message
          : 'Impossible de joindre le serveur. Le statut n’a pas été modifié.');
      });
  }

  kanban.querySelectorAll('.kanban-list').forEach(function (liste) {
    Sortable.create(liste, {
      group: 'kanban',
      animation: 150,
      ghostClass: 'kanban-ghost',
      disabled: !modifiable,
      onEnd: function (evt) { if (evt.from !== evt.to) enregistrer(evt); }
    });
  });

  majCompteurs();
})();