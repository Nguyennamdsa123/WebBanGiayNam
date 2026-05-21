package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.CallHistory;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CallHistoryRepository extends MongoRepository<CallHistory, String> {
    List<CallHistory> findByConversationIdOrderByStartedAtDesc(String conversationId);
}
