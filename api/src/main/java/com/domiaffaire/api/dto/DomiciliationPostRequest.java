package com.domiaffaire.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DomiciliationPostRequest {
    // CIN : exactement 8 chiffres, 0 en tête compris, même règle que le formulaire du client (action 5, cas 4 de
    // docs/mesures/v0/defauts/defaut-envoi-domiciliation-v0.md : un CIN commençant par 0 était refusé). @Pattern
    // laisse passer null, d'où @NotNull ; la chaîne vide est refusée par le motif, avec le même message.
    @NotNull(message = "Invalid CIN")
    @Pattern(regexp = "^\\d{8}$", message = "Invalid CIN")
    private String cin;
    private String denomination;
    private String legalForm;
    private String companyStatus;
    private String draftStatus;
    private Double shareCapital;
    private String management;
    private String oldDraftStatus;
    private String oldLegalForm;
    private Double oldShareCapital;
    private String oldManagement;
    private String pack;
    private String paymentMode;
}
