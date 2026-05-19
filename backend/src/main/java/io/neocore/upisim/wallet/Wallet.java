package io.neocore.upisim.wallet;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "wallet")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "balance_minor", nullable = false)
    private Long balanceMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Version
    private Long version;
}
