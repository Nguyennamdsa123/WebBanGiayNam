package org.example.sd18_websitesneaker.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReactionRequest {
    private String messageId;
    private Integer userId;
    private String reaction; // LIKE, LOVE, HAHA, WOW, SAD, ANGRY
}
