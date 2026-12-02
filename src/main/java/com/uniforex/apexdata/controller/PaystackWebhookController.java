package com.uniforex.apexdata.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniforex.apexdata.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/webhooks")
public class PaystackWebhookController {

    private static final Logger log = LoggerFactory.getLogger(PaystackWebhookController.class);

    @Value("${paystack.secret.key}")
    private String paystackSecretKey;

    @Value("${apexdata.premium.whatsapp.link}")
    private String premiumWhatsappLink;

    private final ObjectMapper objectMapper;
    private final EmailService emailService;
    private final Set<String> processedReferences = ConcurrentHashMap.newKeySet();

    public PaystackWebhookController(ObjectMapper objectMapper, EmailService emailService) {
        this.objectMapper = objectMapper;
        this.emailService = emailService;
    }

    @PostMapping("/paystack")
    public ResponseEntity<String> handlePaystackWebhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "x-paystack-signature", required = false) String signature) {

        if (signature == null || !isValidSignature(rawPayload, signature)) {
            log.warn("Rejected Paystack webhook with invalid signature");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid signature");
        }

        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String event = root.path("event").asText();

            if ("charge.success".equals(event)) {
                JsonNode data = root.path("data");
                String reference = data.path("reference").asText();

                // Prevent duplicate emails if Paystack retries the same event
                if (!processedReferences.add(reference)) {
                    log.info("Duplicate Paystack webhook ignored for ref: {}", reference);
                    return ResponseEntity.ok("Already processed");
                }

                JsonNode customer = data.path("customer");
                String email = customer.path("email").asText();
                JsonNode firstNameNode = customer.path("first_name");
                String firstName = (firstNameNode.isMissingNode() || firstNameNode.isNull() || firstNameNode.asText().isBlank())
                        ? "Trader"
                        : firstNameNode.asText().trim();

                // Paystack sends amounts in cents. (49900 -> 499.00)
                double amountZar = data.path("amount").asDouble() / 100.0;

                emailService.sendFoundingMemberWelcome(
                        email, firstName, amountZar, reference, premiumWhatsappLink
                );
            }

            return ResponseEntity.ok("Webhook received");
        } catch (Exception e) {
            log.error("Failed to process Paystack webhook", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Webhook error");
        }
    }

    private boolean isValidSignature(String payload, String expectedSignature) {
        try {
            Mac sha512Hmac = Mac.getInstance("HmacSHA512");
            SecretKeySpec keySpec = new SecretKeySpec(
                    paystackSecretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA512"
            );
            sha512Hmac.init(keySpec);
            byte[] hash = sha512Hmac.doFinal(payload.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }

            return MessageDigest.isEqual(
                    hex.toString().getBytes(StandardCharsets.UTF_8),
                    expectedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            log.error("Signature verification error", e);
            return false;
        }
    }
}