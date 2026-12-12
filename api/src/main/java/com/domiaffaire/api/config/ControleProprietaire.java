package com.domiaffaire.api.config;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Contrôle d'accès au niveau de l'objet (OWASP API1:2023, ASVS 8.2.2) : le rôle ne suffit pas,
 * l'utilisateur connecté doit être le propriétaire de la ressource qu'il modifie ou qu'il lit.
 * Si la ressource n'existe pas, le contrôle laisse passer : le service répond 404 comme avant.
 */
@Component
@RequiredArgsConstructor
public class ControleProprietaire {

    private final UserRepository userRepository;
    private final ConsultationRequestRepository consultationRequestRepository;
    private final DomiciliationRequestRepository domiciliationRequestRepository;
    private final BlogRepository blogRepository;

    /** Réponse commune quand la ressource appartient à un autre utilisateur. */
    public static ResponseEntity<String> refus() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("{\"message\": \"Access denied: this resource belongs to another user\"}");
    }

    /** Le compte désigné par son email est celui de l'utilisateur connecté. */
    public boolean estMonEmail(String email) {
        String connecte = emailConnecte();
        return connecte != null && connecte.equalsIgnoreCase(email);
    }

    /** Le compte désigné par son identifiant est celui de l'utilisateur connecté. */
    public boolean estMonCompte(String idUtilisateur) {
        return userRepository.findById(idUtilisateur).map(this::estMoi).orElse(true);
    }

    /** La demande de consultation a été envoyée par l'utilisateur connecté (client). */
    public boolean consultationEnvoyeeParMoi(String idDemande) {
        return consultationRequestRepository.findById(idDemande).map(d -> estMoi(d.getSentBy())).orElse(true);
    }

    /** La demande de consultation n'est prise en charge par aucun autre comptable. */
    public boolean consultationLibreOuAMoi(String idDemande) {
        return consultationRequestRepository.findById(idDemande)
                .map(d -> d.getSentTo() == null || estMoi(d.getSentTo())).orElse(true);
    }

    /** La demande de domiciliation est celle du client connecté. */
    public boolean domiciliationAMoi(String idDemande) {
        return domiciliationRequestRepository.findById(idDemande).map(d -> estMoi(d.getClient())).orElse(true);
    }

    /** Le blog a été écrit par le comptable connecté. */
    public boolean blogEcritParMoi(String idBlog) {
        return blogRepository.findById(idBlog).map(b -> estMoi(b.getCreatedBy())).orElse(true);
    }

    private boolean estMoi(User user) {
        return user != null && estMonEmail(user.getEmail());
    }

    private static String emailConnecte() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? null : authentication.getName();
    }
}
