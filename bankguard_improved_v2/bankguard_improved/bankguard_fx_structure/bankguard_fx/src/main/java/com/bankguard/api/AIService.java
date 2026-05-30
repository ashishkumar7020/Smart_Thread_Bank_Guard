package com.bankguard.api;

import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;

import java.util.concurrent.CompletableFuture;

public interface AIService {
    CompletableFuture<PredictionDTO> analyze(Transaction transaction);
}
