package org.example.sd18_websitesneaker.Service.impl;

import org.example.sd18_websitesneaker.Service.HinhAnhService;
import org.example.sd18_websitesneaker.entity.HinhAnh;
import org.example.sd18_websitesneaker.repository.RepoChiTietSanPham;
import org.example.sd18_websitesneaker.repository.RepoHinhAnh;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class HinhAnhServiceImpl implements HinhAnhService {
    @Autowired
    private RepoHinhAnh repoHinhAnh;
    @Autowired
    private RepoChiTietSanPham repoChiTietSanPham;
    @Override
    public List<HinhAnh> getAllHinhanh() {
        return repoHinhAnh.findAll();
    }

//    Detail
    @Override
    public Optional<HinhAnh> getHinhanhById(int id) {
        return repoHinhAnh.findById(id);
    }

    //Thêm
    @Override
    public void addHinhAnh(HinhAnh hinhAnh) {
        repoHinhAnh.save(hinhAnh);
    }
    //Sửa
    @Override
    public void updateHinhAnh(HinhAnh hinhAnh) {
        repoHinhAnh.save(hinhAnh);
    }
    //Xóa
    @Override
    public void deleteHinhAnh(int id) {
        repoChiTietSanPham.removeHinhAnhReference(id);// Xóa ctsp trc
        repoHinhAnh.deleteById(id);
    }

    @Override
    public Optional<HinhAnh> findByTenHinhAnh(String tenHinhAnh){
         return repoHinhAnh.findByTenHinhAnh(tenHinhAnh);
    }
//    @Override
//    public List<HinhAnh> findByChiTietSanPhamId(Integer chiTietSanPhamId) {
//        return repoHinhAnh.findByChiTietSanPhamId(chiTietSanPhamId);
//    }
}
