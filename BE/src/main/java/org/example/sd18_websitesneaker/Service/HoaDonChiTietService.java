package org.example.sd18_websitesneaker.Service;

import org.example.sd18_websitesneaker.Dto.HoaDonChiTietDTO;
import org.example.sd18_websitesneaker.entity.HoaDon;
import org.example.sd18_websitesneaker.entity.HoaDonChiTiet;

import java.util.List;

public interface HoaDonChiTietService {
    List<HoaDonChiTietDTO> getChiTietByHoaDonId(Integer hoaDonId);
    HoaDonChiTietDTO updateQuantity(Integer id, Integer soLuong);
    void removeProduct(Integer id);
    HoaDonChiTietDTO getById(Integer id);
    HoaDonChiTietDTO updateProduct(Integer id, HoaDonChiTietDTO dto);
    HoaDonChiTiet save(HoaDonChiTiet hoaDonChiTiet);
}