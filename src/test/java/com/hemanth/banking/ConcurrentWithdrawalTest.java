package com.hemanth.banking;

import com.hemanth.banking.dto.AccountResponse;
import com.hemanth.banking.dto.RegisterRequest;
import com.hemanth.banking.exception.InsufficientFundsException;
import com.hemanth.banking.service.AccountService;
import com.hemanth.banking.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shows why the row lock matters: 20 threads try to withdraw 100 each from an account
 * holding 1000, all at the same moment. Exactly 10 must succeed and the balance must end at
 * exactly 0. Without the lock, two threads could read the same balance and both succeed.
 */
@SpringBootTest(properties = "spring.datasource.hikari.maximum-pool-size=50")
class ConcurrentWithdrawalTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AccountService accountService;

    @Test
    void concurrentWithdrawalsNeverOverdrawTheAccount() throws Exception {
        String email = "concurrent-" + UUID.randomUUID() + "@example.com";
        authService.register(new RegisterRequest("Concurrent User", email, "secret123"));
        String account = accountService.openAccount(email).accountNumber();
        accountService.deposit(account, new BigDecimal("1000"), null, email);

        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startTogether = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                startTogether.await();
                try {
                    accountService.withdraw(account, new BigDecimal("100"), null, email);
                    succeeded.incrementAndGet();
                } catch (InsufficientFundsException e) {
                    rejected.incrementAndGet();
                }
                return null;
            }));
        }
        startTogether.countDown();
        for (Future<?> future : futures) {
            future.get(60, TimeUnit.SECONDS); // rethrows any unexpected error
        }
        pool.shutdown();

        AccountResponse finalState = accountService.getAccount(account, email);
        assertThat(succeeded.get()).isEqualTo(10);
        assertThat(rejected.get()).isEqualTo(10);
        assertThat(finalState.balance()).isEqualByComparingTo("0");
    }
}
