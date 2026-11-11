
(function () {
  'use strict';

  var canvas = document.getElementById('graphique');
  if (!canvas || typeof Chart === 'undefined' || typeof donneesGraphique === 'undefined') return;

  var vert = '#2f9a5d', gris = '#b9c6d8', rouge = '#c93636';
  var donnees = donneesGraphique || [];

  new Chart(canvas, {
    type: 'bar',
    data: {
      labels: donnees.map(function (d) { return d.nom; }),
      datasets: [
        { label: 'Estimé (h)', data: donnees.map(function (d) { return d.estime; }),
          backgroundColor: gris, borderRadius: 4, maxBarThickness: 22 },
        { label: 'Réel (h)', data: donnees.map(function (d) { return d.reel; }),
          backgroundColor: donnees.map(function (d) { return d.reel > d.estime ? rouge : vert; }),
          borderRadius: 4, maxBarThickness: 22 }
      ]
    },
    options: {
      indexAxis: 'y',
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: { position: 'top', align: 'end', labels: { boxWidth: 12, boxHeight: 12 } },
        tooltip: {
          callbacks: {
            afterBody: function (items) {
              var d = donnees[items[0].dataIndex];
              var ecart = d.reel - d.estime;
              return 'Écart : ' + (ecart > 0 ? '+' : '') + ecart + ' h';
            }
          }
        }
      },
      scales: {
        x: { beginAtZero: true, title: { display: true, text: 'Heures' }, grid: { color: '#edf0f5' } },
        y: { grid: { display: false } }
      }
    }
  });
})();
