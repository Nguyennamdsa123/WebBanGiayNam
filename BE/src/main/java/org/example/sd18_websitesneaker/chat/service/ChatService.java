package org.example.sd18_websitesneaker.chat.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.sd18_websitesneaker.chat.dto.CreateConversationRequest;
import org.example.sd18_websitesneaker.chat.dto.ReactionRequest;
import org.example.sd18_websitesneaker.chat.dto.SendMessageRequest;
import org.example.sd18_websitesneaker.chat.model.CallHistory;
import org.example.sd18_websitesneaker.chat.model.ChatMessage;
import org.example.sd18_websitesneaker.chat.model.ChatUser;
import org.example.sd18_websitesneaker.chat.model.Conversation;
import org.example.sd18_websitesneaker.chat.repository.CallHistoryRepository;
import org.example.sd18_websitesneaker.chat.repository.ChatMessageRepository;
import org.example.sd18_websitesneaker.chat.repository.ChatUserRepository;
import org.example.sd18_websitesneaker.chat.repository.ConversationRepository;
import org.example.sd18_websitesneaker.entity.KhachHang;
import org.example.sd18_websitesneaker.entity.NhanVien;
import org.example.sd18_websitesneaker.entity.TaiKhoan;
import org.example.sd18_websitesneaker.repository.RepoKhachHang;
import org.example.sd18_websitesneaker.repository.RepoNhanVien;
import org.example.sd18_websitesneaker.repository.RepoTaiKhoan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final ChatUserRepository chatUserRepository;
    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final CallHistoryRepository callHistoryRepository;
    private final RepoTaiKhoan repoTaiKhoan;
    private final RepoNhanVien repoNhanVien;
    private final RepoKhachHang repoKhachHang;
    private final SimpMessagingTemplate messagingTemplate;
    private final MongoTemplate mongoTemplate;

    // In-memory online user tracking (can migrate to Redis later)
    private final Map<Integer, String> onlineUsers = new ConcurrentHashMap<>();

    // ==================== USER MANAGEMENT ====================

    public ChatUser getOrCreateChatUser(Integer userId, String role, String name, String email) {
        Optional<ChatUser> existing = chatUserRepository.findByUserId(userId);
        if (existing.isPresent()) {
            ChatUser user = existing.get();
            boolean updated = false;
            if (name != null && !name.equals(user.getName())) {
                user.setName(name);
                updated = true;
            }
            if (email != null && !email.equals(user.getEmail())) {
                user.setEmail(email);
                updated = true;
            }
            if (role != null && !role.equals(user.getRole())) {
                user.setRole(role);
                updated = true;
            }
            if (updated) {
                chatUserRepository.save(user);
                // Also update name in conversations
                updateConversationNames(userId, name, role);
            }
            return user;
        }
        ChatUser newUser = ChatUser.builder()
                .userId(userId)
                .role(role)
                .name(name)
                .email(email)
                .status("OFFLINE")
                .createdAt(Instant.now())
                .build();
        return chatUserRepository.save(newUser);
    }

    /**
     * Sync chat user data from SQL Server (nhan_vien / khach_hang tables)
     */
    public ChatUser syncChatUserFromDb(Integer userId, String role) {
        try {
            TaiKhoan tk = repoTaiKhoan.findById(userId).orElse(null);
            if (tk == null) return getOrCreateChatUser(userId, role, null, null);

            String latestName = null;
            String latestEmail = tk.getEmail();

            if ("STAFF".equals(role) || "ADMIN".equals(role)) {
                Optional<NhanVien> nv = repoNhanVien.findByTaiKhoan_Id(userId);
                latestName = nv.map(NhanVien::getHoTen).orElse(latestEmail != null ? latestEmail.split("@")[0] : "Staff");
            } else {
                Optional<KhachHang> kh = repoKhachHang.findByTaiKhoan_Id(userId);
                latestName = kh.map(KhachHang::getHoTen).orElse(latestEmail != null ? latestEmail.split("@")[0] : "Customer");
            }

            return getOrCreateChatUser(userId, role, latestName, latestEmail);
        } catch (Exception e) {
            log.warn("Could not sync chat user from DB for userId {}: {}", userId, e.getMessage());
            return getOrCreateChatUser(userId, role, null, null);
        }
    }

    private void updateConversationNames(Integer userId, String newName, String role) {
        if (newName == null) return;
        try {
            if ("CUSTOMER".equals(role)) {
                List<Conversation> convs = conversationRepository.findByCustomerIdOrderByLastMessageTimeDesc(userId);
                convs.forEach(c -> c.setCustomerName(newName));
                if (!convs.isEmpty()) conversationRepository.saveAll(convs);
            } else {
                List<Conversation> convs = conversationRepository.findByStaffIdOrderByLastMessageTimeDesc(userId);
                convs.forEach(c -> c.setStaffName(newName));
                if (!convs.isEmpty()) conversationRepository.saveAll(convs);
            }
        } catch (Exception e) {
            log.warn("Could not update conversation names for userId {}: {}", userId, e.getMessage());
        }
    }

    public void setUserOnline(Integer userId) {
        onlineUsers.put(userId, "ONLINE");
        chatUserRepository.findByUserId(userId).ifPresent(user -> {
            user.setStatus("ONLINE");
            chatUserRepository.save(user);
        });
    }

    public void setUserOffline(Integer userId) {
        onlineUsers.remove(userId);
        chatUserRepository.findByUserId(userId).ifPresent(user -> {
            user.setStatus("OFFLINE");
            user.setLastSeen(Instant.now());
            chatUserRepository.save(user);
        });
    }

    public boolean isUserOnline(Integer userId) {
        return onlineUsers.containsKey(userId);
    }

    public List<ChatUser> getOnlineStaff() {
        // Get registered chat users
        Map<Integer, ChatUser> chatUserMap = chatUserRepository
                .findByRoleIn(List.of("STAFF", "ADMIN")).stream()
                .collect(Collectors.toMap(ChatUser::getUserId, u -> u, (a, b) -> a));

        // Also get ALL staff/admin from SQL Server tai_khoan
        List<TaiKhoan> sqlStaff = repoTaiKhoan.findByVaiTroAndTrangThai(TaiKhoan.VaiTro.NHANVIEN, 1);
        List<TaiKhoan> sqlAdmins = repoTaiKhoan.findByVaiTroAndTrangThai(TaiKhoan.VaiTro.ADMIN, 1);

        // Merge: create ChatUser entries for SQL Server users not in MongoDB
        Stream.concat(sqlStaff.stream(), sqlAdmins.stream()).forEach(tk -> {
            if (!chatUserMap.containsKey(tk.getId())) {
                // Get name from nhan_vien table
                String name = tk.getEmail().split("@")[0];
                try {
                    List<NhanVien> nvList = repoNhanVien.findAllWithTaiKhoan();
                    for (NhanVien nv : nvList) {
                        if (nv.getTaiKhoan() != null && nv.getTaiKhoan().getId().equals(tk.getId())) {
                            name = nv.getHoTen();
                            break;
                        }
                    }
                } catch (Exception e) {
                    log.warn("Could not fetch NhanVien name for userId {}", tk.getId());
                }

                String role = tk.getVaiTro() == TaiKhoan.VaiTro.ADMIN ? "ADMIN" : "STAFF";
                // Auto-register in MongoDB
                ChatUser newUser = getOrCreateChatUser(tk.getId(), role, name, tk.getEmail());
                chatUserMap.put(tk.getId(), newUser);
            }
        });

        // Set real-time online status
        return chatUserMap.values().stream()
                .peek(u -> u.setStatus(isUserOnline(u.getUserId()) ? "ONLINE" : "OFFLINE"))
                .toList();
    }

    public Map<Integer, String> getOnlineUsersMap() {
        Map<Integer, String> result = new ConcurrentHashMap<>();
        onlineUsers.forEach((userId, status) -> result.put(userId, status));
        return result;
    }

    // ==================== CONVERSATION MANAGEMENT ====================

    public Conversation createOrGetConversation(CreateConversationRequest request) {
        Optional<Conversation> existing = conversationRepository.findByCustomerIdAndStaffId(
                request.getCustomerId(), request.getStaffId());
        if (existing.isPresent()) {
            return existing.get();
        }

        Conversation conv = Conversation.builder()
                .customerId(request.getCustomerId())
                .staffId(request.getStaffId())
                .customerName(request.getCustomerName())
                .staffName(request.getStaffName())
                .unreadCustomer(0)
                .unreadStaff(0)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        Conversation saved = conversationRepository.save(conv);

        // Notify staff about new conversation via WebSocket
        try {
            messagingTemplate.convertAndSend(
                    "/queue/notifications/" + request.getStaffId(),
                    Map.of(
                            "type", "NEW_CONVERSATION",
                            "conversationId", saved.getId(),
                            "customerId", saved.getCustomerId(),
                            "customerName", saved.getCustomerName() != null ? saved.getCustomerName() : "",
                            "staffId", saved.getStaffId()
                    ));
        } catch (Exception e) {
            log.warn("Could not notify staff about new conversation: {}", e.getMessage());
        }

        // Also notify all ADMINs
        try {
            List<TaiKhoan> admins = repoTaiKhoan.findByVaiTroAndTrangThai(TaiKhoan.VaiTro.ADMIN, 1);
            for (TaiKhoan admin : admins) {
                if (!admin.getId().equals(request.getStaffId())) {
                    messagingTemplate.convertAndSend(
                            "/queue/notifications/" + admin.getId(),
                            Map.of(
                                    "type", "NEW_CONVERSATION",
                                    "conversationId", saved.getId(),
                                    "customerId", saved.getCustomerId(),
                                    "customerName", saved.getCustomerName() != null ? saved.getCustomerName() : "",
                                    "staffId", saved.getStaffId()
                            ));
                }
            }
        } catch (Exception e) {
            log.warn("Could not notify admins about new conversation: {}", e.getMessage());
        }

        return saved;
    }

    public List<Conversation> getConversationsByUserId(Integer userId, String role) {
        if ("ADMIN".equals(role)) {
            return conversationRepository.findAllByOrderByLastMessageTimeDesc();
        } else if ("STAFF".equals(role)) {
            return conversationRepository.findByStaffIdOrderByLastMessageTimeDesc(userId);
        } else {
            return conversationRepository.findByCustomerIdOrderByLastMessageTimeDesc(userId);
        }
    }

    public Page<Conversation> getConversationsByUserIdPaged(Integer userId, String role, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        if ("ADMIN".equals(role)) {
            return conversationRepository.findAllByOrderByLastMessageTimeDesc(pageable);
        } else if ("STAFF".equals(role)) {
            return conversationRepository.findByStaffIdOrderByLastMessageTimeDesc(userId, pageable);
        } else {
            return conversationRepository.findByCustomerIdOrderByLastMessageTimeDesc(userId, pageable);
        }
    }

    public Optional<Conversation> getConversationById(String conversationId) {
        return conversationRepository.findById(conversationId);
    }

    // ==================== MESSAGE MANAGEMENT ====================

    public ChatMessage sendMessage(SendMessageRequest request) {
        // Deduplication: if clientMessageId is provided, check for existing message
        if (request.getClientMessageId() != null && !request.getClientMessageId().isBlank()) {
            Optional<ChatMessage> existing = chatMessageRepository.findByClientMessageId(request.getClientMessageId());
            if (existing.isPresent()) {
                log.info("Duplicate message detected (clientMessageId={}), returning existing", request.getClientMessageId());
                return existing.get();
            }
        }

        // Use client timestamp for createdAt if provided and within 30s of server time
        Instant createdAt = Instant.now();
        if (request.getClientTimestamp() != null && request.getClientTimestamp() > 0) {
            Instant clientTime = Instant.ofEpochMilli(request.getClientTimestamp());
            long diffMs = Math.abs(createdAt.toEpochMilli() - clientTime.toEpochMilli());
            if (diffMs <= 30000) {
                createdAt = clientTime;
            }
        }

        ChatMessage message = ChatMessage.builder()
                .conversationId(request.getConversationId())
                .senderId(request.getSenderId())
                .receiverId(request.getReceiverId())
                .senderRole(request.getSenderRole())
                .type(request.getType() != null ? request.getType() : "TEXT")
                .content(request.getContent())
                .attachments(request.getAttachments())
                .clientMessageId(request.getClientMessageId())
                .status("SENT")
                .createdAt(createdAt)
                .build();

        ChatMessage saved;
        try {
            saved = chatMessageRepository.save(message);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // Race condition: another request with same clientMessageId was saved between check and save
            log.info("DuplicateKeyException for clientMessageId={}, returning existing", request.getClientMessageId());
            return chatMessageRepository.findByClientMessageId(request.getClientMessageId())
                    .orElseThrow(() -> new RuntimeException("Duplicate key but message not found"));
        }

        // Atomic update: increment unread count + set lastMessage in one operation
        Update convUpdate = new Update()
                .set("lastMessage", request.getContent())
                .set("lastMessageTime", Instant.now())
                .set("updatedAt", Instant.now());
        if ("CUSTOMER".equals(request.getSenderRole())) {
            convUpdate.inc("unreadStaff", 1);
        } else {
            convUpdate.inc("unreadCustomer", 1);
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("id").is(request.getConversationId())),
                convUpdate,
                Conversation.class
        );

        return saved;
    }

    public Page<ChatMessage> getMessages(String conversationId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return chatMessageRepository.findByConversationIdOrderByCreatedAtDesc(conversationId, pageable);
    }

    public void markMessagesAsSeen(String conversationId, Integer userId) {
        // Atomic bulk update: set status to SEEN for all unread messages for this user
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("conversationId").is(conversationId)
                        .and("status").is("SENT")
                        .and("receiverId").is(userId)),
                Update.update("status", "SEEN"),
                ChatMessage.class
        );

        // Atomic reset unread count
        Conversation conv = conversationRepository.findById(conversationId).orElse(null);
        if (conv == null) return;

        String field = conv.getCustomerId().equals(userId) ? "unreadCustomer" : "unreadStaff";
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("id").is(conversationId)),
                Update.update(field, 0),
                Conversation.class
        );
    }

    // ==================== REACTIONS ====================

    public ChatMessage addReaction(ReactionRequest request) {
        String messageId = request.getMessageId();
        Integer userId = request.getUserId();

        // Atomic step 1: remove any existing reaction from this user
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("id").is(messageId)),
                new Update().pull("reactions", Query.query(Criteria.where("userId").is(userId))),
                ChatMessage.class
        );

        // Atomic step 2: add the new reaction
        ChatMessage.MessageReaction newReaction = ChatMessage.MessageReaction.builder()
                .userId(userId)
                .reaction(request.getReaction())
                .createdAt(Instant.now())
                .build();

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("id").is(messageId)),
                new Update().push("reactions", newReaction),
                ChatMessage.class
        );

        // Return the updated message
        return chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
    }

    // ==================== CALL HISTORY ====================

    public CallHistory saveCallHistory(CallHistory callHistory) {
        return callHistoryRepository.save(callHistory);
    }

    public List<CallHistory> getCallHistory(String conversationId) {
        return callHistoryRepository.findByConversationIdOrderByStartedAtDesc(conversationId);
    }

    // ==================== STATS ====================

    public long getUnreadCount(String conversationId, Integer userId) {
        return chatMessageRepository.countByConversationIdAndStatusAndReceiverId(conversationId, "SENT", userId);
    }
}
