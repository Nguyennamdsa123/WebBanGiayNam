package org.example.sd18_websitesneaker.Service.impl;

import org.example.sd18_websitesneaker.Service.DanhMucService;
import org.example.sd18_websitesneaker.entity.DanhMuc;
import org.example.sd18_websitesneaker.repository.RepoDanhMuc;
import org.example.sd18_websitesneaker.repository.RepoSanPham;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class DanhMucServiceImpl implements DanhMucService {
    @Autowired
    private RepoDanhMuc repoDanhMuc;
    @Autowired
    private RepoSanPham repoSanPham;
    @Override
    public List<DanhMuc> getDanhMuc() {
        return repoDanhMuc.findAll();
    }

    @Override
    public Optional<DanhMuc> getDanhMucById(int id) {
        return repoDanhMuc.findById(id);
    }

    @Override
    public void addDanhMuc(DanhMuc danhMuc) {
        repoDanhMuc.save(danhMuc);
    }

    @Override
    public void updateDanhMuc(DanhMuc danhMuc) {
        repoDanhMuc.save(danhMuc);
    }

    @Override
    public void deleteDanhMuc(int id) {
        repoSanPham.removeDanhMucReference(id);// Gỡ ràng buộc khóa ngoại từ bảng san_pham
        repoDanhMuc.deleteById(id);
    }
}
