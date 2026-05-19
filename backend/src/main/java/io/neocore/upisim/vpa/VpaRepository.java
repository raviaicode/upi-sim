package io.neocore.upisim.vpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VpaRepository extends JpaRepository<Vpa, Long> {

    Optional<Vpa> findByHandle(String handle);

    boolean existsByHandle(String handle);

    List<Vpa> findAllByUserId(Long userId);

    @Query("SELECT v FROM Vpa v WHERE v.userId = :userId AND v.isPrimary = true")
    Optional<Vpa> findPrimaryByUserId(@Param("userId") Long userId);
}
