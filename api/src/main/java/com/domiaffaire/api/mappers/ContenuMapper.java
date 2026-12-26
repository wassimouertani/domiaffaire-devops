package com.domiaffaire.api.mappers;

import com.domiaffaire.api.dto.BlogCategoryDTO;
import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.FaqDTO;
import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.entities.Faq;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

/** Conversions des contenus publiés : blogs, catégories, questions fréquentes. */
@Component
public class ContenuMapper {
    public BlogDTO fromBlogToBlogDTO(Blog blog) {
        BlogDTO dto = new BlogDTO();
        BeanUtils.copyProperties(blog, dto);
        return dto;
    }

    public BlogCategoryDTO fromBlogCategoryToBlogCategoryDTO(BlogCategory blogCategory) {
        BlogCategoryDTO dto = new BlogCategoryDTO();
        BeanUtils.copyProperties(blogCategory, dto);
        return dto;
    }

    public FaqDTO fromFaqToFaqDTO(Faq faq) {
        FaqDTO dto = new FaqDTO();
        BeanUtils.copyProperties(faq, dto);
        return dto;
    }
}
