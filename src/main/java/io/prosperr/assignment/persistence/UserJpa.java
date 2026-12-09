package io.prosperr.assignment.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface UserJpa extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByAgentId(String agentId);

    List<UserEntity> findAllByOrderByNameAsc();


    @Query(value = "select exists (select 1 from ticket_notes where user_id = :id)"
            + " or exists (select 1 from handover_requests where decided_by = :id)", nativeQuery = true)
    boolean hasHistory(long id);

    @Modifying
    @Query(value = "delete from notifications where user_id = :id", nativeQuery = true)
    void deleteNotifications(long id);
}
