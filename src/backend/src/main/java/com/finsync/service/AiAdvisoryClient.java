package com.finsync.service;

import java.util.Map;
import java.util.Optional;

public interface AiAdvisoryClient {

    /**
     * Calls the external Python/Gemini advisory service with a PII-stripped payload.
     * Returns Optional.empty() when unconfigured or unavailable so caller can fall back to BASIC.
     */
    Optional<Map<String, Object>> analyze(Map<String, Object> anonymizedPayload);
}
