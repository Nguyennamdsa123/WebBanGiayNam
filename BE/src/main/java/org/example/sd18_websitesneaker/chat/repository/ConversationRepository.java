package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface ConversationRepository extends MongoRepository<Conversation, String> {

    Optional<Conversation> findByCustomerIdAndStaffId(Integer customerId, Integer staffId);

    List<Conversation> findByCustomerIdOrderByLastMessageTimeDesc(Integer customerId);

    List<Conversation> findByStaffIdOrderByLastMessageTimeDesc(Integer staffId);

    List<Conversation> findAllByOrderByLastMessageTimeDesc();

    // Paginated versions
    Page<Conversation> findByCustomerIdOrderByLastMessageTimeDesc(Integer customerId, Pageable pageable);

    Page<Conversation> findByStaffIdOrderByLastMessageTimeDesc(Integer staffId, Pageable pageable);

    Page<Conversation> findAllByOrderByLastMessageTimeDesc(Pageable pageable);
}
