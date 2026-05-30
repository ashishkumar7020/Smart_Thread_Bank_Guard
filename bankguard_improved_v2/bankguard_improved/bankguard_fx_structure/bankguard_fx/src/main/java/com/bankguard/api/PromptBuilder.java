package com.bankguard.api;

import com.bankguard.model.Transaction;

public class PromptBuilder {
    public String build(Transaction t) {
        return """
                You are BankGuard AI, a banking fraud analyst. Analyze this banking transaction using the provided behavioral dataset fields.
                Return ONLY valid JSON.
                Do not return markdown.
                Do not wrap the JSON in ``` fences.
                Do not write any explanation outside JSON.

                Format:
                {"riskScore":82,"status":"HIGH_RISK","prediction":"SUSPICIOUS","riskLevel":"HIGH","confidence":91,"reason":"Rapid high-value suspicious transfer"}

                Transaction:
                transaction_id: %s
                sender_account: %s
                receiver_account: %s
                amount: %s
                hour_of_day: %d
                is_new_receiver: %s
                is_blacklisted_receiver: %s
                transactions_last_10min: %d
                device_changed: %s
                amount_to_balance_ratio: %s
                risk_score_from_dataset: %d
                device_info: %s
                location: %s
                message: %s

                Allowed status values: GENUINE, SUSPICIOUS, HIGH_RISK, BLOCKED.
                Allowed prediction values: GENUINE, SUSPICIOUS, FRAUD.
                Allowed riskLevel values: LOW, MEDIUM, HIGH, CRITICAL.

                Scoring guide:
                0-30 GENUINE, 31-60 SUSPICIOUS, 61-84 HIGH_RISK, 85-100 BLOCKED.
                Consider transfer size, rapid frequency, device changes, blacklisted receiver, unusual time,
                balance ratio, new receiver behavior, and whether the narrative looks normal or suspicious.
                """.formatted(
                safe(t.getTransactionId()), safe(t.getSenderAccount()), safe(t.getReceiverAccount()), t.getAmount(),
                t.getHourOfDay(), t.isNewReceiver(), t.isBlacklistedReceiver(), t.getTransactionsLast10min(),
                t.isDeviceChanged(), t.getAmountToBalanceRatio(), t.getRiskScore(), safe(t.getDeviceInfo()),
                safe(t.getLocation()), safe(t.getMessage()));
    }

    private String safe(String v) {
        return v == null ? "" : v.replace('\n', ' ').replace('\r', ' ');
    }
}
