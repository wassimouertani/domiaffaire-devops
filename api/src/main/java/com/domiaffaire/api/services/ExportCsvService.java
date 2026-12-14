package com.domiaffaire.api.services;

import com.domiaffaire.api.entities.Reservation;
import com.domiaffaire.api.entities.Room;
import com.domiaffaire.api.enums.ReservationStatus;
import com.domiaffaire.api.repositories.ReservationRepository;
import com.domiaffaire.api.repositories.RoomRepository;
import com.opencsv.CSVWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.FileWriter;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

/** Export CSV des salles et des réservations acceptées pour le système de recommandation. */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExportCsvService {
    private static final String CREE = "CSV file created successfully!";

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;

    public void exportReservationsToCSV(String filePath) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
        try (CSVWriter writer = new CSVWriter(new FileWriter(filePath), CSVWriter.DEFAULT_SEPARATOR,
                CSVWriter.NO_QUOTE_CHARACTER, CSVWriter.DEFAULT_ESCAPE_CHARACTER, CSVWriter.DEFAULT_LINE_END)) {
            writer.writeNext(new String[]{"room_id", "dateBegining", "dateEnding"});
            for (Reservation reservation : reservationRepository.findAllByStatusIs(ReservationStatus.ACCEPTED)) {
                writer.writeNext(new String[]{
                        reservation.getRoom().getId(),
                        reservation.getDateBegining().format(formatter),
                        reservation.getDateEnding().format(formatter)
                });
            }
            log.info(CREE);
        } catch (IOException e) {
            log.error("Export CSV des réservations impossible", e);
        }
    }

    public void exportRoomsToCSV(String filePath) {
        try (FileWriter writer = new FileWriter(filePath)) {
            writer.write("room_id,nbrPlaces,equipments\n");
            for (Room room : roomRepository.findAll()) {
                String equipments = "\"" + String.join(",", room.getEquipments()) + "\"";
                writer.write(room.getId() + "," + room.getNbrPlaces() + "," + equipments + "\n");
            }
            log.info(CREE);
        } catch (IOException e) {
            log.error("Export CSV des salles impossible", e);
        }
    }
}
