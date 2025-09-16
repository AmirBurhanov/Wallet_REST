package com.wallet.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.dto.TransactionRequest;
import com.wallet.entity.WalletTransaction;
import com.wallet.enums.OperationType;
import com.wallet.exception.InsufficientFundsException;
import com.wallet.exception.WalletNotFoundException;
import com.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WalletController.class)
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private WalletService walletService;

    private final UUID testWalletId = UUID.randomUUID();

    @Test
    void processTransaction_Deposit_ShouldReturnSuccess() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("100.00"));

        // 1. Создаем mock-транзакцию
        WalletTransaction mockTransaction = new WalletTransaction();
        mockTransaction.setId(1L);
        mockTransaction.setWalletId(testWalletId);
        mockTransaction.setOperationType(OperationType.DEPOSIT);
        mockTransaction.setAmount(new BigDecimal("100.00"));


        // 2. Настраиваем заглушку на возврат транзакции
        when(walletService.processTransaction(
                any(UUID.class),
                any(OperationType.class),
                any(BigDecimal.class))
        ).thenReturn(mockTransaction);

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                // 3. (Опционально) Добавляем проверки ответа
                .andExpect(jsonPath("$.walletId").value(testWalletId.toString()))
                .andExpect(jsonPath("$.operationType").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(100.00));
    }

    @Test
    void processTransaction_InvalidRequest_ShouldReturnBadRequest() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("-100.00")); // Negative amount

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void processTransaction_WalletNotFound_ShouldReturnNotFound() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("100.00"));

        when(walletService.processTransaction(any(), any(), any()))
                .thenThrow(new WalletNotFoundException(testWalletId));

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("WALLET_NOT_FOUND"));
    }

    @Test
    void processTransaction_InsufficientFunds_ShouldReturnBadRequest() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("1000.00"));

        when(walletService.processTransaction(any(), any(), any()))
                .thenThrow(new InsufficientFundsException(testWalletId,
                        new BigDecimal("100.00"), new BigDecimal("1000.00")));

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_FUNDS"));
    }

    @Test
    void getBalance_ValidWallet_ShouldReturnBalance() throws Exception {
        when(walletService.getBalance(testWalletId)).thenReturn(new BigDecimal("500.00"));

        mockMvc.perform(get("/api/v1/wallets/{walletId}", testWalletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(testWalletId.toString()))
                .andExpect(jsonPath("$.balance").value(500.00));
    }

    @Test
    void getBalance_WalletNotFound_ShouldReturnNotFound() throws Exception {
        when(walletService.getBalance(testWalletId))
                .thenThrow(new WalletNotFoundException(testWalletId));

        mockMvc.perform(get("/api/v1/wallets/{walletId}", testWalletId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("WALLET_NOT_FOUND"));
    }
}