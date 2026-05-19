package io.neocore.upisim.vpa;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "vpa")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Vpa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, unique = true)
    private String handle;

    @Column(name = "is_primary", nullable = false)
    private boolean isPrimary;
}
