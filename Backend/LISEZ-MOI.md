# Backend LAG Inc. – Sprint 3

Application Spring Boot (Java 21) reliée à MySQL. Elle sert toutes les pages du sprint 2
et gère réellement les comptes utilisateurs.

## Ce que fait ce sprint

| Point du sprint 3 | Où dans le code |
|---|---|
| 1. Intégrer toutes les interfaces au backend | `templates/` (pages Thymeleaf) + `web/ControleurPages.java` |
| 2. Création des utilisateurs validée avec la base | `service/ServiceUtilisateur.java` + contraintes `UNIQUE` de `schema.sql` |
| 3. Visualisation des utilisateurs par l'admin | `web/ControleurAdmin.java` + `templates/admin/utilisateurs.html` |
| 4. Bouton qui envoie un courriel | `service/ServiceCourriel.java` (bouton « Courriel » de la liste) |
| 5. Vérifications faites par le serveur | `ServiceUtilisateur.valider(...)` et `securite/ConfigSecurite.java` |

Les pages des projets, tâches et feuilles de temps affichent encore les données d'exemple :
les user stories seront branchées aux prochains sprints.

## Lancer l'application

1. **Installer MySQL 8** (MySQL Installer pour Windows) et noter le mot de passe de `root`.
2. Ouvrir `src/main/resources/application.properties` et remplacer `CHANGEZ_MOI`
   par ce mot de passe.
3. Ouvrir le dossier `Backend` dans **IntelliJ IDEA** (il reconnaît le `pom.xml`
   et télécharge les dépendances tout seul).
4. Lancer `LagIncApplication.java` (bouton ▶).
5. Ouvrir **http://localhost:8080** dans le navigateur.

La base `lag_inc` et toutes les tables sont créées automatiquement au premier démarrage
(`schema.sql`), avec les trois rôles (`data.sql`).

## Premier compte

Au premier démarrage, un administrateur est créé :

- courriel : `admin@laginc.com`
- mot de passe : `Admin123!`

Il sert à créer les autres comptes (gestionnaires, employés) depuis la page **Utilisateurs**.

## Activer l'envoi de courriels (point 4)

Dans `application.properties`, retirer les `#` de la section « Courriel » et mettre
un compte Gmail avec un **mot de passe d'application**
(Compte Google → Sécurité → Validation en deux étapes → Mots de passe des applications).
Sans cette configuration, le bouton « Courriel » affiche un message clair au lieu d'envoyer.

## Organisation du code

```
com.laginc.gestion
├── modele/     Utilisateur (abstraite) → Administrateur, GestionnaireProjet, Employe ; Role
├── depot/      accès à la base (Spring Data JPA)
├── service/    règles et validations (ServiceUtilisateur), envoi de courriels (ServiceCourriel)
├── securite/   connexion, rôles, mots de passe hachés BCrypt
├── web/        contrôleurs : une méthode par page ou par action
└── config/     création de l'administrateur initial
```

**Héritage** : les trois sous-classes sont enregistrées dans la seule table `UTILISATEUR`
(`@Inheritance(SINGLE_TABLE)`) ; la colonne `id_role` dit quelle classe créer
(1 = Administrateur, 2 = GestionnaireProjet, 3 = Employe).
**Polymorphisme** : `getPageAccueil()`, `getLibelleRole()`… donnent une réponse différente
selon la sous-classe ; c'est ce qui envoie chaque rôle sur sa page après la connexion.
