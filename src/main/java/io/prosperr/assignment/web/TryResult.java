package io.prosperr.assignment.web;

/** One ticket sent from the Try it page. {@code agent} is null when nobody could take it. */
public record TryResult(String ticketId, String subject, String customer, String agent, String reason) {}
