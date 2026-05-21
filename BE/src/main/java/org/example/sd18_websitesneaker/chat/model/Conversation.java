package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "conversations")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@CompoundIndexes({
    @CompoundIndex(name = "customer_staff_idx", def = "{'customerId': 1, 'staffId': 1}", unique = true),
    @CompoundIndex(name = "customer_lastmsg_idx", def = "{'customerId': 1, 'lastMessageTime': -1}"),
    @CompoundIndex(name = "staff_lastmsg_idx", def = "{'staffId': 1, 'lastMessageTime': -1}")
})
public class Conversation {

    @Id
    private String id;

    @Indexed
    private Integer customerId; // ID tai_khoan khách hàng

    @Indexed
    private Integer staffId; // ID tai_khoan nhân viên

    private String customerName;

    private String staffName;

    private String lastMessage;

    @Indexed
    private Instant lastMessageTime;

    private Integer unreadCustomer; // Số tin chưa đọc phía customer

    private Integer unreadStaff; // Số tin chưa đọc phía staff

    @Builder.Default
    private Instant createdAt = Instant.now();

    private Instant updatedAt;

    @Version
    private Long version; // Optimistic locking
}
