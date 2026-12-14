package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.PackCountDTO;
import com.domiaffaire.api.dto.PackDTO;
import com.domiaffaire.api.dto.PackRequest;
import com.domiaffaire.api.entities.Pack;
import com.domiaffaire.api.exceptions.PackNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.PackRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** DÉMONSTRATION (PR fermée sans fusion) : copie de PackService pour franchir les seuils du contrat. */
@Service
@RequiredArgsConstructor
public class PackServiceCopie {
    private final PackRepository packRepository;
    private final Mapper mapper;

    private Pack trouver(String id) throws PackNotFoundException {
        return packRepository.findById(id).orElseThrow(() -> new PackNotFoundException("Pack not found"));
    }

    private PackDTO remplirEtEnregistrer(Pack pack, PackRequest request) {
        pack.setDesignation(request.getDesignation());
        pack.setDescription(request.getDescription());
        pack.setPrice(request.getPrice());
        packRepository.save(pack);
        return mapper.fromPackToPackDTO(pack);
    }

    public PackDTO addPack(PackRequest packRequest) {
        return remplirEtEnregistrer(new Pack(), packRequest);
    }

    public PackDTO updatePack(PackRequest packRequest, String id) throws PackNotFoundException {
        return remplirEtEnregistrer(trouver(id), packRequest);
    }

    public PackDTO getPackById(String id) throws PackNotFoundException {
        return mapper.fromPackToPackDTO(trouver(id));
    }

    public List<PackDTO> getAllPacks() {
        return packRepository.findAll().stream().map(mapper::fromPackToPackDTO).toList();
    }

    public void deletePack(String id) throws PackNotFoundException {
        packRepository.delete(trouver(id));
    }

    public List<PackCountDTO> getPackCounts() {
        return packRepository.findAll().stream()
                .map(pack -> new PackCountDTO(pack.getDesignation(), pack.getUsers().size()))
                .toList();
    }
}
