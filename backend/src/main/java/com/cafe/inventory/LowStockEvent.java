package com.cafe.inventory;

import java.math.BigDecimal;
import java.util.UUID;

public record LowStockEvent(UUID ingredientId, String name, BigDecimal quantity, String unit) {
}
