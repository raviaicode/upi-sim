package io.neocore.upisim.transfer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TxnRepository extends JpaRepository<Txn, UUID> {

    Optional<Txn> findByClientRef(UUID clientRef);

    @Query("""
        SELECT t FROM Txn t
        WHERE t.fromVpa IN :handles OR t.toVpa IN :handles
        ORDER BY t.createdAt DESC
    """)
    Page<Txn> findHistory(@Param("handles") java.util.Collection<String> handles, Pageable pageable);
}
