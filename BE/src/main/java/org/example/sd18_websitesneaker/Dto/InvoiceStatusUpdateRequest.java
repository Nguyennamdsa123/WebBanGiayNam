package org.example.sd18_websitesneaker.Dto;

import lombok.*;

@Data
public class InvoiceStatusUpdateRequest {
    private String trangThai;
    private String ghiChu;
    private String lyDoHuy;
    private Integer nhanVienId;

    // Constructors, getters và setters
}