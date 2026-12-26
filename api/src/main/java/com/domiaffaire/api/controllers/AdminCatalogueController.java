package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.FaqService;
import com.domiaffaire.api.services.PackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Administration : packs et questions fréquentes. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminCatalogueController {
    private final FaqService faqService;
    private final PackService packService;

    @PostMapping("/packs")
    public PackDTO addPack(@RequestBody @Valid PackRequest packRequest){
        return packService.addPack(packRequest);
    }

    @PutMapping("/packs/{id}")
    public ResponseEntity<PackDTO> updatePack(@RequestBody PackRequest packRequest, @PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(packService.updatePack(packRequest, id));
    }

    @DeleteMapping("/packs/{id}")
    public ResponseEntity<String> deletePack(@PathVariable String id) throws ExceptionMetier {
        packService.deletePack(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Pack deleted successfully\"}");
    }

    @GetMapping("/packs/{id}")
    public ResponseEntity<PackDTO> findPackById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(packService.getPackById(id));
    }

    @GetMapping("/packs")
    public ResponseEntity<List<PackDTO>> findAllPacks() {
        return ResponseEntity.status(HttpStatus.OK).body(packService.getAllPacks());
    }

    @PostMapping("/faqs")
    public FaqDTO addFaq(@RequestBody @Valid FaqRequest faqRequest){
        return faqService.addFaq(faqRequest);
    }

    @GetMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> findFaqById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(faqService.getFaqById(id));
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDTO>> findAllFaqs() {
        return ResponseEntity.status(HttpStatus.OK).body(faqService.getAllFaqs());
    }

    @PutMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> updateFaq(@RequestBody FaqRequest faqRequest, @PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(faqService.updateFaq(faqRequest, id));
    }

    @DeleteMapping("/faqs/{id}")
    public ResponseEntity<String> deleteFaq(@PathVariable String id) throws ExceptionMetier {
        faqService.deleteFaq(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Faq deleted successfully\"}");
    }
}
