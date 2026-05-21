package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "chat_users")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatUser {

    @Id
    private String id;

    @Indexed(unique = true)
    private Integer userId; // ID từ bảng tai_khoan (SQL Server)

    private String role; // CUSTOMER, STAFF, ADMIN

    private String name;

    private String email;

    private String avatar;

    @Builder.Default
    private String status = "OFFLINE"; // ONLINE, OFFLINE

    private Instant lastSeen;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
