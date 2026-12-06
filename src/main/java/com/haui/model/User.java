package com.haui.model;

import io.quarkus.security.jpa.Password;
import io.quarkus.security.jpa.PasswordType;
import io.quarkus.security.jpa.Roles;
import io.quarkus.security.jpa.UserDefinition;
import io.quarkus.security.jpa.Username;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@UserDefinition
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Username
    @Column(length = 100, unique = true)
    @NotBlank(message = "Tên đăng nhập không được để trống")
    public String username;

    @Column(length = 100, unique = true, nullable = false)
    @Email(message = "Email không hợp lệ", regexp = "^[a-zA-Z0-9_!#$%&'*+/=?`{|}~^.-]+@[a-zA-Z0-9.-]+$")
    @NotBlank(message = "Email không được để trống")
    public String email;

    @Password(value = PasswordType.MCF)
    @Column(length = 255)
    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
    public String password;

    @Column(name = "full_name", length = 100, nullable = false)
    @NotBlank(message = "Họ và tên không được để trống")
    public String fullName;

    @Column(length = 255)
    public String address;

    @Column(length = 15, unique = true)
    @Pattern(regexp = "^$|^[0-9]{10,15}$", message = "Số điện thoại không hợp lệ")
    public String phone;

    @Column(length = 1000)
    public String avatar;

    @ManyToOne
    @JoinColumn(name = "role_id")
    public Role role;

    //Role cho admin
    @Roles
    public String getRoleName() {
        return role != null ? role.name : "USER";
    }

    @Column(name = "created_date")
    public LocalDateTime createdDate;

     @OneToOne(mappedBy = "user")
     public Cart cart;

    @PrePersist
    public void defaults() {
        if (createdDate == null) {
            createdDate = LocalDateTime.now();
        }
    }
}