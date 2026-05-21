package org.example.sd18_websitesneaker.controller;

import lombok.RequiredArgsConstructor;
import org.example.sd18_websitesneaker.Dto.DoanhThuThangDTO;
import org.example.sd18_websitesneaker.Dto.SoLuongBanDTO;
import org.example.sd18_websitesneaker.Dto.TopSanPhamDTO;
import org.example.sd18_websitesneaker.Service.ThongKeService;
import org.example.sd18_websitesneaker.repository.ThongKeRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
@RestController
@RequestMapping("/thong-ke")
@RequiredArgsConstructor
public class ThongKeController {

    private final ThongKeService thongKeService;

    @GetMapping
    public Map<String, Object> getThongKe(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        if (startDate != null && endDate != null) {
            return thongKeService.getThongKeTongQuan(startDate, endDate);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("totalRevenue", thongKeService.getTongDoanhThu());
        result.put("totalOrders", thongKeService.getTongDonHang());
        result.put("totalCustomers", thongKeService.getTongKhachHang());
        result.put("totalProducts", thongKeService.getTongSanPham());
        return result;
    }

    @GetMapping("/doanh-thu")
    public ResponseEntity<List<Map<String, Object>>> getDoanhThu(
            @RequestParam String startDate,
            @RequestParam String endDate,
            @RequestParam(defaultValue = "DAY") String groupBy) {
        return ResponseEntity.ok(thongKeService.getDoanhThuTheoThoiGian(startDate, endDate, groupBy));
    }

    @GetMapping("/doanh-thu-thang")
    public ResponseEntity<List<DoanhThuThangDTO>> getDoanhThuThang() {
        return ResponseEntity.ok(thongKeService.getDoanhThuTheoThang());
    }

    @GetMapping("/top-ban-chay")
    public List<TopSanPhamDTO> getTopSanPhamBanChay(
            @RequestParam(defaultValue = "5") int top,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        if (startDate != null && endDate != null) {
            return thongKeService.getTopSanPhamBanChayByDateRange(top, startDate, endDate);
        }
        return thongKeService.getTopSanPhamBanChay(top);
    }

    @GetMapping("/trang-thai-don-hang")
    public List<Map<String, Object>> getThongKeDonHangTheoTrangThai(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        if (startDate != null && endDate != null) {
            return thongKeService.getDonHangTheoTrangThaiByDateRange(startDate, endDate);
        }
        return thongKeService.getThongKeDonHangTheoTrangThaiHoaDon();
    }

    @GetMapping("/doanh-thu-thuong-hieu")
    public ResponseEntity<List<Map<String, Object>>> getDoanhThuTheoThuongHieu(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getDoanhThuTheoThuongHieu(startDate, endDate));
    }

    @GetMapping("/loai-don-hang")
    public ResponseEntity<List<Map<String, Object>>> getThongKeLoaiDonHang(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getThongKeLoaiDonHang(startDate, endDate));
    }

    @GetMapping("/phuong-thuc-thanh-toan")
    public ResponseEntity<List<Map<String, Object>>> getDoanhThuTheoPTTT(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getDoanhThuTheoPTTT(startDate, endDate));
    }

    // ====== SHIPPING COST STATISTICS ENDPOINTS ======

    @GetMapping("/van-chuyen/tong-chi-phi")
    public ResponseEntity<Map<String, Object>> getTotalShippingCost() {
        return ResponseEntity.ok(thongKeService.getTotalShippingCost());
    }

    @GetMapping("/van-chuyen/thong-ke")
    public ResponseEntity<Map<String, Object>> getShippingCostStatistics(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getShippingCostStatistics(startDate, endDate));
    }

    @GetMapping("/van-chuyen/free-ship")
    public ResponseEntity<Map<String, Object>> getFreeShipStatistics(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getFreeShipStatistics(startDate, endDate));
    }

    @GetMapping("/van-chuyen/chi-phi-trung-binh")
    public ResponseEntity<Map<String, Object>> getAverageShippingCost(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getAverageShippingCost(startDate, endDate));
    }

    @GetMapping("/van-chuyen/theo-ngay")
    public ResponseEntity<List<Map<String, Object>>> getShippingCostByDay(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getShippingCostByDay(startDate, endDate));
    }

    @GetMapping("/van-chuyen/phan-bo")
    public ResponseEntity<List<Map<String, Object>>> getShippingCostDistribution(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getShippingCostDistribution(startDate, endDate));
    }

    @GetMapping("/van-chuyen/khach-hang-tra")
    public ResponseEntity<Map<String, Object>> getCustomerShippingCost(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(thongKeService.getCustomerShippingCost(startDate, endDate));
    }

}
