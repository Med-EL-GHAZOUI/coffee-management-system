package com.cafe.reports;

import com.cafe.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** Toutes les journées sont découpées à l'heure du café, pas en UTC. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReportService {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public record Summary(LocalDate from, LocalDate to, BigDecimal revenue, long orders, BigDecimal averageBasket,
                          BigDecimal expenses, BigDecimal costOfGoods, BigDecimal estimatedProfit) {
    }

    public record Dashboard(Summary today, BigDecimal previousDayRevenue, long ordersInProgress,
                            long occupiedTables, long availableTables, long lowStock,
                            List<Map<String, Object>> topProducts, List<Map<String, Object>> lastSevenDays) {
    }

    public Dashboard dashboard() {
        LocalDate today = LocalDate.now(clock);
        return new Dashboard(summary(today, today), revenue(today.minusDays(1), today.minusDays(1)),
                count("select count(*) from orders where status not in ('COMPLETED','CANCELLED')"),
                count("select count(*) from cafe_tables where not archived and status = 'OCCUPIED'"),
                count("select count(*) from cafe_tables where not archived and status = 'AVAILABLE'"),
                count("select count(*) from ingredients where current_quantity <= minimum_quantity"),
                topProducts(today, today, 5), daily(today.minusDays(6), today));
    }

    public Summary summary(LocalDate from, LocalDate to) {
        check(from, to);
        BigDecimal revenue = revenue(from, to);
        long orders = jdbc.queryForObject("select count(*) from orders where payment_status = 'PAID' "
                + "and created_at >= ? and created_at < ?", Long.class, start(from), end(to));
        BigDecimal paidTotal = jdbc.queryForObject("select coalesce(sum(total_amount), 0) from orders "
                        + "where payment_status = 'PAID' and created_at >= ? and created_at < ?",
                BigDecimal.class, start(from), end(to));
        BigDecimal expenses = jdbc.queryForObject("select coalesce(sum(amount), 0) from expenses "
                + "where expense_date between ? and ?", BigDecimal.class, Date.valueOf(from), Date.valueOf(to));
        BigDecimal cost = jdbc.queryForObject("select coalesce(sum(i.quantity * p.purchase_price), 0) "
                        + "from order_items i join orders o on o.id = i.order_id "
                        + "join products p on p.id = i.product_id "
                        + "where o.payment_status = 'PAID' and o.created_at >= ? and o.created_at < ?",
                BigDecimal.class, start(from), end(to)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal average = orders == 0 ? BigDecimal.ZERO
                : paidTotal.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP);
        return new Summary(from, to, revenue, orders, average, expenses, cost,
                revenue.subtract(cost).subtract(expenses));
    }

    public List<Map<String, Object>> daily(LocalDate from, LocalDate to) {
        check(from, to);
        return jdbc.queryForList("select to_char(d, 'YYYY-MM-DD') as day, coalesce(sum(p.amount), 0) as revenue "
                        + "from generate_series(?::date, ?::date, interval '1 day') d "
                        + "left join payments p on (p.paid_at at time zone ?)::date = d::date "
                        + "and p.status <> 'CANCELLED' "
                        + "group by d order by d",
                Date.valueOf(from), Date.valueOf(to), clock.getZone().getId());
    }

    public List<Map<String, Object>> topProducts(LocalDate from, LocalDate to, int limit) {
        check(from, to);
        return jdbc.queryForList("select i.product_name as name, c.name as category, sum(i.quantity) as quantity, "
                        + "sum(i.subtotal) as amount from order_items i join orders o on o.id = i.order_id "
                        + "join products p on p.id = i.product_id join categories c on c.id = p.category_id "
                        + "where o.payment_status = 'PAID' and o.created_at >= ? and o.created_at < ? "
                        + "group by i.product_name, c.name order by quantity desc, amount desc limit ?",
                start(from), end(to), limit);
    }

    public List<Map<String, Object>> consumption(LocalDate from, LocalDate to) {
        check(from, to);
        return jdbc.queryForList("select g.name, g.unit, -sum(m.quantity) as quantity from stock_movements m "
                        + "join ingredients g on g.id = m.ingredient_id where m.movement_type = 'SALE' "
                        + "and m.created_at >= ? and m.created_at < ? group by g.name, g.unit order by g.name",
                start(from), end(to));
    }

    private BigDecimal revenue(LocalDate from, LocalDate to) {
        return jdbc.queryForObject("select coalesce(sum(amount), 0) from payments where status <> 'CANCELLED' "
                        + "and paid_at >= ? and paid_at < ?",
                BigDecimal.class, start(from), end(to));
    }

    private long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    private OffsetDateTime start(LocalDate day) {
        return day.atStartOfDay(clock.getZone()).toOffsetDateTime();
    }

    private OffsetDateTime end(LocalDate day) {
        return start(day.plusDays(1));
    }

    private static void check(LocalDate from, LocalDate to) {
        if (from.isAfter(to) || from.plusYears(2).isBefore(to)) {
            throw ApiException.badRequest("Période invalide (2 ans maximum)");
        }
    }
}
