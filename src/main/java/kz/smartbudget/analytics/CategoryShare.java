package kz.smartbudget.analytics;

import java.math.BigDecimal;
import kz.smartbudget.model.Category;

public record CategoryShare(Category category, BigDecimal totalKzt, BigDecimal percent) {
}
