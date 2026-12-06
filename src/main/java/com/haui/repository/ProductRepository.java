package com.haui.repository;

import com.haui.model.Product;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class ProductRepository implements PanacheRepositoryBase<Product, Integer> {

    public List<Product> searchByKeyword(String keyword) {
        String pattern = "%" + keyword.toLowerCase() + "%";
        return list("LOWER(name) LIKE ?1 OR LOWER(shortDesc) LIKE ?1", pattern);
    }

    public List<Product> findByCategoryId(Integer categoryId) {
        return list("category.id", categoryId);
    }

    public long countByCategoryId(Integer categoryId) {
        return count("category.id", categoryId);
    }

    public long countExpiringBefore(Date date) {
        return count("expireDate <= ?1", date);
    }

    public List<Product> findAlertProducts(Date expireThreshold) {
        return list("(expireDate <= ?1) OR (quantity <= 10)", expireThreshold);
    }

    public Map<Integer, Long> countGroupedByCategory() {
        List<Object[]> rows = getEntityManager()
                .createQuery("SELECT p.category.id, COUNT(p) FROM Product p WHERE p.category IS NOT NULL GROUP BY p.category.id", Object[].class)
                .getResultList();
        Map<Integer, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put((Integer) row[0], (Long) row[1]);
        }
        return counts;
    }
}
