package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.Fichiers;
import com.domiaffaire.api.services.BlogCategorieService;
import com.domiaffaire.api.services.BlogService;
import com.domiaffaire.api.services.BlogUtilisateurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/** Administration : catégories, blogs et blogs archivés. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminBlogController {
    private final BlogCategorieService blogCategorieService;
    private final BlogService blogService;
    private final BlogUtilisateurService blogUtilisateurService;

    @PostMapping("/blog-categories")
    public BlogCategoryDTO addBlogCategory(@RequestBody @Valid BlogCategoryRequest blogCategoryRequest){
        return blogCategorieService.addBlogCategory(blogCategoryRequest);
    }

    @GetMapping("/blog-categories/{id}")
    public ResponseEntity<BlogCategoryDTO> findBlogCategoryById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogCategorieService.getBlogCategoryById(id));
    }

    @GetMapping("/blog-categories")
    public ResponseEntity<List<BlogCategoryDTO>> findAllBlogCategories() {
        return ResponseEntity.status(HttpStatus.OK).body(blogCategorieService.getAllBlogCategories());
    }

    @PutMapping("/blog-categories/{id}")
    public ResponseEntity<BlogCategoryDTO> updateBlogCategory(@RequestBody BlogCategoryRequest blogCategoryRequest, @PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogCategorieService.updateBlogCategory(blogCategoryRequest, id));
    }

    @DeleteMapping("/blog-categories/{id}")
    public ResponseEntity<String> deleteBlogCategorie(@PathVariable String id) throws ExceptionMetier {
        blogCategorieService.deleteBlogCategory(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog category deleted successfully\"}");
    }

    @PostMapping("/blogs")
    public ResponseEntity<BlogDTO> addBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@RequestPart("image") MultipartFile image) throws IOException, ExceptionMetier {
        Fichiers.exigerImage(image);
        return ResponseEntity.ok(blogService.addBlog(blogRequest,image));
    }

    @GetMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> findBlogById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getBlogById(id));
    }

    @GetMapping("/blogs")
    public ResponseEntity<List<BlogDTO>> findAllBlogs() {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogs());
    }

    @PutMapping("/blogs/{id}")
    public ResponseEntity<BlogDTO> updateBlog(@RequestPart("blog") @Valid BlogRequest blogRequest
            ,@PathVariable String id
            ,@RequestPart("image") MultipartFile image) throws IOException, ExceptionMetier {
        Fichiers.exigerImage(image);
        return ResponseEntity.ok(blogService.updateBlog(blogRequest,id,image));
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

    @DeleteMapping("/blogs/{id}")
    public ResponseEntity<String> deleteBlog(@PathVariable String id) throws ExceptionMetier {
        blogService.deleteBlog(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"Blog deleted successfully\"}");
    }

    @GetMapping("/blogs-admin")
    public ResponseEntity<List<BlogDTO>> findAllAdminAuthenticatedBlogs() throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(blogService.getAllBlogsByAuthenticatedAdmin());
    }
}
