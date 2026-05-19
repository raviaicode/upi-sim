package io.neocore.upisim.transfer;

import io.neocore.upisim.common.ApiException;
import io.neocore.upisim.vpa.Vpa;
import io.neocore.upisim.vpa.VpaRepository;
import io.neocore.upisim.wallet.Wallet;
import io.neocore.upisim.wallet.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final TxnRepository txnRepo;
    private final LedgerRepository ledgerRepo;
    private final WalletRepository walletRepo;
    private final VpaRepository vpaRepo;

    @Transactional
    public Txn transfer(Long fromUserId, TransferDtos.TransferRequest req) {
        // 1. Idempotency — same clientRef returns the existing txn
        var existing = txnRepo.findByClientRef(req.clientRef());
        if (existing.isPresent()) return existing.get();

        // 2. Resolve VPAs
        var fromVpa = vpaRepo.findPrimaryByUserId(fromUserId)
                .orElseThrow(() -> ApiException.badRequest("Sender has no primary VPA"));
        var toVpa = vpaRepo.findByHandle(req.toVpa().toLowerCase())
                .orElseThrow(() -> ApiException.notFound("Beneficiary VPA not found"));
        if (fromVpa.getUserId().equals(toVpa.getUserId())) {
            throw ApiException.badRequest("Cannot send to yourself");
        }

        // 3. Lock wallets in deterministic order to prevent deadlocks
        Wallet fromWallet = lockOrdered(fromVpa, toVpa, true);
        Wallet toWallet   = lockOrdered(fromVpa, toVpa, false);

        // 4. Validate balance
        if (fromWallet.getBalanceMinor() < req.amountMinor()) {
            throw ApiException.badRequest("Insufficient balance");
        }

        // 5. Create txn + 2 ledger entries (debit + credit). Same amount on both sides.
        Txn txn;
        try {
            txn = txnRepo.save(Txn.builder()
                    .id(UUID.randomUUID())
                    .clientRef(req.clientRef())
                    .fromVpa(fromVpa.getHandle())
                    .toVpa(toVpa.getHandle())
                    .amountMinor(req.amountMinor())
                    .currency("INR")
                    .status(TxnStatus.PENDING)
                    .note(req.note())
                    .build());
        } catch (DataIntegrityViolationException dup) {
            // A concurrent request beat us on the unique clientRef — return the winner.
            return txnRepo.findByClientRef(req.clientRef())
                    .orElseThrow(() -> ApiException.conflict("Duplicate clientRef"));
        }

        fromWallet.setBalanceMinor(fromWallet.getBalanceMinor() - req.amountMinor());
        toWallet.setBalanceMinor(toWallet.getBalanceMinor() + req.amountMinor());
        walletRepo.save(fromWallet);
        walletRepo.save(toWallet);

        ledgerRepo.save(LedgerEntry.builder()
                .txnId(txn.getId())
                .walletId(fromWallet.getId())
                .direction(Direction.DEBIT)
                .amountMinor(req.amountMinor())
                .balanceAfterMinor(fromWallet.getBalanceMinor())
                .build());
        ledgerRepo.save(LedgerEntry.builder()
                .txnId(txn.getId())
                .walletId(toWallet.getId())
                .direction(Direction.CREDIT)
                .amountMinor(req.amountMinor())
                .balanceAfterMinor(toWallet.getBalanceMinor())
                .build());

        txn.setStatus(TxnStatus.SUCCESS);
        txn.setCompletedAt(Instant.now());
        return txn;
    }

    // Lock the lower userId first, then the higher one — deadlock-free regardless of transfer direction.
    private Wallet lockOrdered(Vpa from, Vpa to, boolean returnFrom) {
        long lo = Math.min(from.getUserId(), to.getUserId());
        long hi = Math.max(from.getUserId(), to.getUserId());
        Wallet first  = walletRepo.lockByUserId(lo).orElseThrow(() -> ApiException.notFound("Wallet missing for user " + lo));
        Wallet second = walletRepo.lockByUserId(hi).orElseThrow(() -> ApiException.notFound("Wallet missing for user " + hi));
        boolean fromIsLo = from.getUserId() == lo;
        if (returnFrom) return fromIsLo ? first : second;
        return fromIsLo ? second : first;
    }
}
