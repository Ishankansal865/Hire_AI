package com.hireai.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;

/** Validates ?token=JWT&interviewId=ID on the WebSocket handshake. */
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER = "authUser";
    public static final String ATTR_INTERVIEW_ID = "interviewId";

    private final AccountGuard accountGuard;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        var params = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        String token = params.getFirst("token");
        String interviewId = params.getFirst("interviewId") != null ? params.getFirst("interviewId") : params.getFirst("sessionId");
        Optional<AuthUser> user = token == null ? Optional.empty() : accountGuard.resolve(token);
        if (user.isEmpty() || interviewId == null || !interviewId.matches("\\d+")) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(ATTR_USER, user.get());
        attributes.put(ATTR_INTERVIEW_ID, Long.valueOf(interviewId));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
