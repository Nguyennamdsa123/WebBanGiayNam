package org.example.sd18_websitesneaker.Service.impl;

import org.example.sd18_websitesneaker.Dto.KhuyenMaiRequest;
import org.example.sd18_websitesneaker.Service.KhuyenMaiService;
import org.example.sd18_websitesneaker.Service.KhuyenMaiChiTietService;
import org.example.sd18_websitesneaker.entity.KhuyenMai;
import org.example.sd18_websitesneaker.repository.KhuyenMaiRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
@Transactional
public class KhuyenMaiServiceImpl implements KhuyenMaiService {
    @Autowired
    private KhuyenMaiRepository repository;
    
    @Autowired
    private KhuyenMaiChiTietService khuyenMaiChiTietService;

    @Override
    public List<KhuyenMai> getAll() {
        // Cleanup các khuyến mãi hết hạn trước khi return
        performExpiredPromotionCleanup();
        return repository.findAll();
    }

    @Override
    public KhuyenMai getById(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khuyến mãi với ID: " + id));
    }

    @Override
    public KhuyenMai create(KhuyenMaiRequest request) {
        if (repository.findByMaKhuyenMai(request.getMaKhuyenMai()).isPresent()) {
            throw new RuntimeException("Mã khuyến mãi đã tồn tại: " + request.getMaKhuyenMai());
        }

        KhuyenMai khuyenMai = new KhuyenMai();
        khuyenMai.setMaKhuyenMai(request.getMaKhuyenMai());
        khuyenMai.setTenKhuyenMai(request.getTenKhuyenMai());
        khuyenMai.setNgayBatDau(request.getNgayBatDau());
        khuyenMai.setNgayKetThuc(request.getNgayKetThuc());
        khuyenMai.setTrangThai(request.getTrangThai());
        khuyenMai.setGiaTri(request.getGiaTri());
        khuyenMai.setNgayTao(new Date());

        return repository.save(khuyenMai);
    }

    @Override
    public KhuyenMai update(Integer id, KhuyenMaiRequest request) {
        KhuyenMai khuyenMai = getById(id);
        
        // Lưu trạng thái cũ để xác định nếu có re-activate
        Integer oldStatus = khuyenMai.getTrangThai();
        Date oldNgayKetThuc = khuyenMai.getNgayKetThuc();

        if (!khuyenMai.getMaKhuyenMai().equals(request.getMaKhuyenMai())) {
            if (repository.findByMaKhuyenMai(request.getMaKhuyenMai()).isPresent()) {
                throw new RuntimeException("Mã khuyến mãi đã tồn tại: " + request.getMaKhuyenMai());
            }
        }

        khuyenMai.setMaKhuyenMai(request.getMaKhuyenMai());
        khuyenMai.setTenKhuyenMai(request.getTenKhuyenMai());
        khuyenMai.setNgayBatDau(request.getNgayBatDau());
        khuyenMai.setNgayKetThuc(request.getNgayKetThuc());
        khuyenMai.setTrangThai(request.getTrangThai());
        khuyenMai.setGiaTri(request.getGiaTri());
        khuyenMai.setNgayCapNhat(new Date());

        KhuyenMai updated = repository.save(khuyenMai);
        
        try {
            // ✅ Nếu từ 0 (ngừng) → 1 (hoạt động): RE-ACTIVATE giá khuyến mãi
            if (oldStatus == 0 && request.getTrangThai() == 1) {
                System.out.println("Re-activating promotion through update: " + updated.getTenKhuyenMai());
                khuyenMaiChiTietService.reactivatePromotionPrices(id);
            } else {
                // ❌ Cleanup nếu hết hạn hoặc bị tắt
                khuyenMaiChiTietService.cleanupExpiredPromotions(id);
            }
        } catch (Exception e) {
            System.err.println("Cảnh báo: Lỗi khi xử lý update đợt khuyến mãi: " + e.getMessage());
            // Không throw - không nên block việc update khuyến mãi
        }
        
        return updated;
    }

    @Override
    public void delete(Integer id) {
        KhuyenMai khuyenMai = getById(id);
        repository.delete(khuyenMai);
    }

    @Override
    public List<KhuyenMai> getByTrangThai(Integer trangThai) {
        return repository.findByTrangThai(trangThai);
    }

    @Override
    public List<KhuyenMai> getActivePromotions() {
        return repository.findActivePromotions(new Date());
    }

    @Override
    public List<KhuyenMai> searchByKeyword(String keyword) {
        return repository.findByKeyword(keyword);
    }

    @Override
    public KhuyenMai changeStatus(Integer id) {
        KhuyenMai khuyenMai = getById(id);
        
        // Lưu status cũ để xác định hành động
        Integer oldStatus = khuyenMai.getTrangThai();
        
        // Nếu là "Đã hết hạn" (status=2), không cho toggle
        if (oldStatus == 2) {
            throw new RuntimeException("Không thể thay đổi trạng thái của khuyến mãi đã hết hạn. Vui lòng tạo khuyến mãi mới.");
        }
        
        // Toggle giữa 0 (Không hoạt động) ↔ 1 (Đang hoạt động)
        Integer newStatus = oldStatus == 1 ? 0 : 1;
        
        khuyenMai.setTrangThai(newStatus);
        khuyenMai.setNgayCapNhat(new Date());
        
        KhuyenMai updated = repository.save(khuyenMai);
        
        try {
            // Nếu từ 0 (ngừng) → 1 (hoạt động): RE-ACTIVATE giá khuyến mãi
            if (oldStatus == 0 && newStatus == 1) {
                System.out.println("Re-activating promotion: " + updated.getTenKhuyenMai());
                khuyenMaiChiTietService.reactivatePromotionPrices(id);
            }
            // Nếu từ 1 (hoạt động) → 0 (ngừng): CLEANUP sản phẩm
            else if (oldStatus == 1 && newStatus == 0) {
                System.out.println("Deactivating promotion: " + updated.getTenKhuyenMai());
                khuyenMaiChiTietService.cleanupExpiredPromotions(id);
            }
        } catch (Exception e) {
            System.err.println("Cảnh báo: Lỗi khi xử lý trạng thái đợt khuyến mãi: " + e.getMessage());
            // Không throw - không nên block việc thay đổi status
        }
        
        return updated;
    }

    /**
     * Helper method: Tự động cleanup tất cả khuyến mãi hết hạn
     * Được gọi mỗi lần load danh sách khuyến mãi
     */
    private void performExpiredPromotionCleanup() {
        try {
            Date now = new Date();
            List<KhuyenMai> allPromotions = repository.findAll();
            
            for (KhuyenMai km : allPromotions) {
                boolean isExpired = km.getNgayKetThuc().before(now);
                
                // Nếu hết hạn và status không phải 2 (Đã hết hạn), update và cleanup
                if (isExpired && km.getTrangThai() != 2) {
                    km.setTrangThai(2);
                    repository.save(km);
                    
                    // Cleanup sản phẩm khỏi khuyến mãi hết hạn
                    try {
                        khuyenMaiChiTietService.cleanupExpiredPromotions(km.getId());
                        System.out.println("✓ Auto-cleanup (on getAll): " + km.getTenKhuyenMai());
                    } catch (Exception e) {
                        System.err.println("⚠ Error cleanup on getAll: " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("⚠ Error in performExpiredPromotionCleanup: " + e.getMessage());
            // Không throw - không nên block việc lấy danh sách
        }
    }
}