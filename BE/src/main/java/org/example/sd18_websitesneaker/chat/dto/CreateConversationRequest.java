package org.example.sd18_websitesneaker.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateConversationRequest {
    private Integer customerId;
    private Integer staffId;
    private String customerName;
    private String staffName;
}
