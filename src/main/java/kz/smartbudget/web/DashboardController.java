package kz.smartbudget.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import kz.smartbudget.analytics.CategoryShare;
import kz.smartbudget.analytics.DashboardSummary;
import kz.smartbudget.analytics.SpendingAggregator;
import kz.smartbudget.repo.TransactionRepository;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1_000);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private final TransactionRepository transactionRepository;
    private final SpendingAggregator spendingAggregator;
    private final MessageSource messageSource;

    public DashboardController(TransactionRepository transactionRepository, SpendingAggregator spendingAggregator,
                               MessageSource messageSource) {
        this.transactionRepository = transactionRepository;
        this.spendingAggregator = spendingAggregator;
        this.messageSource = messageSource;
    }

    @GetMapping("/")
    public String showDashboard(Locale locale, Model model) {
        DashboardSummary summary = spendingAggregator.summarize(transactionRepository.findAll());
        model.addAttribute("page", buildPage(summary, locale));
        return "dashboard";
    }

    private DashboardPage buildPage(DashboardSummary summary, Locale locale) {
        BigDecimal ceiling = AxisScale.niceCeiling(summary.monthlyTotals().values().stream()
                .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
        DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMM yy", locale);
        NumberFormat wholeNumbers = NumberFormat.getIntegerInstance(locale);
        List<DashboardPage.MonthColumn> months = summary.monthlyTotals().entrySet().stream()
                .map(entry -> new DashboardPage.MonthColumn(
                        entry.getKey().format(monthFormat),
                        entry.getValue(),
                        wholeNumbers.format(entry.getValue()) + " ₸",
                        percentOf(entry.getValue(), ceiling)))
                .toList();
        List<DashboardPage.AxisTick> ticks = List.of(
                new DashboardPage.AxisTick(compact(ceiling, locale), 100),
                new DashboardPage.AxisTick(compact(ceiling.divide(BigDecimal.TWO), locale), 50),
                new DashboardPage.AxisTick("0", 0));
        BigDecimal largestCategory = summary.categoryShares().stream()
                .map(CategoryShare::totalKzt).max(BigDecimal::compareTo).orElse(BigDecimal.ONE);
        List<DashboardPage.CategoryBar> categories = summary.categoryShares().stream()
                .map(share -> new DashboardPage.CategoryBar(share, percentOf(share.totalKzt(), largestCategory)))
                .toList();
        return new DashboardPage(summary, months, ticks, categories);
    }

    private static double percentOf(BigDecimal part, BigDecimal whole) {
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP).doubleValue();
    }

    private String compact(BigDecimal amount, Locale locale) {
        NumberFormat oneDecimal = NumberFormat.getNumberInstance(locale);
        oneDecimal.setMaximumFractionDigits(1);
        if (amount.compareTo(MILLION) >= 0) {
            return oneDecimal.format(amount.divide(MILLION)) + " " + unit("dash.unit.million", locale);
        }
        if (amount.compareTo(THOUSAND) >= 0) {
            return oneDecimal.format(amount.divide(THOUSAND)) + " " + unit("dash.unit.thousand", locale);
        }
        return oneDecimal.format(amount);
    }

    private String unit(String key, Locale locale) {
        return messageSource.getMessage(key, null, locale);
    }
}
