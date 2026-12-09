package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.DomainException;
import java.util.function.Supplier;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Every form follows post, then redirect, then show a message. The action returns the success message.
 * A rule it breaks (a duplicate ID, overlapping leave...) becomes the error message instead.
 */
final class Flash {

    private Flash() {}

    static String outcome(RedirectAttributes flash, String redirectTo, Supplier<String> action) {
        try {
            flash.addFlashAttribute("notice", action.get());
        } catch (DomainException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + redirectTo;
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
