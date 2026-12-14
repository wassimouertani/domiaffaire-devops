package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.RoomDTO;
import com.domiaffaire.api.dto.RoomRequest;
import com.domiaffaire.api.entities.Room;
import com.domiaffaire.api.exceptions.RoomNotFoundException;
import com.domiaffaire.api.mappers.ReservationMapper;
import com.domiaffaire.api.repositories.RoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Salles de réunion proposées à la réservation. */
@Service
@RequiredArgsConstructor
public class SalleService {
    private final RoomRepository roomRepository;
    private final ReservationMapper mapper;

    private Room trouver(String id) throws RoomNotFoundException {
        return roomRepository.findById(id).orElseThrow(() -> new RoomNotFoundException("Room not found"));
    }

    private RoomDTO remplirEtEnregistrer(Room room, RoomRequest request) {
        room.setName(request.getName());
        room.setNbrPlaces(request.getNbrPlaces());
        room.setEquipments(request.getEquipments());
        roomRepository.save(room);
        return mapper.fromRoomToRoomDTO(room);
    }

    public RoomDTO addRoom(RoomRequest roomRequest) {
        return remplirEtEnregistrer(new Room(), roomRequest);
    }

    public RoomDTO updateRoom(String id, RoomRequest roomRequest) throws RoomNotFoundException {
        return remplirEtEnregistrer(trouver(id), roomRequest);
    }

    public RoomDTO getRoomById(String id) throws RoomNotFoundException {
        return mapper.fromRoomToRoomDTO(trouver(id));
    }

    public List<RoomDTO> getAllRooms() {
        return roomRepository.findAllByOrderByCreatedAtDesc().stream().map(mapper::fromRoomToRoomDTO).toList();
    }

    public void deleteRoom(String id) throws RoomNotFoundException {
        roomRepository.delete(trouver(id));
    }
}
