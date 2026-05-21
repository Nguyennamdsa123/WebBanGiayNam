package org.example.sd18_websitesneaker.repository;

import org.example.sd18_websitesneaker.entity.HoaDon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface ThongKeRepository extends JpaRepository<HoaDon , Integer> {

    // Doanh thu theo tháng
    @Query(value = """
            SELECT 
                MONTH(hd.ngay_tao) AS thang, 
                COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanh_thu
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            GROUP BY MONTH(hd.ngay_tao)
            ORDER BY thang
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoThang();

    // Tổng doanh thu (chỉ hóa đơn đã thanh toán)
    @Query(value = """
            SELECT COALESCE(SUM(hd.tong_thanh_toan), 0)
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            """, nativeQuery = true)
    Integer getTongDoanhThu();

    // Tổng đơn hàng
    @Query(value = "SELECT COUNT(*) FROM hoa_don", nativeQuery = true)
    Integer getTongDonHang();

    // Tổng khách hàng
    @Query(value = "SELECT COUNT(*) FROM khach_hang", nativeQuery = true)
    Integer getTongKhachHang();

    // Tổng sản phẩm
    @Query(value = "SELECT COUNT(*) FROM san_pham", nativeQuery = true)
    Integer getTongSanPham();

    // Số lượng bán chạy theo tháng
    @Query(value = """
    SELECT MONTH(hd.ngay_tao) AS thang,
           SUM(hdct.so_luong) AS soLuong
    FROM hoa_don_chi_tiet hdct
    JOIN hoa_don hd ON hdct.id_hoa_don = hd.id
    WHERE hd.trang_thai_hoa_don = 'DA_THANH_TOAN'
    GROUP BY MONTH(hd.ngay_tao)
    ORDER BY thang
    """, nativeQuery = true)
    List<Object[]> getSoLuongBanTheoThang();

    // Số lượng bán chạy theo tuần
    @Query(value = """
    SELECT DATEPART(WEEK, hd.ngay_tao) AS tuan,
           SUM(hdct.so_luong) AS soLuong
    FROM hoa_don_chi_tiet hdct
    JOIN hoa_don hd ON hdct.id_hoa_don = hd.id
    WHERE hd.trang_thai_hoa_don = 'DA_THANH_TOAN'
    GROUP BY DATEPART(WEEK, hd.ngay_tao)
    ORDER BY tuan
    """, nativeQuery = true)
    List<Object[]> getSoLuongBanTheoTuan();

    // Top sản phẩm bán chạy (Top N)
    @Query(value = """
            SELECT TOP (:top) 
                sp.id AS idSanPham,
                sp.ma_san_pham AS maSanPham,
                sp.ten_san_pham AS tenSanPham,
                SUM(hdct.so_luong) AS tongSoLuongBan,
                SUM(hdct.so_luong * hdct.gia) AS tongDoanhThu
            FROM hoa_don_chi_tiet hdct
            JOIN chi_tiet_san_pham ctsp ON hdct.id_ctsp = ctsp.id
            JOIN san_pham sp ON ctsp.id_san_pham = sp.id
            JOIN hoa_don hd ON hdct.id_hoa_don = hd.id
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            GROUP BY sp.id, sp.ma_san_pham, sp.ten_san_pham
            ORDER BY tongSoLuongBan DESC
            """, nativeQuery = true)
    List<Object[]> findTopSanPhamBanChay(int top);

    // Trạng thái đơn hàng

    @Query("""
        SELECT new map(hd.trangThaiHoaDon as status, COUNT(hd) as count)
        FROM HoaDon hd
        GROUP BY hd.trangThaiHoaDon
    """)
    List<Map<String, Object>> thongKeDonHangTheoTrangThaiHoaDon();

    // ====== DATE-FILTERED QUERIES ======

    @Query(value = """
            SELECT COALESCE(SUM(hd.tong_thanh_toan), 0)
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    Double getTongDoanhThuByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT COUNT(*)
            FROM hoa_don hd
            WHERE CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    Integer getTongDonHangByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT COUNT(*)
            FROM hoa_don hd
            WHERE (hd.trang_thai_hoa_don = N'Hoàn thành' OR hd.trang_thai_hoa_don = 'COMPLETED')
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    Integer getDonHangHoanThanhByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT COUNT(*)
            FROM khach_hang kh
            WHERE CAST(kh.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(kh.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    Integer getKhachHangMoiByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT COUNT(*)
            FROM hoa_don hd
            WHERE (hd.trang_thai_hoa_don = N'Đã hủy' OR hd.trang_thai_hoa_don = 'CANCELLED')
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    Integer getDonHangHuyByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Revenue by day
    @Query(value = """
            SELECT CAST(hd.ngay_tao AS DATE) AS ngay,
                   COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanhThu,
                   COUNT(hd.id) AS soDonHang
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY CAST(hd.ngay_tao AS DATE)
            ORDER BY ngay
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoNgay(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Revenue by hour
    @Query(value = """
            SELECT DATEPART(HOUR, hd.ngay_tao) AS gio,
                   COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanhThu,
                   COUNT(hd.id) AS soDonHang
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY DATEPART(HOUR, hd.ngay_tao)
            ORDER BY gio
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoGio(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Revenue by month (date-filtered)
    @Query(value = """
            SELECT MONTH(hd.ngay_tao) AS thang,
                   YEAR(hd.ngay_tao) AS nam,
                   COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanhThu,
                   COUNT(hd.id) AS soDonHang
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY MONTH(hd.ngay_tao), YEAR(hd.ngay_tao)
            ORDER BY nam, thang
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoThangByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Top products (date-filtered)
    @Query(value = """
            SELECT TOP (:top)
                sp.id AS idSanPham,
                sp.ma_san_pham AS maSanPham,
                sp.ten_san_pham AS tenSanPham,
                SUM(hdct.so_luong) AS tongSoLuongBan,
                SUM(hdct.so_luong * hdct.gia) AS tongDoanhThu
            FROM hoa_don_chi_tiet hdct
            JOIN chi_tiet_san_pham ctsp ON hdct.id_ctsp = ctsp.id
            JOIN san_pham sp ON ctsp.id_san_pham = sp.id
            JOIN hoa_don hd ON hdct.id_hoa_don = hd.id
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY sp.id, sp.ma_san_pham, sp.ten_san_pham
            ORDER BY tongSoLuongBan DESC
            """, nativeQuery = true)
    List<Object[]> findTopSanPhamBanChayByDateRange(@Param("top") int top, @Param("startDate") String startDate, @Param("endDate") String endDate);

    // Order status (date-filtered)
    @Query(value = """
            SELECT hd.trang_thai_hoa_don AS status, COUNT(hd.id) AS soLuong
            FROM hoa_don hd
            WHERE CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY hd.trang_thai_hoa_don
            """, nativeQuery = true)
    List<Object[]> thongKeDonHangTheoTrangThaiByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Revenue by brand
    @Query(value = """
            SELECT th.ten_thuong_hieu AS thuongHieu,
                   COALESCE(SUM(hdct.so_luong * hdct.gia), 0) AS doanhThu,
                   SUM(hdct.so_luong) AS soLuong
            FROM hoa_don_chi_tiet hdct
            JOIN hoa_don hd ON hdct.id_hoa_don = hd.id
            JOIN chi_tiet_san_pham ctsp ON hdct.id_ctsp = ctsp.id
            JOIN san_pham sp ON ctsp.id_san_pham = sp.id
            JOIN thuong_hieu th ON sp.id_thuong_hieu = th.id
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY th.ten_thuong_hieu
            ORDER BY doanhThu DESC
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoThuongHieu(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Orders by type (POS vs Online)
    @Query(value = """
            SELECT COALESCE(hd.loai_hoa_don, N'Khác') AS loai,
                   COUNT(hd.id) AS soLuong,
                   COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanhThu
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY hd.loai_hoa_don
            """, nativeQuery = true)
    List<Object[]> getThongKeLoaiDonHang(@Param("startDate") String startDate, @Param("endDate") String endDate);

    // Revenue by payment method
    @Query(value = """
            SELECT COALESCE(hd.phuong_thuc_thanh_toan, N'Khác') AS phuongThuc,
                   COUNT(hd.id) AS soLuong,
                   COALESCE(SUM(hd.tong_thanh_toan), 0) AS doanhThu
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'Đã hủy', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Hoàn thành', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            GROUP BY hd.phuong_thuc_thanh_toan
            """, nativeQuery = true)
    List<Object[]> getDoanhThuTheoPTTT(@Param("startDate") String startDate, @Param("endDate") String endDate);
    // Valid order codes for cross-referencing with shipping data
    @Query(value = """
            SELECT hd.ma_hoa_don
            FROM hoa_don hd
            WHERE (
                (hd.phuong_thuc_thanh_toan = 'VNPAY' AND hd.trang_thai_hoa_don NOT IN (N'\u0110\u00e3 h\u1ee7y', 'CANCELLED'))
                OR
                (COALESCE(hd.phuong_thuc_thanh_toan, 'COD') <> 'VNPAY' AND hd.trang_thai_hoa_don IN (N'Ho\u00e0n th\u00e0nh', 'COMPLETED'))
            )
            AND CAST(hd.ngay_tao AS DATE) >= CAST(:startDate AS DATE)
            AND CAST(hd.ngay_tao AS DATE) <= CAST(:endDate AS DATE)
            """, nativeQuery = true)
    List<String> getValidOrderCodesByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);
}
