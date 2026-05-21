package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "call_history")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CallHistory {

    @Id
    private String id;

    @Indexed
    private String conversationId;

    private Integer callerId;
    private String callerName;

    private Integer receiverId;
    private String receiverName;

    private String status; // MISSED, REJECTED, COMPLETED

    private Instant startedAt;
    private Instant endedAt;

    private Long durationSeconds; // null if missed/rejected
}
