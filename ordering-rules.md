# Ordering Rules

## Strategy for Deterministic Ordering

To ensure the Shadow Ledger maintains a consistent and correct state, we employ the following ordering strategy:

1.  **Kafka Partitioning by Account ID**:
    *   All events are produced to the `transactions.raw` topic.
    *   We use `accountId` as the Kafka Message Key.
    *   This guarantees that all events for a specific account are delivered to the same Kafka partition.
    *   Kafka guarantees strict ordering within a partition.

2.  **In-Memory Sorting (Tie-Breaking)**:
    *   In the case of batch processing or reprocessing, events are sorted primarily by `timestamp` (ascending).
    *   If timestamps are identical, we sort by `eventId` (lexicographical) to ensure determinism.
    *   *Note*: Since we process events correctly one-by-one as they arrive from Kafka, the primary ordering authority is the Producer's send order, which should align with logical time.

3.  **Deduplication**:
    *   We maintain an idempotent consumer design.
    *   Before processing any event, we check if `eventId` already exists in the `ledger` table.
    *   Duplicate events are silently ignored to prevent double-spending.

## Implementation Details

*   **Producer**: Uses `StringSerializer` for keys, ensuring `accountId` hashes consistently.
*   **Consumer**: Single-threaded per partition (default Spring Kafka behavior).
*   **Database**: Uses transactional writes to ensure an event is only marked as "processed" (saved) if the balance update is valid.
