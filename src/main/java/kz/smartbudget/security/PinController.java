package kz.smartbudget.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PinController {

    private final PinService pinService;
    private final Clock clock;

    public PinController(PinService pinService, Clock clock) {
        this.pinService = pinService;
        this.clock = clock;
    }

    @GetMapping("/pin")
    public String showPinScreen() {
        return pinService.isPinSet() ? "pin" : "redirect:/pin/setup";
    }

    @PostMapping("/pin")
    public String enterPin(@RequestParam("pin") String pin, HttpServletRequest request, Model model) {
        if (!pinService.isPinSet()) {
            return "redirect:/pin/setup";
        }
        return switch (pinService.checkPin(pin)) {
            case PinService.PinCheck.Accepted accepted -> unlock(request);
            case PinService.PinCheck.Rejected rejected -> {
                model.addAttribute("remainingAttempts", rejected.remainingAttempts());
                yield "pin";
            }
            case PinService.PinCheck.Locked locked -> {
                model.addAttribute("lockedMinutes", minutesUntil(locked.until()));
                yield "pin";
            }
        };
    }

    @GetMapping("/pin/setup")
    public String showSetup() {
        return pinService.isPinSet() ? "redirect:/pin" : "pin-setup";
    }

    @PostMapping("/pin/setup")
    public String setFirstPin(@RequestParam("pin") String pin, @RequestParam("confirmation") String confirmation,
                              HttpServletRequest request, Model model) {
        if (pinService.isPinSet()) {
            return "redirect:/pin";
        }
        String errorKey = findNewPinError(pin, confirmation);
        if (errorKey != null) {
            model.addAttribute("errorKey", errorKey);
            return "pin-setup";
        }
        pinService.setFirstPin(pin);
        return unlock(request);
    }

    @GetMapping("/pin/change")
    public String showChange() {
        return "pin-change";
    }

    @PostMapping("/pin/change")
    public String changePin(@RequestParam("current") String current, @RequestParam("pin") String pin,
                            @RequestParam("confirmation") String confirmation, HttpSession session, Model model) {
        String errorKey = findNewPinError(pin, confirmation);
        if (errorKey != null) {
            model.addAttribute("errorKey", errorKey);
            return "pin-change";
        }
        return switch (pinService.changePin(current, pin)) {
            case PinService.PinCheck.Accepted accepted -> {
                model.addAttribute("changed", true);
                yield "pin-change";
            }
            case PinService.PinCheck.Rejected rejected -> {
                model.addAttribute("remainingAttempts", rejected.remainingAttempts());
                yield "pin-change";
            }
            case PinService.PinCheck.Locked locked -> {
                session.invalidate();
                yield "redirect:/pin";
            }
        };
    }

    @PostMapping("/pin/lock")
    public String lock(HttpSession session) {
        session.invalidate();
        return "redirect:/pin";
    }

    /** A new session id on unlock, so an id planted before the PIN was entered is worthless. */
    private static String unlock(HttpServletRequest request) {
        request.getSession(true);
        request.changeSessionId();
        request.getSession().setAttribute(PinGate.UNLOCKED_ATTRIBUTE, Boolean.TRUE);
        return "redirect:/";
    }

    private static String findNewPinError(String pin, String confirmation) {
        if (!PinService.isWellFormed(pin)) {
            return "pin.error.format";
        }
        return pin.equals(confirmation) ? null : "pin.error.mismatch";
    }

    private long minutesUntil(Instant until) {
        return Math.max(1, Duration.between(clock.instant(), until).toSeconds() / 60 + 1);
    }
}
