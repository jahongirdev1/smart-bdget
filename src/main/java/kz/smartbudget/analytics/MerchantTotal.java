package kz.smartbudget.analytics;

import java.math.BigDecimal;

public record MerchantTotal(String merchant, BigDecimal totalKzt, long transactionCount) {
}
