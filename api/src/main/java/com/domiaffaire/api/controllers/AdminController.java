package com.domiaffaire.api.controllers;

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
import java.util.List;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminController {
    private final DomiAffaireServiceImpl service;
    private final DeadlineServiceImpl deadlineService;
    private final ReservationServiceImpl reservationService;

    @PutMapping(value = "/update-profile/{id}", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<UserDTO> updateUser(@RequestPart("image") MultipartFile file,
                                        @RequestPart("updateRequest") @Valid UpdateAdminProfileRequest updateAdminProfileRequest,
                                        @PathVariable String id) throws IOException {

        byte[] imageBytes = file.getBytes();
        UserDTO createdUserDto = service.updateAdmin(updateAdminProfileRequest, imageBytes,id);
        if (createdUserDto != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUserDto);
        } else {
            throw new RequeteInvalideException("Failed to update user.");
        }
    }

    @PutMapping("/clients/archive/{id}")
    public ResponseEntity<String> archiveUser(@PathVariable String id) throws UserNotFoundException {
        service.archiveProfile(id);
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"User archived successfully\"}");
    }



    @PutMapping("/clients/unarchive/{id}")
    public ResponseEntity<String> unarchiveUser(@PathVariable String id) throws UserNotFoundException {
        service.unarchiveProfile(id);
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"User unarchived successfully\"}");
    }

    @GetMapping("/{email}")
    public ResponseEntity<User> findClientByEmail(@PathVariable String email) throws UserNotFoundException {
        User admin = service.findUserByEmail(email);
        return ResponseEntity.ok(admin);
    }

    @GetMapping("/clients")
    public ResponseEntity<List<ClientDTO>> findAllClients() throws NoContentException {
        List<ClientDTO> users = service.findAllClients();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/clients/archived")
    public ResponseEntity<List<ClientDTO>> findAllClientsArchived() throws NoContentException {
        List<ClientDTO> users = service.findAllClientsArchived();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/accountants")
    public ResponseEntity<List<AccountantDTO>> findAllComptables() throws NoContentException {
        return ResponseEntity.ok(service.findAllAccountants());
    }
    //mezelt fazet l compression
    @PostMapping("/company-creation/documents")
    public ResponseEntity<String> uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
        if (file != null && (file.getContentType().equals("application/pdf")
                || file.getContentType().equals("application/msword"))
                || file.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            String uploadFile = service.uploadFileCompanyCreation(file);
            return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + uploadFile + "\"}");
        } else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\": \"Error: Only PDF or DOC files are allowed\"}");
        }
    }

    @PutMapping("/company-creation/documents/rename-file/{id}")
    public ResponseEntity<FileDTO> renameFile(@RequestBody RenameFileRequest renameFileRequest, @PathVariable String id) throws FileNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.renameFile(renameFileRequest,id));
    }

    @PutMapping("/company-creation/documents/update-file/{id}")
    public ResponseEntity<FileDTO> updateFile(@RequestParam("file") MultipartFile file, @PathVariable String id) throws FileNotFoundException, IOException {
        if (file != null && (file.getContentType().equals("application/pdf")
                || file.getContentType().equals("application/msword"))
                || file.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            return ResponseEntity.status(HttpStatus.OK).body(service.updateFile(file, id));
        }else{
            throw new RequeteInvalideException("Error: Only PDF or DOC files are allowed");
        }
    }

    @GetMapping("/company-creation/documents")
    public List<FileDTO> findAllFiles(){
        return service.findAllFilesCompanyCreation();
    }

    @GetMapping("/company-creation/documents/{id}")
    public ResponseEntity<FileDTO> findFileById(@PathVariable String id) throws FileNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getFileById(id));
    }

    @DeleteMapping("/company-creation/documents/{id}")
    public ResponseEntity<String> deleteFile(@PathVariable String id) throws FileNotFoundException {
        service.deleteFile(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"File deleted successfully\"}");
    }

    @PostMapping("/packs")
    public PackDTO addPack(@RequestBody @Valid PackRequest packRequest){
        return service.addPack(packRequest);
    }

    @PutMapping("/packs/{id}")
    public ResponseEntity<PackDTO> updatePack(@RequestBody PackRequest packRequest, @PathVariable String id) throws PackNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.updatePack(packRequest, id));
    }

    @DeleteMapping("/packs/{id}")
    public ResponseEntity<String> deletePack(@PathVariable String id) throws PackNotFoundException {
        service.deletePack(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Pack deleted successfully\"}");
    }

    @GetMapping("/packs/{id}")
    public ResponseEntity<PackDTO> findPackById(@PathVariable String id) throws PackNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getPackById(id));
    }

    @GetMapping("/packs")
    public ResponseEntity<List<PackDTO>> findAllPacks() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllPacks());
    }

    @GetMapping("/domiciliation-requests")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequests() throws UserNotFoundException {
        return ResponseEntity.ok().body(service.findAllDomiciliationRequests());
    }

    @GetMapping("/domiciliation-requests/in-progress")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsInProgress() {
        return ResponseEntity.ok().body(service.findAllDomiciliationRequestsInProcess());
    }

    @GetMapping("/domiciliation-requests/accepted")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsAccepted() {
        return ResponseEntity.ok().body(service.findAllDomiciliationRequestsAccepted());
    }

    @GetMapping("/domiciliation-requests/rejected")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsRejected() {
        return ResponseEntity.ok().body(service.findAllDomiciliationRequestsRejected());
    }

    @GetMapping("/domiciliation-requests/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findDomiciliationRequestById(@PathVariable String id) throws DomiciliationRequestNotFoundException {
        return ResponseEntity.ok().body(service.getDomiciliationRequestById(id));
    }

    @PostMapping("/domiciliation-requests/response-admin/accept/{id}")
    public ResponseEntity<String> acceptDomiciliationRequest(@RequestParam("draftContract") MultipartFile draftContract,
                                                        @PathVariable String id) throws DomiciliationRequestNotFoundException, IOException, UserNotFoundException {
        if (draftContract != null && (draftContract.getContentType().equals("application/pdf")
                || draftContract.getContentType().equals("application/msword"))
                || draftContract.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            String message = service.acceptDomiciliationRequestAdmin(id,draftContract);
            return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
        }else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\": \"Error: Only PDF or DOC files are allowed\"}");
        }
    }


    @PostMapping("/domiciliation-requests/add-patente/{id}")
    public ResponseEntity<String> addPatente(@RequestParam("patente") MultipartFile patente,
                                                        @PathVariable String id) throws DomiciliationRequestNotFoundException, IOException {
        if (patente != null && (patente.getContentType().equals("application/pdf")
                || patente.getContentType().equals("application/msword"))
                || patente.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            String message = service.addPatenteFileToDomiciliation(id,patente);
            return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
        }else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\": \"Error: Only PDF or DOC files are allowed\"}");
        }
    }

    @PostMapping("/domiciliation-requests/add-contract/{id}")
    public ResponseEntity<String> addContract(@RequestParam("contract") MultipartFile contract,
                                        @PathVariable String id) throws DomiciliationRequestNotFoundException, IOException {
        if (contract != null && (contract.getContentType().equals("application/pdf")
                || contract.getContentType().equals("application/msword"))
                || contract.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            String message = service.addContractFileToDomiciliation(id,contract);
            return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
        }else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\": \"Error: Only PDF or DOC files are allowed\"}");
        }
    }

    @PostMapping("/domiciliation-requests/add-existence-declaration/{id}")
    public ResponseEntity<String> addExistenceDeclaration(@RequestParam("ed") MultipartFile ed,
                                         @PathVariable String id) throws DomiciliationRequestNotFoundException, IOException {
        if (ed != null && (ed.getContentType().equals("application/pdf")
                || ed.getContentType().equals("application/msword"))
                || ed.getContentType().equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) {
            String message = service.addExistenceDeclaration(id,ed);
            return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
        }else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\": \"Error: Only PDF or DOC files are allowed\"}");
        }
    }



    @GetMapping("/response-admin/{id}")
    public ResponseEntity<ResponseDomiAdminDTO> getResponseAdminById(@PathVariable String id) throws ResponseAdminNotFoundException {
        return ResponseEntity.ok().body(service.getResponseDomiAdminById(id));
    }

    @PostMapping("/domiciliation-requests/response-admin/reject/{id}")
    public ResponseEntity<String> rejectDomiciliationRequest(@PathVariable String id) throws DomiciliationRequestNotFoundException {
            String message = service.rejectDomiciliationRequestAdmin(id);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @PostMapping("/blog-categories")
    public BlogCategoryDTO addBlogCategory(@RequestBody @Valid BlogCategoryRequest blogCategoryRequest){
        return service.addBlogCategory(blogCategoryRequest);
    }

    @GetMapping("/blog-categories/{id}")
    public ResponseEntity<BlogCategoryDTO> findBlogCategoryById(@PathVariable String id) throws BlogCategoryNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getBlogCategoryById(id));
    }

    @GetMapping("/blog-categories")
    public ResponseEntity<List<BlogCategoryDTO>> findAllBlogCategories() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogCategories());
    }

    @PutMapping("/blog-categories/{id}")
    public ResponseEntity<BlogCategoryDTO> updateBlogCategory(@RequestBody BlogCategoryRequest blogCategoryRequest, @PathVariable String id) throws BlogCategoryNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.updateBlogCategory(blogCategoryRequest, id));
    }

    @DeleteMapping("/blog-categories/{id}")
    public ResponseEntity<String> deleteBlogCategorie(@PathVariable String id) throws BlogCategoryNotFoundException {
        service.deleteBlogCategory(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog category deleted successfully\"}");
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
        if (image != null && (image.getContentType().equals("image/jpeg")
                ||  image.getContentType().equals("image/png")
                ||  image.getContentType().equals("image/bmp"))){
            return ResponseEntity.ok(service.updateBlog(blogRequest,id,image));
        }else{
            throw new RequeteInvalideException("Error: Only images files are allowed");
        }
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

    @DeleteMapping("/blogs/{id}")
    public ResponseEntity<String> deleteBlog(@PathVariable String id) throws BlogNotFoundException {
        service.deleteBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog deleted successfully\"}");
    }

    @PostMapping("/faqs")
    public FaqDTO addFaq(@RequestBody @Valid FaqRequest faqRequest){
        return service.addFaq(faqRequest);
    }

    @GetMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> findFaqById(@PathVariable String id) throws FaqNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getFaqById(id));
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDTO>> findAllFaqs() {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllFaqs());
    }

    @PutMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> updateFaq(@RequestBody FaqRequest faqRequest, @PathVariable String id) throws FaqNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.updateFaq(faqRequest, id));
    }

    @DeleteMapping("/faqs/{id}")
    public ResponseEntity<String> deleteFaq(@PathVariable String id) throws FaqNotFoundException {
        service.deleteFaq(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Faq deleted successfully\"}");
    }

    @GetMapping("/blogs-admin")
    public ResponseEntity<List<BlogDTO>> findAllAdminAuthenticatedBlogs() throws UserNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllBlogsByAuthenticatedAdmin());
    }

    @DeleteMapping("/delete/{email}")
    public ResponseEntity<String> deleteUser(@PathVariable String email) throws UserNotFoundException {
        service.deleteAccount(email);
        return ResponseEntity.ok().body("{\"message\": \"User has been deleted successfully\"}");
    }

    @GetMapping("/domiciliation-request/client-response/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findClientResponse(@PathVariable String id) throws DomiciliationRequestNotFoundException {
        return ResponseEntity.ok().body(service.getDomiciliationRequestById(id));
    }

    @PutMapping("/domiciliation-request/deadline/change-price/{id}")
    public ResponseEntity<String> updateDomiciliationPrice(@PathVariable String id, @RequestBody @Valid UpdateNetPayableRequest updateNetPayableRequest) throws DomiciliationRequestNotFoundException {
        return ResponseEntity.ok().body("{\"message\":\"" + service.updateNetPayable(id,updateNetPayableRequest) + "\"}");
    }

    @PostMapping("/rooms")
    public RoomDTO addRoom(@RequestBody RoomRequest roomRequest){
        RoomDTO roomDTO = reservationService.addRoom(roomRequest);
        reservationService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");        return roomDTO;
    }

    @PutMapping("/rooms/{id}")
    public RoomDTO updateRoom(@PathVariable String id,@RequestBody RoomRequest roomRequest) throws RoomNotFoundException {
        RoomDTO roomDTO = reservationService.updateRoom(id,roomRequest);
        reservationService.exportRoomsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/rooms.csv");
        return roomDTO;
    }

    @GetMapping("/rooms")
    public List<RoomDTO> getAllRooms(){
        return reservationService.getAllRooms();
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<RoomDTO> getRoomById(@PathVariable String id) throws RoomNotFoundException {
        return ResponseEntity.ok().body(reservationService.getRoomById(id));
    }

    @DeleteMapping("/rooms/{id}")
    public ResponseEntity<String> deleteRoom(@PathVariable String id) throws RoomNotFoundException {
        reservationService.deleteRoom(id);
        return ResponseEntity.ok().body("{\"message\":\"Room deleted successfully\"}");
    }

    @PostMapping("/deadlines-filter")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesBetweenTwoDates(@RequestBody DeadlineFilterRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesBetweenTwoDates(request)));
    }

    @GetMapping("/deadlines")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesBetweenTwoWeeks() {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesBetweenTwoDatesFixed()));
    }

    @GetMapping("/client-deadlines/{id}")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesByClient(@PathVariable String id) throws UserNotFoundException {
        return ResponseEntity.status(HttpStatus.OK).body((deadlineService.getDeadlinesOfClientById(id)));
    }

    @GetMapping("/domiciliations-documents")
    public List<DomiciliationRequestDTO> findAllDomiciliationDocuments(){
        return service.findAllDomiciliationDocuments();
    }

    @GetMapping("/reservation/accept/{id}")
    public ResponseEntity<String> acceptReservation(@PathVariable String id) throws ReservationNotFoundException {
        String message = reservationService.acceptReservation(id);
        reservationService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/reservation/reject/{id}")
    public ResponseEntity<String> rejectReservation(@PathVariable String id) throws ReservationNotFoundException {
        String message = reservationService.rejectReservation(id);
        reservationService.exportReservationsToCSV("C:/Users/ouert/Desktop/DomiAffaire-master/room-recommendation-system/data/reservations.csv");
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/reservations")
    public List<ReservationDTO> findAll(){
        return reservationService.getAllReservations();
    }

    @GetMapping("/reservations/{id}")
    public ResponseEntity<ReservationDTO> getReservationById(@PathVariable String id) throws ReservationNotFoundException {
        return ResponseEntity.ok().body(reservationService.getReservationById(id));
    }

    @GetMapping("/reporting/packs")
    public List<PackCountDTO> getPackCounts() {
        return service.getPackCounts();
    }

    @GetMapping("/reporting/capitaux")
    public List<CapitalSocialDTO> getCapitalSocialDistribution() {
        return service.getCapitalSocialDistribution();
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
