package com.finsync.finance.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class IdempotencyService {
    private final Map<String, RequestRecord> store = new ConcurrentHashMap<>();

    public String deduplicate(String requestId, String canonicalPayloadHash, String responsePayload) {
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("requestId is required.");
        }
        if (canonicalPayloadHash == null || canonicalPayloadHash.isBlank()) {
            throw new IllegalArgumentException("canonicalPayloadHash is required.");
        }

        RequestRecord existing = store.get(requestId);
        if (existing == null) {
            store.put(requestId, new RequestRecord(canonicalPayloadHash, responsePayload));
            return responsePayload;
        }

        if (existing.canonicalPayloadHash.equals(canonicalPayloadHash)) {
            return existing.responsePayload;
        }

        throw new IllegalStateException("Request ID is already used with different payload content.");
    }

    private record RequestRecord(String canonicalPayloadHash, String responsePayload) {
    }
}
