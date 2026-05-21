package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.ChatUser;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface ChatUserRepository extends MongoRepository<ChatUser, String> {

    Optional<ChatUser> findByUserId(Integer userId);

    List<ChatUser> findByRole(String role);

    List<ChatUser> findByStatus(String status);

    List<ChatUser> findByRoleIn(List<String> roles);
}
