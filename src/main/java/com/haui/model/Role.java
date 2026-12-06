package com.haui.model;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "`name`", length = 20, nullable = false)
    public String name;

    @Column(name = "description", columnDefinition = "TEXT")
    public String description;

     @OneToMany(mappedBy = "role")
     public List<User> users;
}