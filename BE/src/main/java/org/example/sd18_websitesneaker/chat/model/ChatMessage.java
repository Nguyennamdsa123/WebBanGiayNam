package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.ArrayList;

@Document(collection = "messages")
@CompoundIndexes({
    @CompoundIndex(name = "conv_created_idx", def = "{'conversationId': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "conv_status_receiver_idx", def = "{'conversationId': 1, 'status': 1, 'receiverId': 1}")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessage {

    @Id
    private String id;

    @Indexed
    private String conversationId;

    @Indexed(unique = true, sparse = true)
    private String clientMessageId; // Client-generated UUID for deduplication

    private Integer senderId; // ID tai_khoan người gửi

    private Integer receiverId; // ID tai_khoan người nhận

    private String senderRole; // CUSTOMER, STAFF, ADMIN

    private String type; // TEXT, IMAGE, VIDEO

    private String content;

    @Builder.Default
    private List<String> attachments = new ArrayList<>(); // URLs of attached files

    @Builder.Default
    private String status = "SENT"; // SENT, DELIVERED, SEEN

    @Builder.Default
    private List<MessageReaction> reactions = new ArrayList<>();

    @Indexed
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MessageReaction {
        private Integer userId;
        private String reaction; // LIKE, LOVE, HAHA, WOW, SAD, ANGRY
        private Instant createdAt;
    }
}
