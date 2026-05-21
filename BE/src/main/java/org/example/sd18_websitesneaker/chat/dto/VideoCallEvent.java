package org.example.sd18_websitesneaker.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VideoCallEvent {
    private String conversationId;
    private Integer callerId;
    private Integer receiverId;
    private String callerName;
    private String type; // CALL, ACCEPT, REJECT, END, OFFER, ANSWER, ICE_CANDIDATE
    private Object signal; // WebRTC signaling data (SDP offer/answer, ICE candidates)
}
