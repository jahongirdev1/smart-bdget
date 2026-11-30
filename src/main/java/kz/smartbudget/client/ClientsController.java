package kz.smartbudget.client;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.stream.Collectors;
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
public class ClientsController {

    private final ClientRepository clientRepository;
    private final ClientImporter clientImporter;
    private final MessageSource messageSource;
    private final Clock clock;

    public ClientsController(ClientRepository clientRepository, ClientImporter clientImporter,
                             MessageSource messageSource, Clock clock) {
        this.clientRepository = clientRepository;
        this.clientImporter = clientImporter;
        this.messageSource = messageSource;
        this.clock = clock;
    }

    @GetMapping("/clients")
    public String showClients(@RequestParam(name = "q", defaultValue = "") String query,
                              @RequestParam(name = "deleteRefused", defaultValue = "false") boolean deleteRefused,
                              Model model) {
        model.addAttribute("clients", clientRepository.findClients(query));
        model.addAttribute("query", query);
        model.addAttribute("deleteRefused", deleteRefused);
        return "clients";
    }

    @GetMapping("/clients/new")
    public String showNewClient(Model model) {
        model.addAttribute("form", ClientForm.empty());
        return "client-form";
    }

    @PostMapping("/clients")
    public String addClient(@Valid @ModelAttribute("form") ClientForm form, BindingResult errors, Model model) {
        if (errors.hasErrors()) {
            return showFormErrors(errors, model);
        }
        clientRepository.insertClient(form, LocalDate.now(clock));
        return "redirect:/clients";
    }

    @GetMapping("/clients/{id}/edit")
    public String showEditClient(@PathVariable long id, Model model) {
        Client client = clientRepository.findClient(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("form", ClientForm.of(client));
        model.addAttribute("clientId", id);
        return "client-form";
    }

    @PostMapping("/clients/{id}")
    public String updateClient(@PathVariable long id, @Valid @ModelAttribute("form") ClientForm form,
                               BindingResult errors, Model model) {
        if (errors.hasErrors()) {
            model.addAttribute("clientId", id);
            return showFormErrors(errors, model);
        }
        clientRepository.updateClient(id, form);
        return "redirect:/clients";
    }

    @GetMapping("/clients/import")
    public String showImport(Model model) {
        return ClientImporter.PAGE.show(model);
    }

    @PostMapping("/clients/import")
    public String importClients(@RequestParam("file") MultipartFile file, Model model) {
        return ClientImporter.PAGE.importUpload(file, clientImporter::importClients, model);
    }

    @GetMapping("/clients/import/template.xlsx")
    public void downloadTemplate(Locale locale, HttpServletResponse response) throws IOException {
        ClientImporter.PAGE.writeTemplate(response, messageSource, locale);
    }

    @PostMapping("/clients/{id}/delete")
    public String deleteClient(@PathVariable long id) {
        return clientRepository.deleteClientWithoutDebts(id) ? "redirect:/clients" : "redirect:/clients?deleteRefused=true";
    }

    private static String showFormErrors(BindingResult errors, Model model) {
        model.addAttribute("invalidFields", errors.getFieldErrors().stream()
                .map(FieldError::getField).collect(Collectors.toSet()));
        return "client-form";
    }
}
