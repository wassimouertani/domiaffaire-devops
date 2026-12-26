package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.NoContentException;
import com.domiaffaire.api.exceptions.RequeteInvalideException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.exceptions.WrongPasswordException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Comptes des utilisateurs : recherche, listes, profil, archivage, mot de passe. */
@Service
@RequiredArgsConstructor
public class CompteService {
    private static final String NO_CLIENTS = "No clients found.";

    private final UserRepository userRepository;
    private final Mapper mapper;

    public User findUserByEmail(String email) throws UserNotFoundException {
        return userRepository.findFirstByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    public List<UserDTO> findAllUsers() {
        return userRepository.findAll().stream().map(mapper::fromUserToUserDTO).toList();
    }

    public List<ClientDTO> findAllClientsArchived() throws NoContentException {
        List<User> archives = userRepository.findAllByUserRole(UserRole.CLIENT).stream()
                .filter(user -> !user.isNotArchived())
                .toList();
        if (archives.isEmpty()) {
            throw new NoContentException(NO_CLIENTS);
        }
        return archives.stream().map(mapper::fromUserToClientDTO).toList();
    }

    public List<ClientDTO> findAllClients() throws NoContentException {
        List<User> users = userRepository.findAllByUserRole(UserRole.CLIENT);
        if (users.isEmpty()) {
            throw new NoContentException(NO_CLIENTS);
        }
        return users.stream()
                .filter(user -> user.isEnabled() && user.isNotArchived())
                .map(mapper::fromUserToClientDTO)
                .toList();
    }

    public List<AccountantDTO> findAllAccountants() throws NoContentException {
        List<User> users = userRepository.findAllByUserRole(UserRole.ACCOUNTANT);
        if (users.isEmpty()) {
            throw new NoContentException(NO_CLIENTS);
        }
        return users.stream().map(mapper::fromUserToAccountantDTO).toList();
    }

    public void deleteAccount(String email) throws UserNotFoundException {
        User user = userRepository.findFirstByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found."));
        userRepository.delete(user);
    }

    public void archiveProfile(String id) throws UserNotFoundException {
        changerArchivage(id, false);
    }

    public void unarchiveProfile(String id) throws UserNotFoundException {
        changerArchivage(id, true);
    }

    private void changerArchivage(String id, boolean actif) throws UserNotFoundException {
        User user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("User not found"));
        user.setNotArchived(actif);
        userRepository.save(user);
    }

    /** Mise à jour du profil d'un client ou d'un comptable ; null pour un autre rôle. */
    public UserDTO updateUser(UpdateProfileRequest request, byte[] imageBytes, String role, String id) {
        UserRole userRole;
        if (role.equals(UserRole.CLIENT.toString())) {
            userRole = UserRole.CLIENT;
        } else if (role.equals(UserRole.ACCOUNTANT.toString())) {
            userRole = UserRole.ACCOUNTANT;
        } else {
            return null;
        }
        User user = userRepository.findById(id).orElseThrow();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setImage(imageBytes);
        user.setPhoneNumber(request.getPhoneNumber());
        user.setBirthDate(request.getBirthDate());
        user.setUserRole(userRole);
        return versDto(userRepository.save(user));
    }

    public UserDTO updateAdmin(UpdateAdminProfileRequest request, byte[] imageBytes, String id) {
        User admin = userRepository.findById(id).orElseThrow();
        admin.setName(request.getUsername());
        admin.setImage(imageBytes);
        admin.setUserRole(UserRole.ADMIN);
        return versDto(userRepository.save(admin));
    }

    /** Profil d'un client ou d'un comptable avec sa nouvelle photo ; 400 si la mise à jour échoue. */
    public UserDTO mettreAJourProfil(UpdateProfileRequest request, MultipartFile image, String role, String id)
            throws IOException {
        return exigerResultat(updateUser(request, image.getBytes(), role, id));
    }

    public UserDTO mettreAJourAdmin(UpdateAdminProfileRequest request, MultipartFile image, String id) throws IOException {
        return exigerResultat(updateAdmin(request, image.getBytes(), id));
    }

    private static UserDTO exigerResultat(UserDTO dto) {
        if (dto == null) {
            throw new RequeteInvalideException("Failed to update user.");
        }
        return dto;
    }

    private static UserDTO versDto(User user) {
        UserDTO dto = new UserDTO();
        BeanUtils.copyProperties(user, dto);
        return dto;
    }

    public void changePassword(String id, ChangePasswordRequest request) throws WrongPasswordException {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return;
        }
        BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder();
        if (!encodeur.matches(request.getOldPassword(), user.getPassword())) {
            throw new WrongPasswordException("False old password");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new WrongPasswordException("Passwords does not match");
        }
        user.setPwd(encodeur.encode(request.getNewPassword()));
        userRepository.save(user);
    }
}
