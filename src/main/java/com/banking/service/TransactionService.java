package com.banking.service;

import com.banking.dao.AccountDao;
import com.banking.dao.AuditDao;
import com.banking.dao.TransactionDao;
import com.banking.exception.*;
import com.banking.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

public class TransactionService {
    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final int MYSQL_DUPLICATE_KEY = 1062;

    private final DataSource ds;
    private final AccountDao accountDao = new AccountDao();
    private final TransactionDao txnDao = new TransactionDao();
    private final AuditDao auditDao = new AuditDao();

    public TransactionService(DataSource ds) { this.ds = ds; }

    /** Lifecycle: validate -> idempotency check -> begin + lock -> apply -> audit + commit -> respond. */
    public TransactionResult process(TransactionRequest req) {
        long start = System.nanoTime();
        if (req == null) {
            return new TransactionResult(null, TransactionStatus.REJECTED,
                    ErrorCategory.INVALID_REQUEST, "Request is null");
        }
        log.debug("Received txnId={} op={}", req.transactionId(), opName(req));

        TransactionResult result;
        try {
            validate(req);
            if (isDuplicate(req.transactionId())) {
                throw new DuplicateTransactionException(req.transactionId());
            }
            result = executeWithRetry(req, start);
        } catch (DuplicateTransactionException e) {
            result = handleDuplicate(req, start);
        } catch (BankingException e) {
            result = recordNonSuccess(req, TransactionStatus.REJECTED, e.getCategory(), e.getMessage(), start);
        } catch (Exception e) {
            log.error("Unexpected error txnId={}", req.transactionId(), e);
            result = recordNonSuccess(req, TransactionStatus.FAILED, ErrorCategory.SYSTEM_ERROR,
                    "Unexpected error: " + e.getClass().getSimpleName(), start);
        }
        logResult(req, result, start);
        return result;
    }

    // ---------- validation ----------

    private void validate(TransactionRequest r) {
        if (r.transactionId() == null || r.transactionId().isBlank())
            throw new InvalidTransactionException(ErrorCategory.INVALID_REQUEST, "Transaction id is required");
        if (r.type() == null)
            throw new InvalidTransactionException(ErrorCategory.INVALID_REQUEST, "Transaction type is required");
        if (r.amount() == null || r.amount().signum() <= 0)
            throw new InvalidTransactionException(ErrorCategory.INVALID_AMOUNT, "Amount must be greater than zero");
        if (r.amount().scale() > 2)
            throw new InvalidTransactionException(ErrorCategory.INVALID_AMOUNT, "Amount allows at most 2 decimal places");
        switch (r.type()) {
            case DEPOSIT -> requireAccount(r.destinationAccount(), "Destination account is required");
            case WITHDRAWAL -> requireAccount(r.sourceAccount(), "Source account is required");
            case TRANSFER -> {
                requireAccount(r.sourceAccount(), "Source account is required");
                requireAccount(r.destinationAccount(), "Destination account is required");
                if (r.sourceAccount().equals(r.destinationAccount()))
                    throw new InvalidTransactionException(ErrorCategory.INVALID_REQUEST,
                            "Source and destination must differ");
            }
        }
    }

    private void requireAccount(String id, String message) {
        if (id == null || id.isBlank())
            throw new InvalidTransactionException(ErrorCategory.INVALID_REQUEST, message);
    }

    // ---------- idempotency (application-level layer; the PRIMARY KEY is the DB-level layer) ----------

    private boolean isDuplicate(String transactionId) throws SQLException {
        try (Connection c = ds.getConnection()) {
            return txnDao.exists(c, transactionId);
        }
    }

    // ---------- the money transaction ----------

    private TransactionResult executeWithRetry(TransactionRequest req, long start) throws SQLException {
        for (int attempt = 1; ; attempt++) {
            try {
                return executeMoneyTransaction(req, start);
            } catch (SQLException e) {
                // SQLState 40001 = deadlock / serialization failure: safe to retry the whole transaction
                if ("40001".equals(e.getSQLState()) && attempt < MAX_ATTEMPTS) {
                    log.warn("Deadlock, retrying txnId={} attempt={}", req.transactionId(), attempt);
                    continue;
                }
                throw e;
            }
        }
    }

    private TransactionResult executeMoneyTransaction(TransactionRequest req, long start) throws SQLException {
        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);                       // explicit transaction boundary
            try {
                claimTransactionId(conn, req);               // PK insert: a second request with same id fails here
                applyOperation(conn, req);                   // lock rows, check rules, update balances
                auditDao.insertAudit(conn, req.transactionId(), Thread.currentThread().getName(),
                        opName(req), "SUCCESS", elapsedMs(start), "Processed successfully");
                conn.commit();                               // success is returned only after commit
                return new TransactionResult(req.transactionId(), TransactionStatus.SUCCESS, null,
                        "Processed successfully");
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);                       // undo balances AND the claimed id
                throw e;
            }
        }
    }

    private void claimTransactionId(Connection conn, TransactionRequest req) throws SQLException {
        try {
            txnDao.insert(conn, req, TransactionStatus.SUCCESS);   // rolled back if anything below fails
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_KEY) {
                throw new DuplicateTransactionException(req.transactionId());
            }
            throw e;
        }
    }

    private void applyOperation(Connection conn, TransactionRequest req) throws SQLException {
        BigDecimal amount = req.amount();
        switch (req.type()) {
            case DEPOSIT -> {
                lockActive(conn, req.destinationAccount());
                accountDao.credit(conn, req.destinationAccount(), amount);
            }
            case WITHDRAWAL -> {
                Account acc = lockActive(conn, req.sourceAccount());
                if (acc.balance().compareTo(amount) < 0)
                    throw new InsufficientBalanceException(req.sourceAccount());
                accountDao.debit(conn, req.sourceAccount(), amount);
            }
            case TRANSFER -> {
                String src = req.sourceAccount();
                String dst = req.destinationAccount();
                boolean srcFirst = src.compareTo(dst) < 0;           // deterministic lock order
                Account first = lockActive(conn, srcFirst ? src : dst);
                Account second = lockActive(conn, srcFirst ? dst : src);
                Account source = srcFirst ? first : second;
                if (source.balance().compareTo(amount) < 0)
                    throw new InsufficientBalanceException(src);
                accountDao.debit(conn, src, amount);
                accountDao.credit(conn, dst, amount);
            }
        }
    }

    private Account lockActive(Connection conn, String accountId) throws SQLException {
        Account acc = accountDao.findForUpdate(conn, accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        if (!"ACTIVE".equals(acc.status()))
            throw new InvalidTransactionException(ErrorCategory.ACCOUNT_INACTIVE,
                    "Account is not active: " + accountId);
        return acc;
    }

    // ---------- recording rejected / failed / duplicate outcomes (separate DB transaction) ----------

    private TransactionResult recordNonSuccess(TransactionRequest req, TransactionStatus status,
                                               ErrorCategory category, String reason, long start) {
        boolean duplicate = false;
        if (canPersist(req)) {
            try (Connection conn = ds.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    txnDao.insert(conn, req, status);
                    auditDao.insertAudit(conn, req.transactionId(), Thread.currentThread().getName(),
                            opName(req), status.name(), elapsedMs(start), reason);
                    auditDao.insertFailure(conn, req.transactionId(), category.name(), reason);
                    conn.commit();
                } catch (SQLException e) {
                    rollbackQuietly(conn);
                    if (e.getErrorCode() == MYSQL_DUPLICATE_KEY) {
                        duplicate = true;                        // id already used by another request
                    } else {
                        throw e;
                    }
                }
            } catch (SQLException e) {
                log.error("Could not record outcome txnId={}", req.transactionId(), e);
            }
        }
        // Connection is released before the duplicate path acquires its own.
        if (duplicate) {
            return handleDuplicate(req, start);
        }
        return new TransactionResult(req.transactionId(), status, category, reason);
    }

    private TransactionResult handleDuplicate(TransactionRequest req, long start) {
        String msg = "Duplicate transaction id ignored; no financial impact";
        if (canPersist(req)) {
            try (Connection conn = ds.getConnection()) {
                auditDao.insertAudit(conn, req.transactionId(), Thread.currentThread().getName(),
                        opName(req), "DUPLICATE", elapsedMs(start), msg);
            } catch (SQLException e) {
                log.error("Could not audit duplicate txnId={}", req.transactionId(), e);
            }
        }
        return new TransactionResult(req.transactionId(), TransactionStatus.DUPLICATE,
                ErrorCategory.DUPLICATE_TRANSACTION, msg);
    }

    /** Only requests with the NOT NULL columns can be stored. Others are logged only. */
    private boolean canPersist(TransactionRequest r) {
        return r.transactionId() != null && !r.transactionId().isBlank()
                && r.type() != null && r.amount() != null;
    }

    // ---------- helpers ----------

    private void rollbackQuietly(Connection conn) {
        try { conn.rollback(); } catch (SQLException e) { log.warn("Rollback failed", e); }
    }

    private long elapsedMs(long startNanos) { return (System.nanoTime() - startNanos) / 1_000_000; }

    private String opName(TransactionRequest r) { return r.type() == null ? "UNKNOWN" : r.type().name(); }

    private void logResult(TransactionRequest r, TransactionResult res, long start) {
        String fmt = "txnId={} op={} src={} dst={} result={} category={} durationMs={}";
        Object[] args = {r.transactionId(), opName(r), r.sourceAccount(), r.destinationAccount(),
                res.status(), res.errorCategory(), elapsedMs(start)};
        switch (res.status()) {
            case SUCCESS -> log.info(fmt, args);
            case REJECTED, DUPLICATE -> log.warn(fmt, args);
            case FAILED -> log.error(fmt, args);
        }
    }
}