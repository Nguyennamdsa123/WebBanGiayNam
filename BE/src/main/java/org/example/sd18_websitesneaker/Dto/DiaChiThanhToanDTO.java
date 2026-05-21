package org.example.sd18_websitesneaker.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DiaChiThanhToanDTO {
    private Integer id;
    private Integer idTaiKhoan;
    private String maTinh;
    private String maQuan;
    private String maPhuong;
    private String tenTinh;
    private String tenQuan;
    private String tenPhuong;
    private String diaChiChiTiet;
    private Boolean isDefault;
    private Integer trangThai;
    private Date ngayTao;
    private Date ngayCapNhat;
}
