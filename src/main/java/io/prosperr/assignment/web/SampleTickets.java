package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Priority;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Realistic subjects and customers for the Try it page, which stands in for the main app. */
final class SampleTickets {

    private static final List<String> CUSTOMERS = List.of(
            "Priya Sharma", "Rahul Verma", "Ananya Iyer", "Karan Mehta", "Sneha Reddy",
            "Arjun Nair", "Fatima Khan", "Vikas Gupta", "Meera Joshi", "Rohan Das");

    private static final Map<String, List<String>> SUBJECTS = Map.of(
            "claim", List.of(
                    "Parcel arrived damaged", "Item missing from my order", "Wrong size delivered",
                    "Screen cracked on arrival", "Marked delivered but not received", "Late delivery compensation"),
            "refund", List.of(
                    "Refund for cancelled order", "Charged twice for one order", "Return picked up, no refund yet"));

    private static final List<String> OTHER = List.of("Question about my order", "Need help with my account");

    private static final Map<String, String> DESCRIPTIONS = Map.ofEntries(
            Map.entry("Parcel arrived damaged", "The outer box was crushed and the item inside is cracked. "
                    + "The customer has photos and wants a replacement."),
            Map.entry("Item missing from my order", "The order had three items but only two arrived. "
                    + "The packing slip lists all three."),
            Map.entry("Wrong size delivered", "Ordered a medium, received a large. The customer needs it before "
                    + "the weekend."),
            Map.entry("Screen cracked on arrival", "The phone screen was cracked when the box was opened. "
                    + "Seal was intact."),
            Map.entry("Marked delivered but not received", "Tracking says delivered yesterday at 6 pm, but nothing "
                    + "arrived. Neighbours haven't seen it either."),
            Map.entry("Late delivery compensation", "The parcel arrived four days after the promised date. "
                    + "The customer is asking for the delivery fee back."),
            Map.entry("Refund for cancelled order", "The order was cancelled within an hour of placing it, "
                    + "but no refund has shown up after a week."),
            Map.entry("Charged twice for one order", "Two identical charges appear on the card statement for "
                    + "a single order."),
            Map.entry("Return picked up, no refund yet", "The courier collected the return ten days ago. "
                    + "The refund hasn't arrived."));

    private SampleTickets() {}

    /** A readable ID such as ACME-1007. {@code number} grows with every ticket the service has seen. */
    static String id(String clientId, long number) {
        return clientId.toUpperCase(Locale.ROOT) + "-" + (1000 + number);
    }

    static String subject(String ticketType, long number) {
        List<String> subjects = SUBJECTS.getOrDefault(ticketType, OTHER);
        return subjects.get((int) (number % subjects.size()));
    }

    static String description(String subject) {
        return DESCRIPTIONS.get(subject);
    }

    /** Mostly normal, some high, the odd urgent or low one, so a board looks like a real day. */
    static Priority priority(long number) {
        if (number % 7 == 0) {
            return Priority.URGENT;
        }
        if (number % 4 == 0) {
            return Priority.HIGH;
        }
        return number % 5 == 0 ? Priority.LOW : Priority.NORMAL;
    }

    static String customer(long number) {
        return CUSTOMERS.get((int) (number % CUSTOMERS.size()));
    }
}
