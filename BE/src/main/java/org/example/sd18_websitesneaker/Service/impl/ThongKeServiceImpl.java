package org.example.sd18_websitesneaker.Service.impl;

import lombok.RequiredArgsConstructor;
import org.example.sd18_websitesneaker.Dto.DoanhThuThangDTO;
import org.example.sd18_websitesneaker.Dto.SoLuongBanDTO;
import org.example.sd18_websitesneaker.Dto.TopSanPhamDTO;
import org.example.sd18_websitesneaker.chat.model.ShippingCostRecord;
import org.example.sd18_websitesneaker.chat.repository.ShippingCostRepository;
import org.example.sd18_websitesneaker.repository.ThongKeRepository;
import org.example.sd18_websitesneaker.Service.ThongKeService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ThongKeServiceImpl implements ThongKeService {

    private final ThongKeRepository thongKeRepository;
    private final ShippingCostRepository shippingCostRepository;

    @Override
    public Integer getTongDoanhThu() {
        Integer doanhThu = thongKeRepository.getTongDoanhThu();
        return doanhThu != null ? doanhThu : 0;
    }

    @Override
    public Integer getTongDonHang() {
        Integer donHang = thongKeRepository.getTongDonHang();
        return donHang != null ? donHang : 0;
    }

    @Override
    public Integer getTongKhachHang() {
        Integer khachHang = thongKeRepository.getTongKhachHang();
        return khachHang != null ? khachHang : 0;
    }

    @Override
    public Integer getTongSanPham() {
        Integer sanPham = thongKeRepository.getTongSanPham();
        return sanPham != null ? sanPham : 0;
    }

    //    @Override
//    public List<Object[]> getDoanhThuTheoThang() {
//        return thongKeRepository.getDoanhThuTheoThang();
//    }
    @Override
    public List<DoanhThuThangDTO> getDoanhThuTheoThang() {
        List<Object[]> results = thongKeRepository.getDoanhThuTheoThang();
        Map<Integer, Double> map = new HashMap<>();

        for (Object[] row : results) {
            Integer thang = ((Number) row[0]).intValue();
            Double doanhThu = ((Number) row[1]).doubleValue();
            map.put(thang, doanhThu);
        }

        List<DoanhThuThangDTO> dtos = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            dtos.add(new DoanhThuThangDTO(i, map.getOrDefault(i, 0.0)));
        }
        return dtos;
    }


    @Override
    public List<TopSanPhamDTO> getTopSanPhamBanChay(int top) {
        List<Object[]> results = thongKeRepository.findTopSanPhamBanChay(top);
        List<TopSanPhamDTO> list = new ArrayList<>();

        for (Object[] row : results) {
            TopSanPhamDTO dto = new TopSanPhamDTO(
                    (Integer) row[0],              // idSanPham
                    (String) row[1],               // maSanPham
                    (String) row[2],               // tenSanPham
                    ((Number) row[3]).longValue(), // tongSoLuongBan
                    ((Number) row[4]).doubleValue()// tongDoanhThu
            );
            list.add(dto);
        }
        return list;
    }

    @Override
    public List<Map<String, Object>> getThongKeDonHangTheoTrangThaiHoaDon() {
        return thongKeRepository.thongKeDonHangTheoTrangThaiHoaDon();
    }

    // ====== DATE-FILTERED METHODS ======

    @Override
    public Map<String, Object> getThongKeTongQuan(String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        Double doanhThu = thongKeRepository.getTongDoanhThuByDateRange(startDate, endDate);
        Integer tongDonHang = thongKeRepository.getTongDonHangByDateRange(startDate, endDate);
        Integer donHoanThanh = thongKeRepository.getDonHangHoanThanhByDateRange(startDate, endDate);
        Integer khachHangMoi = thongKeRepository.getKhachHangMoiByDateRange(startDate, endDate);
        Integer donHuy = thongKeRepository.getDonHangHuyByDateRange(startDate, endDate);

        result.put("totalRevenue", doanhThu != null ? doanhThu : 0);
        result.put("totalOrders", tongDonHang != null ? tongDonHang : 0);
        result.put("completedOrders", donHoanThanh != null ? donHoanThanh : 0);
        result.put("newCustomers", khachHangMoi != null ? khachHangMoi : 0);
        result.put("cancelledOrders", donHuy != null ? donHuy : 0);
        result.put("avgOrderValue", donHoanThanh != null && donHoanThanh > 0
                ? (doanhThu != null ? doanhThu / donHoanThanh : 0) : 0);
        return result;
    }

    @Override
    public List<Map<String, Object>> getDoanhThuTheoThoiGian(String startDate, String endDate, String groupBy) {
        List<Object[]> results;
        List<Map<String, Object>> data = new ArrayList<>();

        switch (groupBy.toUpperCase()) {
            case "HOUR":
                results = thongKeRepository.getDoanhThuTheoGio(startDate, endDate);
                for (Object[] row : results) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("label", row[0] + ":00");
                    item.put("doanhThu", ((Number) row[1]).doubleValue());
                    item.put("soDonHang", ((Number) row[2]).intValue());
                    data.add(item);
                }
                break;
            case "MONTH":
                results = thongKeRepository.getDoanhThuTheoThangByDateRange(startDate, endDate);
                for (Object[] row : results) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("label", "T" + row[0] + "/" + row[1]);
                    item.put("doanhThu", ((Number) row[2]).doubleValue());
                    item.put("soDonHang", ((Number) row[3]).intValue());
                    data.add(item);
                }
                break;
            default: // DAY
                results = thongKeRepository.getDoanhThuTheoNgay(startDate, endDate);
                for (Object[] row : results) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("label", row[0].toString());
                    item.put("doanhThu", ((Number) row[1]).doubleValue());
                    item.put("soDonHang", ((Number) row[2]).intValue());
                    data.add(item);
                }
                break;
        }
        return data;
    }

    @Override
    public List<TopSanPhamDTO> getTopSanPhamBanChayByDateRange(int top, String startDate, String endDate) {
        List<Object[]> results = thongKeRepository.findTopSanPhamBanChayByDateRange(top, startDate, endDate);
        List<TopSanPhamDTO> list = new ArrayList<>();
        for (Object[] row : results) {
            TopSanPhamDTO dto = new TopSanPhamDTO(
                    (Integer) row[0],
                    (String) row[1],
                    (String) row[2],
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).doubleValue()
            );
            list.add(dto);
        }
        return list;
    }

    @Override
    public List<Map<String, Object>> getDonHangTheoTrangThaiByDateRange(String startDate, String endDate) {
        List<Object[]> results = thongKeRepository.thongKeDonHangTheoTrangThaiByDateRange(startDate, endDate);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Object[] row : results) {
            Map<String, Object> item = new HashMap<>();
            item.put("status", row[0] != null ? row[0].toString() : "Không xác định");
            item.put("count", ((Number) row[1]).intValue());
            data.add(item);
        }
        return data;
    }

    @Override
    public List<Map<String, Object>> getDoanhThuTheoThuongHieu(String startDate, String endDate) {
        List<Object[]> results = thongKeRepository.getDoanhThuTheoThuongHieu(startDate, endDate);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Object[] row : results) {
            Map<String, Object> item = new HashMap<>();
            item.put("thuongHieu", row[0] != null ? row[0].toString() : "Không xác định");
            item.put("doanhThu", ((Number) row[1]).doubleValue());
            item.put("soLuong", ((Number) row[2]).intValue());
            data.add(item);
        }
        return data;
    }

    @Override
    public List<Map<String, Object>> getThongKeLoaiDonHang(String startDate, String endDate) {
        List<Object[]> results = thongKeRepository.getThongKeLoaiDonHang(startDate, endDate);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Object[] row : results) {
            Map<String, Object> item = new HashMap<>();
            item.put("loai", row[0] != null ? row[0].toString() : "Khác");
            item.put("soLuong", ((Number) row[1]).intValue());
            item.put("doanhThu", ((Number) row[2]).doubleValue());
            data.add(item);
        }
        return data;
    }

    @Override
    public List<Map<String, Object>> getDoanhThuTheoPTTT(String startDate, String endDate) {
        List<Object[]> results = thongKeRepository.getDoanhThuTheoPTTT(startDate, endDate);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Object[] row : results) {
            Map<String, Object> item = new HashMap<>();
            item.put("phuongThuc", row[0] != null ? row[0].toString() : "Khác");
            item.put("soLuong", ((Number) row[1]).intValue());
            item.put("doanhThu", ((Number) row[2]).doubleValue());
            data.add(item);
        }
        return data;
    }

    // ====== SHIPPING COST STATISTICS ======

    /**
     * Get valid ShippingCostRecords: VNPAY = not cancelled, COD/others = completed only.
     */
    private List<ShippingCostRecord> getValidShippingRecords(String startDate, String endDate) {
        List<String> validCodes = thongKeRepository.getValidOrderCodesByDateRange(startDate, endDate);
        if (validCodes == null || validCodes.isEmpty()) return new ArrayList<>();
        Instant from = convertStringToInstant(startDate, false);
        Instant to = convertStringToInstant(endDate, true);
        return shippingCostRepository.findByMaHoaDonInAndCreatedAtBetween(validCodes, from, to);
    }

    @Override
    public Map<String, Object> getTotalShippingCost() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> data = shippingCostRepository.getTotalShippingCost();
        if (data != null && !data.isEmpty()) {
            result.put("totalCost", data.get(0).getOrDefault("totalCost", 0));
        } else {
            result.put("totalCost", 0);
        }
        return result;
    }

    @Override
    public Map<String, Object> getShippingCostStatistics(String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            long totalCost = records.stream()
                    .mapToLong(r -> r.getPhiVanChuyenThuc() != null ? r.getPhiVanChuyenThuc() : 0).sum();
            long orderCount = records.size();
            result.put("startDate", startDate);
            result.put("endDate", endDate);
            result.put("totalCostForShippingUnit", totalCost);
            result.put("totalOrders", orderCount);
            result.put("avgCostPerOrder", orderCount > 0 ? (double) totalCost / orderCount : 0);
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    @Override
    public Map<String, Object> getFreeShipStatistics(String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            long freeShipCount = records.stream().filter(r -> Boolean.TRUE.equals(r.getFreeShip())).count();
            long paidShipCount = records.stream().filter(r -> !Boolean.TRUE.equals(r.getFreeShip())).count();
            long totalLoss = records.stream()
                    .filter(r -> Boolean.TRUE.equals(r.getFreeShip()))
                    .mapToLong(r -> r.getPhiVanChuyenThuc() != null ? r.getPhiVanChuyenThuc() : 0).sum();
            long totalOrders = records.size();
            result.put("freeShipCount", freeShipCount);
            result.put("paidShipCount", paidShipCount);
            result.put("totalOrders", totalOrders);
            result.put("freeShipPercentage", totalOrders > 0 ?
                    String.format("%.2f", (double) freeShipCount / totalOrders * 100) + "%" : "0%");
            result.put("totalLossDueToFreeShip", totalLoss);
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    @Override
    public Map<String, Object> getAverageShippingCost(String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            long totalCost = records.stream()
                    .mapToLong(r -> r.getPhiVanChuyenThuc() != null ? r.getPhiVanChuyenThuc() : 0).sum();
            int count = records.size();
            result.put("avgCost", count > 0 ? (double) totalCost / count : 0.0);
            result.put("totalCost", totalCost);
            result.put("orderCount", count);
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getShippingCostByDay(String startDate, String endDate) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            Map<String, List<ShippingCostRecord>> byDay = records.stream()
                    .collect(Collectors.groupingBy(r -> r.getCreatedAt().toString().substring(0, 10)));
            new java.util.TreeMap<>(byDay).forEach((date, recs) -> {
                Map<String, Object> item = new HashMap<>();
                item.put("date", date);
                item.put("totalCost", recs.stream()
                        .mapToLong(r -> r.getPhiVanChuyenThuc() != null ? r.getPhiVanChuyenThuc() : 0).sum());
                item.put("orderCount", recs.size());
                result.add(item);
            });
        } catch (Exception e) {
            Map<String, Object> errorItem = new HashMap<>();
            errorItem.put("error", e.getMessage());
            result.add(errorItem);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getShippingCostDistribution(String startDate, String endDate) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            int[] boundaries = {0, 10000, 20000, 30000, 40000, 50000, 100000};
            Map<Object, long[]> buckets = new java.util.LinkedHashMap<>();
            for (int i = 0; i < boundaries.length - 1; i++) {
                buckets.put(boundaries[i], new long[]{0, 0});
            }
            buckets.put("other", new long[]{0, 0});
            for (ShippingCostRecord r : records) {
                int cost = r.getPhiVanChuyenThuc() != null ? r.getPhiVanChuyenThuc() : 0;
                Object key = "other";
                for (int i = 0; i < boundaries.length - 1; i++) {
                    if (cost >= boundaries[i] && cost < boundaries[i + 1]) {
                        key = boundaries[i];
                        break;
                    }
                }
                long[] bucket = buckets.get(key);
                bucket[0]++;
                bucket[1] += cost;
            }
            buckets.forEach((k, v) -> {
                Map<String, Object> item = new HashMap<>();
                item.put("priceRange", k);
                item.put("orderCount", (int) v[0]);
                item.put("totalCost", v[1]);
                result.add(item);
            });
        } catch (Exception e) {
            Map<String, Object> errorItem = new HashMap<>();
            errorItem.put("error", e.getMessage());
            result.add(errorItem);
        }
        return result;
    }

    @Override
    public Map<String, Object> getCustomerShippingCost(String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<ShippingCostRecord> records = getValidShippingRecords(startDate, endDate);
            List<ShippingCostRecord> paidRecords = records.stream()
                    .filter(r -> !Boolean.TRUE.equals(r.getFreeShip()))
                    .collect(Collectors.toList());
            long totalCustomerPaid = paidRecords.stream()
                    .mapToLong(r -> r.getPhiVanChuyenKhachTra() != null ? r.getPhiVanChuyenKhachTra() : 0).sum();
            int count = paidRecords.size();
            result.put("totalCustomerPaid", totalCustomerPaid);
            result.put("orderCount", count);
            result.put("avgCustomerPaid", count > 0 ? (double) totalCustomerPaid / count : 0.0);
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    private Instant convertStringToInstant(String dateString, boolean isEndDate) {
        try {
            // Parse format: 2026-04-16 or 2026-04-16T15:51:24
            LocalDateTime localDateTime = dateString.contains("T")
                    ? LocalDateTime.parse(dateString.split("\\.")[0])
                    : LocalDateTime.parse(dateString + "T00:00:00");

            // Nếu là endDate, thêm 1 ngày để include toàn bộ ngày cuối
            if (isEndDate) {
                localDateTime = localDateTime.plusDays(1);
            }

            // Convert sang UTC timezone (MongoDB lưu dữ liệu dưới dạng UTC)
            return localDateTime.atZone(ZoneId.of("UTC")).toInstant();
        } catch (Exception e) {
            // Default to now if parsing fails
            return Instant.now();
        }
    }
}