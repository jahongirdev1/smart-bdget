package kz.smartbudget.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Sends every request of a session that has not entered the PIN to the PIN screen, or to setup if none exists. */
@Component
public class PinGate implements HandlerInterceptor {

    public static final String UNLOCKED_ATTRIBUTE = "pinUnlocked";

    private final PinService pinService;

    public PinGate(PinService pinService) {
        this.pinService = pinService;
    }

    public static boolean isUnlocked(HttpSession session) {
        return session != null && Boolean.TRUE.equals(session.getAttribute(UNLOCKED_ATTRIBUTE));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (isUnlocked(request.getSession(false))) {
            return true;
        }
        response.sendRedirect(request.getContextPath() + (pinService.isPinSet() ? "/pin" : "/pin/setup"));
        return false;
    }
}
