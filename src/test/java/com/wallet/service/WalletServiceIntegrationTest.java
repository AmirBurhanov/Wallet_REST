package com.wallet.service;

import com.wallet.entity.Wallet;
import com.wallet.enums.OperationType;
import com.wallet.exception.InsufficientFundsException;
import com.wallet.exception.WalletNotFoundException;
import com.wallet.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WalletServiceIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    private UUID walletId;

    @BeforeEach
    void setUp() {
        Wallet wallet = Wallet.builder()
                .id(UUID.randomUUID())
                .balance(new BigDecimal("1000.00"))
                .build();
        walletRepository.save(wallet);
        walletId = wallet.getId();
    }

    @Test
    void processTransaction_Deposit_ShouldIncreaseBalance() {
        var transaction = walletService.processTransaction(
                walletId, OperationType.DEPOSIT, new BigDecimal("500.00"));

        BigDecimal newBalance = walletService.getBalance(walletId);
        assertEquals(0, new BigDecimal("1500.00").compareTo(newBalance));
        assertEquals(0, new BigDecimal("1500.00").compareTo(transaction.getNewBalance()));
    }

    @Test
    void processTransaction_Withdraw_ShouldDecreaseBalance() {
        var transaction = walletService.processTransaction(
                walletId, OperationType.WITHDRAW, new BigDecimal("300.00"));

        BigDecimal newBalance = walletService.getBalance(walletId);
        assertEquals(0, new BigDecimal("700.00").compareTo(newBalance));
        assertEquals(0, new BigDecimal("700.00").compareTo(transaction.getNewBalance()));
    }

    @Test
    void processTransaction_InsufficientFunds_ShouldThrowException() {
        assertThrows(InsufficientFundsException.class, () ->
                walletService.processTransaction(
                        walletId, OperationType.WITHDRAW, new BigDecimal("2000.00")));
    }

    @Test
    void processTransaction_NonExistentWallet_ShouldThrowException() {
        UUID nonExistentId = UUID.randomUUID();
        assertThrows(WalletNotFoundException.class, () ->
                walletService.processTransaction(
                        nonExistentId, OperationType.DEPOSIT, new BigDecimal("100.00")));
    }

    @Test
    void concurrentTransactions_ShouldMaintainConsistency() throws InterruptedException {
        int numberOfThreads = 10;
        ExecutorService executorService = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(numberOfThreads);

        for (int i = 0; i < numberOfThreads; i++) {
            executorService.submit(() -> {
                try {
                    walletService.processTransaction(
                            walletId, OperationType.DEPOSIT, new BigDecimal("100.00"));
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executorService.shutdown();

        BigDecimal finalBalance = walletService.getBalance(walletId);
        assertEquals(0, new BigDecimal("2000.00").compareTo(finalBalance));
    }
}