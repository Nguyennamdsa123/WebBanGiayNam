package org.example.sd18_websitesneaker.Dto;

import java.math.BigDecimal;
import java.util.Date;

public class ChiTietTraHangDTO {
    private Integer id;
    private String maChiTietTraHang;
    private Integer soLuong;
    private String trangThaiHoaDon;
    private Date ngayTao;
    private Date ngayTaoTraHang;
    private Date ngayCapNhat;

    // ✅ THÊM: Thông tin lý do và ảnh
    private String lyDo;
    private String duongDanAnh;

    // Thông tin hóa đơn
    private Integer hoaDonId;
    private String maHoaDon;

    // Thông tin chi tiết sản phẩm
    private Integer chiTietSanPhamId;
    private String maChiTiet;
    private String maSKU;
    private String tenSanPham;
    private String maSanPham;
    private String mauSac;
    private String kichThuoc;
    private String thuongHieu;
    private String danhMuc;
    private String hinhAnh;
    private Double giaGoc;
    private Double giaBan;

    // Giá trên hóa đơn (giá thực tế bán, chưa tính voucher)
    private Double giaHoaDon;
    // Đơn giá hoàn trả (đã phân bổ voucher theo tỷ lệ)
    private Double donGiaHoanTra;

    // Thông tin tính toán
    private BigDecimal thanhTien;
    private BigDecimal tienHoan;

    public ChiTietTraHangDTO() {}

    public ChiTietTraHangDTO(Integer id, String maChiTietTraHang, Integer soLuong, String trangThaiHoaDon,
                             Date ngayTao, Date ngayTaoTraHang, Date ngayCapNhat, String lyDo, String duongDanAnh) {
        this.id = id;
        this.maChiTietTraHang = maChiTietTraHang;
        this.soLuong = soLuong;
        this.trangThaiHoaDon = trangThaiHoaDon;
        this.ngayTao = ngayTao;
        this.ngayTaoTraHang = ngayTaoTraHang;
        this.ngayCapNhat = ngayCapNhat;
        this.lyDo = lyDo;
        this.duongDanAnh = duongDanAnh;
    }

    // Method để tính toán các giá trị
    public void calculateValues() {
        // Ưu tiên dùng donGiaHoanTra (đã phân bổ voucher) nếu có
        Double giaHoan = donGiaHoanTra != null ? donGiaHoanTra : giaBan;
        if (giaHoan != null && soLuong != null) {
            this.tienHoan = BigDecimal.valueOf(Math.floor(giaHoan * soLuong));
        } else {
            this.tienHoan = BigDecimal.ZERO;
        }
        // thanhTien vẫn tính theo giá gốc sản phẩm
        if (giaBan != null && soLuong != null) {
            this.thanhTien = BigDecimal.valueOf(giaBan * soLuong);
        } else {
            this.thanhTien = BigDecimal.ZERO;
        }
    }

    // Getters/setters for new fields
    public Double getGiaHoaDon() { return giaHoaDon; }
    public void setGiaHoaDon(Double giaHoaDon) { this.giaHoaDon = giaHoaDon; }
    public Double getDonGiaHoanTra() { return donGiaHoanTra; }
    public void setDonGiaHoanTra(Double donGiaHoanTra) { this.donGiaHoanTra = donGiaHoanTra; }

    // Getters and Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getMaChiTietTraHang() {
        return maChiTietTraHang;
    }

    public void setMaChiTietTraHang(String maChiTietTraHang) {
        this.maChiTietTraHang = maChiTietTraHang;
    }

    public Integer getSoLuong() {
        return soLuong;
    }

    public void setSoLuong(Integer soLuong) {
        this.soLuong = soLuong;
    }

    public String getTrangThaiHoaDon() {
        return trangThaiHoaDon;
    }

    public void setTrangThaiHoaDon(String trangThaiHoaDon) {
        this.trangThaiHoaDon = trangThaiHoaDon;
    }

    public Date getNgayTao() {
        return ngayTao;
    }

    public void setNgayTao(Date ngayTao) {
        this.ngayTao = ngayTao;
    }

    public Date getNgayTaoTraHang() {
        return ngayTaoTraHang;
    }

    public void setNgayTaoTraHang(Date ngayTaoTraHang) {
        this.ngayTaoTraHang = ngayTaoTraHang;
    }

    public Date getNgayCapNhat() {
        return ngayCapNhat;
    }

    public void setNgayCapNhat(Date ngayCapNhat) {
        this.ngayCapNhat = ngayCapNhat;
    }

    // ✅ THÊM: Getters và Setters cho lý do và ảnh
    public String getLyDo() {
        return lyDo;
    }

    public void setLyDo(String lyDo) {
        this.lyDo = lyDo;
    }

    public String getDuongDanAnh() {
        return duongDanAnh;
    }

    public void setDuongDanAnh(String duongDanAnh) {
        this.duongDanAnh = duongDanAnh;
    }

    public Integer getHoaDonId() {
        return hoaDonId;
    }

    public void setHoaDonId(Integer hoaDonId) {
        this.hoaDonId = hoaDonId;
    }

    public String getMaHoaDon() {
        return maHoaDon;
    }

    public void setMaHoaDon(String maHoaDon) {
        this.maHoaDon = maHoaDon;
    }

    public Integer getChiTietSanPhamId() {
        return chiTietSanPhamId;
    }

    public void setChiTietSanPhamId(Integer chiTietSanPhamId) {
        this.chiTietSanPhamId = chiTietSanPhamId;
    }

    public String getMaChiTiet() {
        return maChiTiet;
    }

    public void setMaChiTiet(String maChiTiet) {
        this.maChiTiet = maChiTiet;
    }

    public String getMaSKU() {
        return maSKU;
    }

    public void setMaSKU(String maSKU) {
        this.maSKU = maSKU;
    }

    public String getTenSanPham() {
        return tenSanPham;
    }

    public void setTenSanPham(String tenSanPham) {
        this.tenSanPham = tenSanPham;
    }

    public String getMaSanPham() {
        return maSanPham;
    }

    public void setMaSanPham(String maSanPham) {
        this.maSanPham = maSanPham;
    }

    public String getMauSac() {
        return mauSac;
    }

    public void setMauSac(String mauSac) {
        this.mauSac = mauSac;
    }

    public String getKichThuoc() {
        return kichThuoc;
    }

    public void setKichThuoc(String kichThuoc) {
        this.kichThuoc = kichThuoc;
    }

    public String getThuongHieu() {
        return thuongHieu;
    }

    public void setThuongHieu(String thuongHieu) {
        this.thuongHieu = thuongHieu;
    }

    public String getDanhMuc() {
        return danhMuc;
    }

    public void setDanhMuc(String danhMuc) {
        this.danhMuc = danhMuc;
    }

    public String getHinhAnh() {
        return hinhAnh;
    }

    public void setHinhAnh(String hinhAnh) {
        this.hinhAnh = hinhAnh;
    }

    public Double getGiaGoc() {
        return giaGoc;
    }

    public void setGiaGoc(Double giaGoc) {
        this.giaGoc = giaGoc;
    }

    public Double getGiaBan() {
        return giaBan;
    }

    public void setGiaBan(Double giaBan) {
        this.giaBan = giaBan;
    }

    public BigDecimal getThanhTien() {
        return thanhTien;
    }

    public void setThanhTien(BigDecimal thanhTien) {
        this.thanhTien = thanhTien;
    }

    public BigDecimal getTienHoan() {
        return tienHoan;
    }

    public void setTienHoan(BigDecimal tienHoan) {
        this.tienHoan = tienHoan;
    }
}