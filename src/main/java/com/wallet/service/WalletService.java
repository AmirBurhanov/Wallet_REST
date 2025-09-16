package com.wallet.service;

import com.wallet.entity.Wallet;
import com.wallet.entity.WalletTransaction;
import com.wallet.enums.OperationType;
import com.wallet.exception.InsufficientFundsException;
import com.wallet.exception.WalletNotFoundException;
import com.wallet.repository.WalletRepository;
import com.wallet.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public BigDecimal getBalance(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId))
                .getBalance();
    }

    @Transactional
    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttemptsExpression = "${wallet.transaction.retry-attempts:3}",
            backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public WalletTransaction processTransaction(UUID walletId, OperationType operationType, BigDecimal amount) {

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseGet(() -> {
                    Wallet newWallet = new Wallet();
                    newWallet.setId(walletId);
                    newWallet.setBalance(BigDecimal.ZERO);
                    return walletRepository.save(newWallet);
                });

        BigDecimal previousBalance = wallet.getBalance();
        BigDecimal newBalance;

        if (operationType == OperationType.DEPOSIT) {
            newBalance = previousBalance.add(amount);
        } else if (operationType == OperationType.WITHDRAW) {
            if (previousBalance.compareTo(amount) < 0) {
                throw new InsufficientFundsException(walletId, previousBalance, amount);
            }
            newBalance = previousBalance.subtract(amount);
        } else {
            throw new IllegalArgumentException("Invalid operation type: " + operationType);
        }

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        WalletTransaction transaction = WalletTransaction.builder()
                .walletId(walletId)
                .operationType(operationType)
                .amount(amount)
                .previousBalance(previousBalance)
                .newBalance(newBalance)
                .build();

        return transactionRepository.save(transaction);
    }

    public boolean walletExists(UUID walletId) {
        return walletRepository.existsById(walletId);
    }
}