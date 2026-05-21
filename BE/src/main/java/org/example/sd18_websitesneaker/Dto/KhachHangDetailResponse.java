package org.example.sd18_websitesneaker.Dto;

import lombok.Data;
import lombok.Builder;

@Data
@Builder
public class KhachHangDetailResponse {
    private Integer id;
    private String maKhachHang;
    private String hoTen;
    private String sdt;
    private String email;
    private Integer trangThai;
    private Double soLuongDonHang;
    private Double tongChiTieu;
    private String capBacKhachHang;
    private DiaChiResponse diaChi;
}