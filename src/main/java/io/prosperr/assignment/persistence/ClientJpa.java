package io.prosperr.assignment.persistence;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ClientJpa extends JpaRepository<ClientEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClientEntity c where c.id = :id")
    Optional<ClientEntity> findForUpdate(String id);

    List<ClientEntity> findAllByOrderByNameAsc();

    @Query(value = "select exists (select 1 from assignments where client_id = :id)"
            + " or exists (select 1 from tickets where client_id = :id)", nativeQuery = true)
    boolean hasHistory(String id);

    @Modifying
    @Query(value = "delete from members where client_id = :id", nativeQuery = true)
    void deleteMembers(String id);
}
