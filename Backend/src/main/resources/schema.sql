-- ======================================================================
--  LAG Inc. - schéma de la base de données (MySQL)
--  Identique au diagramme de base de données de l'équipe.
--  Exécuté automatiquement au démarrage ; ne recrée pas ce qui existe.
-- ======================================================================

CREATE TABLE IF NOT EXISTS role (
    id_role      INT          NOT NULL AUTO_INCREMENT,
    code_role    VARCHAR(20)  NOT NULL,
    description  VARCHAR(255),
    PRIMARY KEY (id_role),
    UNIQUE KEY uq_role_code (code_role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS utilisateur (
    id_utilisateur     INT           NOT NULL AUTO_INCREMENT,
    nom                VARCHAR(50)   NOT NULL,
    prenom             VARCHAR(50)   NOT NULL,
    courriel           VARCHAR(100)  NOT NULL,
    mot_de_passe_hash  VARCHAR(255)  NOT NULL,
    statut_compte      ENUM('EN_ATTENTE','ACTIF','DESACTIVE') NOT NULL DEFAULT 'EN_ATTENTE',
    id_role            INT           NOT NULL,
    PRIMARY KEY (id_utilisateur),
    UNIQUE KEY uq_utilisateur_courriel (courriel),
    CONSTRAINT fk_utilisateur_role FOREIGN KEY (id_role) REFERENCES role (id_role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS projet (
    id_projet                INT           NOT NULL AUTO_INCREMENT,
    code_projet              VARCHAR(20)   NOT NULL,
    titre                    VARCHAR(100)  NOT NULL,
    description              TEXT,
    statut_projet            ENUM('ACTIF','EN_ATTENTE','COMPLETE') NOT NULL DEFAULT 'EN_ATTENTE',
    est_template             BOOLEAN       NOT NULL DEFAULT FALSE,
    heures_estimees_totales  DECIMAL(8,2),
    date_debut               DATE,
    date_echeance            DATE,
    id_gestionnaire          INT           NOT NULL,
    PRIMARY KEY (id_projet),
    UNIQUE KEY uq_projet_code (code_projet),
    CONSTRAINT fk_projet_gestionnaire FOREIGN KEY (id_gestionnaire) REFERENCES utilisateur (id_utilisateur)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS tache (
    id_tache          INT           NOT NULL AUTO_INCREMENT,
    id_projet         INT           NOT NULL,
    id_tache_parente  INT           NULL,
    nom_tache         VARCHAR(100)  NOT NULL,
    description       TEXT,
    statut_tache      ENUM('BACKLOG','PRET','EN_COURS','EN_REVUE','FINI') NOT NULL DEFAULT 'BACKLOG',
    heures_estimees   DECIMAL(6,2),
    PRIMARY KEY (id_tache),
    CONSTRAINT fk_tache_projet  FOREIGN KEY (id_projet)        REFERENCES projet (id_projet),
    CONSTRAINT fk_tache_parente FOREIGN KEY (id_tache_parente) REFERENCES tache (id_tache)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS affectation (
    id_affectation    INT   NOT NULL AUTO_INCREMENT,
    id_tache          INT   NOT NULL,
    id_utilisateur    INT   NOT NULL,
    date_affectation  DATE,
    PRIMARY KEY (id_affectation),
    UNIQUE KEY uq_affectation (id_tache, id_utilisateur),
    CONSTRAINT fk_affectation_tache       FOREIGN KEY (id_tache)       REFERENCES tache (id_tache),
    CONSTRAINT fk_affectation_utilisateur FOREIGN KEY (id_utilisateur) REFERENCES utilisateur (id_utilisateur)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS feuille_temps (
    id_feuille         INT       NOT NULL AUTO_INCREMENT,
    id_employe         INT       NOT NULL,
    semaine_debut      DATE      NOT NULL,
    semaine_fin        DATE      NOT NULL,
    statut_feuille     ENUM('BROUILLON','SOUMISE','APPROUVEE','REJETEE') NOT NULL DEFAULT 'BROUILLON',
    date_soumission    DATETIME,
    PRIMARY KEY (id_feuille),
    UNIQUE KEY uq_feuille (id_employe, semaine_debut),
    CONSTRAINT fk_feuille_employe FOREIGN KEY (id_employe) REFERENCES utilisateur (id_utilisateur)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS approbation_projet (
    id_approbation      INT          NOT NULL AUTO_INCREMENT,
    id_feuille          INT          NOT NULL,
    id_projet           INT          NOT NULL,
    statut_approbation  ENUM('SOUMISE','APPROUVEE','REJETEE') NOT NULL DEFAULT 'SOUMISE',
    id_approbateur      INT          NULL,
    date_decision       DATETIME     NULL,
    commentaire_rejet   VARCHAR(255) NULL,
    PRIMARY KEY (id_approbation),
    UNIQUE KEY uq_approbation (id_feuille, id_projet),
    CONSTRAINT fk_approbation_feuille     FOREIGN KEY (id_feuille)     REFERENCES feuille_temps (id_feuille) ON DELETE CASCADE,
    CONSTRAINT fk_approbation_projet      FOREIGN KEY (id_projet)      REFERENCES projet (id_projet),
    CONSTRAINT fk_approbation_approbateur FOREIGN KEY (id_approbateur) REFERENCES utilisateur (id_utilisateur)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS saisie_temps (
    id_saisie           INT           NOT NULL AUTO_INCREMENT,
    id_feuille          INT           NOT NULL,
    id_tache            INT           NOT NULL,
    date_saisie         DATE          NOT NULL,
    heures_travaillees  DECIMAL(4,2)  NOT NULL,
    commentaire         VARCHAR(255),
    PRIMARY KEY (id_saisie),
    CONSTRAINT fk_saisie_feuille FOREIGN KEY (id_feuille) REFERENCES feuille_temps (id_feuille),
    CONSTRAINT fk_saisie_tache   FOREIGN KEY (id_tache)   REFERENCES tache (id_tache)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

