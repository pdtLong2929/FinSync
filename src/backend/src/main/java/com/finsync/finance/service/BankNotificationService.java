package com.finsync.finance.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.finsync.analysis.client.AiServiceClient;
import com.finsync.finance.repository.WalletRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BankNotificationService {

    private final AiServiceClient aiServiceClient;
    private final WalletRepository walletRepository;

    public BankNotificationService(AiServiceClient aiServiceClient, WalletRepository walletRepository) {
        this.aiServiceClient = aiServiceClient;
        this.walletRepository = walletRepository;
    }

    public record BankAlertParseRequest(
        @Size(max = 100) String source,
        @NotBlank @Size(max = 8000) String text
    ) {
    }

    public record BankAlertParseResponse(
        boolean accepted,
        String reason,
        String source,
        String direction,
        String amount,
        String currency,
        String referenceCode,
        String suggestedNote
    ) {
    }

    public BankAlertParseResponse parse(Long userId, BankAlertParseRequest request) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
        String source = request.source() == null || request.source().isBlank()
            ? "BankAlert"
            : request.source().trim();
        try {
            JsonNode node = aiServiceClient.parseBankNotification(Map.of(
                "source", source,
                "text", request.text()
            ));
            return new BankAlertParseResponse(
                node.path("accepted").asBoolean(false),
                node.path("reason").asText("UNAVAILABLE"),
                node.path("source").asText(source),
                node.path("direction").asText("UNKNOWN"),
                node.path("amount").isNull() ? null : node.path("amount").asText(null),
                node.path("currency").isNull() ? null : node.path("currency").asText(null),
                node.path("referenceCode").isNull() ? null : node.path("referenceCode").asText(null),
                node.path("suggestedNote").isNull() ? null : node.path("suggestedNote").asText(null)
            );
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Bank alert parser service is temporarily unavailable.",
                ex
            );
        }
    }
}
