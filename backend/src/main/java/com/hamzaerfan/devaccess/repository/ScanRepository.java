
package com.hamzaerfan.devaccess.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hamzaerfan.devaccess.entity.Scan;

public interface ScanRepository extends JpaRepository<Scan, Long> {

    List<Scan> findAllByUserIdOrderByScannedAtDesc(Long userId);

    Optional<Scan> findByIdAndUserId(Long id, Long userId);
}
