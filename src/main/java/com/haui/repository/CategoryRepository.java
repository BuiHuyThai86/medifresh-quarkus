package com.haui.repository;

import com.haui.model.Category;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class CategoryRepository implements PanacheRepositoryBase<Category, Integer> {

    public List<Category> findAllOrdered() {
        return listAll(Sort.by("id").ascending());
    }

    public Category findBySlug(String slug) {
        return find("slug", slug).firstResult();
    }

    public Category findBySlugOrName(String value) {
        return find("slug = ?1 or name = ?1", value).firstResult();
    }
}
