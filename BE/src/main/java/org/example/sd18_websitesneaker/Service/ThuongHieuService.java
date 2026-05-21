package org.example.sd18_websitesneaker.Service;

import org.example.sd18_websitesneaker.entity.ThuongHieu;

import java.util.List;
import java.util.Optional;

public interface ThuongHieuService {
    //Hiển thi
    List<ThuongHieu> getAllThuongHieu();
    Optional<ThuongHieu> getThuongHieuById(int id);
    void addThuongHieu(ThuongHieu thuongHieu);
    void updateThuongHieu(ThuongHieu thuongHieu);
    void deleteThuongHieuById(int id);
}
