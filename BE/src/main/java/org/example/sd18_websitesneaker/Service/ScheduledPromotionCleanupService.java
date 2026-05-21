package org.example.sd18_websitesneaker.Service;

import org.example.sd18_websitesneaker.entity.KhuyenMai;
import org.example.sd18_websitesneaker.repository.KhuyenMaiRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class ScheduledPromotionCleanupService {
    
    @Autowired
    private KhuyenMaiRepository khuyenMaiRepository;
    
    @Autowired
    private KhuyenMaiChiTietService khuyenMaiChiTietService;
    
    /**
     * Chạy mỗi giây để cleanup các khuyến mãi hết hạn
     * Cron: * * * * * * = mỗi giây
     */
    @Scheduled(cron = "* * * * * *")
    @Transactional
    public void cleanupExpiredPromotions() {
        try {
            Date now = new Date();
            
            // Lấy tất cả khuyến mãi đang active hoặc chưa xử lý
            List<KhuyenMai> allPromotions = khuyenMaiRepository.findAll();
            
            int cleanedCount = 0;
            
            for (KhuyenMai km : allPromotions) {
                // Kiểm tra nếu khuyến mãi hết hạn
                boolean isExpired = km.getNgayKetThuc().before(now);
                
                // Nếu hết hạn và chưa được đánh dấu là "Đã hết hạn" (trangThai != 2)
                if (isExpired && km.getTrangThai() != 2) {
                    // Đánh dấu là "Đã hết hạn" (trangThai = 2)
                    km.setTrangThai(2);
                    khuyenMaiRepository.save(km);
                    
                    // Cleanup sản phẩm khỏi khuyến mãi hết hạn
                    khuyenMaiChiTietService.cleanupExpiredPromotions(km.getId());
                    
                    cleanedCount++;
                    
                    System.out.println("✓ Auto-cleaned expired promotion: " + km.getTenKhuyenMai() + 
                                     " (ID: " + km.getId() + ") - Status set to 2 (Đã hết hạn)");
                }
            }
            
            if (cleanedCount > 0) {
                System.out.println("✓ Scheduled cleanup completed: " + cleanedCount + " promotions cleaned");
            }
            
        } catch (Exception e) {
            System.err.println("❌ Error in scheduled promotion cleanup: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Tùy chọn: Chạy định kỳ hằng ngày vào lúc nửa đêm để cleanup toàn bộ
     */
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void dailyPromotionCleanup() {
        System.out.println("=== Daily Promotion Cleanup Started ===");
        cleanupExpiredPromotions();
        System.out.println("=== Daily Promotion Cleanup Completed ===");
    }
}
