package org.example.sd18_websitesneaker.Dto.BanHang;

import lombok.*;
import org.example.sd18_websitesneaker.Dto.KhachHangDetailResponse;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoaDonDetailResponse {
    private Integer id;
    private String maHoaDon;
    private String tenKhach;
    private String sdt;
    private String email;
    private String diaChi;
    private String trangThaiHoaDon;
    private String loaiHoaDon;
    private BigDecimal tongTien;
    private BigDecimal tongThanhToan;
    private Date ngayTao;
    private Date ngayHoanThanh;
    private String ghiChu;

    // Thông tin liên quan
    private NhanVienResponse nhanVien;
    private KhachHangResponse khachHang;
    private List<HoaDonChiTietResponse> chiTiets;
    private List<LichSuHoaDonResponse> lichSu;
}
