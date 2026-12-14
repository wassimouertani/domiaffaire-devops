package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.SignupRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.WrongCodeAccountantException;
import com.domiaffaire.api.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Action 9 (S3, ASVS 13.3.1, CWE-798) : le code d'inscription comptable vient de ACCOUNTANT_SIGNUP_CODE.
 * Le code de test est tiré au hasard à chaque exécution : aucune valeur n'est écrite dans le dépôt.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String CODE = UUID.randomUUID().toString();

    @Mock
    UserRepository userRepository;

    private AuthServiceImpl service(String codeConfigure) {
        return new AuthServiceImpl(userRepository, codeConfigure);
    }

    private static SignupRequest inscription(UserRole role, String code) {
        SignupRequest request = new SignupRequest();
        request.setEmail("inscrit@test.local");
        request.setPwd("Motdepasse1");
        request.setFirstName("Prenom");
        request.setLastName("Nom");
        request.setPhoneNumber("21234567");
        request.setRole(role.toString());
        request.setCode(code);
        return request;
    }

    private void verifierRefus(AuthServiceImpl service, String code) {
        SignupRequest request = inscription(UserRole.ACCOUNTANT, code);
        assertThrows(WrongCodeAccountantException.class, () -> service.createUser(request, new byte[]{1}));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Comptable, bon code : compte créé, code non enregistré")
    void comptableAvecBonCode() throws Exception {
        when(userRepository.save(any())).thenAnswer(appel -> appel.getArgument(0));

        User cree = service(CODE).createUser(inscription(UserRole.ACCOUNTANT, CODE), new byte[]{1});

        assertEquals(UserRole.ACCOUNTANT, cree.getUserRole());
        ArgumentCaptor<User> enregistre = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(enregistre.capture());
        assertFalse(enregistre.getValue().toString().contains(CODE), "le code ne doit pas être enregistré");
    }

    @ParameterizedTest(name = "Comptable, code reçu « {0} » : refusé")
    @NullSource
    @ValueSource(strings = {"", "abcd", "code-faux"})
    void comptableAvecMauvaisCode(String code) {
        verifierRefus(service(CODE), code);
    }

    @ParameterizedTest(name = "Variable non configurée, code reçu « {0} » : refusé")
    @NullSource
    @ValueSource(strings = {"", "   ", "abcd"})
    void comptableSansVariableConfiguree(String code) {
        verifierRefus(service(""), code);
        verifierRefus(service("   "), code);
    }

    @Test
    @DisplayName("Client : inscription inchangée, aucun code demandé")
    void clientSansCode() throws Exception {
        when(userRepository.save(any())).thenAnswer(appel -> appel.getArgument(0));

        User cree = service("").createUser(inscription(UserRole.CLIENT, null), new byte[]{1});

        assertEquals(UserRole.CLIENT, cree.getUserRole());
    }

    @Test
    @DisplayName("Spring lit ACCOUNTANT_SIGNUP_CODE ; sans la variable, l'API démarre et refuse")
    void codeLuDansLaVariable() {
        ApplicationContextRunner contexte = new ApplicationContextRunner()
                .withBean(UserRepository.class, () -> userRepository)
                .withBean(AuthServiceImpl.class);

        contexte.run(sansVariable -> verifierRefus(sansVariable.getBean(AuthServiceImpl.class), CODE));

        when(userRepository.save(any())).thenAnswer(appel -> appel.getArgument(0));
        contexte.withPropertyValues("ACCOUNTANT_SIGNUP_CODE=" + CODE).run(avecVariable -> assertNotNull(
                avecVariable.getBean(AuthServiceImpl.class)
                        .createUser(inscription(UserRole.ACCOUNTANT, CODE), new byte[]{1})));
    }
}
