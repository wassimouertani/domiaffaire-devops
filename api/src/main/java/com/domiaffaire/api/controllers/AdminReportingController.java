package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.DomiciliationService;
import com.domiaffaire.api.services.PackService;
import com.domiaffaire.api.services.ReservationServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Administration : échéances et tableaux de bord. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminReportingController {
    private final DomiciliationService domiciliationService;
    private final PackService packService;
    private final DeadlineServiceImpl deadlineService;
    private final ReservationServiceImpl reservationService;

    @PostMapping("/deadlines-filter")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesBetweenTwoDates(@RequestBody DeadlineFilterRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesBetweenTwoDates(request)));
    }

    @GetMapping("/deadlines")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesBetweenTwoWeeks() {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesBetweenTwoDatesFixed()));
    }

    @GetMapping("/client-deadlines/{id}")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesByClient(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesOfClientById(id)));
    }

    @GetMapping("/reporting/packs")
    public List<PackCountDTO> getPackCounts() {
        return packService.getPackCounts();
    }

    @GetMapping("/reporting/capitaux")
    public List<CapitalSocialDTO> getCapitalSocialDistribution() {
        return domiciliationService.getCapitalSocialDistribution();
    }

    @GetMapping("/reporting/deadlines")
    public List<DeadlineCountDTO> getDeadlineDistribution() {
        return deadlineService.getDeadlineDistribution();
    }

    @GetMapping("/reporting/reservations-equipments")
    public List<EquipmentCountDTO> getEquipmentDistribution() {
        return reservationService.getEquipmentDistribution();
    }
}
