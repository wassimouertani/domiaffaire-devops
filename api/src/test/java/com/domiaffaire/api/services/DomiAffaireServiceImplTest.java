package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChangePasswordRequest;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.BlogCategoryNotFoundException;
import com.domiaffaire.api.exceptions.ConsultationRequestNotFoundException;
import com.domiaffaire.api.exceptions.PackNotFoundException;
import com.domiaffaire.api.exceptions.WrongPasswordException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import com.domiaffaire.api.repositories.PackRepository;
import com.domiaffaire.api.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de DomiAffaireServiceImpl, la classe « fourre-tout » de l'Analyze (point chaud n° 3).
 * Logique métier testée sans base : calcul du net à payer, changement de mot de passe, packs et catégories.
 */
@ExtendWith(MockitoExtension.class)
class DomiAffaireServiceImplTest {

    @Mock
    UserRepository userRepository;
    @Mock
    ConsultationRequestRepository consultationRequestRepository;
    @Mock
    PackRepository packRepository;
    @Mock
    BlogRepository blogRepository;
    @Mock
    BlogCategoryRepository blogCategoryRepository;
    @Mock
    Mapper mapper;
    @InjectMocks
    DomiAffaireServiceImpl service;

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
    void netAPayerAvecTvaRetenueALaSourceEtTimbre() {
        // 100 x 3 = 300 HT ; + TVA 19 % = 357 TTC ; - retenue 10 % = 321,3 ; + timbre 1 = 322,300
        assertEquals(new BigDecimal("322.300"), service.calculateNetPayable(100f, 3, 1));
    }

    @Test
    void netAPayerArrondiATroisDecimales() {
        assertEquals(3, service.calculateNetPayable(33.33f, 6, 1).scale());
    }

    @Test
    void changementDeMotDePasseRefuseSiAncienFaux() {
        User user = compte();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        assertThrows(WrongPasswordException.class,
                () -> service.changePassword("u1", changement("Faux1pass", "Nouveau1pass", "Nouveau1pass")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changementDeMotDePasseRefuseSiConfirmationDifferente() {
        User user = compte();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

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
    void packInconnu() {
        when(packRepository.findById("p0")).thenReturn(Optional.empty());

        assertThrows(PackNotFoundException.class, () -> service.getPackById("p0"));
        assertThrows(PackNotFoundException.class, () -> service.deletePack("p0"));
    }

    @Test
    void consultationInconnueNonAnnulee() {
        when(consultationRequestRepository.findById("c0")).thenReturn(Optional.empty());

        assertThrows(ConsultationRequestNotFoundException.class, () -> service.cancelConsultationRequest("c0"));
        verify(consultationRequestRepository, never()).delete(any());
    }

    @Test
    void suppressionDUneCategorieRangeSesBlogsDansDefault() throws Exception {
        BlogCategory supprimee = new BlogCategory();
        supprimee.setName("Fiscalité");
        BlogCategory parDefaut = new BlogCategory();
        parDefaut.setName("Default");
        Blog blog = new Blog();
        blog.setCategory(supprimee);
        when(blogCategoryRepository.findById("cat1")).thenReturn(Optional.of(supprimee));
        when(blogRepository.findAllByCategoryIsAndIsArchivedFalse(supprimee)).thenReturn(List.of(blog));
        when(blogCategoryRepository.findByName("Default")).thenReturn(Optional.of(parDefaut));

        service.deleteBlogCategory("cat1");

        assertEquals(parDefaut, blog.getCategory());
        verify(blogRepository).save(blog);
        verify(blogCategoryRepository).delete(supprimee);
    }

    @Test
    void categorieInconnue() {
        when(blogCategoryRepository.findById("cat0")).thenReturn(Optional.empty());

        assertThrows(BlogCategoryNotFoundException.class, () -> service.deleteBlogCategory("cat0"));
    }
}
