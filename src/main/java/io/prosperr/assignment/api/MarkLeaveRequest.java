package io.prosperr.assignment.api;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** Leave end_date out for a single day. {@code part}: full (default), morning or afternoon, for a single day. */
public record MarkLeaveRequest(@NotNull LocalDate startDate, LocalDate endDate, String part) {}
