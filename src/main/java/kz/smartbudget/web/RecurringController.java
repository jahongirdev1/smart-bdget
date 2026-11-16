package kz.smartbudget.web;

import java.math.BigDecimal;
import java.util.List;
import kz.smartbudget.analytics.RecurringDetector;
import kz.smartbudget.analytics.RecurringPayment;
import kz.smartbudget.repo.TransactionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class RecurringController {

    private final TransactionRepository transactionRepository;
    private final RecurringDetector recurringDetector;

    public RecurringController(TransactionRepository transactionRepository, RecurringDetector recurringDetector) {
        this.transactionRepository = transactionRepository;
        this.recurringDetector = recurringDetector;
    }

    @GetMapping("/recurring")
    public String showRecurring(Model model) {
        List<RecurringPayment> payments =
                recurringDetector.detectRecurringPayments(transactionRepository.findAll());
        model.addAttribute("payments", payments);
        model.addAttribute("monthlyTotalKzt", payments.stream().map(RecurringPayment::monthlyCostKzt)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return "recurring";
    }
}
