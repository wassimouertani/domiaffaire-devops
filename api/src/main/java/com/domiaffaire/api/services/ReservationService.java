package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.ReservationNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;

import java.util.List;

public interface ReservationService {
    String addReservation(RecommendationRequest recommendationRequest) throws UserNotFoundException;
    String acceptReservation(String id)throws ReservationNotFoundException;
    String rejectReservation(String id)throws ReservationNotFoundException;
    List<ReservationDTO> getAllReservations();
    ReservationDTO getReservationById(String id)throws ReservationNotFoundException;

    List<EquipmentCountDTO> getEquipmentDistribution();
}
