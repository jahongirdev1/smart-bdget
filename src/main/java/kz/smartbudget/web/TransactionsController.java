package kz.smartbudget.web;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import kz.smartbudget.filter.FilterCatalog;
import kz.smartbudget.filter.TransactionQuery;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class TransactionsController {

    private static final int PAGE_SIZE = 50;

    private final TransactionRepository transactionRepository;
    private final FilterCatalog filterCatalog;

    public TransactionsController(TransactionRepository transactionRepository, FilterCatalog filterCatalog) {
        this.transactionRepository = transactionRepository;
        this.filterCatalog = filterCatalog;
    }

    @GetMapping("/transactions")
    public String showTransactions(@ModelAttribute("query") TransactionQuery query,
                                   @RequestParam(name = "page", defaultValue = "1") int page, Model model) {
        List<Transaction> matching = query.toFilter(filterCatalog).apply(transactionRepository.findAll()).stream()
                .sorted(Comparator.comparing(Transaction::bookedOn).reversed()
                        .thenComparing(Transaction::reference))
                .toList();
        int pageCount = Math.max(1, (matching.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int currentPage = Math.min(Math.max(1, page), pageCount);
        int fromIndex = (currentPage - 1) * PAGE_SIZE;
        model.addAttribute("rows", matching.subList(fromIndex, Math.min(matching.size(), fromIndex + PAGE_SIZE)));
        model.addAttribute("matchCount", matching.size());
        model.addAttribute("matchTotalKzt", matching.stream().map(Transaction::amountKzt)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("pageCount", pageCount);
        model.addAttribute("categories", Arrays.stream(Category.values())
                .filter(category -> category != Category.UNCATEGORIZED).toList());
        model.addAttribute("presetKeys", filterCatalog.presetKeys());
        return "transactions";
    }
}
