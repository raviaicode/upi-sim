package io.neocore.upisim.transfer;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public class TransferDtos {

    public record TransferRequest(
            @NotNull UUID clientRef,
            @NotBlank String toVpa,
            @Positive long amountMinor,
            @Size(max = 200) String note
    ) {}

    public record TransferResponse(
            UUID txnId,
            String status,
            String fromVpa,
            String toVpa,
            long amountMinor,
            Instant completedAt
    ) {
        public static TransferResponse from(Txn t) {
            return new TransferResponse(t.getId(), t.getStatus().name(), t.getFromVpa(),
                    t.getToVpa(), t.getAmountMinor(), t.getCompletedAt());
        }
    }

    private TransferDtos() {}
}
