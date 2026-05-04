package com.email.writer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;

@Service
public class EmailGeneratorService {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String apiKey;
    private final String baseUrl;

    // ✅ Constructor (clean)
    public EmailGeneratorService(
            @Value("${gemini.api.url}") String baseUrl,
            @Value("${gemini.api.key}") String geminiApiKey) {

        this.apiKey = geminiApiKey;
        this.baseUrl = baseUrl;
    }

    public String generateEmailReply(EmailRequest emailRequest) {

        // BUILD PROMPT
        String prompt = buildPrompt(emailRequest);

        // JSON safe
        String safePrompt = prompt.replace("\"", "\\\"");

        String requestBody = String.format("""
        {
          "contents": [
            {
              "parts": [
                {
                  "text": "%s"
                }
              ]
            }
          ]
        }
        """, safePrompt);

        // HEADERS
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

        // ✅ API CALL (RestTemplate)
        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl + "/v1beta/models/gemini-3-flash-preview:generateContent",
                entity,
                String.class
        );

        String responseBody = response.getBody();

        // EXTRACT RESPONSE
        return extractResponseContent(responseBody);
    }

    private String extractResponseContent(String response) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(response);

            return root.path("candidates")
                    .get(0)
                    .path("content")
                    .path("parts")
                    .get(0)
                    .path("text")
                    .asText();

        } catch (Exception e) {
            e.printStackTrace();
            return "Error extracting response";
        }
    }

    private String buildPrompt(EmailRequest emailRequest) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("Generate a professional email reply.\n");
        prompt.append("ONLY one reply.\n");
        prompt.append("Around 70 words.\n");
        prompt.append("No subject, only body.\n\n");

        if (emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()) {
            prompt.append("Use ").append(emailRequest.getTone()).append(" tone.\n");
        }

        prompt.append("Original Email:\n")
                .append(emailRequest.getEmailContent());

        return prompt.toString();
    }
}