package dev.nero.gearloop;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import jakarta.validation.constraints.*;

public final class Contracts {
    private Contracts() {}
    public record Borrow(@NotNull UUID requestId, @NotBlank @Size(max=80) String borrower,
                         @NotNull LocalDate dueDate) {}
    public record Return(@NotNull UUID requestId) {}
    public record Asset(long id, String name, String category, UUID activeLoanId, String borrower,
                        LocalDate dueDate, boolean overdue) {}
    public record Loan(UUID id, long assetId, String borrower, LocalDate dueDate,
                       OffsetDateTime borrowedAt, OffsetDateTime returnedAt) {}
    public record Result(Loan loan, boolean created) {}
    public record Problem(String code, String message) {}
    public static final class Rule extends RuntimeException {
        final int status; final String code;
        Rule(int status, String code, String message) { super(message); this.status=status; this.code=code; }
    }
}
