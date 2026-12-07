package com.banking;

import com.banking.model.TransactionResult;
import com.banking.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyTest extends DbTestBase {

    /** Mandatory scenario: balance 10,000, concurrent withdrawals of 7,000 and 5,000. Repeated 50 times. */
    @Test
    void bothWithdrawalsCannotSucceed() throws Exception {
        for (int round = 0; round < 50; round++) {
            setBalance("ACC_A", "10000.00");
            String id7 = "W7K-" + round;
            String id5 = "W5K-" + round;

            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Future<TransactionResult> f7 = pool.submit(() -> {
                ready.countDown(); go.await();
                return withdraw(id7, "ACC_A", "7000.00");
            });
            Future<TransactionResult> f5 = pool.submit(() -> {
                ready.countDown(); go.await();
                return withdraw(id5, "ACC_A", "5000.00");
            });
            ready.await();
            go.countDown();                       // release both threads at the same moment
            TransactionResult r7 = f7.get();
            TransactionResult r5 = f5.get();
            pool.shutdown();

            int successes = (r7.status() == TransactionStatus.SUCCESS ? 1 : 0)
                    + (r5.status() == TransactionStatus.SUCCESS ? 1 : 0);
            assertEquals(1, successes, "exactly one withdrawal must succeed (round " + round + ")");

            BigDecimal bal = balance("ACC_A");
            assertTrue(bal.signum() >= 0, "balance must never be negative");
            assertTrue(sameAmount("3000.00", bal) || sameAmount("5000.00", bal),
                    "unexpected balance " + bal + " in round " + round);
        }
    }

    /** 200 concurrent deposits of 10 on one account: a lost update would leave the total short. */
    @Test
    void concurrentDepositsLoseNoUpdates() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<TransactionResult>> futures = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            final int k = i;
            futures.add(pool.submit(() -> deposit("DEP-" + k, "ACC_A", "10.00")));
        }
        for (Future<TransactionResult> f : futures) {
            assertEquals(TransactionStatus.SUCCESS, f.get().status());
        }
        pool.shutdown();
        assertTrue(sameAmount("12000.00", balance("ACC_A")));
    }

    /** A->B and B->A at the same time: ordered locking prevents deadlock; total money is conserved. */
    @Test
    void oppositeTransfersConserveMoneyAndDoNotFail() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<TransactionResult>> futures = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            final int k = i;
            futures.add(pool.submit(() -> k % 2 == 0
                    ? transfer("TRF-" + k, "ACC_A", "ACC_B", "10.00")
                    : transfer("TRF-" + k, "ACC_B", "ACC_A", "10.00")));
        }
        for (Future<TransactionResult> f : futures) {
            assertEquals(TransactionStatus.SUCCESS, f.get().status());
        }
        pool.shutdown();
        BigDecimal total = balance("ACC_A").add(balance("ACC_B"));
        assertTrue(sameAmount("20000.00", total), "money must be conserved, got " + total);
    }
}