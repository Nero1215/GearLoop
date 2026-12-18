package dev.nero.gearloop;

import static dev.nero.gearloop.Contracts.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LendingService {
    private final JdbcTemplate db;
    private final Clock clock;
    private final RowMapper<Loan> mapper = (rs, row) -> new Loan(rs.getObject("id", UUID.class),
        rs.getLong("asset_id"), rs.getString("borrower"), rs.getObject("due_date", LocalDate.class),
        rs.getObject("borrowed_at", OffsetDateTime.class), rs.getObject("returned_at", OffsetDateTime.class));
    public LendingService(JdbcTemplate db, Clock clock) { this.db=db; this.clock=clock; }
    public LocalDate today() { return LocalDate.now(clock); }

    public List<Asset> assets() {
        return db.query("SELECT a.*, l.id AS loan_id,l.borrower,l.due_date FROM assets a LEFT JOIN active_loans x ON x.asset_id=a.id LEFT JOIN loans l ON l.id=x.loan_id ORDER BY a.id",
            (rs,n) -> new Asset(rs.getLong("id"), rs.getString("name"), rs.getString("category"),
                rs.getObject("loan_id",UUID.class),rs.getString("borrower"),rs.getObject("due_date",LocalDate.class),
                rs.getDate("due_date")!=null && rs.getDate("due_date").toLocalDate().isBefore(today())));
    }
    public List<Loan> history(long assetId) {
        requireAsset(assetId, false);
        return db.query("SELECT * FROM loans WHERE asset_id=? ORDER BY borrowed_at DESC,id",mapper,assetId);
    }
    private void requireAsset(long id, boolean lock) {
        if (db.queryForList("SELECT id FROM assets WHERE id=?"+(lock?" FOR UPDATE":""),id).isEmpty())
            throw new Rule(404,"ASSET_NOT_FOUND","Equipment was not found");
    }
    private Loan loan(UUID id) {
        return db.query("SELECT * FROM loans WHERE id=?",mapper,id).stream().findFirst().orElse(null);
    }
    @Transactional
    public Result borrow(long assetId, Borrow request) {
        requireAsset(assetId,true);
        String borrower=request.borrower().strip();
        if (borrower.length()<2 || borrower.codePoints().anyMatch(Character::isISOControl))
            throw new Rule(400,"INVALID_BORROWER","Use 2–80 characters without control characters");
        Loan existing=loan(request.requestId());
        if (existing!=null) {
            if (existing.assetId()!=assetId || !existing.borrower().equals(borrower) || !existing.dueDate().equals(request.dueDate()))
                throw new Rule(409,"REQUEST_ID_REUSED","Request ID already belongs to different borrowing details");
            return new Result(existing,false);
        }
        if (request.dueDate().isBefore(today()) || request.dueDate().isAfter(today().plusDays(14)))
            throw new Rule(400,"INVALID_DUE_DATE","Due date must be today through 14 days from today");
        if (!db.queryForList("SELECT loan_id FROM active_loans WHERE asset_id=?",assetId).isEmpty())
            throw new Rule(409,"ALREADY_BORROWED","Equipment is already on loan");
        db.update("INSERT INTO loans(id,asset_id,borrower,due_date,borrowed_at) VALUES (?,?,?,?,?)",
            request.requestId(),assetId,borrower,request.dueDate(),OffsetDateTime.now(clock));
        db.update("INSERT INTO active_loans(asset_id,loan_id) VALUES (?,?)",assetId,request.requestId());
        return new Result(loan(request.requestId()),true);
    }
    @Transactional
    public Loan giveBack(long assetId, UUID loanId, Return request) {
        requireAsset(assetId,true);
        Loan current=loan(loanId);
        if (current==null || current.assetId()!=assetId) throw new Rule(404,"LOAN_NOT_FOUND","Loan was not found for this equipment");
        if (current.returnedAt()!=null) return current;
        int removed=db.update("DELETE FROM active_loans WHERE asset_id=? AND loan_id=?",assetId,loanId);
        if (removed!=1) throw new Rule(409,"INCONSISTENT_LOAN","Active loan no longer matches; refresh before retrying");
        db.update("UPDATE loans SET returned_at=?,return_request=? WHERE id=?",OffsetDateTime.now(clock),request.requestId(),loanId);
        return loan(loanId);
    }
}
