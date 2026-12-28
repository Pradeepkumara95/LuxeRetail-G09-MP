package com.luxeretail.order.repository;

import com.luxeretail.order.model.FlashOrder;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<FlashOrder, Long> {

    @Query("SELECT o FROM FlashOrder o WHERE (o.deleted IS NULL OR o.deleted = false) "
            + "AND UPPER(o.status) <> 'CANCELLED' ORDER BY o.createdAt DESC, o.id DESC")
    List<FlashOrder> findActiveOrdersNewestFirst();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM FlashOrder o WHERE o.id = :id")
    Optional<FlashOrder> findByIdForUpdate(@Param("id") Long id);

    Optional<FlashOrder> findByClientRequestId(String clientRequestId);
}
