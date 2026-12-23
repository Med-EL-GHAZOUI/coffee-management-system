package com.cafe.tables;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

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
    @Version
    private long version;
}
