package org.example.sd18_websitesneaker.repository;

import org.example.sd18_websitesneaker.entity.HoaDon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepoHoaDon extends JpaRepository<HoaDon, Integer> {

    // Tìm kiếm và sắp xếp cơ bản
    @Query("SELECT h FROM HoaDon h ORDER BY h.ngayTao DESC")
    List<HoaDon> findAllOrderByNgayTaoDesc();

    @Query("SELECT h FROM HoaDon h WHERE h.trangThaiHoaDon = :status ORDER BY h.ngayTao DESC")
    List<HoaDon> findByTrangThaiHoaDonOrderByNgayTaoDesc(@Param("status") String status);

    @Query("SELECT h FROM HoaDon h WHERE h.loaiHoaDon = 'OFFLINE' ORDER BY h.ngayTao DESC")
    List<HoaDon> findPOSInvoices();

    @Query("SELECT h FROM HoaDon h WHERE h.loaiHoaDon = 'ONLINE' ORDER BY h.ngayTao DESC")
    List<HoaDon> findOnlineInvoices();

    // Tìm kiếm với điều kiện
    @Query("SELECT h FROM HoaDon h WHERE " +
            "(:keyword IS NULL OR :keyword = '' OR " +
            "h.maHoaDon LIKE %:keyword% OR " +
            "h.tenNguoiDung LIKE %:keyword% OR " +
            "h.sdt LIKE %:keyword% OR " +
            "(h.khachHang IS NOT NULL AND h.khachHang.hoTen LIKE %:keyword%)) AND " +
            "(:trangThai IS NULL OR :trangThai = '' OR h.trangThaiHoaDon = :trangThai) AND " +
            "(:loaiHoaDon IS NULL OR :loaiHoaDon = '' OR h.loaiHoaDon = :loaiHoaDon) " +
            "ORDER BY h.ngayTao DESC")
    List<HoaDon> searchInvoices(@Param("keyword") String keyword,
                                @Param("trangThai") String trangThai,
                                @Param("loaiHoaDon") String loaiHoaDon);

    // Đếm theo trạng thái
    Long countByTrangThaiHoaDon(String trangThai);

    // ✅ QUERY AN TOÀN - Tính tổng tiền theo trạng thái
    @Query("SELECT COALESCE(SUM(h.tongTien), 0.0) FROM HoaDon h WHERE h.trangThaiHoaDon = :status")
    Double sumTotalAmountByStatus(@Param("status") String status);

    // ✅ QUERY AN TOÀN - Doanh thu theo tháng với tham số
    @Query("SELECT COALESCE(SUM(h.tongTien), 0.0) FROM HoaDon h WHERE " +
            "h.trangThaiHoaDon = 'COMPLETED' AND " +
            "FUNCTION('YEAR', h.ngayTao) = :year AND " +
            "FUNCTION('MONTH', h.ngayTao) = :month")
    Double sumMonthlyRevenue(@Param("year") int year, @Param("month") int month);

    // ✅ QUERY AN TOÀN - Doanh thu theo ngày với tham số
    @Query("SELECT COALESCE(SUM(h.tongTien), 0.0) FROM HoaDon h WHERE " +
            "h.trangThaiHoaDon = 'COMPLETED' AND " +
            "h.ngayTao >= :startOfDay AND h.ngayTao < :endOfDay")
    Double sumDailyRevenue(@Param("startOfDay") Date startOfDay, @Param("endOfDay") Date endOfDay);

    // ✅ QUERY ĐƠN GIẢN NHẤT - Doanh thu theo năm
    @Query("SELECT COALESCE(SUM(h.tongTien), 0.0) FROM HoaDon h WHERE " +
            "h.trangThaiHoaDon = 'COMPLETED' AND " +
            "FUNCTION('YEAR', h.ngayTao) = :year")
    Double sumYearlyRevenue(@Param("year") int year);

    // ✅ DOANH THU THEO KHOẢNG THỜI GIAN - AN TOÀN NHẤT
    @Query("SELECT COALESCE(SUM(h.tongTien), 0.0) FROM HoaDon h WHERE " +
            "h.trangThaiHoaDon = 'COMPLETED' AND " +
            "h.ngayTao >= :startDate AND h.ngayTao <= :endDate")
    Double sumRevenueByDateRange(@Param("startDate") Date startDate, @Param("endDate") Date endDate);

    Optional<HoaDon> findByEmailAndMaHoaDon(String email, String maHoaDon);
    // ✅ XÓA method sumTodayRevenue() vì nó gây lỗi
    // Method này sẽ được thay thế bằng sumDailyRevenue() với startOfDay và endOfDay
    @Query("SELECT h FROM HoaDon h WHERE h.khachHang.id = :khachHangId ORDER BY h.ngayTao DESC")
    List<HoaDon> findByKhachHangId(@Param("khachHangId") Integer khachHangId);

    // Kiểm tra guest orders
    boolean existsByEmailAndKhachHangIsNull(String email);
    boolean existsBySdtAndKhachHangIsNull(String sdt);
    boolean existsByEmailAndSdtAndKhachHangIsNull(String email, String sdt);
}