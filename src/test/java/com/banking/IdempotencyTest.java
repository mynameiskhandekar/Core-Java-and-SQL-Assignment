package com.banking;

import com.banking.model.TransactionResult;
import com.banking.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyTest extends DbTestBase {

    @Test
    void repeatedTransactionIdChangesBalanceOnlyOnce() throws Exception {
        TransactionResult first = deposit("DUP-1", "ACC_A", "100.00");
        TransactionResult second = deposit("DUP-1", "ACC_A", "100.00");

        assertEquals(TransactionStatus.SUCCESS, first.status());
        assertEquals(TransactionStatus.DUPLICATE, second.status());
        assertTrue(sameAmount("10100.00", balance("ACC_A")));
        assertEquals("1", scalar("SELECT COUNT(*) FROM transactions WHERE transaction_id = 'DUP-1'"));
    }

    @Test
    void sameIdSubmittedByTenThreadsAtOnceAppliesOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch ready = new CountDownLatch(10);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<TransactionResult>> futures = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown(); go.await();
                return deposit("DUP-RACE", "ACC_A", "100.00");
            }));
        }
        ready.await();
        go.countDown();

        int success = 0;
        int duplicate = 0;
        for (Future<TransactionResult> f : futures) {
            TransactionStatus s = f.get().status();
            if (s == TransactionStatus.SUCCESS) success++;
            if (s == TransactionStatus.DUPLICATE) duplicate++;
        }
        pool.shutdown();

        assertEquals(1, success);
        assertEquals(9, duplicate);
        assertTrue(sameAmount("10100.00", balance("ACC_A")));
        assertEquals("1", scalar("SELECT COUNT(*) FROM transactions WHERE transaction_id = 'DUP-RACE'"));
    }
}