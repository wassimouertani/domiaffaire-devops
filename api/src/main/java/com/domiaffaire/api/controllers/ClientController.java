package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.DomiAffaireServiceImpl;
import com.domiaffaire.api.services.ReservationServiceImpl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.Message;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clients")
@CrossOrigin(origins = "http://localhost:4200")
public class ClientController {
    private final ControleProprietaire controle;
    private final DomiAffaireServiceImpl service;
    private final DeadlineServiceImpl deadlineService;
    private final ReservationServiceImpl reservationService;

    @GetMapping("/{email}")
    public ResponseEntity<User> findUserByEmail(@PathVariable String email) throws UserNotFoundException {
        if (!controle.estMonEmail(email)) {
            throw new AccesRefuseException();
        }
        User client = service.findUserByEmail(email);
        return ResponseEntity.ok(client);
    }

    @PutMapping(value = "/update-profile/{id}", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<UserDTO> updateUser(@RequestPart("image") MultipartFile file,
                                        @RequestPart("updateRequest") @Valid UpdateProfileRequest updateProfileRequest,
                                        @PathVariable String id) throws IOException {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }

        byte[] imageBytes = file.getBytes();
        UserDTO createdUserDto = service.updateUser(updateProfileRequest, imageBytes,"CLIENT",id);
        if (createdUserDto != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUserDto);
        } else {
            throw new RequeteInvalideException("Failed to update user.");
        }
    }

    @PutMapping("/change-password/{id}")
    public ResponseEntity<String> changePassword(@RequestBody @Valid ChangePasswordRequest changePasswordRequest, @PathVariable String id) throws WrongPasswordException {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }
        service.changePassword(id,changePasswordRequest);
        return  ResponseEntity.ok().body("{\"message\": \"Password has been changed successfully\"}");
    }

    @PostMapping("/consultion-request")
    public ResponseEntity<ConsultationRequestDTO> addConsultationRequest(@RequestBody @Valid ConsultationPostRequest consultationPostRequest) throws UserNotFoundException {
        return ResponseEntity.ok().body(service.addConsultationRequest(consultationPostRequest));
    }

    @DeleteMapping("/consultion-request/{id}")
    public ResponseEntity<String> cancelConsultationRequest(@PathVariable String id) throws ConsultationRequestNotFoundException {
        if (!controle.consultationEnvoyeeParMoi(id)) {
            throw new AccesRefuseException();
        }
        service.cancelConsultationRequest(id);
        return ResponseEntity.ok().body("{\"message\": \"Consultation request has been canceled successfully\"}");
    }

    @DeleteMapping("/domiciliation-request/{id}")
    public ResponseEntity<String> cancelDomiciliationRequest(@PathVariable String id) throws DomiciliationRequestNotFoundException {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        service.cancelDomiciliationRequest(id);
        return ResponseEntity.ok().body("{\"message\": \"Domiciliation request has been canceled successfully\"}");
    }

    @GetMapping("/all-client-consultation-request")
    public ResponseEntity<List<ConsultationRequestDTO>> findAllConsultationRequestsByClient() throws UserNotFoundException {
        return ResponseEntity.ok().body(service.findAllConsultationsByClient());
    }

    @GetMapping("/all-client-domiciliation-request")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsByClient() throws UserNotFoundException {
        return ResponseEntity.ok().body(service.findAllDomiciliationRequestByClient());
    }

    @PostMapping("/domiciliations/domiciliation-request/pp")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPP(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            , @RequestPart("cin") MultipartFile cin
            , @RequestPart("denomination")MultipartFile denomination) throws IOException, UserNotFoundException {
        return ResponseEntity.ok(service.sendDomiciliationRequestPP(domiciliationPostRequest,cin,denomination));
    }

    @PostMapping("/domiciliations/domiciliation-request/pm/in-process")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPMInProcess(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            , @RequestPart("cin") MultipartFile cin
            , @RequestPart("denomination")MultipartFile denomination
            , @RequestPart("extractRNE")MultipartFile extractRNE) throws IOException, UserNotFoundException {
        return ResponseEntity.ok(service.sendDomiciliationRequestPMInProcess(domiciliationPostRequest,cin,denomination,extractRNE));
    }

    @GetMapping("/packs/{id}")
    public ResponseEntity<PackDTO> findPackById(@PathVariable String id) throws PackNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getPackById(id));
    }

    @GetMapping("/packs")
    public ResponseEntity<List<PackDTO>> findAllPacks() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllPacks());
    }


    @PostMapping("/domiciliations/domiciliation-request/pm/transfer")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPMTransfer(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            ,@RequestPart("cin") MultipartFile cin
            ,@RequestPart("denomination")MultipartFile denomination
            ,@RequestPart("extractRNE")MultipartFile extractRNE
            ,@RequestPart("pvChangeAddress")MultipartFile pvChangeAddress
            ,@RequestPart("oldBusinessLicence")MultipartFile oldBusinessLicence
            ,@RequestPart("oldExistenceDeclaration")MultipartFile oldExistenceDeclaration) throws IOException, UserNotFoundException {
        return ResponseEntity.ok(service.sendDomiciliationRequestPMTransfert(domiciliationPostRequest,cin,denomination,extractRNE,pvChangeAddress,oldBusinessLicence,oldExistenceDeclaration));
    }

    @GetMapping("/domiciliation-requests/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findDomiciliationRequestById(@PathVariable String id) throws DomiciliationRequestNotFoundException {
        return ResponseEntity.ok().body(service.getDomiciliationRequestById(id));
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



    @PostMapping("/domiciliation-requests/response-client/accept/{id}")
    public ResponseEntity<String> acceptContractTerms(@PathVariable String id) throws DomiciliationRequestNotFoundException {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        String message = service.acceptContractTermsClient(id);
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");
    }

    @PostMapping("/domiciliation-requests/response-client/reject/{id}")
    public ResponseEntity<String> protestContractTerms(@PathVariable String id, @RequestBody @Valid ClientResponse clientResponse) throws DomiciliationRequestNotFoundException {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        String message = service.protestContractTermsClient(id,clientResponse);
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsNotArchived());
    }

    @GetMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> findFaqById(@PathVariable String id) throws FaqNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getFaqById(id));
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDTO>> findAllFaqs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllFaqs());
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

    @GetMapping("/deadlines")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesByClient() throws UserNotFoundException {
        return ResponseEntity.ok().body(deadlineService.getDeadlinesOfClientAuthenticated());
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
