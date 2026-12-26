package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.BlogCategoryDTO;
import com.domiaffaire.api.dto.BlogCategoryRequest;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.exceptions.BlogCategoryNotFoundException;
import com.domiaffaire.api.mappers.ContenuMapper;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.BlogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Catégories des blogs. */
@Service
@RequiredArgsConstructor
public class BlogCategorieService {
    static final String NOT_FOUND = "Blog category not found";
    static final String PAR_DEFAUT = "Default";

    private final BlogCategoryRepository blogCategoryRepository;
    private final BlogRepository blogRepository;
    private final ContenuMapper mapper;

    private BlogCategory trouver(String id) throws BlogCategoryNotFoundException {
        return blogCategoryRepository.findById(id).orElseThrow(() -> new BlogCategoryNotFoundException(NOT_FOUND));
    }

    public BlogCategoryDTO addBlogCategory(BlogCategoryRequest request) {
        BlogCategory categorie = new BlogCategory();
        categorie.setName(request.getName());
        blogCategoryRepository.save(categorie);
        return mapper.fromBlogCategoryToBlogCategoryDTO(categorie);
    }

    public BlogCategoryDTO getBlogCategoryById(String id) throws BlogCategoryNotFoundException {
        return mapper.fromBlogCategoryToBlogCategoryDTO(trouver(id));
    }

    public List<BlogCategoryDTO> getAllBlogCategories() {
        return blogCategoryRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(mapper::fromBlogCategoryToBlogCategoryDTO).toList();
    }

    public BlogCategoryDTO updateBlogCategory(BlogCategoryRequest request, String id) throws BlogCategoryNotFoundException {
        trouver(id);
        BlogCategory categorie = new BlogCategory();
        categorie.setId(id);
        categorie.setName(request.getName());
        blogCategoryRepository.save(categorie);
        return mapper.fromBlogCategoryToBlogCategoryDTO(categorie);
    }

    /** Les blogs de la catégorie supprimée sont rangés dans la catégorie « Default ». */
    public void deleteBlogCategory(String id) throws BlogCategoryNotFoundException {
        BlogCategory categorie = trouver(id);
        List<Blog> blogs = blogRepository.findAllByCategoryIsAndIsArchivedFalse(categorie);
        if (!blogs.isEmpty()) {
            BlogCategory parDefaut = blogCategoryRepository.findByName(PAR_DEFAUT).orElseThrow();
            for (Blog blog : blogs) {
                blog.setCategory(parDefaut);
                blogRepository.save(blog);
            }
        }
        blogCategoryRepository.delete(categorie);
    }
}
