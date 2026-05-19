package io.neocore.upisim.transfer;

import io.neocore.upisim.common.CurrentUser;
import io.neocore.upisim.vpa.Vpa;
import io.neocore.upisim.vpa.VpaRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;
    private final TxnRepository txnRepo;
    private final VpaRepository vpaRepo;

    @PostMapping("/transfer")
    public TransferDtos.TransferResponse transfer(@Valid @RequestBody TransferDtos.TransferRequest req) {
        var txn = transferService.transfer(CurrentUser.id(), req);
        return TransferDtos.TransferResponse.from(txn);
    }

    @GetMapping("/transactions")
    public List<Map<String, Object>> history(@RequestParam(defaultValue = "20") int limit) {
        List<String> handles = vpaRepo.findAllByUserId(CurrentUser.id()).stream().map(Vpa::getHandle).toList();
        if (handles.isEmpty()) return List.of();
        var page = txnRepo.findHistory(handles,
                PageRequest.of(0, Math.min(limit, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return page.getContent().stream()
                .map(t -> Map.<String, Object>of(
                        "id", t.getId(),
                        "fromVpa", t.getFromVpa(),
                        "toVpa", t.getToVpa(),
                        "amountMinor", t.getAmountMinor(),
                        "status", t.getStatus().name(),
                        "note", t.getNote() == null ? "" : t.getNote(),
                        "createdAt", t.getCreatedAt()))
                .toList();
    }
}
