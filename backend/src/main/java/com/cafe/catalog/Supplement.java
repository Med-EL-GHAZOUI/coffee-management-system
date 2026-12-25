package com.cafe.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "supplements")
@Getter
@Setter
public class Supplement {
    @Id
    @GeneratedValue
    private UUID id;
    private String name;
    private BigDecimal price;
    private boolean active = true;
}
