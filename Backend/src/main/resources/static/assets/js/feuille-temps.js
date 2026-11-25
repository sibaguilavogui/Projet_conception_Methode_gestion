/* =====================================================================
   Feuille de temps hebdomadaire (US-08, US-09, US-10, ENF-07)
   - totaux par ligne, par jour et pour la semaine, calculés en direct
   - contrôle : heures positives, au plus 16 h par jour
   - ajout et retrait de lignes (tâches ouvertes et assignées)
   Les mêmes règles sont revérifiées par le serveur (ENF-05).
   ===================================================================== */
(function () {
  'use strict';

  var form = document.getElementById('formFeuille');
  if (!form) return;

  var grille = document.getElementById('grilleFeuille');
  var corps = grille.querySelector('tbody');
  var maxJour = parseFloat(form.getAttribute('data-max-jour') || '16');
  var modifiable = form.getAttribute('data-modifiable') !== 'false';
  var zoneErreur = document.getElementById('erreurFeuille');
  var btnSoumettre = document.getElementById('btnSoumettre');

  function lire(input) {
    var v = parseFloat(String(input.value).replace(',', '.'));
    return isNaN(v) ? 0 : v;
  }
  function format(n) {
    return n.toLocaleString('fr-CA', { minimumFractionDigits: 1, maximumFractionDigits: 2 });
  }

  function recalculer() {
    var totauxJours = [0, 0, 0, 0, 0, 0, 0];
    var erreurs = [];

    corps.querySelectorAll('tr[data-ligne]').forEach(function (ligne) {
      var totalLigne = 0;
      ligne.querySelectorAll('input.heures').forEach(function (input) {
        var v = lire(input);
        var invalide = v < 0;
        input.classList.toggle('is-invalid', invalide);
        if (invalide) erreurs.push('Les heures ne peuvent pas être négatives.');
        totalLigne += v;
        totauxJours[parseInt(input.getAttribute('data-jour'), 10)] += v;
      });
      ligne.querySelector('.total-ligne').textContent = format(totalLigne);
    });

    var totalSemaine = 0;
    grille.querySelectorAll('tfoot .total-jour').forEach(function (cell) {
      var j = parseInt(cell.getAttribute('data-jour'), 10);
      var depasse = totauxJours[j] > maxJour;
      cell.textContent = format(totauxJours[j]);
      cell.classList.toggle('depassement', depasse);
      corps.querySelectorAll('input.heures[data-jour="' + j + '"]').forEach(function (i) {
        i.classList.toggle('is-invalid', depasse || lire(i) < 0);
      });
      if (depasse) {
        var nomJour = grille.querySelectorAll('thead th.jour')[j];
        var libelleJour = nomJour ? Array.prototype.map.call(nomJour.childNodes, function (n) { return n.textContent.trim(); })
          .filter(Boolean).join(' ') : 'jour';
        erreurs.push('Le total du ' + libelleJour +
          ' dépasse ' + maxJour + ' h (' + format(totauxJours[j]) + ' h).');
      }
      totalSemaine += totauxJours[j];
    });

    document.getElementById('totalSemaine').textContent = format(totalSemaine);
    document.getElementById('totalSemaineTexte').textContent = format(totalSemaine) + ' h';
    document.querySelectorAll('[data-total-modal]').forEach(function (s) { s.textContent = format(totalSemaine) + ' h'; });

    if (zoneErreur) {
      var uniques = erreurs.filter(function (m, i) { return erreurs.indexOf(m) === i; });
      zoneErreur.innerHTML = uniques.map(function (m) { return '<div><i class="bi bi-exclamation-triangle me-1"></i>' + m + '</div>'; }).join('');
      zoneErreur.classList.toggle('d-none', uniques.length === 0);
    }
    if (btnSoumettre) {
      btnSoumettre.disabled = erreurs.length > 0 || totalSemaine === 0;
      btnSoumettre.title = totalSemaine === 0 ? 'Saisissez au moins une heure avant de soumettre.' :
        (erreurs.length ? 'Corrigez les erreurs avant de soumettre.' : '');
    }
    return erreurs.length === 0;
  }

  /* Renumérote les noms des champs (lignes[0], lignes[1]…) pour que Spring relie la grille sans trou */
  function renumeroter() {
    corps.querySelectorAll('tr[data-ligne]').forEach(function (ligne, i) {
      ligne.querySelectorAll('input[name]').forEach(function (input) {
        input.name = input.name.replace(/lignes\[\d+\]/, 'lignes[' + i + ']');
        if (input.id) input.id = input.id.replace(/lignes\d+/, 'lignes' + i);
      });
    });
  }

  corps.addEventListener('input', function (e) { if (e.target.matches('input.heures')) recalculer(); });

  if (modifiable) {
    var choix = document.getElementById('choixTache');
    var modele = document.getElementById('modeleLigne');

    document.getElementById('btnAjouterLigne').addEventListener('click', function () {
      var option = choix.options[choix.selectedIndex];
      if (!option || !option.value) { choix.focus(); return; }
      var html = modele.innerHTML.replace(/__I__/g, '9999').replace(/__TACHE__/g, option.value);
      var tmp = document.createElement('tbody');
      tmp.innerHTML = html.trim();
      var ligne = tmp.firstElementChild;
      ligne.querySelector('[data-libelle]').textContent = option.textContent;
      ligne.querySelector('[data-projet]').textContent = option.getAttribute('data-projet') || '';
      ligne.dataset.tacheLibelle = option.textContent;
      ligne.dataset.tacheProjet = option.getAttribute('data-projet') || '';
      corps.appendChild(ligne);
      option.remove();
      choix.value = '';
      renumeroter();
      recalculer();
      ligne.querySelector('input.heures').focus();
    });

    corps.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-retirer-ligne]');
      if (!btn) return;
      var ligne = btn.closest('tr');
      var tacheId = (ligne.querySelector('input[type=hidden]') || {}).value;
      var libelle = ligne.dataset.tacheLibelle || (ligne.querySelector('.fw-semibold') || {}).textContent;
      if (tacheId && libelle && choix) {           /* la tâche redevient disponible dans la liste */
        var opt = new Option(libelle, tacheId);
        opt.setAttribute('data-projet', ligne.dataset.tacheProjet || (ligne.querySelector('.small') || {}).textContent || '');
        choix.add(opt);
      }
      ligne.remove();
      renumeroter();
      recalculer();
    });

    form.addEventListener('submit', function (e) {
      if (!recalculer()) { e.preventDefault(); zoneErreur && zoneErreur.scrollIntoView({ behavior: 'smooth', block: 'center' }); }
    });
  }

  recalculer();
})();
