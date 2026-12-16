package com.finsync.finance.service;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ImageMediaSupport {
    private ImageMediaSupport() {
    }

    public static String detectContentType(byte[] content, String errorMessage) {
        if (content.length >= 8
            && content[0] == (byte) 0x89
            && content[1] == 0x50
            && content[2] == 0x4e
            && content[3] == 0x47
            && content[4] == 0x0d
            && content[5] == 0x0a
            && content[6] == 0x1a
            && content[7] == 0x0a) {
            return "image/png";
        }
        if (content.length >= 3
            && content[0] == (byte) 0xff
            && content[1] == (byte) 0xd8
            && content[2] == (byte) 0xff) {
            return "image/jpeg";
        }
        if (content.length >= 12
            && new String(content, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
            && new String(content, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return "image/webp";
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
    }
}
