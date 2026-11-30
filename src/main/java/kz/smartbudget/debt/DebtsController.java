package kz.smartbudget.debt;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import kz.smartbudget.client.ClientRepository;
import kz.smartbudget.schedule.PaymentPlan;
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
public class DebtsController {

    public record DebtRow(Receivable receivable, PaymentPlan.Status status) {
    }

    private final DebtRepository debtRepository;
    private final ClientRepository clientRepository;
    private final DebtImporter debtImporter;
    private final MessageSource messageSource;
    private final Clock clock;

    public DebtsController(DebtRepository debtRepository, ClientRepository clientRepository,
                           DebtImporter debtImporter, MessageSource messageSource, Clock clock) {
        this.debtRepository = debtRepository;
        this.clientRepository = clientRepository;
        this.debtImporter = debtImporter;
        this.messageSource = messageSource;
        this.clock = clock;
    }

    @GetMapping("/debts")
    public String showDebts(@RequestParam(name = "overdue", defaultValue = "false") boolean overdueOnly,
                            Model model) {
        LocalDate today = LocalDate.now(clock);
        List<DebtRow> all = debtRepository.findReceivables().stream()
                .map(found -> new DebtRow(found.receivable(), found.receivable().plan().statusOn(today, found.paidKzt())))
                .toList();
        List<DebtRow> overdue = all.stream()
                .filter(row -> row.status().standing() == PaymentPlan.Standing.OVERDUE).toList();
        model.addAttribute("rows", overdueOnly ? overdue : all);
        model.addAttribute("overdueOnly", overdueOnly);
        model.addAttribute("outstandingKzt", sum(all.stream().map(row -> row.status().remainingKzt()).toList()));
        model.addAttribute("overdueKzt", sum(overdue.stream().map(row -> row.status().overdueKzt()).toList()));
        model.addAttribute("overdueClients", overdue.stream().map(row -> row.receivable().clientId()).distinct().count());
        return "debts";
    }

    @GetMapping("/debts/import")
    public String showImport(Model model) {
        return DebtImporter.PAGE.show(model);
    }

    @PostMapping("/debts/import")
    public String importDebts(@RequestParam("file") MultipartFile file, Model model) {
        return DebtImporter.PAGE.importUpload(file, debtImporter::importDebts, model);
    }

    @GetMapping("/debts/import/template.xlsx")
    public void downloadTemplate(Locale locale, HttpServletResponse response) throws IOException {
        DebtImporter.PAGE.writeTemplate(response, messageSource, locale);
    }

    @GetMapping("/debts/new")
    public String showNewDebt(@RequestParam(name = "clientId", required = false) Long clientId, Model model) {
        model.addAttribute("form", DebtForm.startingOn(LocalDate.now(clock), clientId));
        return showDebtForm(model);
    }

    @PostMapping("/debts")
    public String addDebt(@Valid @ModelAttribute("form") DebtForm form, BindingResult errors, Model model) {
        if (form.clientId() != null && clientRepository.findClient(form.clientId()).isEmpty()) {
            errors.rejectValue("clientId", "unknown");
        }
        if (errors.hasErrors()) {
            model.addAttribute("invalidFields", invalidFields(errors));
            return showDebtForm(model);
        }
        return "redirect:/debts/" + debtRepository.insertReceivable(form);
    }

    @GetMapping("/debts/{id}")
    public String showDebt(@PathVariable long id, Model model) {
        return showDebtPage(id, new PaymentForm(LocalDate.now(clock), null), model);
    }

    @PostMapping("/debts/{id}/payments")
    public String addPayment(@PathVariable long id, @Valid @ModelAttribute("payment") PaymentForm payment,
                             BindingResult errors, Model model) {
        DebtRepository.ReceivableWithPaid found = findOr404(id);
        BigDecimal remaining = found.receivable().totalKzt().subtract(found.paidKzt());
        if (payment.amountKzt() != null && payment.amountKzt().compareTo(remaining) > 0) {
            errors.rejectValue("amountKzt", "exceedsRemaining");
        }
        if (errors.hasErrors()) {
            model.addAttribute("invalidFields", invalidFields(errors));
            return showDebtPage(id, payment, model);
        }
        debtRepository.insertPayment(id, payment);
        return "redirect:/debts/" + id;
    }

    @PostMapping("/debts/{id}/delete")
    public String deleteDebt(@PathVariable long id) {
        debtRepository.deleteReceivable(id);
        return "redirect:/debts";
    }

    private String showDebtForm(Model model) {
        model.addAttribute("clients", clientRepository.findClients(""));
        return "debt-form";
    }

    private String showDebtPage(long id, PaymentForm payment, Model model) {
        DebtRepository.ReceivableWithPaid found = findOr404(id);
        LocalDate today = LocalDate.now(clock);
        model.addAttribute("debt", found.receivable());
        PaymentPlan plan = found.receivable().plan();
        model.addAttribute("status", plan.statusOn(today, found.paidKzt()));
        model.addAttribute("schedule", plan.statesOn(today, found.paidKzt()));
        model.addAttribute("payments", debtRepository.findPayments(id));
        model.addAttribute("payment", payment);
        return "debt";
    }

    private DebtRepository.ReceivableWithPaid findOr404(long id) {
        return debtRepository.findReceivable(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static Set<String> invalidFields(BindingResult errors) {
        return errors.getFieldErrors().stream().map(FieldError::getField).collect(Collectors.toSet());
    }

    private static BigDecimal sum(List<BigDecimal> amounts) {
        return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
