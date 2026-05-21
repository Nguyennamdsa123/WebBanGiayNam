package org.example.sd18_websitesneaker.Service;


import org.example.sd18_websitesneaker.Dto.DoanhThuThangDTO;
import org.example.sd18_websitesneaker.Dto.SoLuongBanDTO;
import org.example.sd18_websitesneaker.Dto.TopSanPhamDTO;

import java.util.List;
import java.util.Map;

public interface ThongKeService {

    Integer getTongDoanhThu();

    Integer getTongDonHang();

    Integer getTongKhachHang();

    Integer getTongSanPham();

    List<DoanhThuThangDTO> getDoanhThuTheoThang();
    
    List<TopSanPhamDTO> getTopSanPhamBanChay(int top);

    List<Map<String, Object>> getThongKeDonHangTheoTrangThaiHoaDon();

    // Date-filtered methods
    Map<String, Object> getThongKeTongQuan(String startDate, String endDate);

    List<Map<String, Object>> getDoanhThuTheoThoiGian(String startDate, String endDate, String groupBy);

    List<TopSanPhamDTO> getTopSanPhamBanChayByDateRange(int top, String startDate, String endDate);

    List<Map<String, Object>> getDonHangTheoTrangThaiByDateRange(String startDate, String endDate);

    List<Map<String, Object>> getDoanhThuTheoThuongHieu(String startDate, String endDate);

    List<Map<String, Object>> getThongKeLoaiDonHang(String startDate, String endDate);

    List<Map<String, Object>> getDoanhThuTheoPTTT(String startDate, String endDate);

    // ====== Shipping Cost Statistics ======
    
    /**
     * Lấy tổng chi phí vận chuyển cần trả cho đơn vị vận chuyển
     */
    Map<String, Object> getTotalShippingCost();

    /**
     * Lấy thống kê chi phí vận chuyển theo khoảng thời gian
     */
    Map<String, Object> getShippingCostStatistics(String startDate, String endDate);

    /**
     * Lấy thống kê free ship
     */
    Map<String, Object> getFreeShipStatistics(String startDate, String endDate);

    /**
     * Lấy chi phí vận chuyển trung bình
     */
    Map<String, Object> getAverageShippingCost(String startDate, String endDate);

    /**
     * Lấy chi phí vận chuyển theo ngày
     */
    List<Map<String, Object>> getShippingCostByDay(String startDate, String endDate);

    /**
     * Lấy phân bố chi phí vận chuyển theo khoảng giá
     */
    List<Map<String, Object>> getShippingCostDistribution(String startDate, String endDate);

    /**
     * Lấy chi phí vận chuyển khách hàng phải trả (không bao gồm free ship)
     */
    Map<String, Object> getCustomerShippingCost(String startDate, String endDate);
}