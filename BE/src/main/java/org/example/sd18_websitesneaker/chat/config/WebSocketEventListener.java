package org.example.sd18_websitesneaker.chat.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.sd18_websitesneaker.chat.service.ChatService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    // Track session -> userId mapping
    private final Map<String, Integer> sessionUserMap = new ConcurrentHashMap<>();

    // Track userId -> set of active sessionIds (reference counting)
    private final Map<Integer, Set<String>> userSessionsMap = new ConcurrentHashMap<>();

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        log.info("New WebSocket connection established");
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();

        Integer userId = sessionUserMap.remove(sessionId);
        if (userId != null) {
            // Remove this session from user's session set
            Set<String> sessions = userSessionsMap.get(userId);
            if (sessions != null) {
                sessions.remove(sessionId);
            }

            // Only mark offline if user has NO remaining sessions
            int remainingSessions = (sessions != null) ? sessions.size() : 0;
            log.info("User {} lost session {} ({} remaining)", userId, sessionId, remainingSessions);

            if (remainingSessions == 0) {
                userSessionsMap.remove(userId);
                chatService.setUserOffline(userId);
                log.info("User {} is now OFFLINE (last session closed)", userId);

                messagingTemplate.convertAndSend("/topic/online-status",
                        Map.of("userId", userId, "status", "OFFLINE"));
            }
        }
    }

    public void registerSession(String sessionId, Integer userId) {
        sessionUserMap.put(sessionId, userId);
        userSessionsMap.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        log.info("User {} registered session {} (total: {})",
                userId, sessionId, userSessionsMap.get(userId).size());
    }

    /**
     * Get the number of active sessions for a user.
     */
    public int getSessionCount(Integer userId) {
        Set<String> sessions = userSessionsMap.get(userId);
        return sessions != null ? sessions.size() : 0;
    }
}
