package com.domiaffaire.api.services;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Retrouve l'utilisateur connecté (code recopié 25 fois dans l'ancien DomiAffaireServiceImpl). */
@Component
@RequiredArgsConstructor
public class UtilisateurConnecte {
    private final UserRepository userRepository;

    public User get() throws UserNotFoundException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findFirstByEmail(authentication.getName())
                .orElseThrow(() -> new UserNotFoundException("Authenticated user not found."));
    }

    /** Enregistre l'utilisateur après modification (compteurs, blogs enregistrés...). */
    public void enregistrer(User user) {
        userRepository.save(user);
    }
}
