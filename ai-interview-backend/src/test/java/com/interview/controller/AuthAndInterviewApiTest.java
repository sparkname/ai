package com.interview.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.entity.InterviewEvaluation;
import com.interview.entity.InterviewRecord;
import com.interview.entity.User;
import com.interview.repository.InterviewEvaluationRepository;
import com.interview.repository.InterviewRecordRepository;
import com.interview.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("注册登录、鉴权与评估归属")
class AuthAndInterviewApiTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InterviewRecordRepository interviewRecordRepository;

    @Autowired
    private InterviewEvaluationRepository evaluationRepository;

    @Test
    @DisplayName("注册后可以登录并读取当前用户")
    void registerLoginAndMe() throws Exception {
        String username = uniqueName("user");
        String ip = uniqueIp();

        HttpResponse<String> registerResult = postJson("/api/auth/register", ip, """
                {"username":"%s","password":"password123"}
                """.formatted(username));
        assertThat(registerResult.statusCode()).isEqualTo(HttpStatus.OK.value());
        JsonNode registerBody = objectMapper.readTree(registerResult.body());
        assertThat(registerBody.get("token").asText()).isNotBlank();
        assertThat(registerBody.get("user").get("username").asText()).isEqualTo(username);

        HttpResponse<String> loginResult = postJson("/api/auth/login", ip, """
                {"username":"%s","password":"password123"}
                """.formatted(username));
        assertThat(loginResult.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(objectMapper.readTree(loginResult.body()).get("token").asText()).isNotBlank();

        HttpResponse<String> meResult = get("/api/auth/me", registerBody.get("token").asText());
        assertThat(meResult.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(objectMapper.readTree(meResult.body()).get("username").asText()).isEqualTo(username);
    }

    @Test
    @DisplayName("错误密码返回 401")
    void loginFailsWithWrongPassword() throws Exception {
        String username = uniqueName("bad");
        String ip = uniqueIp();

        HttpResponse<String> registerResult = postJson("/api/auth/register", ip, """
                {"username":"%s","password":"password123"}
                """.formatted(username));
        assertThat(registerResult.statusCode()).isEqualTo(HttpStatus.OK.value());

        HttpResponse<String> loginResult = postJson("/api/auth/login", ip, """
                {"username":"%s","password":"wrong-password"}
                """.formatted(username));
        assertThat(loginResult.statusCode()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(objectMapper.readTree(loginResult.body()).get("error").asText())
                .isEqualTo("用户名或密码错误");
    }

    @Test
    @DisplayName("未登录不能读取面试历史")
    void historyRequiresLogin() throws Exception {
        HttpResponse<String> result = get("/api/interviews/my", null);
        assertThat(result.statusCode()).isIn(401, 403);
    }

    @Test
    @DisplayName("用户只能查看自己的面试和评估")
    void usersCanOnlyAccessOwnInterviewAndEvaluation() throws Exception {
        String ownerName = uniqueName("owner");
        String otherName = uniqueName("other");

        String ownerToken = register(ownerName, uniqueIp());
        String otherToken = register(otherName, uniqueIp());

        User owner = userRepository.findByUsername(ownerName).orElseThrow();
        InterviewRecord record = interviewRecordRepository.save(InterviewRecord.builder()
                .user(owner)
                .topic("Java 后端开发")
                .company("阿里巴巴")
                .position("Java 开发工程师")
                .difficulty("MEDIUM")
                .status(InterviewRecord.InterviewStatus.COMPLETED)
                .evaluationStatus("COMPLETED")
                .build());
        evaluationRepository.save(InterviewEvaluation.builder()
                .record(record)
                .overallScore(82)
                .technicalScore(84)
                .communicationScore(80)
                .problemSolvingScore(81)
                .strengths("概念清楚")
                .weaknesses("细节不足")
                .suggestions("继续练习")
                .detailedFeedback("整体表现良好")
                .build());

        HttpResponse<String> history = get("/api/interviews/my", ownerToken);
        assertThat(history.statusCode()).isEqualTo(HttpStatus.OK.value());
        JsonNode historyBody = objectMapper.readTree(history.body());
        assertThat(historyBody.get(0).get("id").asLong()).isEqualTo(record.getId());
        assertThat(historyBody.get(0).get("overallScore").asInt()).isEqualTo(82);

        HttpResponse<String> detail = get("/api/interviews/" + record.getId(), ownerToken);
        assertThat(detail.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(objectMapper.readTree(detail.body()).get("position").asText())
                .isEqualTo("Java 开发工程师");

        HttpResponse<String> evaluation = get("/api/evaluations/" + record.getId(), ownerToken);
        assertThat(evaluation.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(objectMapper.readTree(evaluation.body()).get("overallScore").asInt()).isEqualTo(82);

        assertThat(get("/api/interviews/" + record.getId(), otherToken).statusCode())
                .isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(get("/api/evaluations/" + record.getId(), otherToken).statusCode())
                .isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    @DisplayName("超时仍停在生成中的评估可以重新生成")
    void stalePendingEvaluationCanBeRetried() throws Exception {
        String ownerName = uniqueName("stale");
        String ownerToken = register(ownerName, uniqueIp());
        User owner = userRepository.findByUsername(ownerName).orElseThrow();

        InterviewRecord fresh = interviewRecordRepository.save(InterviewRecord.builder()
                .user(owner)
                .topic("Java 后端开发")
                .status(InterviewRecord.InterviewStatus.COMPLETED)
                .evaluationStatus("PENDING")
                .evaluationStartedAt(LocalDateTime.now())
                .build());
        HttpResponse<String> freshRetry = postJson("/api/evaluations/generate/" + fresh.getId(), uniqueIp(), "{}", ownerToken);
        assertThat(freshRetry.statusCode()).isEqualTo(HttpStatus.ACCEPTED.value());
        assertThat(get("/api/evaluations/" + fresh.getId(), ownerToken).statusCode())
                .isEqualTo(HttpStatus.ACCEPTED.value());

        InterviewRecord stale = interviewRecordRepository.save(InterviewRecord.builder()
                .user(owner)
                .topic("Java 后端开发")
                .status(InterviewRecord.InterviewStatus.COMPLETED)
                .evaluationStatus("PENDING")
                .evaluationStartedAt(LocalDateTime.now().minusMinutes(20))
                .build());
        HttpResponse<String> staleRetry = postJson("/api/evaluations/generate/" + stale.getId(), uniqueIp(), "{}", ownerToken);
        assertThat(staleRetry.statusCode()).isEqualTo(HttpStatus.ACCEPTED.value());

        HttpResponse<String> evaluation = get("/api/evaluations/" + stale.getId(), ownerToken);
        for (int i = 0; i < 20 && evaluation.statusCode() == HttpStatus.ACCEPTED.value(); i++) {
            Thread.sleep(250);
            evaluation = get("/api/evaluations/" + stale.getId(), ownerToken);
        }
        assertThat(evaluation.statusCode()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(objectMapper.readTree(evaluation.body()).get("error").asText())
                .contains("对话轮次不足");
    }

    private String register(String username, String ip) throws Exception {
        HttpResponse<String> result = postJson("/api/auth/register", ip, """
                {"username":"%s","password":"password123"}
                """.formatted(username));
        assertThat(result.statusCode()).isEqualTo(HttpStatus.OK.value());
        JsonNode body = objectMapper.readTree(result.body());
        assertThat(body.get("token").asText()).isNotBlank();
        return body.get("token").asText();
    }

    private HttpResponse<String> postJson(String path, String ip, String body) throws Exception {
        return postJson(path, ip, body, null);
    }

    private HttpResponse<String> postJson(String path, String ip, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .header("X-Forwarded-For", ip)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + path))
                .GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String uniqueName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private String uniqueIp() {
        int suffix = Math.abs(UUID.randomUUID().hashCode() % 200) + 1;
        return "203.0.113." + suffix;
    }
}
