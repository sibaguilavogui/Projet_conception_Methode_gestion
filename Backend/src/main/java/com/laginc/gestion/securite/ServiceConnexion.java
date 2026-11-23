package com.laginc.gestion.securite;

import com.laginc.gestion.depot.UtilisateurDepot;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Va chercher le compte dans la base au moment de la connexion. */
@Service
public class ServiceConnexion implements UserDetailsService {

    private final UtilisateurDepot depot;

    public ServiceConnexion(UtilisateurDepot depot) {
        this.depot = depot;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String courriel) {
        return depot.findByCourrielIgnoreCase(courriel == null ? "" : courriel.trim())
                .map(DetailsUtilisateur::new)
                .orElseThrow(() -> new UsernameNotFoundException("Courriel inconnu"));
    }
}
