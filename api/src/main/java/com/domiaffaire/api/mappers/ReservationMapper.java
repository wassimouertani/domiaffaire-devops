package com.domiaffaire.api.mappers;

import com.domiaffaire.api.dto.ReservationDTO;
import com.domiaffaire.api.dto.ReservationRequestDTO;
import com.domiaffaire.api.dto.RoomDTO;
import com.domiaffaire.api.entities.Reservation;
import com.domiaffaire.api.entities.ReservationRequest;
import com.domiaffaire.api.entities.Room;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

/** Conversions des salles et des réservations. */
@Component
public class ReservationMapper {
    public RoomDTO fromRoomToRoomDTO(Room room) {
        RoomDTO dto = new RoomDTO();
        BeanUtils.copyProperties(room, dto);
        return dto;
    }

    public ReservationRequestDTO fromReservationRequestToReservationRequestDTO(ReservationRequest reservationRequest) {
        ReservationRequestDTO dto = new ReservationRequestDTO();
        BeanUtils.copyProperties(reservationRequest, dto);
        return dto;
    }

    public ReservationDTO fromReservationToReservationDTO(Reservation reservation) {
        ReservationDTO dto = new ReservationDTO();
        BeanUtils.copyProperties(reservation, dto);
        return dto;
    }
}
