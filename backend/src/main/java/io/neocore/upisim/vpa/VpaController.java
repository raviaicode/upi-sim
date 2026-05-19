package io.neocore.upisim.vpa;

import io.neocore.upisim.auth.User;
import io.neocore.upisim.auth.UserRepository;
import io.neocore.upisim.common.ApiException;
import io.neocore.upisim.common.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/vpa")
@RequiredArgsConstructor
public class VpaController {

    private final VpaRepository vpaRepo;
    private final UserRepository userRepo;

    @GetMapping
    public List<Map<String, Object>> mine() {
        return vpaRepo.findAllByUserId(CurrentUser.id()).stream()
                .map(v -> Map.<String, Object>of("handle", v.getHandle(), "primary", v.isPrimary()))
                .toList();
    }

    public record CreateVpaRequest(String handle) {}

    @PostMapping
    public Map<String, Object> create(@RequestBody CreateVpaRequest req) {
        String handle = req.handle() == null ? "" : req.handle().trim().toLowerCase();
        if (!handle.matches("^[a-z0-9._-]{3,30}@[a-z0-9]{2,15}$")) {
            throw ApiException.badRequest("Handle must look like name@neocore");
        }
        if (vpaRepo.existsByHandle(handle)) throw ApiException.conflict("VPA already taken");

        var saved = vpaRepo.save(Vpa.builder()
                .userId(CurrentUser.id())
                .handle(handle)
                .isPrimary(false)
                .build());
        return Map.of("handle", saved.getHandle(), "primary", saved.isPrimary());
    }

    @GetMapping("/resolve/{handle}")
    public Map<String, Object> resolve(@PathVariable String handle) {
        var vpa = vpaRepo.findByHandle(handle).orElseThrow(() -> ApiException.notFound("VPA not found"));
        String name = userRepo.findById(vpa.getUserId()).map(User::getName).orElse("Unknown");
        return Map.of("handle", vpa.getHandle(), "name", name);
    }
}
