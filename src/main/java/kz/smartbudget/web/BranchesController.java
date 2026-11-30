package kz.smartbudget.web;

import java.util.List;
import kz.smartbudget.analytics.ProfitAndLoss;
import kz.smartbudget.analytics.ProfitCalculator;
import kz.smartbudget.filter.FilterCatalog;
import kz.smartbudget.filter.TransactionQuery;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class BranchesController {

    public record BranchRow(BranchDirectory.Branch branch, ProfitAndLoss result) {
    }

    private final TransactionRepository transactionRepository;
    private final ProfitCalculator profitCalculator;
    private final BranchDirectory branchDirectory;
    private final FilterCatalog filterCatalog;

    public BranchesController(TransactionRepository transactionRepository, ProfitCalculator profitCalculator,
                              BranchDirectory branchDirectory, FilterCatalog filterCatalog) {
        this.transactionRepository = transactionRepository;
        this.profitCalculator = profitCalculator;
        this.branchDirectory = branchDirectory;
        this.filterCatalog = filterCatalog;
    }

    /** The branch table always lists every branch for the period; the totals and months follow the branch filter. */
    @GetMapping("/branches")
    public String showBranches(@ModelAttribute("query") TransactionQuery query, Model model) {
        List<Transaction> all = transactionRepository.findAll();
        TransactionQuery periodOnly =
                new TransactionQuery(null, null, null, query.from(), query.to(), null, null, null, null);
        List<Transaction> inPeriod = periodOnly.toFilter(filterCatalog).apply(all);
        List<Transaction> selected = query.toFilter(filterCatalog).apply(inPeriod);
        model.addAttribute("branchOptions", branchDirectory.listBranches(all));
        model.addAttribute("total", profitCalculator.summarize(selected));
        model.addAttribute("months", profitCalculator.summarizeByMonth(selected));
        model.addAttribute("rows", profitCalculator.summarizeByBranch(inPeriod).entrySet().stream()
                .map(entry -> new BranchRow(branchDirectory.branchOf(entry.getKey()), entry.getValue()))
                .toList());
        model.addAttribute("hasData", !all.isEmpty());
        return "branches";
    }
}
