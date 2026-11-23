-- Les trois rôles de l'application. Les numéros sont fixes : le code Java
-- s'en sert pour savoir quelle classe créer (Administrateur, GestionnaireProjet, Employe).
INSERT IGNORE INTO role (id_role, code_role, description) VALUES
    (1, 'ADMIN',        'Administrateur : gère les comptes et les rôles'),
    (2, 'GESTIONNAIRE', 'Gestionnaire de projet : gère ses projets et approuve les feuilles de temps'),
    (3, 'EMPLOYE',      'Employé : saisit ses heures sur les tâches qui lui sont assignées');
