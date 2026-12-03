/* =====================================================================
   Tableau Kanban (US-13, US-04)
   Déplacer une carte change le statut de la tâche : POST {base}{id}/statut
   Si le serveur refuse (droits, règle d'affaires), la carte revient à sa place.
   ===================================================================== */
(function () {
  'use strict';

  var kanban = document.getElementById('kanban');
  if (!kanban || typeof Sortable === 'undefined') return;

  var script = document.getElementById('scriptKanban');
  var baseUrl = script ? script.getAttribute('data-base-url') : '/taches/';
  var modifiable = kanban.getAttribute('data-modifiable') !== 'false';
  var zoneErreur = document.getElementById('erreurKanban');
  var csrfToken = (document.querySelector('meta[name="_csrf"]') || {}).content;
  var csrfHeader = (document.querySelector('meta[name="_csrf_header"]') || {}).content;

  function majCompteurs() {
    var total = 0, terminees = 0;
    kanban.querySelectorAll('.kanban-col').forEach(function (col) {
      var n = col.querySelectorAll('.kanban-card').length;
      col.querySelector('.count').textContent = n;
      total += n;
      if (col.querySelector('.kanban-list').getAttribute('data-statut') === 'TERMINEE') terminees = n;
    });
    var pct = total ? Math.round(terminees * 100 / total) : 0;
    var barre = document.getElementById('barreAvancement');
    if (barre) barre.style.width = pct + '%';
    var texte = document.getElementById('texteAvancement');
    if (texte) texte.textContent = pct + ' %';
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
    if (kanban.hasAttribute('data-prototype')) return;   /* prototype : pas de serveur */
    fetch(baseUrl + carte.getAttribute('data-id') + '/statut', { method: 'POST', headers: entetes, body: corps })
      .then(function (rep) {
        if (rep.ok) return;
        var texte = (rep.headers.get('Content-Type') || '').indexOf('text/plain') === 0;
        return rep.text().then(function (txt) {
          /* on n'affiche que les messages courts en texte brut (pas une page d'erreur HTML) */
          throw new Error(texte && txt && txt.length < 200 ? txt : 'Le changement de statut a été refusé (code ' + rep.status + ').');
        });
      })
      .catch(function (err) {
        /* annulation : la carte retourne dans sa colonne d'origine, à la même position */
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
