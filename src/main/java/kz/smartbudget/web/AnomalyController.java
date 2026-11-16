package kz.smartbudget.web;

import java.util.List;
import kz.smartbudget.analytics.AnomalyDetector;
import kz.smartbudget.analytics.FlaggedTransaction;
import kz.smartbudget.repo.TransactionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AnomalyController {

    private static final int SHOWN_LIMIT = 100;

    private final TransactionRepository transactionRepository;
    private final AnomalyDetector anomalyDetector;

    public AnomalyController(TransactionRepository transactionRepository, AnomalyDetector anomalyDetector) {
        this.transactionRepository = transactionRepository;
        this.anomalyDetector = anomalyDetector;
    }

    @GetMapping("/anomalies")
    public String showAnomalies(Model model) {
        List<FlaggedTransaction> flagged = anomalyDetector.detectAnomalies(transactionRepository.findAll());
        model.addAttribute("flagged", flagged.stream().limit(SHOWN_LIMIT).toList());
        model.addAttribute("flaggedCount", flagged.size());
        model.addAttribute("shownLimit", SHOWN_LIMIT);
        return "anomalies";
    }
}
