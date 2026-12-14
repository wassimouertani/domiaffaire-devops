package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.BlogRequest;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.Fichiers;
import com.domiaffaire.api.services.BlogCategorieService;
import com.domiaffaire.api.services.BlogService;
import com.domiaffaire.api.services.BlogUtilisateurService;
import com.domiaffaire.api.services.FaqService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import com.domiaffaire.api.dto.BlogCategoryDTO;
import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.FaqDTO;
import com.domiaffaire.api.entities.Blog;
import java.util.List;
import java.util.Set;

/** Comptable : blogs, blogs enregistrés ou archivés et questions fréquentes. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/accountants")
public class AccountantBlogController {
    private final ControleProprietaire controle;
    private final BlogCategorieService blogCategorieService;
    private final BlogService blogService;
    private final BlogUtilisateurService blogUtilisateurService;
    private final FaqService faqService;

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogs());
    }

    @PostMapping("/blogs")
    public ResponseEntity<BlogDTO> addBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@RequestPart("image") MultipartFile image) throws IOException, ExceptionMetier {
        Fichiers.exigerImage(image);
        return ResponseEntity.ok(blogService.addBlog(blogRequest,image));
    }

    @PutMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> updateBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@PathVariable String id
            ,@RequestPart("image") MultipartFile image) throws IOException, ExceptionMetier {
        if (!controle.blogEcritParMoi(id)) {
            throw new AccesRefuseException();
        }
        Fichiers.exigerImage(image);
        return ResponseEntity.ok(blogService.updateBlog(blogRequest,id,image));
    }

    @GetMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> findBlogById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getBlogById(id));
    }

    @GetMapping("/blogs/category/{id}")
    public ResponseEntity<List<BlogDTO>> findAllBlogsByCategory(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogsByCategory(id));
    }

    @DeleteMapping("/blogs/{id}")
    public ResponseEntity<String> deleteBlog(@PathVariable String id) throws ExceptionMetier {
        if (!controle.blogEcritParMoi(id)) {
            throw new AccesRefuseException();
        }
        blogService.deleteBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog deleted successfully\"}");
    }

    @GetMapping("/faqs/{id}")
    public ResponseEntity<FaqDTO> findFaqById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(faqService.getFaqById(id));
    }

    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDTO>> findAllFaqs() {
        return ResponseEntity.status(HttpStatus.OK).body(faqService.getAllFaqs());
    }

    @GetMapping("/blogs-accountant")
    public ResponseEntity<List<BlogDTO>> findAllAccountantAuthenticatedBlogs() throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogsByAuthenticatedAccountant());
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

    @GetMapping("/blog-categories")
    public ResponseEntity<List<BlogCategoryDTO>> findAllBlogCategories() {
        return ResponseEntity.status(HttpStatus.OK).body(blogCategorieService.getAllBlogCategories());
    }

    @GetMapping("/blogs/archive/{id}")
    public ResponseEntity<String> archiverBlog(@PathVariable String id) throws ExceptionMetier {
        String message = blogUtilisateurService.archiveBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\""+message+"\"}");
    }

    @GetMapping("/blogs/unarchive/{id}")
    public ResponseEntity<String> desarchiverBlog(@PathVariable String id) throws ExceptionMetier {
        String message = blogUtilisateurService.desarchiveBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\""+message+"\"}");
    }

    @GetMapping("/blogs-archived")
    public ResponseEntity<Set<BlogDTO>> findAllBlogsArchivedByAdmin() throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogUtilisateurService.getAllBlogsArchivedByUser());
    }
}
