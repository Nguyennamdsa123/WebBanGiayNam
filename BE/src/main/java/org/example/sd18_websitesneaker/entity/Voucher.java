package org.example.sd18_websitesneaker.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name = "voucher")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Voucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "ma_voucher", nullable = false, length = 25, unique = true)
    private String maVoucher;

    @Column(name = "ten_voucher", nullable = false,  columnDefinition = "NVARCHAR(255)")
    private String tenVoucher;

    @Column(name = "loai_giam_gia", nullable = false, length = 25)
    private String loaiGiamGia; // PHAN_TRAM hoặc TIEN_MAT

    @Column(name = "trang_thai", nullable = false)
    private Integer trangThai; // 1: Hoạt động, 0: Không hoạt động

    @Column(name = "duong_dan_hinh_anh", length = 500)
    private String duongDanHinhAnh;

    @Column(name = "gia_tri_giam_toi_da", nullable = false)
    private Double giaTriGiamToiDa;

    @Column(name = "gia_tri_giam", nullable = false)
    private Double giaTriGiam;

    @Column(name = "gia_tri_giam_toi_thieu", nullable = false)
    private Double giaTriGiamToiThieu; // Giá trị đơn hàng tối thiểu để áp dụng voucher

    @Column(name = "so_luong", nullable = false)
    private Integer soLuong;

    @Column(name = "ngay_bat_dau", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date ngayBatDau;

    @Column(name = "ngay_ket_thuc", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date ngayKetThuc;

    @Column(name = "ngay_tao")
    @Temporal(TemporalType.TIMESTAMP)
    private Date ngayTao;

    @Column(name = "ngay_cap_nhat")
    @Temporal(TemporalType.TIMESTAMP)
    private Date ngayCapNhat;

//    @Column(name = "mo_ta", length = 1000)
//    private String moTa;

    // Helper methods
    public boolean isActive() {
        return trangThai != null && trangThai == 1;
    }

    public Double tinhGiaTriGiam(Double tongTien) {
        if (tongTien == null || tongTien <= 0) return 0.0;
        if ("PHAN_TRAM".equals(this.loaiGiamGia) || "PERCENT".equals(this.loaiGiamGia)) {
            // Hỗ trợ cả 2 format: fraction (0.10 = 10%) và percentage (10 = 10%)
            double phanTram = this.giaTriGiam != null ? this.giaTriGiam : 0;
            if (phanTram > 0 && phanTram <= 1) {
                // Format fraction: 0.10 = 10%
                phanTram = phanTram * 100;
            }
            Double giam = tongTien * phanTram / 100.0;
            return Math.min(giam, this.giaTriGiamToiDa != null ? this.giaTriGiamToiDa : giam);
        } else {
            // TIEN_MAT, SO_TIEN_CO_DINH, FIXED - giảm số tiền cố định
            Double giaTriCoDinh = this.giaTriGiam != null ? this.giaTriGiam : 0;
            return Math.min(giaTriCoDinh, tongTien);
        }
    }

    public boolean isValid() {
        Date now = new Date();
        return this.trangThai != null && this.trangThai == 1 &&
                this.soLuong != null && this.soLuong > 0 &&
                this.ngayBatDau != null && now.after(this.ngayBatDau) &&
                this.ngayKetThuc != null && now.before(this.ngayKetThuc);
    }
}