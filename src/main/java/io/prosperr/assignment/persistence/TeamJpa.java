package io.prosperr.assignment.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TeamJpa extends JpaRepository<TeamEntity, Long> {

    List<TeamEntity> findAllByOrderByNameAsc();

    Optional<TeamEntity> findByNameIgnoreCase(String name);
}
