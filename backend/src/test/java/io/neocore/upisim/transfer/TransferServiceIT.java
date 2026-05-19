package io.neocore.upisim.transfer;

import io.neocore.upisim.auth.AuthDtos;
import io.neocore.upisim.auth.AuthService;
import io.neocore.upisim.vpa.VpaRepository;
import io.neocore.upisim.wallet.WalletRepository;
import io.neocore.upisim.wallet.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class TransferServiceIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("upisim")
            .withUsername("upisim")
            .withPassword("upisim");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry reg) {
        reg.add("spring.datasource.url", postgres::getJdbcUrl);
        reg.add("spring.datasource.username", postgres::getUsername);
        reg.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired AuthService authService;
    @Autowired TransferService transferService;
    @Autowired WalletService walletService;
    @Autowired WalletRepository walletRepo;
    @Autowired VpaRepository vpaRepo;
    @Autowired LedgerRepository ledgerRepo;
    @Autowired TxnRepository txnRepo;

    private record Pair(Long aliceId, String aliceVpa, Long bobId, String bobVpa) {}

    private Pair seed() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var alice = authService.register(new AuthDtos.RegisterRequest(
                "Alice", "alice" + suffix + "@example.com", "9" + suffix.substring(0, 9), "password123"));
        var bob = authService.register(new AuthDtos.RegisterRequest(
                "Bob",   "bob" + suffix + "@example.com",   "8" + suffix.substring(0, 9), "password123"));
        return new Pair(alice.userId(), alice.primaryVpa(), bob.userId(), bob.primaryVpa());
    }

    @Test
    void transfer_movesMoneyAndWritesBalancedLedger() {
        Pair p = seed();
        walletService.topup(p.aliceId(), 100_00L);

        var txn = transferService.transfer(p.aliceId(),
                new TransferDtos.TransferRequest(UUID.randomUUID(), p.bobVpa(), 60_00L, "lunch"));

        assertThat(txn.getStatus()).isEqualTo(TxnStatus.SUCCESS);
        assertThat(walletRepo.findByUserId(p.aliceId()).orElseThrow().getBalanceMinor()).isEqualTo(40_00L);
        assertThat(walletRepo.findByUserId(p.bobId()).orElseThrow().getBalanceMinor()).isEqualTo(60_00L);

        var entries = ledgerRepo.findAllByTxnId(txn.getId());
        assertThat(entries).hasSize(2);
        long debit  = entries.stream().filter(e -> e.getDirection() == Direction.DEBIT).mapToLong(LedgerEntry::getAmountMinor).sum();
        long credit = entries.stream().filter(e -> e.getDirection() == Direction.CREDIT).mapToLong(LedgerEntry::getAmountMinor).sum();
        assertThat(debit).isEqualTo(credit).isEqualTo(60_00L);
    }

    @Test
    void transfer_isIdempotentOnRetry() {
        Pair p = seed();
        walletService.topup(p.aliceId(), 100_00L);
        UUID ref = UUID.randomUUID();
        var req = new TransferDtos.TransferRequest(ref, p.bobVpa(), 30_00L, "same ref");

        var t1 = transferService.transfer(p.aliceId(), req);
        var t2 = transferService.transfer(p.aliceId(), req);

        assertThat(t1.getId()).isEqualTo(t2.getId());
        assertThat(walletRepo.findByUserId(p.aliceId()).orElseThrow().getBalanceMinor()).isEqualTo(70_00L);
        assertThat(walletRepo.findByUserId(p.bobId()).orElseThrow().getBalanceMinor()).isEqualTo(30_00L);
    }

    @Test
    void transfer_rejectsInsufficientBalance() {
        Pair p = seed();
        walletService.topup(p.aliceId(), 10_00L);
        var req = new TransferDtos.TransferRequest(UUID.randomUUID(), p.bobVpa(), 50_00L, "no money");
        assertThat(catchThrowable(() -> transferService.transfer(p.aliceId(), req)))
                .hasMessageContaining("Insufficient");
    }

    @Test
    void concurrentTransfers_doNotOverdraw() throws Exception {
        Pair p = seed();
        walletService.topup(p.aliceId(), 100_00L);

        int threads = 10;
        long perTxn = 20_00L;  // 10 * 20 = 200, but Alice only has 100 → 5 should succeed
        var pool = Executors.newFixedThreadPool(threads);
        var done = new CountDownLatch(threads);
        var success = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    transferService.transfer(p.aliceId(),
                            new TransferDtos.TransferRequest(UUID.randomUUID(), p.bobVpa(), perTxn, "race"));
                    success.incrementAndGet();
                } catch (Exception ignored) {
                } finally {
                    done.countDown();
                }
            });
        }
        done.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        long aliceBal = walletRepo.findByUserId(p.aliceId()).orElseThrow().getBalanceMinor();
        long bobBal   = walletRepo.findByUserId(p.bobId()).orElseThrow().getBalanceMinor();
        assertThat(aliceBal).isGreaterThanOrEqualTo(0L);
        assertThat(aliceBal + bobBal).isEqualTo(100_00L);  // conservation: total money unchanged
        assertThat(success.get()).isEqualTo(5);
    }

    private static Throwable catchThrowable(Runnable r) {
        try { r.run(); return null; } catch (Throwable t) { return t; }
    }
}
