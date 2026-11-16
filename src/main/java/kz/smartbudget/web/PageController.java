package kz.smartbudget.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping("/")
    public String showDashboard() {
        return "dashboard";
    }

    @GetMapping("/import")
    public String showImport() {
        return "import";
    }

    @GetMapping("/transactions")
    public String showTransactions() {
        return "transactions";
    }

    @GetMapping("/recurring")
    public String showRecurring() {
        return "recurring";
    }

    @GetMapping("/anomalies")
    public String showAnomalies() {
        return "anomalies";
    }
}
