package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.BlogRequest;
import com.domiaffaire.api.dto.ChangePasswordRequest;
import com.domiaffaire.api.dto.UpdateProfileRequest;
import com.domiaffaire.api.dto.UserDTO;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.DomiAffaireServiceImpl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import com.domiaffaire.api.dto.BlogCategoryDTO;
import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.ConsultationRequestDTO;
import com.domiaffaire.api.dto.FaqDTO;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.Message;
import java.util.List;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/accountants")
public class AccountantController {
    private final ControleProprietaire controle;
    private final DomiAffaireServiceImpl service;

    @GetMapping("/{email}")
    public ResponseEntity<User> findClientByEmail(@PathVariable String email) throws UserNotFoundException {
        User comptable = service.findUserByEmail(email);
        return ResponseEntity.ok(comptable);
    }

    @PutMapping(value = "/update-profile/{id}", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<UserDTO> updateUser(@RequestPart("image") MultipartFile file,
                                        @RequestPart("updateRequest") @Valid UpdateProfileRequest updateProfileRequest,
                                        @PathVariable String id) throws IOException {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }

        byte[] imageBytes = file.getBytes();
        UserDTO createdUserDto = service.updateUser(updateProfileRequest, imageBytes,"ACCOUNTANT",id);
        if (createdUserDto != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUserDto);
        } else {
            throw new RequeteInvalideException("Failed to update user.");
        }
    }

    @PutMapping("/consultation-requests/accept/{id}")
    public ResponseEntity<ChatDTO> validateConsultatiionRequest(@PathVariable String id) throws UserNotFoundException, ConsultationRequestNotFoundException {
        if (!controle.consultationLibreOuAMoi(id)) {
            throw new AccesRefuseException();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.validateConsultationRequest(id));
    }

    @PutMapping("/consultation-requests/reject/{id}")
    public ResponseEntity<String> rejectConsultatiionRequest(@PathVariable String id) throws UserNotFoundException, ConsultationRequestNotFoundException {
        if (!controle.consultationLibreOuAMoi(id)) {
            throw new AccesRefuseException();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"" + service.rejectConsultationRequest(id) + "\"}");
    }

    @PutMapping("/change-password/{id}")
    public ResponseEntity<String> changePassword(@RequestBody @Valid ChangePasswordRequest changePasswordRequest, @PathVariable String id) throws WrongPasswordException {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }
        service.changePassword(id,changePasswordRequest);
        return  ResponseEntity.ok().body("{\"message\": \"Password has been changed successfully\"}");
    }

    @GetMapping("/consultation-requests")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequests() {
        return ResponseEntity.ok().body(service.findAllConsultationRequests());
    }

    @GetMapping("/consultation-requests/accepted-or-rejected")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsAcceptedOrRejected() {
        return ResponseEntity.ok().body(service.findAllConsultationsAcceptedOrRejected());
    }

    @GetMapping("/consultation-requests/in-progress")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsInProgress() {
        return ResponseEntity.ok().body(service.findAllConsultationsInProgress());
    }

    @GetMapping("/consultation-requests/accepted")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsAccepted() {
        return ResponseEntity.ok().body(service.findAllConsultationsAccepted());
    }

    @GetMapping("/consultation-requests/rejected")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsRejected() {
        return ResponseEntity.ok().body(service.findAllConsultationsRejected());
    }
    @GetMapping("/all-chats")
    public ResponseEntity<List<ChatDTO>> findAllChatsForAuthenticatedClient() throws UserNotFoundException {
        System.out.println(service.getAllChatsByAuthenticatedUserAccountant().size());
        return ResponseEntity.ok().body(service.getAllChatsByAuthenticatedUserAccountant());
    }

    @GetMapping("/all-chats/{id}")
    public ResponseEntity<ChatDTO> findChatById(@PathVariable String id) throws ChatNotFoundException {
        return ResponseEntity.ok().body(service.getChatById(id));
    }

    @GetMapping("/chat/messages/{id}")
    public ResponseEntity<List<Message>> findChatMessages(@PathVariable String id) {
        return ResponseEntity.ok().body(service.getAllMessagesByChat(id));
    }

    @PostMapping("/blogs")
    public ResponseEntity<BlogDTO> addBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@RequestPart("image") MultipartFile image) throws IOException, UserNotFoundException, BlogCategoryNotFoundException {
        if (image != null && (image.getContentType().equals("image/jpeg")
                ||  image.getContentType().equals("image/png")
                ||  image.getContentType().equals("image/bmp"))){
            return ResponseEntity.ok(service.addBlog(blogRequest,image));
        }else{
            throw new RequeteInvalideException("Error: Only images files are allowed");
        }
    }

    @GetMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> findBlogById(@PathVariable String id) throws BlogNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getBlogById(id));
    }

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogs());
    }

    @PutMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> updateBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@PathVariable String id
            ,@RequestPart("image") MultipartFile image) throws IOException, BlogCategoryNotFoundException, BlogNotFoundException {
        if (!controle.blogEcritParMoi(id)) {
            throw new AccesRefuseException();
        }
        if (image != null && (image.getContentType().equals("image/jpeg")
                ||  image.getContentType().equals("image/png")
                ||  image.getContentType().equals("image/bmp"))){
            return ResponseEntity.ok(service.updateBlog(blogRequest,id,image));
        }else{
            throw new RequeteInvalideException("Error: Only images files are allowed");
        }
    }

    @GetMapping("/blogs/category/{id}")
    public ResponseEntity<List<BlogDTO>> findAllBlogsByCategory(@PathVariable String id) throws BlogCategoryNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsByCategory(id));
    }

    @DeleteMapping("/blogs/{id}")
    public ResponseEntity<String> deleteBlog(@PathVariable String id) throws BlogNotFoundException {
        if (!controle.blogEcritParMoi(id)) {
            throw new AccesRefuseException();
        }
        service.deleteBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog deleted successfully\"}");
    }

    @GetMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> findFaqById(@PathVariable String id) throws FaqNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getFaqById(id));
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDTO>> findAllFaqs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllFaqs());
    }

    @GetMapping("/blogs-accountant")
    public ResponseEntity<List<BlogDTO>> findAllAccountantAuthenticatedBlogs() throws UserNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsByAuthenticatedAccountant());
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

    @GetMapping("/blog-categories")
    public ResponseEntity<List<BlogCategoryDTO>> findAllBlogCategories() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogCategories());
    }

    @GetMapping("/blogs/archive/{id}")
    public ResponseEntity<String> archiverBlog(@PathVariable String id) throws BlogNotFoundException, UserNotFoundException {
        String message = service.archiveBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\""+message+"\"}");
    }

    @GetMapping("/blogs/unarchive/{id}")
    public ResponseEntity<String> desarchiverBlog(@PathVariable String id) throws BlogNotFoundException, UserNotFoundException {
        String message = service.desarchiveBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\""+message+"\"}");
    }

    @GetMapping("/blogs-archived")
    public ResponseEntity<Set<BlogDTO>> findAllBlogsArchivedByAdmin() throws UserNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsArchivedByUser());
    }


}
