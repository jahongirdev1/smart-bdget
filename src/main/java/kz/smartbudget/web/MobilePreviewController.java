package kz.smartbudget.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MobilePreviewController {

    @GetMapping("/mobile")
    public String showMobilePreview() {
        return "mobile";
    }
}
