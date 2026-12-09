package io.prosperr.assignment.api;


/** The main app reports a new status, a new priority, or both. */
public record ChangeTicketStatusRequest(String status, String priority) {}
