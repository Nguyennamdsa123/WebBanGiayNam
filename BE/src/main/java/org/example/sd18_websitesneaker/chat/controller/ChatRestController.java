package org.example.sd18_websitesneaker.chat.controller;

import lombok.RequiredArgsConstructor;
import org.example.sd18_websitesneaker.chat.dto.CreateConversationRequest;
import org.example.sd18_websitesneaker.chat.dto.ReactionRequest;
import org.example.sd18_websitesneaker.chat.dto.SendMessageRequest;
import org.example.sd18_websitesneaker.chat.model.CallHistory;
import org.example.sd18_websitesneaker.chat.model.ChatMessage;
import org.example.sd18_websitesneaker.chat.model.ChatUser;
import org.example.sd18_websitesneaker.chat.model.Conversation;
import org.example.sd18_websitesneaker.chat.service.ChatRateLimiter;
import org.example.sd18_websitesneaker.chat.service.ChatService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
@RequiredArgsConstructor
public class ChatRestController {

    private final ChatService chatService;
    private final ChatRateLimiter rateLimiter;
    private final SimpMessagingTemplate messagingTemplate;

    // ==================== USER ====================

    @PostMapping("/user/register")
    public ResponseEntity<ChatUser> registerChatUser(
            @RequestParam Integer userId,
            @RequestParam String role,
            @RequestParam String name,
            @RequestParam(required = false) String email) {
        ChatUser user = chatService.getOrCreateChatUser(userId, role, name, email);
        return ResponseEntity.ok(user);
    }

    @GetMapping("/staff/online")
    public ResponseEntity<List<ChatUser>> getOnlineStaff() {
        return ResponseEntity.ok(chatService.getOnlineStaff());
    }

    @GetMapping("/users/online")
    public ResponseEntity<Map<Integer, String>> getOnlineUsers() {
        return ResponseEntity.ok(chatService.getOnlineUsersMap());
    }

    // ==================== CONVERSATION ====================

    @PostMapping("/conversation/create")
    public ResponseEntity<Conversation> createConversation(@RequestBody CreateConversationRequest request) {
        Conversation conv = chatService.createOrGetConversation(request);
        return ResponseEntity.ok(conv);
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<Conversation>> getConversations(
            @RequestParam Integer userId,
            @RequestParam(defaultValue = "CUSTOMER") String role) {
        return ResponseEntity.ok(chatService.getConversationsByUserId(userId, role));
    }

    @GetMapping("/conversations/paged")
    public ResponseEntity<Page<Conversation>> getConversationsPaged(
            @RequestParam Integer userId,
            @RequestParam(defaultValue = "CUSTOMER") String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(chatService.getConversationsByUserIdPaged(userId, role, page, size));
    }

    @GetMapping("/conversation/{id}")
    public ResponseEntity<Conversation> getConversation(@PathVariable String id) {
        return chatService.getConversationById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ==================== MESSAGES ====================

    @GetMapping("/messages")
    public ResponseEntity<Page<ChatMessage>> getMessages(
            @RequestParam String conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(chatService.getMessages(conversationId, page, size));
    }

    @PostMapping("/messages/send")
    public ResponseEntity<ChatMessage> sendMessage(@RequestBody SendMessageRequest request) {
        if (!rateLimiter.allowSendMessage(request.getSenderId())) {
            return ResponseEntity.status(429).build();
        }
        ChatMessage message = chatService.sendMessage(request);

        // Broadcast via WebSocket so both parties see it in real-time
        messagingTemplate.convertAndSend(
                "/topic/conversation/" + message.getConversationId(), message);
        messagingTemplate.convertAndSend(
                "/queue/notifications/" + message.getReceiverId(),
                Map.of(
                        "type", "NEW_MESSAGE",
                        "conversationId", message.getConversationId(),
                        "senderId", message.getSenderId(),
                        "content", message.getContent() != null ? message.getContent() : "",
                        "messageId", message.getId()
                ));

        return ResponseEntity.ok(message);
    }

    @PostMapping("/messages/seen")
    public ResponseEntity<Void> markSeen(
            @RequestParam String conversationId,
            @RequestParam Integer userId) {
        chatService.markMessagesAsSeen(conversationId, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/messages/reaction")
    public ResponseEntity<ChatMessage> addReaction(@RequestBody ReactionRequest request) {
        if (!rateLimiter.allowReaction(request.getUserId())) {
            return ResponseEntity.status(429).build();
        }
        ChatMessage message = chatService.addReaction(request);
        return ResponseEntity.ok(message);
    }

    // ==================== CALL HISTORY ====================

    @PostMapping("/call-history")
    public ResponseEntity<CallHistory> saveCallHistory(@RequestBody CallHistory callHistory) {
        return ResponseEntity.ok(chatService.saveCallHistory(callHistory));
    }

    @GetMapping("/call-history")
    public ResponseEntity<List<CallHistory>> getCallHistory(@RequestParam String conversationId) {
        return ResponseEntity.ok(chatService.getCallHistory(conversationId));
    }

    // ==================== FILE UPLOAD ====================

    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam String conversationId) {
        try {
            // Validate file
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
            }

            long maxSize = 10 * 1024 * 1024; // 10MB
            if (file.getSize() > maxSize) {
                return ResponseEntity.badRequest().body(Map.of("error", "File too large (max 10MB)"));
            }

            // Rate limit file uploads (use conversationId hash as fallback userId)
            if (!rateLimiter.allowUpload(conversationId.hashCode())) {
                return ResponseEntity.status(429).body(Map.of("error", "Upload quá nhanh, vui lòng chờ."));
            }

            // Create directory
            String uploadDir = "uploads/chat/" + conversationId;
            Path dirPath = Paths.get(uploadDir);
            Files.createDirectories(dirPath);

            // Generate unique filename
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String filename = UUID.randomUUID() + extension;

            // Save file
            Path filePath = dirPath.resolve(filename);
            Files.copy(file.getInputStream(), filePath);

            String fileUrl = "/" + uploadDir + "/" + filename;

            // Determine type
            String contentType = file.getContentType();
            String type = "FILE";
            if (contentType != null) {
                if (contentType.startsWith("image/")) type = "IMAGE";
                else if (contentType.startsWith("video/")) type = "VIDEO";
            }

            Map<String, String> response = new HashMap<>();
            response.put("url", fileUrl);
            response.put("type", type);
            response.put("filename", originalFilename);

            return ResponseEntity.ok(response);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Upload failed: " + e.getMessage()));
        }
    }
}
