package com.haui.service;

import com.haui.model.Role;
import com.haui.model.User;
import com.haui.repository.RoleRepository;
import com.haui.repository.UserRepository;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class UserService {

    @Inject
    UserRepository userRepository;

    @Inject
    RoleRepository roleRepository;

    public User getCurrentUser(SecurityIdentity identity) {
        if (identity == null || identity.isAnonymous()) {
            return null;
        }
        String principal = identity.getPrincipal().getName();
        return userRepository.findByUsernameOrEmail(principal).orElse(null);
    }

    public List<User> getAllUsers() {
        return userRepository.listAll();
    }

    public User getUserById(Integer id) {
        if (id == null) {
            return null;
        }
        return userRepository.findById(id);
    }

    public User getUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public boolean checkEmailExists(String email) {
        return userRepository.existsByEmail(email);
    }

    public boolean checkUsernameExists(String username) {
        return userRepository.existsByUsername(username);
    }

    public Role getRoleById(Integer roleId) {
        if (roleId == null) {
            return null;
        }
        return roleRepository.findById(roleId);
    }

    public Role getOrCreateUserRole(String roleName) {
        Role role = roleRepository.findByName(roleName);
        if (role == null) {
            role = new Role();
            role.name = roleName;
            roleRepository.persist(role);
        }
        return role;
    }

    @Transactional
    public User saveUser(User user) {
        if (user.id == null) {
            userRepository.persist(user);
            return user;
        }
        return userRepository.getEntityManager().merge(user);
    }

    @Transactional
    public String registerUser(String username, String fullName, String email, String rawPassword, String confirmPassword, String phone, String address) {
        if (username == null || username.isBlank()
                || fullName == null || fullName.isBlank()
                || email == null || email.isBlank()
                || rawPassword == null || rawPassword.isBlank()) {
            return "Vui lòng điền đầy đủ thông tin bắt buộc.";
        }
        if (rawPassword.length() < 6) {
            return "Mật khẩu phải có ít nhất 6 ký tự.";
        }
        if (confirmPassword != null && !rawPassword.equals(confirmPassword)) {
            return "Mật khẩu xác nhận không khớp.";
        }
        if (userRepository.existsByUsername(username.trim())) {
            return "Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác.";
        }
        if (userRepository.existsByEmail(email.trim())) {
            return "Email này đã được đăng ký tài khoản.";
        }
        if (phone != null && !phone.isBlank() && userRepository.existsByPhone(phone.trim())) {
            return "Số điện thoại này đã được sử dụng cho tài khoản khác.";
        }

        User newUser = new User();
        newUser.username = username.trim();
        newUser.fullName = fullName.trim();
        newUser.email = email.trim();
        newUser.password = BcryptUtil.bcryptHash(rawPassword);
        newUser.phone = phone != null ? phone.trim() : null;
        newUser.address = address != null ? address.trim() : null;
        newUser.role = getOrCreateUserRole("USER");
        newUser.avatar = "default.png";
        userRepository.persist(newUser);
        return null;
    }

    @Transactional
    public String updateProfile(Integer userId, String fullName, String phone, String address) {
        User user = userRepository.findById(userId);
        if (user == null) {
            return "Không tìm thấy tài khoản.";
        }
        if (fullName == null || fullName.isBlank()) {
            return "Họ và tên không được để trống.";
        }
        if (phone != null && !phone.isBlank()) {
            String trimmedPhone = phone.trim();
            if (!trimmedPhone.matches("^[0-9]{10,15}$")) {
                return "Số điện thoại phải gồm từ 10 đến 15 chữ số.";
            }
            if (userRepository.existsByPhoneAndIdNot(trimmedPhone, userId)) {
                return "Số điện thoại đã thuộc về tài khoản khác.";
            }
            user.phone = trimmedPhone;
        }
        user.fullName = fullName.trim();
        user.address = address != null ? address.trim() : user.address;
        return null;
    }

    @Transactional
    public String changePassword(Integer userId, String currentPassword, String newPassword, String confirmPassword) {
        User user = userRepository.findById(userId);
        if (user == null) {
            return "Không tìm thấy tài khoản.";
        }
        if (currentPassword == null || !BcryptUtil.matches(currentPassword, user.password)) {
            return "Mật khẩu hiện tại không chính xác.";
        }
        if (newPassword == null || newPassword.length() < 6) {
            return "Mật khẩu mới phải có ít nhất 6 ký tự.";
        }
        if (!newPassword.equals(confirmPassword)) {
            return "Mật khẩu xác nhận không khớp.";
        }
        user.password = BcryptUtil.bcryptHash(newPassword);
        return null;
    }

    @Transactional
    public boolean deleteUserById(Integer id) {
        if (id == null) {
            return false;
        }
        return userRepository.deleteById(id);
    }
}
