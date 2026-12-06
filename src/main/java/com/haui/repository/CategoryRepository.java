package com.haui.repository;

import com.haui.model.Category;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class CategoryRepository implements PanacheRepositoryBase<Category, Integer> {

    public List<Category> findAllOrdered() {
        return listAll(Sort.by("displayOrder").ascending().and("id").ascending());
    }

    public List<Category> findAllActiveOrdered() {
        return list("(isActive IS NULL OR isActive = true) ORDER BY COALESCE(displayOrder, 0) ASC, id ASC");
    }

    public Category findBySlug(String slug) {
        return find("slug", slug).firstResult();
    }

    public Category findBySlugOrName(String value) {
        return find("slug = ?1 or name = ?1", value).firstResult();
    }

    public boolean existsByNameIgnoreCaseExcludingId(String name, Integer excludeId) {
        if (name == null) return false;
        if (excludeId == null) {
            return count("LOWER(name) = ?1", name.trim().toLowerCase()) > 0;
        }
        return count("LOWER(name) = ?1 AND id <> ?2", name.trim().toLowerCase(), excludeId) > 0;
    }

    public boolean existsBySlugIgnoreCaseExcludingId(String slug, Integer excludeId) {
        if (slug == null) return false;
        if (excludeId == null) {
            return count("LOWER(slug) = ?1", slug.trim().toLowerCase()) > 0;
        }
        return count("LOWER(slug) = ?1 AND id <> ?2", slug.trim().toLowerCase(), excludeId) > 0;
    }
}
