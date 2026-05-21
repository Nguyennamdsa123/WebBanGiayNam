package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.SanPhamLoi;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SanPhamLoiRepository extends MongoRepository<SanPhamLoi, String> {

    List<SanPhamLoi> findByChiTietTraHangId(Integer chiTietTraHangId);

    List<SanPhamLoi> findByHoaDonId(Integer hoaDonId);

    List<SanPhamLoi> findByChiTietSanPhamId(Integer chiTietSanPhamId);

    List<SanPhamLoi> findByTenSanPhamContainingIgnoreCase(String tenSanPham);

    List<SanPhamLoi> findByNgayTaoBetween(Instant from, Instant to);

    List<SanPhamLoi> findAllByOrderByNgayTaoDesc();

    long countByChiTietSanPhamId(Integer chiTietSanPhamId);
}
