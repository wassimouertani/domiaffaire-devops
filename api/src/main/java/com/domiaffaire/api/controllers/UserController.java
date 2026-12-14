package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.RecommendationRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.DomiAffaireServiceImpl;
import com.domiaffaire.api.services.ReservationServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.RoomDTO;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.Message;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {
    private final ControleProprietaire controle;
    private final DomiAffaireServiceImpl service;
    final ReservationServiceImpl reservationService;

    @GetMapping("/all-chats/{id}")
    public ResponseEntity<ChatDTO> findChatById(@PathVariable String id) throws ChatNotFoundException {
        return ResponseEntity.ok().body(service.getChatById(id));
    }

    @GetMapping("/all-chats")
    public ResponseEntity<List<ChatDTO>> findAllChatsForAuthenticatedClient() throws UserNotFoundException {
        System.out.println(service.getAllChatsByAuthenticatedUserClient().size());
        return ResponseEntity.ok().body(service.getAllChatsByAuthenticatedUserClient());
    }

    @GetMapping("/chat/messages/{id}")
    public ResponseEntity<List<Message>> findChatMessages(@PathVariable String id) {
        return ResponseEntity.ok().body(service.getAllMessagesByChat(id));
    }

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsNotArchived());
    }

    @GetMapping("/blogs/save/{id}")
    public ResponseEntity<List<Blog>> saveBlog(@PathVariable String id) throws BlogNotFoundException, UserNotFoundException, BlogAlreadyExistsException {
        return ResponseEntity.status(HttpStatus.OK).body(service.saveBlogForClient(id));
    }

    @GetMapping("/blogs/unsave/{id}")
    public ResponseEntity<BlogDTO> unsaveBlog(@PathVariable String id) throws BlogNotFoundException, UserNotFoundException, BlogDoesNotExistException {
        return ResponseEntity.status(HttpStatus.OK).body(service.unsaveBlogForClient(id));
    }

    @GetMapping("/saved-blogs")
    public ResponseEntity<List<BlogDTO>> findAllSavedBlogsByClient() throws UserNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllSavedBlogsByClient());
    }
    @GetMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> findBlogById(@PathVariable String id) throws BlogNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getBlogById(id));
    }

    @GetMapping("/blogs/category/{id}")
    public ResponseEntity<List<BlogDTO>> findAllBlogsByCategory(@PathVariable String id) throws BlogCategoryNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsByCategory(id));
    }

    @DeleteMapping("/delete/{email}")
    public ResponseEntity<String> deleteUser(@PathVariable String email) throws UserNotFoundException {
        if (!controle.estMonEmail(email)) {
            throw new AccesRefuseException();
        }
        service.deleteAccount(email);
        return ResponseEntity.ok().body("{\"message\": \"User has been deleted successfully\"}");
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<RoomDTO> getRoomById(@PathVariable String id) throws RoomNotFoundException {
        return ResponseEntity.ok().body(reservationService.getRoomById(id));
    }
    @PostMapping("/reservations")
    public ResponseEntity<String> saveRecommendation(@RequestBody RecommendationRequest recommendationRequest) throws UserNotFoundException {
        String message = "";
        message = reservationService.addReservation(recommendationRequest);
        reservationService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        reservationService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");

    }

}
