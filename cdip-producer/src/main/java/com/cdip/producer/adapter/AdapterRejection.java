package com.cdip.producer.adapter;

/**
 * One record, message or row an adapter could not turn into a canonical event: a Layer 1 (STR)
 * structural failure. Always a hard reject; there is no warn severity at this layer.
 *
 * @param ruleId      one of {@code STR-01}..{@code STR-12}
 * @param recordRef   position within the file (message #, row #, segment line), for the ledger
 *                    and quarantine
 * @param message     human-readable cause; must never contain PHI
 * @param rawFragment the rejected content, kept for quarantine and replay
 */
public record AdapterRejection(String ruleId, String recordRef, String message, String rawFragment) {
}
