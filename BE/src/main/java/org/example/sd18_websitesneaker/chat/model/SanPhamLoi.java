package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "san_pham_loi")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SanPhamLoi {

    @Id
    private String id;

    // ID chi tiết trả hàng (SQL Server)
    @Indexed
    private Integer chiTietTraHangId;

    // ID hóa đơn gốc
    @Indexed
    private Integer hoaDonId;
    private String maHoaDon;

    // Thông tin sản phẩm
    @Indexed
    private Integer chiTietSanPhamId;
    private String maSanPham;
    private String maSKU;
    private String tenSanPham;
    private String mauSac;
    private String kichThuoc;
    private String thuongHieu;
    private String danhMuc;
    private String hinhAnh;

    // Số lượng lỗi
    private Integer soLuong;

    // Giá trị
    private Double giaBan;
    private Double tongGiaTri; // giaBan * soLuong

    // Lý do trả hàng / mô tả lỗi
    private String lyDo;
    private String ghiChuAdmin;

    // Ảnh minh chứng
    private String duongDanAnh;

    @Builder.Default
    private Instant ngayTao = Instant.now();

    private Instant ngayCapNhat;
}
