package com.laginc.gestion.securite;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Connexion et contrôle d'accès par rôle.
 * Chaque dossier de pages est réservé à un rôle : un autre rôle reçoit la page « Accès refusé ».
 */
@Configuration
@EnableWebSecurity
public class ConfigSecurite {

    @Bean
    public PasswordEncoder encodeurMotDePasse() {
        return new BCryptPasswordEncoder();   // mots de passe enregistrés hachés
    }

    @Bean
    public SecurityFilterChain filtre(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(acces -> acces
                        .requestMatchers("/assets/**", "/connexion", "/inscription", "/error").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/gestionnaire/**").hasRole("GESTIONNAIRE")
                        .requestMatchers("/employe/**").hasRole("EMPLOYE")
                        .anyRequest().authenticated())
                .formLogin(connexion -> connexion
                        .loginPage("/connexion")
                        .loginProcessingUrl("/connexion")
                        .usernameParameter("courriel")
                        .passwordParameter("motDePasse")
                        // après la connexion, chaque rôle arrive sur sa propre page d'accueil
                        .successHandler((requete, reponse, auth) -> reponse.sendRedirect(
                                requete.getContextPath() + ((DetailsUtilisateur) auth.getPrincipal()).getPageAccueil()))
                        .failureHandler((requete, reponse, erreur) -> {
                            String destination;
                            if (erreur instanceof LockedException) {
                                destination = "/connexion?attente";        // compte pas encore approuvé
                            } else if (erreur instanceof DisabledException) {
                                destination = "/connexion?desactive";      // accès retiré
                            } else {
                                destination = "/connexion?erreur";         // identifiants faux
                            }
                            reponse.sendRedirect(requete.getContextPath() + destination);
                        })
                        .permitAll())
                .logout(deconnexion -> deconnexion
                        .logoutUrl("/deconnexion")
                        .logoutSuccessUrl("/connexion?deconnexion")
                        .permitAll())
                .exceptionHandling(e -> e.accessDeniedPage("/acces-refuse"));
        return http.build();
    }
}