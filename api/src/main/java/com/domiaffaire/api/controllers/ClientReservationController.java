package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.ReservationServiceImpl;
import com.domiaffaire.api.services.ExportCsvService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Client : réservation de salle. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clients")
@CrossOrigin(origins = "http://localhost:4200")
public class ClientReservationController {
    private final ReservationServiceImpl reservationService;
    private final ExportCsvService exportCsvService;

    @PostMapping("/reservations")
    public ResponseEntity<String> saveRecommendation(@RequestBody RecommendationRequest recommendationRequest) throws ExceptionMetier {
        String message = "";
        message = reservationService.addReservation(recommendationRequest);
        exportCsvService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        exportCsvService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");

    }
}
