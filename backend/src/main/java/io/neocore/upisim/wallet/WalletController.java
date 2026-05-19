package io.neocore.upisim.wallet;

import io.neocore.upisim.common.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    public Map<String, Object> me() {
        var w = walletService.getByUserId(CurrentUser.id());
        return Map.of("balanceMinor", w.getBalanceMinor(), "currency", w.getCurrency());
    }

    public record TopupRequest(long amountMinor) {}

    @PostMapping("/topup")
    public Map<String, Object> topup(@RequestBody TopupRequest req) {
        var w = walletService.topup(CurrentUser.id(), req.amountMinor());
        return Map.of("balanceMinor", w.getBalanceMinor(), "currency", w.getCurrency());
    }
}
