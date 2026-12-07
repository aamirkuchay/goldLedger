package com.ledger.repository;

import com.ledger.dto.ShopSummary;
import com.ledger.entity.LedgerEntry;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;


@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @Query("select e from LedgerEntry e left join fetch e.product " +
            "where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate " +
            "order by e.entryDate asc, e.id asc")
    List<LedgerEntry> findLedger(@Param("shopId") Long shopId,
                                 @Param("fromDate") LocalDate fromDate,
                                 @Param("toDate") LocalDate toDate);

    @Query("select e from LedgerEntry e join fetch e.shop left join fetch e.product where e.id = :id")
    Optional<LedgerEntry> findDetail(@Param("id") Long id);

    /** billed - received for everything before the date (may be null). */
    @Query("select sum(e.subtotal - e.paymentReceived) from LedgerEntry e " +
            "where e.shop.id = :shopId and e.entryDate < :before")
    BigDecimal openingBalance(@Param("shopId") Long shopId, @Param("before") LocalDate before);

    /** [shopId, totalBilled, totalReceived] */
    @Query("select e.shop.id, sum(e.subtotal), sum(e.paymentReceived) from LedgerEntry e group by e.shop.id")
    List<Object[]> totalsPerShop();

    /** [shopId, totalCut] for the shops list */
    @Query("select e.shop.id, sum(e.personalCut) from LedgerEntry e group by e.shop.id")
    List<Object[]> totalCutPerShop();




    /** One page of a shop's ledger inside the date range */
    @Query(value = "select e from LedgerEntry e left join fetch e.product " +
            "where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate",
            countQuery = "select count(e) from LedgerEntry e " +
                    "where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate")
    Page<LedgerEntry> findLedgerPage(@Param("shopId") Long shopId,
                                     @Param("fromDate") LocalDate fromDate,
                                     @Param("toDate") LocalDate toDate,
                                     Pageable pageable);

//    /** [billed, received, cut] for the whole period (not just one page) */
//    @Query("select coalesce(sum(e.subtotal), 0), coalesce(sum(e.paymentReceived), 0), " +
//            "coalesce(sum(e.personalCut * e.pieceQuantity), 0) " +
//            "from LedgerEntry e where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate")
//    List<Object[]> periodTotals(@Param("shopId") Long shopId,
//                                @Param("fromDate") LocalDate fromDate,
//                                @Param("toDate") LocalDate toDate);

    /** billed - received of the first :limit entries of the period (those before the current page) */
    @Query(value = "select coalesce(sum(t.subtotal - t.payment_received), 0) from (" +
            "select subtotal, payment_received from ledger_entries " +
            "where shop_id = :shopId and entry_date between :fromDate and :toDate " +
            "order by entry_date asc, id asc limit :limit) t",
            nativeQuery = true)
    BigDecimal netOfFirst(@Param("shopId") Long shopId,
                          @Param("fromDate") LocalDate fromDate,
                          @Param("toDate") LocalDate toDate,
                          @Param("limit") int limit);















//    /** [totalBilled, totalReceived, totalCut, entryCount] inside the date range, all shops */
//    @Query("select coalesce(sum(e.subtotal), 0), coalesce(sum(e.paymentReceived), 0), " +
//            "coalesce(sum(e.personalCut * e.pieceQuantity), 0), count(e) " +
//            "from LedgerEntry e where e.entryDate between :fromDate and :toDate")
//    List<Object[]> summaryBetween(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

//    /** [shopId, billed, received, cut] per shop inside the date range */
//    @Query("select e.shop.id, sum(e.subtotal), sum(e.paymentReceived), sum(e.personalCut * e.pieceQuantity) " +
//            "from LedgerEntry e where e.entryDate between :fromDate and :toDate " +
//            "group by e.shop.id")
//    List<Object[]> shopTotalsBetween(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

    /** [shopId, billed - received] of everything BEFORE the date, per shop */
    @Query("select e.shop.id, sum(e.subtotal - e.paymentReceived) from LedgerEntry e " +
            "where e.entryDate < :before group by e.shop.id")
    List<Object[]> shopNetBefore(@Param("before") LocalDate before);






//    =======================REPORT QUERY==================================================


    /** Report search: one page of entries. pattern is already lower-case, like '%noor%' */
    @Query(value = "select e from LedgerEntry e join fetch e.shop left join fetch e.product " +
            "where lower(e.shop.name) like :pattern " +
            "and e.entryDate between :fromDate and :toDate " +
            "order by e.shop.name asc, e.entryDate asc, e.id asc",
            countQuery = "select count(e) from LedgerEntry e " +
                    "where lower(e.shop.name) like :pattern " +
                    "and e.entryDate between :fromDate and :toDate")
    Page<LedgerEntry> searchReport(@Param("pattern") String pattern,
                                   @Param("fromDate") LocalDate fromDate,
                                   @Param("toDate") LocalDate toDate,
                                   Pageable pageable);

    /** Report totals for the whole search: [billed, received, cut, shopCount] */
    @Query("select coalesce(sum(e.subtotal), 0), coalesce(sum(e.paymentReceived), 0), " +
            "coalesce(sum(e.personalCut), 0), count(distinct e.shop.id) " +
            "from LedgerEntry e " +
            "where lower(e.shop.name) like :pattern " +
            "and e.entryDate between :fromDate and :toDate")
    List<Object[]> reportTotals(@Param("pattern") String pattern,
                                @Param("fromDate") LocalDate fromDate,
                                @Param("toDate") LocalDate toDate);


//    /** All shops matching the search, each with its own subtotals + entry count. */

    @Query("""
    select new com.ledger.dto.ShopSummary(
        s.id, s.name, s.address, s.openingPending,
        coalesce(sum(e.subtotal), 0),
        coalesce(sum(e.paymentReceived), 0),
        coalesce(sum(e.personalCut), 0),
        count(e)
    )
    from LedgerEntry e join e.shop s
    where lower(s.name) like :pattern and e.entryDate between :from and :to
    group by s.id, s.name, s.address, s.openingPending
    order by s.name
""")
    List<ShopSummary> listShops(@Param("pattern") String pattern,
                                @Param("from") LocalDate from,
                                @Param("to") LocalDate to);

    /** One page of entries for a single shop. */
    @Query(value = "select e from LedgerEntry e join fetch e.shop left join fetch e.product " +
            "where e.shop.id = :shopId " +
            "and e.entryDate between :fromDate and :toDate " +
            "order by e.entryDate asc, e.id asc",
            countQuery = "select count(e) from LedgerEntry e " +
                    "where e.shop.id = :shopId " +
                    "and e.entryDate between :fromDate and :toDate")
    Page<LedgerEntry> searchShopEntries(@Param("shopId") Long shopId,
                                        @Param("fromDate") LocalDate fromDate,
                                        @Param("toDate") LocalDate toDate,
                                        Pageable pageable);

    @Query("""
    select coalesce(sum(e.subtotal), 0) - coalesce(sum(e.paymentReceived), 0)
    from LedgerEntry e
    where e.shop.id = :shopId
      and e.entryDate between :from and :to
      and ( e.entryDate < (select e2.entryDate from LedgerEntry e2 where e2.id = :boundaryId)
            or (e.entryDate = (select e2.entryDate from LedgerEntry e2 where e2.id = :boundaryId)
                and e.id < :boundaryId) )
""")
    BigDecimal sumNetBefore(@Param("shopId") Long shopId,
                            @Param("from") LocalDate from,
                            @Param("to") LocalDate to,
                            @Param("boundaryId") Long boundaryId);

    @Query("""
    select coalesce(sum(e.subtotal), 0) - coalesce(sum(e.paymentReceived), 0)
    from LedgerEntry e
    where e.shop.id = :shopId and e.entryDate between :from and :to
""")
    BigDecimal sumNetForShop(@Param("shopId") Long shopId,
                             @Param("from") LocalDate from,
                             @Param("to") LocalDate to);

    @Query("select s.openingPending from Shop s where s.id = :id")
    BigDecimal findOpeningPendingByShopId(@Param("id") Long id);





    //---------------------------------------------------------------------

    /** [shopId, totalOrderedPieces, totalReceivedPieces] */
    @Query("select e.shop.id, sum(e.pieceQuantity), sum(e.piecesReceived) from LedgerEntry e group by e.shop.id")
    List<Object[]> pieceTotalsPerShop();


    /** [billed, received, cut, orderedPieces, receivedPieces] for the whole period */
    @Query("select coalesce(sum(e.subtotal), 0), coalesce(sum(e.paymentReceived), 0), " +
            "coalesce(sum(e.personalCut), 0), " +
            "coalesce(sum(e.pieceQuantity), 0), coalesce(sum(e.piecesReceived), 0) " +
            "from LedgerEntry e where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate")
    List<Object[]> periodTotals(@Param("shopId") Long shopId,
                                @Param("fromDate") LocalDate fromDate,
                                @Param("toDate") LocalDate toDate);


    /** [billed, received, cut, entryCount, orderedPieces, receivedPieces] */
    @Query("select coalesce(sum(e.subtotal), 0), coalesce(sum(e.paymentReceived), 0), " +
            "coalesce(sum(e.personalCut * e.pieceQuantity), 0), count(e), " +
            "coalesce(sum(e.pieceQuantity), 0), coalesce(sum(e.piecesReceived), 0) " +
            "from LedgerEntry e where e.entryDate between :fromDate and :toDate")
    List<Object[]> summaryBetween(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);


    /** [shopId, billed, received, cut, orderedPieces, receivedPieces] */
    @Query("select e.shop.id, sum(e.subtotal), sum(e.paymentReceived), sum(e.personalCut * e.pieceQuantity), " +
            "sum(e.pieceQuantity), sum(e.piecesReceived) " +
            "from LedgerEntry e where e.entryDate between :fromDate and :toDate group by e.shop.id")
    List<Object[]> shopTotalsBetween(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

    /** Value of pending pieces for the whole period of one shop */
    @Query("select coalesce(sum(e.ratePerPiece * (e.pieceQuantity - e.piecesReceived)), 0) " +
            "from LedgerEntry e where e.shop.id = :shopId and e.entryDate between :fromDate and :toDate")
    BigDecimal pendingValueForPeriod(@Param("shopId") Long shopId,
                                     @Param("fromDate") LocalDate fromDate,
                                     @Param("toDate") LocalDate toDate);





    /** [productId, orderedPieces, receivedPieces] inside the date range, per inventory item */
    @Query("select e.product.id, sum(e.pieceQuantity), sum(e.piecesReceived) " +
            "from LedgerEntry e where e.product.id is not null " +
            "and e.entryDate between :fromDate and :toDate group by e.product.id")
    List<Object[]> productPieceTotalsBetween(@Param("fromDate") LocalDate fromDate,
                                             @Param("toDate") LocalDate toDate);
}
