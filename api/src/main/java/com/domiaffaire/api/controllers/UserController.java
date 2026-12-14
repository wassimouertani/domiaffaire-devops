package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.RecommendationRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.BlogService;
import com.domiaffaire.api.services.BlogUtilisateurService;
import com.domiaffaire.api.services.ChatService;
import com.domiaffaire.api.services.CompteService;
import com.domiaffaire.api.services.ReservationServiceImpl;
import com.domiaffaire.api.services.SalleService;
import com.domiaffaire.api.services.ExportCsvService;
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
    private final BlogService blogService;
    private final BlogUtilisateurService blogUtilisateurService;
    private final ChatService chatService;
    private final CompteService compteService;
    final ReservationServiceImpl reservationService;
    private final SalleService salleService;
    private final ExportCsvService exportCsvService;

    @GetMapping("/all-chats/{id}")
    public ResponseEntity<ChatDTO> findChatById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(chatService.getChatById(id));
    }

    @GetMapping("/all-chats")
    public ResponseEntity<List<ChatDTO>> findAllChatsForAuthenticatedClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(chatService.getAllChatsByAuthenticatedUserClient());
    }

    @GetMapping("/chat/messages/{id}")
    public ResponseEntity<List<Message>> findChatMessages(@PathVariable String id) {
        return ResponseEntity.ok().body(chatService.getAllMessagesByChat(id));
    }

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogsNotArchived());
    }

    @GetMapping("/blogs/save/{id}")
    public ResponseEntity<List<Blog>> saveBlog(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogUtilisateurService.saveBlogForClient(id));
    }

    @GetMapping("/blogs/unsave/{id}")
    public ResponseEntity<BlogDTO> unsaveBlog(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogUtilisateurService.unsaveBlogForClient(id));
    }

    @GetMapping("/saved-blogs")
    public ResponseEntity<List<BlogDTO>> findAllSavedBlogsByClient() throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogUtilisateurService.getAllSavedBlogsByClient());
    }
    @GetMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> findBlogById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getBlogById(id));
    }

    @GetMapping("/blogs/category/{id}")
    public ResponseEntity<List<BlogDTO>> findAllBlogsByCategory(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogsByCategory(id));
    }

    @DeleteMapping("/delete/{email}")
    public ResponseEntity<String> deleteUser(@PathVariable String email) throws ExceptionMetier {
        if (!controle.estMonEmail(email)) {
            throw new AccesRefuseException();
        }
        compteService.deleteAccount(email);
        return ResponseEntity.ok().body("{\"message\": \"User has been deleted successfully\"}");
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<RoomDTO> getRoomById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(salleService.getRoomById(id));
    }
    @PostMapping("/reservations")
    public ResponseEntity<String> saveRecommendation(@RequestBody RecommendationRequest recommendationRequest) throws ExceptionMetier {
        String message = "";
        message = reservationService.addReservation(recommendationRequest);
        exportCsvService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        exportCsvService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");

    }

}
