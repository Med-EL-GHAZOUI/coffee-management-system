package com.cafe.tables;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Formula;

import java.util.UUID;

@Entity
@Table(name = "cafe_tables")
@Getter
@Setter
public class CafeTable {
    @Id
    @GeneratedValue
    private UUID id;
    private String tableNumber;
    private String area;
    private int capacity = 4;
    @Enumerated(EnumType.STRING)
    private TableStatus status = TableStatus.AVAILABLE;
    private boolean archived;
    /** Occupée mais plus rien à encaisser : le serveur doit confirmer que la table est vide. */
    @Formula("(status = 'OCCUPIED' and not exists (select 1 from orders o where o.table_id = id "
            + "and o.status not in ('COMPLETED', 'CANCELLED') and o.payment_status <> 'PAID'))")
    private boolean awaitingClear;
    @Version
    private long version;
}
