package io.neocore.upisim.wallet;

import io.neocore.upisim.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepo;

    public Wallet getByUserId(Long userId) {
        return walletRepo.findByUserId(userId).orElseThrow(() -> ApiException.notFound("Wallet not found"));
    }

    @Transactional
    public Wallet topup(Long userId, long amountMinor) {
        if (amountMinor <= 0) throw ApiException.badRequest("Amount must be positive");
        if (amountMinor > 100_000_00L) throw ApiException.badRequest("Topup limited to ₹100,000 in demo");
        var wallet = walletRepo.lockByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("Wallet not found"));
        wallet.setBalanceMinor(wallet.getBalanceMinor() + amountMinor);
        return walletRepo.save(wallet);
    }
}
