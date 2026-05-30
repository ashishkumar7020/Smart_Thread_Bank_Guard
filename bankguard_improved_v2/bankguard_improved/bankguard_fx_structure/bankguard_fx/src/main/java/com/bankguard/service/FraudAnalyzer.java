package com.bankguard.service;

import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;

public interface FraudAnalyzer {
    PredictionDTO analyze(Transaction transaction);
}
