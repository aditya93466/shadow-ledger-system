# Correction Strategy

## Overview

The Drift Correction Service ensures the Shadow Ledger remains consistent with the Core Banking System (CBS).

## Drift Detection Logic

1.  **Input**: A JSON list of CBS balances: `[{ "accountId": "A10", "reportedBalance": 700 }]`.
2.  **Comparison**:
    *   The service iterates through each entry.
    *   It queries the local `ledger` table for the *current shadow balance* of that account.
    *   Logic: `Diff = ReportedCBS - ShadowLedger`.
3.  **Threshold**:
    *   We check if `Math.abs(Diff) > 0.01` to account for floating-point errors.

## Correction Generation

If a drift is detected, we generate a **Correction Event**:

*   **Case 1: Positive Diff (Reported > Shadow)**
    *   Meaning: The ledger is missing money (or has extra debits).
    *   Action: Create a **CREDIT** event.
    *   Amount: `Diff`.

*   **Case 2: Negative Diff (Reported < Shadow)**
    *   Meaning: The ledger has too much money (or missing debits).
    *   Action: Create a **DEBIT** event.
    *   Amount: `Math.abs(Diff)`.

## Event Propagation

*   The Correction Event is assigned a unique ID starting with `CORR-`.
*   It is published to the `transactions.corrections` Kafka topic.
*   The **Shadow Ledger Service** consumes this topic and updates the ledger, bringing `ShadowBalance` to match `ReportedBalance`.
