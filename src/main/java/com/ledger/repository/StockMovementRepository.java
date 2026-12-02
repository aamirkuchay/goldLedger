package com.ledger.repository;

import com.ledger.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {



    /** productId = null means all items. Range is [fromTime, toTime). */
    @Query(value = "select m from StockMovement m join fetch m.product " +
            "where (:productId is null or m.product.id = :productId) " +
            "and m.createdAt >= :fromTime and m.createdAt < :toTime " +
            "order by m.createdAt desc, m.id desc",
            countQuery = "select count(m) from StockMovement m " +
                    "where (:productId is null or m.product.id = :productId) " +
                    "and m.createdAt >= :fromTime and m.createdAt < :toTime")
    Page<StockMovement> search(@Param("productId") Long productId,
                               @Param("fromTime") LocalDateTime fromTime,
                               @Param("toTime") LocalDateTime toTime,
                               Pageable pageable);
}