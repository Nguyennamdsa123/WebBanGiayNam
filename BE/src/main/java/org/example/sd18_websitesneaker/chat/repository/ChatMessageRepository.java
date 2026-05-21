package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {

    Page<ChatMessage> findByConversationIdOrderByCreatedAtDesc(String conversationId, Pageable pageable);

    List<ChatMessage> findByConversationIdAndStatusAndReceiverIdOrderByCreatedAtAsc(
            String conversationId, String status, Integer receiverId);

    long countByConversationIdAndStatusAndReceiverId(String conversationId, String status, Integer receiverId);

    Optional<ChatMessage> findByClientMessageId(String clientMessageId);
}
