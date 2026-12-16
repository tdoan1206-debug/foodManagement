package com.foodmanagement.ai;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Whitelisted, bounded view of currently sellable menu candidates. */
public record AIMenuContext(List<Item> items, LocalDateTime referenceTime) {
    public AIMenuContext {
        items = List.copyOf(items);
    }

    public record Item(long foodId, String name, String category, String description,
                       BigDecimal unitPrice, String promotionName, BigDecimal promotionPercent,
                       BigDecimal estimatedUnitPrice) { }
}
