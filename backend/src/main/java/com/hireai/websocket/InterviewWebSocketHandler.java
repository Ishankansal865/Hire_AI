package com.hireai.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.exception.ApiException;
import com.hireai.entity.enums.Role;
import com.hireai.dto.InterviewDtos.AnswerSignals;
import com.hireai.dto.InterviewDtos.InterviewState;
import com.hireai.service.InterviewService;
import com.hireai.security.AuthUser;
import com.hireai.security.JwtHandshakeInterceptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 🎤 Real-time AI interview over WebSocket.
 *
 * Client → server:  {"type":"START"} | {"type":"ANSWER","content":"...","signals":{...}} | {"type":"FINISH"}
 * Server → client:  {"type":"THINKING"} | {"type":"QUESTION", ...state} | {"type":"COMPLETED", ...state}
 *                   | {"type":"ERROR","message":"..."}
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InterviewWebSocketHandler extends TextWebSocketHandler {

    private final InterviewService interviewService;
    private final ObjectMapper mapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession ws) throws IOException {
        AuthUser user = user(ws);
        if (user.role() != Role.CANDIDATE) {
            ws.close(CloseStatus.POLICY_VIOLATION.withReason("Only candidates can join interviews"));
            return;
        }
        try {
            send(ws, stateMessage(interviewService.currentState(interviewId(ws), user.id())));
        } catch (ApiException e) {
            sendError(ws, e.getMessage());
            ws.close(CloseStatus.POLICY_VIOLATION);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession ws, TextMessage message) throws IOException {
        AuthUser user = user(ws);
        Long interviewId = interviewId(ws);
        try {
            JsonNode msg = mapper.readTree(message.getPayload());
            String type = msg.path("type").asText("").toUpperCase();
            send(ws, Map.of("type", "THINKING")); // UI can show a typing indicator while the agent works
            InterviewState state = switch (type) {
                case "START" -> interviewService.start(interviewId, user.id());
                case "ANSWER" -> {
                    String content = msg.path("content").asText("");
                    if (content.isBlank()) throw ApiException.badRequest("Answer cannot be empty");
                    yield interviewService.answer(interviewId, user.id(), content, signals(msg.path("signals")));
                }
                case "FINISH" -> interviewService.finish(interviewId, user.id());
                default -> throw ApiException.badRequest("Unknown message type: " + type);
            };
            send(ws, stateMessage(state));
            if (state.completed()) ws.close(CloseStatus.NORMAL);
        } catch (ApiException e) {
            sendError(ws, e.getMessage());
        } catch (Exception e) {
            log.error("Interview WS error on interview {}", interviewId, e);
            sendError(ws, "Something went wrong, please retry");
        }
    }

    /** Signals are optional extras: a malformed value must never cost the candidate their answer. */
    private AnswerSignals signals(JsonNode node) {
        if (!node.isObject()) return null;
        try {
            return mapper.treeToValue(node, AnswerSignals.class);
        } catch (Exception e) {
            log.warn("Ignoring unreadable answer signals: {}", e.getMessage());
            return null;
        }
    }

    private Map<String, Object> stateMessage(InterviewState s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", s.completed() ? "COMPLETED" : s.currentQuestion() == null ? "READY" : "QUESTION");
        m.put("state", s);
        return m;
    }

    private void sendError(WebSocketSession ws, String message) throws IOException {
        send(ws, Map.of("type", "ERROR", "message", message));
    }

    private void send(WebSocketSession ws, Object payload) throws IOException {
        if (!ws.isOpen()) return;
        synchronized (ws) {
            ws.sendMessage(new TextMessage(mapper.writeValueAsString(payload)));
        }
    }

    private static AuthUser user(WebSocketSession ws) {
        return (AuthUser) ws.getAttributes().get(JwtHandshakeInterceptor.ATTR_USER);
    }

    private static Long interviewId(WebSocketSession ws) {
        return (Long) ws.getAttributes().get(JwtHandshakeInterceptor.ATTR_INTERVIEW_ID);
    }
}
