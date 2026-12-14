package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.BlogRequest;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.exceptions.BlogCategoryNotFoundException;
import com.domiaffaire.api.exceptions.BlogNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.ContenuMapper;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.FileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Blogs : écriture par l'administration ou un comptable, lecture par tous. */
@Service
@RequiredArgsConstructor
public class BlogService {
    static final String NOT_FOUND = "Blog not found";

    private final BlogRepository blogRepository;
    private final BlogCategoryRepository blogCategoryRepository;
    private final FileRepository fileRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final ContenuMapper mapper;

    private List<BlogDTO> versDto(List<Blog> blogs) {
        return blogs.stream().map(mapper::fromBlogToBlogDTO).toList();
    }

    private Blog trouver(String id) throws BlogNotFoundException {
        return blogRepository.findById(id).orElseThrow(() -> new BlogNotFoundException(NOT_FOUND));
    }

    /** Catégorie demandée, ou « Default » si aucune n'est donnée. */
    private BlogCategory categorie(String id) throws BlogCategoryNotFoundException {
        if (id == null) {
            return blogCategoryRepository.findByName(BlogCategorieService.PAR_DEFAUT).orElseThrow();
        }
        return blogCategoryRepository.findById(id)
                .orElseThrow(() -> new BlogCategoryNotFoundException(BlogCategorieService.NOT_FOUND));
    }

    private BlogDTO remplirEtEnregistrer(Blog blog, BlogRequest request, BlogCategory categorie, MultipartFile image)
            throws IOException {
        blog.setTitle(request.getTitle());
        blog.setContent(request.getContent());
        blog.setCategory(categorie);
        blog.setImage(fileRepository.save(Fichiers.depuis(image)));
        blogRepository.save(blog);
        return mapper.fromBlogToBlogDTO(blog);
    }

    public BlogDTO addBlog(BlogRequest blogRequest, MultipartFile image)
            throws UserNotFoundException, IOException, BlogCategoryNotFoundException {
        BlogCategory categorie = categorie(blogRequest.getCategory());
        Blog blog = new Blog();
        blog.setCreatedBy(utilisateurConnecte.get());
        return remplirEtEnregistrer(blog, blogRequest, categorie, image);
    }

    public BlogDTO updateBlog(BlogRequest blogRequest, String id, MultipartFile image)
            throws BlogNotFoundException, IOException, BlogCategoryNotFoundException {
        Blog blog = trouver(id);
        return remplirEtEnregistrer(blog, blogRequest, categorie(blogRequest.getCategory()), image);
    }

    public BlogDTO getBlogById(String id) throws BlogNotFoundException {
        return mapper.fromBlogToBlogDTO(trouver(id));
    }

    public void deleteBlog(String id) throws BlogNotFoundException {
        blogRepository.delete(trouver(id));
    }

    public List<BlogDTO> getAllBlogs() {
        return versDto(blogRepository.findAllByOrderByCreatedAtDesc());
    }

    public List<BlogDTO> getAllBlogsNotArchived() {
        return versDto(blogRepository.findAllByIsArchivedFalseOrderByCreatedAtDesc());
    }

    public List<BlogDTO> getAllBlogsByCategory(String id) throws BlogCategoryNotFoundException {
        BlogCategory categorie = blogCategoryRepository.findById(id)
                .orElseThrow(() -> new BlogCategoryNotFoundException("Category not found"));
        return versDto(blogRepository.findAllByCategoryIsAndIsArchivedFalse(categorie));
    }

    /** Blogs non archivés écrits par l'utilisateur connecté (administrateur ou comptable). */
    public List<BlogDTO> getAllBlogsByAuthenticatedAdmin() throws UserNotFoundException {
        return versDto(blogRepository.findAllByCreatedByAndIsArchivedFalseOrderByCreatedAtDesc(utilisateurConnecte.get()));
    }

    public List<BlogDTO> getAllBlogsByAuthenticatedAccountant() throws UserNotFoundException {
        return getAllBlogsByAuthenticatedAdmin();
    }
}
