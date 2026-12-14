package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChangePasswordRequest;
import com.domiaffaire.api.dto.ClientDTO;
import com.domiaffaire.api.dto.UpdateProfileRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.NoContentException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.exceptions.WrongPasswordException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comptes : changement de mot de passe (tests repris de DomiAffaireServiceImplTest), archivage, listes, profil.
 */
@ExtendWith(MockitoExtension.class)
class CompteServiceTest {

    @Mock
    UserRepository userRepository;
    @Mock
    Mapper mapper;
    @InjectMocks
    CompteService service;

    private static final String ANCIEN = "Ancien1pass";

    private static User compte() {
        User user = new User();
        user.setId("u1");
        user.setPwd(new BCryptPasswordEncoder().encode(ANCIEN));
        return user;
    }

    private static ChangePasswordRequest changement(String ancien, String nouveau, String confirmation) {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setOldPassword(ancien);
        request.setNewPassword(nouveau);
        request.setConfirmPassword(confirmation);
        return request;
    }

    @Test
    void changementDeMotDePasseRefuseSiAncienFaux() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(compte()));

        assertThrows(WrongPasswordException.class,
                () -> service.changePassword("u1", changement("Faux1pass", "Nouveau1pass", "Nouveau1pass")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changementDeMotDePasseRefuseSiConfirmationDifferente() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(compte()));

        assertThrows(WrongPasswordException.class,
                () -> service.changePassword("u1", changement(ANCIEN, "Nouveau1pass", "Autre1pass")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changementDeMotDePasseEnregistreUnHashBcrypt() throws Exception {
        User user = compte();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        service.changePassword("u1", changement(ANCIEN, "Nouveau1pass", "Nouveau1pass"));

        assertNotEquals("Nouveau1pass", user.getPwd());
        assertTrue(new BCryptPasswordEncoder().matches("Nouveau1pass", user.getPwd()));
        verify(userRepository).save(user);
    }

    @Test
    void compteInconnuSansChangement() throws Exception {
        when(userRepository.findById("u0")).thenReturn(Optional.empty());

        service.changePassword("u0", changement(ANCIEN, "Nouveau1pass", "Nouveau1pass"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void archivageEtDesarchivage() throws Exception {
        User user = compte();
        user.setNotArchived(true);
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        service.archiveProfile("u1");
        assertFalse(user.isNotArchived());
        service.unarchiveProfile("u1");
        assertTrue(user.isNotArchived());
        verify(userRepository, times(2)).save(user);
    }

    @Test
    void archivageDUnCompteInconnu() {
        when(userRepository.findById("u0")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.archiveProfile("u0"));
    }

    @Test
    void listeDesClientsGardeLesComptesActifsNonArchives() throws Exception {
        User actif = compte();
        actif.setEnabled(true);
        actif.setNotArchived(true);
        User archive = compte();
        archive.setEnabled(true);
        archive.setNotArchived(false);
        ClientDTO dto = new ClientDTO();
        when(userRepository.findAllByUserRole(UserRole.CLIENT)).thenReturn(List.of(actif, archive));
        when(mapper.fromUserToClientDTO(actif)).thenReturn(dto);

        assertEquals(List.of(dto), service.findAllClients());
    }

    @Test
    void aucunClient() {
        when(userRepository.findAllByUserRole(UserRole.CLIENT)).thenReturn(List.of());

        assertThrows(NoContentException.class, () -> service.findAllClients());
        assertThrows(NoContentException.class, () -> service.findAllClientsArchived());
    }

    @Test
    void miseAJourDuProfilDUnClient() {
        User user = compte();
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFirstName("Rim");
        request.setLastName("Ben Salah");
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        assertEquals(UserRole.CLIENT, service.updateUser(request, new byte[0], "CLIENT", "u1").getUserRole());
        assertEquals("Rim", user.getFirstName());
        assertEquals("Ben Salah", user.getLastName());
    }

    @Test
    void miseAJourRefuseePourUnAutreRole() {
        assertNull(service.updateUser(new UpdateProfileRequest(), new byte[0], "ADMIN", "u1"));
        verifyNoInteractions(userRepository);
    }

    @Test
    void emailInconnu() {
        when(userRepository.findFirstByEmail("x@test.tn")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.findUserByEmail("x@test.tn"));
        assertThrows(UserNotFoundException.class, () -> service.deleteAccount("x@test.tn"));
    }
}
