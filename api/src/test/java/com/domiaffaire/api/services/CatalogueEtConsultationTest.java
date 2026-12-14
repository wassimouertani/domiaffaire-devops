package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.PackRequest;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.entities.ConsultationRequest;
import com.domiaffaire.api.entities.Pack;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.ConsultationStatus;
import com.domiaffaire.api.exceptions.BlogCategoryNotFoundException;
import com.domiaffaire.api.exceptions.ConsultationRequestNotFoundException;
import com.domiaffaire.api.exceptions.PackNotFoundException;
import com.domiaffaire.api.mappers.ContenuMapper;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import com.domiaffaire.api.repositories.PackRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Packs, catégories de blogs et consultations (tests repris de DomiAffaireServiceImplTest,
 * maintenant sur les services issus du découpage).
 */
@ExtendWith(MockitoExtension.class)
class CatalogueEtConsultationTest {

    @Mock
    PackRepository packRepository;
    @Mock
    ConsultationRequestRepository consultationRequestRepository;
    @Mock
    BlogRepository blogRepository;
    @Mock
    BlogCategoryRepository blogCategoryRepository;
    @Mock
    UtilisateurConnecte utilisateurConnecte;
    @Mock
    ChatService chatService;
    @Mock
    Mapper mapper;
    @Mock
    ContenuMapper contenuMapper;
    @InjectMocks
    PackService packService;
    @InjectMocks
    ConsultationService consultationService;
    @InjectMocks
    BlogCategorieService blogCategorieService;

    @Test
    void packInconnu() {
        when(packRepository.findById("p0")).thenReturn(Optional.empty());

        assertThrows(PackNotFoundException.class, () -> packService.getPackById("p0"));
        assertThrows(PackNotFoundException.class, () -> packService.deletePack("p0"));
    }

    @Test
    void modificationDUnPack() throws Exception {
        Pack pack = new Pack();
        PackRequest request = new PackRequest();
        request.setDesignation("Pack Pro");
        request.setPrice(120f);
        when(packRepository.findById("p1")).thenReturn(Optional.of(pack));

        packService.updatePack(request, "p1");

        assertEquals("Pack Pro", pack.getDesignation());
        assertEquals(120f, pack.getPrice());
        verify(packRepository).save(pack);
    }

    @Test
    void consultationInconnueNonAnnulee() {
        when(consultationRequestRepository.findById("c0")).thenReturn(Optional.empty());

        assertThrows(ConsultationRequestNotFoundException.class, () -> consultationService.cancelConsultationRequest("c0"));
        verify(consultationRequestRepository, never()).delete(any());
    }

    @Test
    void validationDUneConsultationOuvreLaDiscussion() throws Exception {
        User client = new User();
        client.setId("cli");
        User comptable = new User();
        comptable.setId("cpt");
        ConsultationRequest demande = new ConsultationRequest();
        demande.setSentBy(client);
        ChatDTO discussion = new ChatDTO();
        when(utilisateurConnecte.get()).thenReturn(comptable);
        when(consultationRequestRepository.findById("c1")).thenReturn(Optional.of(demande));
        when(chatService.trouverOuCreer("cli", "cpt")).thenReturn(discussion);

        assertSame(discussion, consultationService.validateConsultationRequest("c1"));
        assertEquals(ConsultationStatus.ACCEPTED, demande.getStatus());
        assertSame(comptable, demande.getSentTo());
    }

    @Test
    void refusDUneConsultation() throws Exception {
        ConsultationRequest demande = new ConsultationRequest();
        when(utilisateurConnecte.get()).thenReturn(new User());
        when(consultationRequestRepository.findById("c1")).thenReturn(Optional.of(demande));

        assertEquals("Consultation Request Rejected", consultationService.rejectConsultationRequest("c1"));
        assertEquals(ConsultationStatus.REJECTED, demande.getStatus());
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

        blogCategorieService.deleteBlogCategory("cat1");

        assertEquals(parDefaut, blog.getCategory());
        verify(blogRepository).save(blog);
        verify(blogCategoryRepository).delete(supprimee);
    }

    @Test
    void categorieInconnue() {
        when(blogCategoryRepository.findById("cat0")).thenReturn(Optional.empty());

        assertThrows(BlogCategoryNotFoundException.class, () -> blogCategorieService.deleteBlogCategory("cat0"));
    }
}
