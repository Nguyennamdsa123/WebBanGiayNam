package org.example.sd18_websitesneaker.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendMessageRequest {
    private String conversationId;
    private Integer senderId;
    private Integer receiverId;
    private String senderRole;
    private String type; // TEXT, IMAGE, VIDEO
    private String content;
    private List<String> attachments;
    private String clientMessageId; // Client-generated UUID for deduplication
    private Long clientTimestamp;    // Client monotonic timestamp for ordering
}
