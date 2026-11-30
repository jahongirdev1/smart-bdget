package kz.smartbudget.loan;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import kz.smartbudget.schedule.PaymentPlan;
import kz.smartbudget.web.BranchDirectory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class LoansController {

    public record LoanRow(Loan loan, PaymentPlan.Status status) {
    }

    public record Repayment(Transaction transaction, String branchName) {
    }

    private final LoanRepository loanRepository;
    private final LoanImporter loanImporter;
    private final TransactionRepository transactionRepository;
    private final BranchDirectory branchDirectory;
    private final MessageSource messageSource;
    private final Clock clock;

    public LoansController(LoanRepository loanRepository, LoanImporter loanImporter,
                           TransactionRepository transactionRepository, BranchDirectory branchDirectory,
                           MessageSource messageSource, Clock clock) {
        this.loanRepository = loanRepository;
        this.loanImporter = loanImporter;
        this.transactionRepository = transactionRepository;
        this.branchDirectory = branchDirectory;
        this.messageSource = messageSource;
        this.clock = clock;
    }

    @GetMapping("/loans")
    public String showLoans(Model model) {
        LocalDate today = LocalDate.now(clock);
        List<Transaction> statement = transactionRepository.findAll();
        List<LoanRow> rows = loanRepository.findLoans().stream()
                .map(loan -> new LoanRow(loan, loan.plan().statusOn(today, paidKzt(loan, statement))))
                .toList();
        model.addAttribute("rows", rows);
        model.addAttribute("remainingKzt", rows.stream().map(row -> row.status().remainingKzt())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("overdueKzt", rows.stream().map(row -> row.status().overdueKzt())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("monthlyKzt", rows.stream()
                .filter(row -> row.status().standing() != PaymentPlan.Standing.PAID)
                .map(row -> row.loan().monthlyPaymentKzt()).reduce(BigDecimal.ZERO, BigDecimal::add));
        return "loans";
    }

    @GetMapping("/loans/import")
    public String showImport(Model model) {
        return LoanImporter.PAGE.show(model);
    }

    @PostMapping("/loans/import")
    public String importLoans(@RequestParam("file") MultipartFile file, Model model) {
        return LoanImporter.PAGE.importUpload(file, loanImporter::importLoans, model);
    }

    @GetMapping("/loans/import/template.xlsx")
    public void downloadTemplate(Locale locale, HttpServletResponse response) throws IOException {
        LoanImporter.PAGE.writeTemplate(response, messageSource, locale);
    }

    @GetMapping("/loans/new")
    public String showNewLoan(Model model) {
        model.addAttribute("form", LoanForm.startingOn(LocalDate.now(clock)));
        return "loan-form";
    }

    @PostMapping("/loans")
    public String addLoan(@Valid @ModelAttribute("form") LoanForm form, BindingResult errors, Model model) {
        if (errors.hasErrors()) {
            model.addAttribute("invalidFields", errors.getFieldErrors().stream()
                    .map(FieldError::getField).collect(Collectors.toSet()));
            return "loan-form";
        }
        return "redirect:/loans/" + loanRepository.insertLoan(form);
    }

    @GetMapping("/loans/{id}")
    public String showLoan(@PathVariable long id, Model model) {
        Loan loan = loanRepository.findLoan(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        LocalDate today = LocalDate.now(clock);
        List<Transaction> repayments = transactionRepository.findAll().stream().filter(loan::isRepaidBy)
                .sorted(Comparator.comparing(Transaction::bookedOn)).toList();
        BigDecimal paid = repayments.stream().map(Transaction::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("loan", loan);
        model.addAttribute("status", loan.plan().statusOn(today, paid));
        model.addAttribute("states", loan.plan().statesOn(today, paid));
        model.addAttribute("rows", loan.amortization());
        model.addAttribute("repayments", repayments.stream()
                .map(found -> new Repayment(found, branchDirectory.branchOf(found.account()).name())).toList());
        return "loan";
    }

    @PostMapping("/loans/{id}/delete")
    public String deleteLoan(@PathVariable long id) {
        loanRepository.deleteLoan(id);
        return "redirect:/loans";
    }

    private static BigDecimal paidKzt(Loan loan, List<Transaction> statement) {
        return statement.stream().filter(loan::isRepaidBy).map(Transaction::amountKzt)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
