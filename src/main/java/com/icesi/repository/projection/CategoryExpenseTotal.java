package com.icesi.repository.projection;

import java.math.BigDecimal;

public interface CategoryExpenseTotal {

    Long getCategoryId();

    String getCategoryName();

    BigDecimal getTotal();
}
