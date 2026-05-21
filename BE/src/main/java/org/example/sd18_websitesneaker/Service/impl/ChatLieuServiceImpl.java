package org.example.sd18_websitesneaker.Service.impl;


import org.example.sd18_websitesneaker.Service.ChatLieuService;
import org.example.sd18_websitesneaker.entity.ChatLieu;
import org.example.sd18_websitesneaker.repository.RepoChatLieu;
import org.example.sd18_websitesneaker.repository.RepoSanPham;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ChatLieuServiceImpl implements ChatLieuService {
    @Autowired
    RepoChatLieu chatLieuRepository;

    @Autowired
    RepoSanPham sanPhamRepository;

    @Override
    public List<ChatLieu> getAllChatLieu() {
        return chatLieuRepository.findAll();
    }

    @Override
    public Optional<ChatLieu> getChatLieuById(int id) {
        return chatLieuRepository.findById(id);
    }

    @Override
    public void addChatLieu(ChatLieu chatLieu) {
        chatLieuRepository.save(chatLieu);
    }

    @Override
    public void updateChatLieu(ChatLieu chatLieu) {
        chatLieuRepository.save(chatLieu);
    }

    @Override
    public void deleteChatLieu(int id) {
        sanPhamRepository.removeChatLieuReference(id);// Gỡ ràng buộc khóa ngoại từ bảng san_pham
        chatLieuRepository.deleteById(id);
    }
}
