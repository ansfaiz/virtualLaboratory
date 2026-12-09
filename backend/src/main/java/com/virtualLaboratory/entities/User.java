package com.virtualLaboratory.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false)
    private String username;
    private String fullName;
    private String password;
    @Column(unique = true)
    private String email;
    @Enumerated(EnumType.STRING)
    private Role role;
    private boolean active;
    private Integer tokenVersion = 0;

    public int currentTokenVersion() {
        return tokenVersion != null ? tokenVersion : 0;
    }

    public void incrementTokenVersion() {
        this.tokenVersion = currentTokenVersion() + 1;
    }

    public enum Role{
        ADMIN,
        STUDENT,
        TEACHER,
        Deen,
        Coordinator
    }

}
