package org.example.sd18_websitesneaker.Dto.BanHang;

import lombok.*;

import java.util.Date;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThuongHieuResponse {
    private Integer id;
    private String maThuongHieu;
    private String tenThuongHieu;
    private Integer trangThai;
    private Integer soLuongSanPham;
    private Date ngayTao;           // ← THÊM field này
    private Date ngayCapNhat;
}
