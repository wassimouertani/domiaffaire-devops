package com.domiaffaire.api.mappers;

import com.domiaffaire.api.dto.DomiciliationRequestDTO;
import com.domiaffaire.api.dto.ResponseDomiAdminDTO;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.ResponseDomiAdmin;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

/** Conversions des demandes de domiciliation et des réponses de l'administration. */
@Component
public class DomiciliationMapper {
    public DomiciliationRequestDTO fromDomiciliationRequestToDomiciliationRequestDTO(DomiciliationRequest domiciliationRequest) {
        DomiciliationRequestDTO dto = new DomiciliationRequestDTO();
        BeanUtils.copyProperties(domiciliationRequest, dto);
        return dto;
    }

    public ResponseDomiAdminDTO fromResponseDomiAdminToResponseDomiAdminDTO(ResponseDomiAdmin responseDomiAdmin) {
        ResponseDomiAdminDTO dto = new ResponseDomiAdminDTO();
        BeanUtils.copyProperties(responseDomiAdmin, dto);
        return dto;
    }
}
