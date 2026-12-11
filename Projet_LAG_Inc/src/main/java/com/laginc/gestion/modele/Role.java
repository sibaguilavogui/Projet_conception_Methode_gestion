package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Table ROLE : ADMIN, GESTIONNAIRE, EMPLOYE (créés par data.sql). */
@Entity
@Table(name = "role")
public class Role {

    /** Numéros fixes, utilisés comme discriminant de l'héritage dans la table UTILISATEUR. */
    public static final int ID_ADMIN = 1;
    public static final int ID_GESTIONNAIRE = 2;
    public static final int ID_EMPLOYE = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_role")
    private Long idRole;

    @Column(name = "code_role", nullable = false, unique = true, length = 20)
    private String codeRole;

    @Column(name = "description")
    private String description;

    public Long getIdRole() { return idRole; }
    public String getCodeRole() { return codeRole; }
    public String getDescription() { return description; }
}
