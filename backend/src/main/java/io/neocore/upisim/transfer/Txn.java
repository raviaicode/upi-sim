package io.neocore.upisim.transfer;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "txn")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Txn {

    @Id
    private UUID id;

    @Column(name = "client_ref", nullable = false, unique = true)
    private UUID clientRef;

    @Column(name = "from_vpa", nullable = false)
    private String fromVpa;

    @Column(name = "to_vpa", nullable = false)
    private String toVpa;

    @Column(name = "amount_minor", nullable = false)
    private Long amountMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TxnStatus status;

    private String note;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}
