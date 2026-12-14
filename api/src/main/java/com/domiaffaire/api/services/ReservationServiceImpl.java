package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.entities.Reservation;
import com.domiaffaire.api.entities.Room;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.ReservationStatus;
import com.domiaffaire.api.exceptions.ReservationNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.ReservationMapper;
import com.domiaffaire.api.repositories.ReservationRepository;
import com.domiaffaire.api.repositories.RoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Réservations des salles : demande du client, décision de l'administration, statistiques. */
@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {
    private static final String NOT_FOUND = "Reservation not found";

    private final RoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final ReservationMapper mapper;

    /** Une réservation par créneau demandé, dans la salle choisie. */
    @Override
    public String addReservation(RecommendationRequest recommendationRequest) throws UserNotFoundException {
        User client = utilisateurConnecte.get();
        for (Slot creneau : recommendationRequest.getSlots()) {
            Room room = roomRepository.findById(recommendationRequest.getRoom_id()).orElseThrow();
            LocalDate date = LocalDate.parse(creneau.getDate());
            Reservation reservation = new Reservation();
            reservation.setClient(client);
            reservation.setRoom(room);
            reservation.setDateBegining(LocalDateTime.of(date, LocalTime.parse(creneau.getStart_time())));
            reservation.setDateEnding(LocalDateTime.of(date, LocalTime.parse(creneau.getEnd_time())));
            reservationRepository.save(reservation);
        }
        return "Reservations are saved";
    }

    private Reservation trouver(String id) throws ReservationNotFoundException {
        return reservationRepository.findById(id).orElseThrow(() -> new ReservationNotFoundException(NOT_FOUND));
    }

    @Override
    public String acceptReservation(String id) throws ReservationNotFoundException {
        List<Reservation> acceptees = reservationRepository.findAllByStatusIs(ReservationStatus.ACCEPTED);
        Reservation reservation = trouver(id);
        if (acceptees.contains(reservation)) {
            return "The room is already reserved in this date";
        }
        reservation.setStatus(ReservationStatus.ACCEPTED);
        reservationRepository.save(reservation);
        return "Reservation validated successfully";
    }

    @Override
    public String rejectReservation(String id) throws ReservationNotFoundException {
        Reservation reservation = trouver(id);
        reservation.setStatus(ReservationStatus.REJECTED);
        reservationRepository.save(reservation);
        return "Reservation rejected successfully";
    }

    @Override
    public ReservationDTO getReservationById(String id) throws ReservationNotFoundException {
        return mapper.fromReservationToReservationDTO(trouver(id));
    }

    /** Nombre de réservations acceptées par équipement. */
    @Override
    public List<EquipmentCountDTO> getEquipmentDistribution() {
        Map<String, Long> parEquipement = reservationRepository
                .findAllByStatusIsOrderByCreatedAtDesc(ReservationStatus.ACCEPTED).stream()
                .flatMap(reservation -> reservation.getRoom().getEquipments().stream())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return parEquipement.entrySet().stream()
                .map(entry -> new EquipmentCountDTO(entry.getKey(), entry.getValue().intValue()))
                .toList();
    }

    @Override
    public List<ReservationDTO> getAllReservations() {
        return reservationRepository.findAllByStatusIsOrderByCreatedAtDesc(ReservationStatus.IN_PROGRESS).stream()
                .map(mapper::fromReservationToReservationDTO)
                .toList();
    }
}
