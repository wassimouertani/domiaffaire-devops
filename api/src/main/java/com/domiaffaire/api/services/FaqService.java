package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.FaqDTO;
import com.domiaffaire.api.dto.FaqRequest;
import com.domiaffaire.api.entities.Faq;
import com.domiaffaire.api.exceptions.FaqNotFoundException;
import com.domiaffaire.api.mappers.ContenuMapper;
import com.domiaffaire.api.repositories.FaqRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Questions fréquentes publiées sur le site. */
@Service
@RequiredArgsConstructor
public class FaqService {
    private final FaqRepository faqRepository;
    private final ContenuMapper mapper;

    private Faq trouver(String id) throws FaqNotFoundException {
        return faqRepository.findById(id).orElseThrow(() -> new FaqNotFoundException("Faq not found"));
    }

    private FaqDTO remplirEtEnregistrer(Faq faq, FaqRequest request) {
        faq.setQuestion(request.getQuestion());
        faq.setAnswer(request.getAnswer());
        faqRepository.save(faq);
        return mapper.fromFaqToFaqDTO(faq);
    }

    public FaqDTO addFaq(FaqRequest faqRequest) {
        return remplirEtEnregistrer(new Faq(), faqRequest);
    }

    public FaqDTO updateFaq(FaqRequest faqRequest, String id) throws FaqNotFoundException {
        return remplirEtEnregistrer(trouver(id), faqRequest);
    }

    public FaqDTO getFaqById(String id) throws FaqNotFoundException {
        return mapper.fromFaqToFaqDTO(trouver(id));
    }

    public List<FaqDTO> getAllFaqs() {
        return faqRepository.findAll().stream().map(mapper::fromFaqToFaqDTO).toList();
    }

    public void deleteFaq(String id) throws FaqNotFoundException {
        faqRepository.delete(trouver(id));
    }
}
