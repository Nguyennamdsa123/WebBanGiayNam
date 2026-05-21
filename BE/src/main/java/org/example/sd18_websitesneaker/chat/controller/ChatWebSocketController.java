package org.example.sd18_websitesneaker.chat.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.sd18_websitesneaker.chat.config.WebSocketEventListener;
import org.example.sd18_websitesneaker.chat.dto.ReactionRequest;
import org.example.sd18_websitesneaker.chat.dto.SendMessageRequest;
import org.example.sd18_websitesneaker.chat.dto.TypingEvent;
import org.example.sd18_websitesneaker.chat.dto.VideoCallEvent;
import org.example.sd18_websitesneaker.chat.model.ChatMessage;
import org.example.sd18_websitesneaker.chat.service.ChatRateLimiter;
import org.example.sd18_websitesneaker.chat.service.ChatService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.Map;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatWebSocketController {

    private final SimpMessagingTemplate messagingTemplate;
    private final ChatService chatService;
    private final WebSocketEventListener webSocketEventListener;
    private final ChatRateLimiter rateLimiter;

    /**
     * Client gửi tin nhắn: /app/chat.sendMessage
     * Server broadcast tới: /topic/conversation/{conversationId}
     * + Notification tới receiver: /queue/notifications/{receiverId}
     */
    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload SendMessageRequest request) {
        // Rate limit check
        if (!rateLimiter.allowSendMessage(request.getSenderId())) {
            log.warn("Rate limit exceeded for sendMessage, userId={}", request.getSenderId());
            java.util.Map<String, Object> rateLimitResponse = new java.util.HashMap<>();
            rateLimitResponse.put("type", "RATE_LIMITED");
            rateLimitResponse.put("content", "Bạn gửi tin nhắn quá nhanh, vui lòng chờ.");
            if (request.getClientMessageId() != null) {
                rateLimitResponse.put("clientMessageId", request.getClientMessageId());
            }
            messagingTemplate.convertAndSend(
                    "/queue/notifications/" + request.getSenderId(),
                    rateLimitResponse);
            return;
        }

        log.info("WS Message: {} -> conv {}", request.getSenderId(), request.getConversationId());

        // Lưu vào MongoDB
        ChatMessage saved = chatService.sendMessage(request);

        // Gửi tới conversation topic (cả 2 bên đều subscribe)
        messagingTemplate.convertAndSend(
                "/topic/conversation/" + request.getConversationId(), saved);

        // Gửi notification tới receiver
        messagingTemplate.convertAndSend(
                "/queue/notifications/" + request.getReceiverId(),
                Map.of(
                        "type", "NEW_MESSAGE",
                        "conversationId", request.getConversationId(),
                        "senderId", request.getSenderId(),
                        "content", request.getContent(),
                        "messageId", saved.getId()
                ));
    }

    /**
     * Typing indicator: /app/chat.typing
     * Broadcast tới: /topic/conversation/{conversationId}/typing
     */
    @MessageMapping("/chat.typing")
    public void typing(@Payload TypingEvent event) {
        if (!rateLimiter.allowTyping(event.getUserId())) return;
        messagingTemplate.convertAndSend(
                "/topic/conversation/" + event.getConversationId() + "/typing", event);
    }

    /**
     * Mark messages as seen: /app/chat.seen
     * Broadcast tới: /topic/conversation/{conversationId}/seen
     */
    @MessageMapping("/chat.seen")
    public void seenMessage(@Payload Map<String, Object> payload) {
        String conversationId = (String) payload.get("conversationId");
        Integer userId = (Integer) payload.get("userId");
        Integer senderId = (Integer) payload.get("senderId");

        chatService.markMessagesAsSeen(conversationId, userId);

        // Notify sender that messages are seen
        messagingTemplate.convertAndSend(
                "/topic/conversation/" + conversationId + "/seen",
                Map.of("userId", userId, "conversationId", conversationId));
    }

    /**
     * User connects: /app/chat.connect
     * Broadcast online status: /topic/online-status
     */
    @MessageMapping("/chat.connect")
    public void userConnect(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
        Integer userId = (Integer) payload.get("userId");
        String role = (String) payload.get("role");
        String name = (String) payload.get("name");
        String email = (String) payload.get("email");

        // Sync latest name/email from SQL Server (nhan_vien / khach_hang)
        chatService.syncChatUserFromDb(userId, role);
        chatService.setUserOnline(userId);

        // Track session → userId for disconnect cleanup
        String sessionId = headerAccessor.getSessionId();
        if (sessionId != null) {
            webSocketEventListener.registerSession(sessionId, userId);
        }

        log.info("User connected: {} ({}) session={}", name, role, sessionId);

        messagingTemplate.convertAndSend("/topic/online-status",
                Map.of("userId", userId, "status", "ONLINE", "name", name != null ? name : ""));
    }

    /**
     * User disconnects: /app/chat.disconnect
     * Only broadcast OFFLINE if no other active sessions remain.
     */
    @MessageMapping("/chat.disconnect")
    public void userDisconnect(@Payload Map<String, Object> payload) {
        Integer userId = (Integer) payload.get("userId");

        // Check remaining sessions — the WebSocketEventListener handles the actual
        // session removal on transport close. This explicit disconnect is called by
        // the client before closing. Only mark offline if this is the last session.
        int remaining = webSocketEventListener.getSessionCount(userId);
        if (remaining <= 1) {
            chatService.setUserOffline(userId);
            log.info("User {} disconnected (last session)", userId);
            messagingTemplate.convertAndSend("/topic/online-status",
                    Map.of("userId", userId, "status", "OFFLINE"));
        } else {
            log.info("User {} sent disconnect but has {} other session(s), staying ONLINE", userId, remaining - 1);
        }
    }

    /**
     * Add reaction: /app/chat.reaction
     * Broadcast tới: /topic/conversation/{conversationId}/reaction
     * + Notification tới sender của message gốc
     */
    @MessageMapping("/chat.reaction")
    public void addReaction(@Payload ReactionRequest request) {
        if (!rateLimiter.allowReaction(request.getUserId())) {
            log.warn("Rate limit exceeded for reaction, userId={}", request.getUserId());
            return;
        }

        ChatMessage updated = chatService.addReaction(request);

        // Broadcast reaction update to conversation
        messagingTemplate.convertAndSend(
                "/topic/conversation/" + updated.getConversationId() + "/reaction",
                Map.of("messageId", updated.getId(), "reactions", updated.getReactions()));

        // Send notification to the message sender (if reactor is not the sender)
        if (updated.getSenderId() != null && !updated.getSenderId().equals(request.getUserId())) {
            messagingTemplate.convertAndSend(
                    "/queue/notifications/" + updated.getSenderId(),
                    Map.of(
                            "type", "REACTION",
                            "conversationId", updated.getConversationId(),
                            "messageId", updated.getId(),
                            "senderId", request.getUserId(),
                            "reaction", request.getReaction(),
                            "content", "đã bày tỏ cảm xúc về tin nhắn của bạn"
                    ));
        }
    }

    /**
     * Video call signaling: /app/chat.videoCall
     * Forward tới: /queue/video-call/{receiverId}
     */
    @MessageMapping("/chat.videoCall")
    public void videoCall(@Payload VideoCallEvent event) {
        log.info("Video call event: {} -> {} ({})", event.getCallerId(), event.getReceiverId(), event.getType());

        messagingTemplate.convertAndSend(
                "/queue/video-call/" + event.getReceiverId(), event);
    }
}
