package com.domiaffaire.api.controllers;

import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

/**
 * Réponses des dépendances simulées dans RoutesControleursTest : « vrai » pour un booléen (contrôle d'accès
 * accepté), une valeur vide pour le reste (liste vide, Optional vide, null) et un nouveau simulacre pour une
 * interface de l'application ou de Spring (par exemple le UserDetailsService utilisé par la connexion).
 */
class ReponsesParDefaut implements Answer<Object> {

    @Override
    public Object answer(InvocationOnMock invocation) throws Throwable {
        Class<?> type = invocation.getMethod().getReturnType();
        if (type == boolean.class || type == Boolean.class) {
            return true;
        }
        Object valeur = RETURNS_DEFAULTS.answer(invocation);
        if (valeur == null && type.isInterface() && !type.getName().startsWith("java.")) {
            return mock(type, withSettings().defaultAnswer(this));
        }
        return valeur;
    }
}
