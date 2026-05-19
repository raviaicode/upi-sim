package io.neocore.upisim.auth;

import io.neocore.upisim.common.ApiException;
import io.neocore.upisim.common.JwtService;
import io.neocore.upisim.vpa.Vpa;
import io.neocore.upisim.vpa.VpaRepository;
import io.neocore.upisim.wallet.Wallet;
import io.neocore.upisim.wallet.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepo;
    private final WalletRepository walletRepo;
    private final VpaRepository vpaRepo;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {
        if (userRepo.existsByEmail(req.email())) throw ApiException.conflict("Email already registered");
        if (userRepo.existsByPhone(req.phone())) throw ApiException.conflict("Phone already registered");

        var user = userRepo.save(User.builder()
                .name(req.name())
                .email(req.email().toLowerCase())
                .phone(req.phone())
                .passwordHash(encoder.encode(req.password()))
                .build());

        walletRepo.save(Wallet.builder().userId(user.getId()).balanceMinor(0L).currency("INR").build());

        String handle = defaultHandle(req.email());
        if (vpaRepo.existsByHandle(handle)) handle = handle + "-" + user.getId();
        vpaRepo.save(Vpa.builder().userId(user.getId()).handle(handle).isPrimary(true).build());

        return new AuthDtos.AuthResponse(jwt.issue(user.getId(), user.getEmail()),
                user.getId(), user.getName(), user.getEmail(), handle);
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        var user = userRepo.findByEmail(req.email().toLowerCase())
                .orElseThrow(() -> ApiException.unauthorized("Invalid credentials"));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid credentials");
        }
        String primaryVpa = vpaRepo.findPrimaryByUserId(user.getId()).map(Vpa::getHandle).orElse(null);
        return new AuthDtos.AuthResponse(jwt.issue(user.getId(), user.getEmail()),
                user.getId(), user.getName(), user.getEmail(), primaryVpa);
    }

    private String defaultHandle(String email) {
        String local = email.toLowerCase().split("@")[0].replaceAll("[^a-z0-9]", "");
        return local + "@neocore";
    }
}
