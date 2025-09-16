package com.wallet.dto;

import com.wallet.entity.WalletTransaction;
import com.wallet.enums.OperationType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class TransactionResponse {
    private UUID walletId;
    private OperationType operationType;
    private BigDecimal amount;
    private BigDecimal previousBalance;
    private BigDecimal newBalance;
    private LocalDateTime timestamp;

    public static TransactionResponse fromTransaction(WalletTransaction transaction) {
        TransactionResponse response = new TransactionResponse();
        response.setWalletId(transaction.getWalletId());
        response.setOperationType(transaction.getOperationType());
        response.setAmount(transaction.getAmount());
        response.setPreviousBalance(transaction.getPreviousBalance());
        response.setNewBalance(transaction.getNewBalance());
        response.setTimestamp(transaction.getCreatedAt());
        return response;
    }
}