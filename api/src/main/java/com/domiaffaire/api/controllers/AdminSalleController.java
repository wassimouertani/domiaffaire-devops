package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.ReservationServiceImpl;
import com.domiaffaire.api.services.SalleService;
import com.domiaffaire.api.services.ExportCsvService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Administration : salles et réservations. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminSalleController {
    private final ReservationServiceImpl reservationService;
    private final SalleService salleService;
    private final ExportCsvService exportCsvService;

    @PostMapping("/rooms")
    public RoomDTO addRoom(@RequestBody RoomRequest roomRequest){
        RoomDTO roomDTO = salleService.addRoom(roomRequest);
        exportCsvService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");        return roomDTO;
    }

    @PutMapping("/rooms/{id}")
    public RoomDTO updateRoom(@PathVariable String id,@RequestBody RoomRequest roomRequest) throws ExceptionMetier {
        RoomDTO roomDTO = salleService.updateRoom(id,roomRequest);
        exportCsvService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");
        return roomDTO;
    }

    @GetMapping("/rooms")
    public List<RoomDTO> getAllRooms(){
        return salleService.getAllRooms();
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<RoomDTO> getRoomById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(salleService.getRoomById(id));
    }

    @DeleteMapping("/rooms/{id}")
    public ResponseEntity<String> deleteRoom(@PathVariable String id) throws ExceptionMetier {
        salleService.deleteRoom(id);
        return ResponseEntity.ok().body("{\"message\":\"Room deleted successfully\"}");
    }

    @GetMapping("/reservation/accept/{id}")
    public ResponseEntity<String> acceptReservation(@PathVariable String id) throws ExceptionMetier {
        String message = reservationService.acceptReservation(id);
        exportCsvService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/reservation/reject/{id}")
    public ResponseEntity<String> rejectReservation(@PathVariable String id) throws ExceptionMetier {
        String message = reservationService.rejectReservation(id);
        exportCsvService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/reservations")
    public List<ReservationDTO> findAll(){
        return reservationService.getAllReservations();
    }

    @GetMapping("/reservations/{id}")
    public ResponseEntity<ReservationDTO> getReservationById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(reservationService.getReservationById(id));
    }
}
