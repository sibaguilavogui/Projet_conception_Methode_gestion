package com.laginc.gestion.securite;

import com.laginc.gestion.modele.StatutCompte;
import com.laginc.gestion.modele.Utilisateur;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Utilisateur connecté, tel que Spring Security le garde en session. */
public class DetailsUtilisateur implements UserDetails {

    private final Long id;
    private final String courriel;
    private final String motDePasseHash;
    private final StatutCompte statut;
    private final String codeRole;
    private final String libelleRole;
    private final String pageAccueil;
    private final String nomComplet;
    private final String prenom;
    private final String initiales;

    public DetailsUtilisateur(Utilisateur u) {
        this.id = u.getIdUtilisateur();
        this.courriel = u.getCourriel();
        this.motDePasseHash = u.getMotDePasseHash();
        this.statut = u.getStatutCompte();
        this.codeRole = u.getCodeRole();
        this.libelleRole = u.getLibelleRole();
        this.pageAccueil = u.getPageAccueil();
        this.nomComplet = u.getNomComplet();
        this.prenom = u.getPrenom();
        this.initiales = u.getInitiales();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + codeRole));
    }

    @Override public String getPassword() { return motDePasseHash; }
    @Override public String getUsername() { return courriel; }

    /** Compte désactivé : Spring Security lève DisabledException. */
    @Override public boolean isEnabled() { return statut != StatutCompte.DESACTIVE; }

    /** Compte en attente d'approbation : Spring Security lève LockedException. */
    @Override public boolean isAccountNonLocked() { return statut != StatutCompte.EN_ATTENTE; }

    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }

    public Long getId() { return id; }
    public String getCodeRole() { return codeRole; }
    public String getRoleLibelle() { return libelleRole; }
    public String getPageAccueil() { return pageAccueil; }
    public String getNomComplet() { return nomComplet; }
    public String getPrenom() { return prenom; }
    public String getInitiales() { return initiales; }
}