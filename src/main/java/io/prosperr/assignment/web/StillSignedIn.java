package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.servlet.HandlerInterceptor;

/** A login that has been deleted, deactivated or given another role is signed out on its next click. */
public class StillSignedIn implements HandlerInterceptor {

    private final UserService users;

    public StillSignedIn(UserService users) {
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        UserAccount me = CurrentUser.signedIn();
        if (me == null) {
            return true;
        }
        boolean stillGood = users.find(me.id())
                .filter(now -> now.active() && now.role() == me.role())
                .isPresent();
        if (stillGood) {
            return true;
        }
        new SecurityContextLogoutHandler()
                .logout(request, response, SecurityContextHolder.getContext().getAuthentication());
        Cookie forget = new Cookie("remember-me", "");
        forget.setPath(request.getContextPath().isEmpty() ? "/" : request.getContextPath());
        forget.setMaxAge(0);
        response.addCookie(forget);
        response.sendRedirect(request.getContextPath() + "/login");
        return false;
    }
}
