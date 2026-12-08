package com.hireai.config;

import com.hireai.websocket.InterviewWebSocketHandler;
import com.hireai.security.JwtHandshakeInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Real-time AI interview channel.
 * Connect: ws://host/ws/interview?interviewId={id}&token={jwt}
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final InterviewWebSocketHandler interviewHandler;
    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;
    private final HireAiProperties properties;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(interviewHandler, "/ws/interview")
                .addInterceptors(jwtHandshakeInterceptor)
                .setAllowedOrigins(properties.cors().allowedOrigins().toArray(String[]::new));
    }
}
