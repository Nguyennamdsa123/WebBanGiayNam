package org.example.sd18_websitesneaker.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypingEvent {
    private String conversationId;
    private Integer userId;
    private String userName;
    private boolean typing;
}
