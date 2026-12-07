package com.banking;

import com.banking.exception.ErrorCategory;
import com.banking.model.TransactionResult;
import com.banking.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BusinessRulesTest extends DbTestBase {

    @Test
    void insufficientBalanceIsRejectedAndBalanceUnchanged() throws Exception {
        TransactionResult r = withdraw("R-1", "ACC_A", "10000.01");
        assertEquals(TransactionStatus.REJECTED, r.status());
        assertEquals(ErrorCategory.INSUFFICIENT_BALANCE, r.errorCategory());
        assertTrue(sameAmount("10000.00", balance("ACC_A")));
        assertEquals("INSUFFICIENT_BALANCE",
                scalar("SELECT error_category FROM failed_transaction WHERE transaction_id = 'R-1'"));
    }

    @Test
    void inactiveAccountIsRejected() throws Exception {
        TransactionResult r = withdraw("R-2", "ACC_INACTIVE", "100.00");
        assertEquals(TransactionStatus.REJECTED, r.status());
        assertEquals(ErrorCategory.ACCOUNT_INACTIVE, r.errorCategory());
        assertTrue(sameAmount("500.00", balance("ACC_INACTIVE")));
    }

    @Test
    void unknownAccountIsRejected() throws Exception {
        TransactionResult r = deposit("R-3", "NOPE", "100.00");
        assertEquals(TransactionStatus.REJECTED, r.status());
        assertEquals(ErrorCategory.ACCOUNT_NOT_FOUND, r.errorCategory());
    }

    @Test
    void invalidAmountsAreRejected() throws Exception {
        assertEquals(ErrorCategory.INVALID_AMOUNT, deposit("R-4", "ACC_A", "0.00").errorCategory());
        assertEquals(ErrorCategory.INVALID_AMOUNT, deposit("R-5", "ACC_A", "-5.00").errorCategory());
        assertEquals(ErrorCategory.INVALID_AMOUNT, deposit("R-6", "ACC_A", "1.005").errorCategory());
        assertTrue(sameAmount("10000.00", balance("ACC_A")));
    }

    @Test
    void transferToSameAccountIsRejected() throws Exception {
        TransactionResult r = transfer("R-7", "ACC_A", "ACC_A", "10.00");
        assertEquals(TransactionStatus.REJECTED, r.status());
        assertEquals(ErrorCategory.INVALID_REQUEST, r.errorCategory());
    }

    @Test
    void failedTransferLeavesBothBalancesUntouched() throws Exception {
        TransactionResult r = transfer("R-8", "ACC_A", "ACC_INACTIVE", "100.00");
        assertEquals(TransactionStatus.REJECTED, r.status());
        assertTrue(sameAmount("10000.00", balance("ACC_A")));
        assertTrue(sameAmount("500.00", balance("ACC_INACTIVE")));
    }

    @Test
    void successfulTransferMovesMoneyAtomically() throws Exception {
        TransactionResult r = transfer("R-9", "ACC_A", "ACC_B", "2500.00");
        assertEquals(TransactionStatus.SUCCESS, r.status());
        assertTrue(sameAmount("7500.00", balance("ACC_A")));
        assertTrue(sameAmount("12500.00", balance("ACC_B")));
    }

    /**
     * Forces a real database error mid-transaction: the credit overflows DECIMAL(15,2).
     * The money transaction must roll back completely and the outcome be recorded as FAILED.
     */
    @Test
    void databaseErrorRollsBackAndIsRecordedAsFailed() throws Exception {
        TransactionResult r = deposit("R-10", "ACC_A", "9999999999999.99");
        assertEquals(TransactionStatus.FAILED, r.status());
        assertEquals(ErrorCategory.SYSTEM_ERROR, r.errorCategory());
        assertTrue(sameAmount("10000.00", balance("ACC_A")));
        assertEquals("FAILED", scalar("SELECT status FROM transactions WHERE transaction_id = 'R-10'"));
        assertEquals("SYSTEM_ERROR",
                scalar("SELECT error_category FROM failed_transaction WHERE transaction_id = 'R-10'"));
    }
}