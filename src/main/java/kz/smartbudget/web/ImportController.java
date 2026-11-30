package kz.smartbudget.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import kz.smartbudget.ingest.ImportResult;
import kz.smartbudget.ingest.ImportService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class ImportController {

    private static final List<String> SAMPLE_FILES = List.of("messy.csv", "messy.json", "business.csv");

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    @GetMapping("/import")
    public String showImport(Model model) {
        model.addAttribute("sampleFiles", SAMPLE_FILES);
        return "import";
    }

    @PostMapping("/import")
    public String importUploadedFile(@RequestParam("file") MultipartFile file, Model model) throws IOException {
        if (file.isEmpty() || file.getOriginalFilename() == null) {
            model.addAttribute("errorKey", "import.error.empty");
            return showImport(model);
        }
        return importAndShow(file.getOriginalFilename(), new String(file.getBytes(), StandardCharsets.UTF_8), model);
    }

    @PostMapping("/import/sample")
    public String importSampleFile(@RequestParam("name") String name, Model model) throws IOException {
        if (!SAMPLE_FILES.contains(name)) {
            model.addAttribute("errorKey", "import.error.unknownSample");
            return showImport(model);
        }
        String content = new ClassPathResource("datasets/" + name).getContentAsString(StandardCharsets.UTF_8);
        return importAndShow(name, content, model);
    }

    @PostMapping("/import/reset")
    public String resetImports(Model model) {
        importService.deleteAllImports();
        model.addAttribute("resetDone", true);
        return showImport(model);
    }

    private String importAndShow(String fileName, String content, Model model) {
        try {
            ImportResult result = importService.importStatement(fileName, content);
            model.addAttribute("result", result);
        } catch (IllegalArgumentException invalidFile) {
            model.addAttribute("errorKey", "import.error.format");
        }
        return showImport(model);
    }
}
