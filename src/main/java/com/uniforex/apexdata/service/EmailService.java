package com.uniforex.apexdata.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    @Value("${brevo.api.key}")
    private String brevoApiKey;

    @Value("${brevo.sender.email}")
    private String senderEmail;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public EmailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public void sendFoundingMemberWelcome(
            String recipientEmail,
            String firstName,
            double amountZar,
            String reference,
            String whatsappLink) {

        String safeName = firstName.replace("<", "&lt;").replace(">", "&gt;");
        String formattedAmount = String.format("R%.2f ZAR", amountZar);

        String htmlBody = """
                <div style="background-color:#000000;color:#ffffff;font-family:Inter,Arial,sans-serif;padding:32px 20px;">
                  <div style="max-width:580px;margin:0 auto;background-color:#0E1015;border:1px solid #222228;border-radius:10px;padding:32px;">
                    <div style="font-size:20px;font-weight:900;letter-spacing:2px;margin-bottom:20px;">
                      APEX<span style="color:#2563EB;">DATA</span>
                      <span style="font-size:11px;color:#71717A;font-weight:600;margin-left:8px;">BY THE UNIVERSITY OF FOREX</span>
                    </div>

                    <h2 style="margin:0 0 12px;font-size:22px;color:#ffffff;">Payment Confirmed — Welcome to the Desk</h2>
                    <p style="color:#A1A1AA;font-size:15px;line-height:1.6;margin:0 0 24px;">
                      Hi %s, thank you for joining the ApexData Founding Membership. Your payment has been verified.
                    </p>

                    <div style="background-color:#08080A;border:1px solid #1E1E24;border-radius:8px;padding:18px;margin-bottom:24px;">
                      <div style="font-size:12px;color:#60A5FA;font-weight:700;letter-spacing:1px;margin-bottom:12px;">PAYMENT RECEIPT</div>
                      <table style="width:100%%;font-size:14px;color:#E4E4E7;border-collapse:collapse;">
                        <tr><td style="padding:6px 0;color:#888888;">Plan</td><td style="padding:6px 0;text-align:right;font-weight:600;">Founding Member Pass (Quarterly)</td></tr>
                        <tr><td style="padding:6px 0;color:#888888;">Amount Paid</td><td style="padding:6px 0;text-align:right;font-weight:700;color:#00ff88;">%s</td></tr>
                        <tr><td style="padding:6px 0;color:#888888;">Reference</td><td style="padding:6px 0;text-align:right;font-family:monospace;">%s</td></tr>
                        <tr><td style="padding:6px 0;color:#888888;">Account Email</td><td style="padding:6px 0;text-align:right;">%s</td></tr>
                      </table>
                    </div>

                    <div style="margin-bottom:24px;">
                      <div style="font-size:13px;font-weight:700;color:#ffffff;margin-bottom:10px;">STEP 1: JOIN THE PRIVATE WHATSAPP DESK</div>
                      <a href="%s" style="display:inline-block;background-color:#2563EB;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:12px 22px;border-radius:6px;">
                        Join Premium WhatsApp Group →
                      </a>
                      <p style="color:#71717A;font-size:12px;margin:8px 0 0;">Please keep this invite link private—it is for paying members only.</p>
                    </div>

                    <div style="border-top:1px solid #1E1E24;padding-top:18px;">
                      <div style="font-size:13px;font-weight:700;color:#ffffff;margin-bottom:6px;">STEP 2: ACCESS THE APEXDATA TERMINAL</div>
                      <p style="color:#A1A1AA;font-size:14px;line-height:1.6;margin:0;">
                        Go to <a href="https://apexdata-dpr.pages.dev" style="color:#60A5FA;">apexdata-dpr.pages.dev</a>, click <strong>Member Login</strong>, and sign up using <strong>%s</strong>. Your terminal access will be activated shortly.
                      </p>
                    </div>

                    <p style="color:#52525B;font-size:12px;margin-top:28px;border-top:1px solid #18181D;padding-top:16px;">
                      Need help? Reply directly to this email.<br/>
                      — The University of Forex | ApexData
                    </p>
                  </div>
                </div>
                """.formatted(safeName, formattedAmount, reference, recipientEmail, whatsappLink, recipientEmail);

        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", "ApexData | University of Forex", "email", senderEmail),
                "replyTo", Map.of("name", "ApexData Support", "email", senderEmail),
                "to", List.of(Map.of("email", recipientEmail, "name", safeName)),
                "subject", "Welcome to ApexData — Payment Receipt & Private WhatsApp Invite",
                "htmlContent", htmlBody
        );

        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BREVO_API_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .header("api-key", brevoApiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Welcome email sent to {} (ref: {})", recipientEmail, reference);
            } else {
                log.error("Brevo API failed ({}): {}", response.statusCode(), response.body());
            }
        } catch (Exception e) {
            log.error("Error sending Brevo email to {}", recipientEmail, e);
        }
    }
}