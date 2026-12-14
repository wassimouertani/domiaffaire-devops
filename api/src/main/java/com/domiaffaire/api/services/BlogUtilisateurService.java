package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.BlogAlreadyExistsException;
import com.domiaffaire.api.exceptions.BlogDoesNotExistException;
import com.domiaffaire.api.exceptions.BlogNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.ContenuMapper;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Blogs archivés (administration, comptables) et blogs enregistrés (clients). */
@Service
@RequiredArgsConstructor
@Slf4j
public class BlogUtilisateurService {
    private static final String BLOG_NOT_FOUND = "Blog not found exception";

    private final BlogRepository blogRepository;
    private final UserRepository userRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final ContenuMapper mapper;

    private Blog trouver(String id) throws BlogNotFoundException {
        return blogRepository.findById(id).orElseThrow(() -> new BlogNotFoundException(BLOG_NOT_FOUND));
    }

    /** Archiver retire le blog des blogs enregistrés de tous les utilisateurs. */
    public String archiveBlog(String id) throws BlogNotFoundException, UserNotFoundException {
        User user = utilisateurConnecte.get();
        Blog blog = trouver(id);
        List<User> users = userRepository.findAll();
        users.forEach(u -> u.getSavedBlogs().remove(blog));
        blog.setArchived(true);
        user.getArchivedBlogs().add(blog);
        userRepository.saveAll(users);
        userRepository.save(user);
        blogRepository.save(blog);
        return "Blog archived successfully";
    }

    public String desarchiveBlog(String id) throws BlogNotFoundException, UserNotFoundException {
        User user = utilisateurConnecte.get();
        Blog blog = trouver(id);
        blog.setArchived(false);
        user.getArchivedBlogs().remove(blog);
        blogRepository.save(blog);
        userRepository.save(user);
        return "Blog unarchived successfully";
    }

    public Set<BlogDTO> getAllBlogsArchivedByUser() throws UserNotFoundException {
        return utilisateurConnecte.get().getArchivedBlogs().stream()
                .map(mapper::fromBlogToBlogDTO)
                .collect(Collectors.toSet());
    }

    public List<Blog> saveBlogForClient(String id) throws BlogNotFoundException, UserNotFoundException, BlogAlreadyExistsException {
        User user = utilisateurConnecte.get();
        Blog blog = trouver(id);
        if (user.getSavedBlogs().contains(blog)) {
            throw new BlogAlreadyExistsException("Blog already exist");
        }
        user.getSavedBlogs().add(blog);
        userRepository.save(user);
        log.info("Saved Blogs size : {}", user.getSavedBlogs().size());
        return user.getSavedBlogs();
    }

    public BlogDTO unsaveBlogForClient(String id) throws BlogNotFoundException, UserNotFoundException, BlogDoesNotExistException {
        User user = utilisateurConnecte.get();
        Blog blog = trouver(id);
        if (!user.getSavedBlogs().contains(blog)) {
            throw new BlogDoesNotExistException("Blog does not exist in tour saved blogs");
        }
        user.getSavedBlogs().remove(blog);
        userRepository.save(user);
        log.info("Saved Blogs size : {}", user.getSavedBlogs().size());
        return mapper.fromBlogToBlogDTO(blog);
    }

    public List<BlogDTO> getAllSavedBlogsByClient() throws UserNotFoundException {
        List<BlogDTO> blogs = utilisateurConnecte.get().getSavedBlogs().stream().map(mapper::fromBlogToBlogDTO).toList();
        log.info("Size of saved blogs : {}", blogs.size());
        return blogs;
    }
}
