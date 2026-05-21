package org.example.sd18_websitesneaker.Service;

import org.example.sd18_websitesneaker.Dto.ApplyPromotionRequest;
import org.example.sd18_websitesneaker.entity.KhuyenMaiChiTiet;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public interface KhuyenMaiChiTietService {
    List<KhuyenMaiChiTiet> getByKhuyenMaiId(Integer khuyenMaiId);
    List<KhuyenMaiChiTiet> applyPromotionToProducts(ApplyPromotionRequest request);
    void removePromotionFromProduct(Integer khuyenMaiId, Integer chiTietSanPhamId);
    void removeAllPromotionsFromKhuyenMai(Integer khuyenMaiId);
    KhuyenMaiChiTiet getDetailById(Integer id);
    void recalculatePricesForPromotion(Integer khuyenMaiId);
    void resetPricesForInactivePromotion(Integer promotionId);
    void resetAllInactivePrices();
    void cleanupExpiredPromotions(Integer khuyenMaiId);
    void reactivatePromotionPrices(Integer khuyenMaiId);
}
