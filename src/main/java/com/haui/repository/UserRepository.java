package com.haui.repository;

import com.haui.model.User;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class UserRepository implements PanacheRepositoryBase<User, Integer> {

    public User findByUsername(String username) {
        return find("username", username).firstResult();
    }

    public User findByEmail(String email) {
        return find("email", email).firstResult();
    }

    public Optional<User> findByUsernameOrEmail(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        return find("username = ?1 or email = ?1", identifier).firstResultOptional();
    }

    public boolean existsByEmail(String email) {
        return count("email", email) > 0;
    }

    public boolean existsByUsername(String username) {
        return count("username", username) > 0;
    }

    public boolean existsByPhone(String phone) {
        return phone != null && !phone.isBlank() && count("phone", phone) > 0;
    }

    public boolean existsByPhoneAndIdNot(String phone, Integer id) {
        return phone != null && !phone.isBlank() && count("phone = ?1 and id != ?2", phone, id) > 0;
    }
}
