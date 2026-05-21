package org.example.sd18_websitesneaker.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "shipping_costs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShippingCostRecord {

    @Id
    private String id;

    @Indexed(unique = true)
    private String maHoaDon;

    private Integer khachHangId;
    private String tenNguoiDung;
    private String diaChi;

    // Phí vận chuyển thực tế từ GHN
    private Integer phiVanChuyenThuc;

    // Phí vận chuyển khách hàng trả (0 nếu free ship)
    private Integer phiVanChuyenKhachTra;

    // Đơn hàng có free ship không
    private Boolean freeShip;

    // Tổng tiền hàng (subtotal)
    private Long tongTienHang;

    // Thông tin GHN
    private Integer toDistrictId;
    private String toWardCode;
    private Integer weight; // gram
    private Integer serviceTypeId;

    @Indexed
    private Instant createdAt;
}
