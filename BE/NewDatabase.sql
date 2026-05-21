USE master
GO

IF EXISTS (SELECT name FROM sys.databases WHERE name = 'PRO2113')
BEGIN
    ALTER DATABASE PRO2113 SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE PRO2113;
END
GO

CREATE DATABASE PRO2113
GO
USE PRO2113
GO

-- ============================================================
-- TABLES (no loyalty points system)
-- ============================================================

CREATE TABLE mau_sac (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_mau_sac VARCHAR(25) NOT NULL,
    ten_mau_sac NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE thuong_hieu (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_thuong_hieu VARCHAR(25) NOT NULL,
    ten_thuong_hieu NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE kich_co (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_kich_co VARCHAR(25) NOT NULL,
    ten_kich_co NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE de_giay (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_de_giay VARCHAR(25) NOT NULL,
    ten_de_giay NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE danh_muc (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_danh_muc VARCHAR(25) NOT NULL,
    ten_danh_muc NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE chat_lieu (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_chat_lieu VARCHAR(25) NOT NULL,
    ten_chat_lieu NVARCHAR(225) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE san_pham (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_san_pham VARCHAR(25) NOT NULL,
    ten_san_pham NVARCHAR(225) NOT NULL,
    so_luong INT NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME,
    id_chat_lieu INT,
    id_de_giay INT,
    id_danh_muc INT,
    id_thuong_hieu INT
)
GO

CREATE TABLE hinh_anh (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_hinh_anh VARCHAR(25),
    ten_hinh_anh NVARCHAR(225),
    duong_dan VARCHAR(225),
    trang_thai INT,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE chi_tiet_san_pham (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_chi_tiet VARCHAR(25) NOT NULL,
    ma_QR NVARCHAR(250),
    so_luong INT NOT NULL,
    gia_ban DECIMAL(10,2),
    gia_goc DECIMAL(10,2) NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME,
    id_mau_sac INT,
    id_kich_co INT,
    id_san_pham INT,
    id_hinh_anh INT
)
GO

CREATE TABLE khuyen_mai (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_khuyen_mai VARCHAR(25) NOT NULL,
    ten_khuyen_mai NVARCHAR(225) NOT NULL,
    ngay_bat_dau DATETIME NOT NULL,
    ngay_ket_thuc DATETIME NOT NULL,
    trang_thai INT NOT NULL,
    gia_tri FLOAT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE khuyen_mai_chi_tiet (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME,
    id_chi_tiet INT,
    id_khuyen_mai INT
)
GO

CREATE TABLE tai_khoan (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_tai_khoan VARCHAR(25) NOT NULL,
    email VARCHAR(100) NOT NULL,
    mat_khau VARCHAR(225) NOT NULL,
    vai_tro INT NOT NULL,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE dia_chi (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT NOT NULL,
    ma_tinh VARCHAR(25) NOT NULL,
    ma_huyen VARCHAR(25),
    ten_huyen NVARCHAR(225),
    ma_phuong VARCHAR(25),
    ten_phuong NVARCHAR(225),
    ten_tinh NVARCHAR(225) NOT NULL,
    dia_chi_chi_tiet NVARCHAR(250) NOT NULL,
    is_default BIT DEFAULT 0,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE khach_hang (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT,
    ma_khach_hang VARCHAR(25) NOT NULL,
    ho_ten NVARCHAR(225) NOT NULL,
    sdt VARCHAR(15),
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE nhan_vien (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT,
    ma_nhan_vien VARCHAR(25) NOT NULL,
    ho_ten NVARCHAR(225) NOT NULL,
    sdt VARCHAR(15),
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE gio_hang (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT,
    ma_gio_hang VARCHAR(25) NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE gio_hang_chi_tiet (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_gio_hang INT,
    id_ctsp INT,
    ma_gio_hang_chi_tiet VARCHAR(25) NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME,
    gia FLOAT NOT NULL,
    so_luong INT NOT NULL,
    trang_thai_hoa_don NVARCHAR(250)
)
GO

CREATE TABLE voucher (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_voucher VARCHAR(25),
    ten_voucher NVARCHAR(225),
    loai_giam_gia VARCHAR(25),
    trang_thai INT NOT NULL,
    duong_dan_hinh_anh VARCHAR(250),
    gia_tri_giam_toi_da FLOAT NOT NULL,
    gia_tri_giam FLOAT NOT NULL,
    gia_tri_giam_toi_thieu FLOAT NOT NULL,
    so_luong INT NOT NULL,
    ngay_bat_dau DATETIME NOT NULL,
    ngay_ket_thuc DATETIME NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE hoa_don (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_khach_hang INT,
    id_nhan_vien INT,
    ma_hoa_don VARCHAR(25) NOT NULL,
    dia_chi NVARCHAR(250),
    email VARCHAR(100),
    ghi_chu NVARCHAR(250),
    sdt VARCHAR(15),
    trang_thai_hoa_don NVARCHAR(250),
    loai_hoa_don VARCHAR(25),
    ten_nguoi_dung NVARCHAR(250),
    phuong_thuc_thanh_toan NVARCHAR(50),
    phi_van_chuyen DECIMAL(10,2),
    tong_tien DECIMAL(10,2),
    tong_thanh_toan DECIMAL(10,2),
    ngay_hoan_thanh DATETIME,
    ngay_xac_nhan DATETIME,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME,
    ngay_giao_hang DATETIME,
    ngay_nhan_hang DATETIME,
    thoi_gian_van_chuyen DATETIME
)
GO

CREATE TABLE hoa_don_chi_tiet (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_hoa_don INT,
    id_ctsp INT,
    gia FLOAT NOT NULL,
    so_luong INT NOT NULL,
    trang_thai_hoa_don NVARCHAR(250) NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE chi_tiet_voucher (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_chi_tiet_voucher VARCHAR(255) NOT NULL,
    id_hoa_don INT,
    id_voucher INT,
    ma_voucher VARCHAR(255),
    ten_voucher NVARCHAR(225),
    loai_giam_gia VARCHAR(25),
    gia_tri_giam FLOAT,
    gia_tri_giam_toi_da FLOAT,
    gia_tri_giam_toi_thieu FLOAT,
    gia_tri_don_hang DECIMAL(18,2),
    so_tien_giam DECIMAL(18,2),
    thanh_tien DECIMAL(18,2) NOT NULL,
    ngay_ap_dung DATETIME NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE tai_khoan_voucher (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT,
    id_voucher INT,
    trang_thai INT NOT NULL,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE lich_su_hoa_don (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_nhan_vien INT,
    id_hoa_don INT,
    mo_ta_hanh_dong NVARCHAR(250),
    trang_thai_hoa_don NVARCHAR(250),
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

CREATE TABLE chi_tiet_tra_hang (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    ma_chi_tiet_tra_hang VARCHAR(25) NOT NULL,
    so_luong INT NOT NULL,
    trang_thai_hoa_don NVARCHAR(250),
    ngay_tao DATETIME,
    ngay_tao_tra_hang DATETIME,
    ngay_cap_nhat DATETIME,
    id_ctsp INT,
    id_hoa_don INT,
    ly_do VARCHAR(255),
    duong_dan_anh VARCHAR(255)
)
GO

CREATE TABLE thong_bao (
    id INT IDENTITY(1,1) PRIMARY KEY NOT NULL,
    id_tai_khoan INT,
    id_hoa_don INT,
    noi_dung_thong_bao NVARCHAR(500),
    nguoi_nhan NVARCHAR(100),
    duong_dan NVARCHAR(500),
    trang_thai INT,
    ngay_tao DATETIME,
    ngay_cap_nhat DATETIME
)
GO

-- ============================================================
-- FOREIGN KEY CONSTRAINTS
-- ============================================================

ALTER TABLE san_pham
    ADD CONSTRAINT fk_sp_th FOREIGN KEY (id_thuong_hieu) REFERENCES thuong_hieu(id),
        CONSTRAINT fk_sp_cl FOREIGN KEY (id_chat_lieu) REFERENCES chat_lieu(id),
        CONSTRAINT fk_sp_dg FOREIGN KEY (id_de_giay) REFERENCES de_giay(id),
        CONSTRAINT fk_sp_dm FOREIGN KEY (id_danh_muc) REFERENCES danh_muc(id)
GO

ALTER TABLE chi_tiet_san_pham
    ADD CONSTRAINT fk_ctsp_ms FOREIGN KEY (id_mau_sac) REFERENCES mau_sac(id),
        CONSTRAINT fk_ctsp_kc FOREIGN KEY (id_kich_co) REFERENCES kich_co(id),
        CONSTRAINT fk_ctsp_sp FOREIGN KEY (id_san_pham) REFERENCES san_pham(id),
        CONSTRAINT fk_ctsp_ha FOREIGN KEY (id_hinh_anh) REFERENCES hinh_anh(id)
GO

ALTER TABLE khuyen_mai_chi_tiet
    ADD CONSTRAINT fk_kmct_ctsp FOREIGN KEY (id_chi_tiet) REFERENCES chi_tiet_san_pham(id),
        CONSTRAINT fk_kmct_km FOREIGN KEY (id_khuyen_mai) REFERENCES khuyen_mai(id)
GO

ALTER TABLE dia_chi
    ADD CONSTRAINT fk_dc_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id)
GO

ALTER TABLE khach_hang
    ADD CONSTRAINT fk_kh_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id)
GO

ALTER TABLE nhan_vien
    ADD CONSTRAINT fk_nv_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id)
GO

ALTER TABLE gio_hang
    ADD CONSTRAINT fk_gh_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id)
GO

ALTER TABLE gio_hang_chi_tiet
    ADD CONSTRAINT fk_ghct_gh FOREIGN KEY (id_gio_hang) REFERENCES gio_hang(id),
        CONSTRAINT fk_ghct_ctsp FOREIGN KEY (id_ctsp) REFERENCES chi_tiet_san_pham(id)
GO

ALTER TABLE hoa_don
    ADD CONSTRAINT fk_hd_kh FOREIGN KEY (id_khach_hang) REFERENCES khach_hang(id),
        CONSTRAINT fk_hd_nv FOREIGN KEY (id_nhan_vien) REFERENCES nhan_vien(id)
GO

ALTER TABLE hoa_don_chi_tiet
    ADD CONSTRAINT fk_hdct_hd FOREIGN KEY (id_hoa_don) REFERENCES hoa_don(id),
        CONSTRAINT fk_hdct_ctsp FOREIGN KEY (id_ctsp) REFERENCES chi_tiet_san_pham(id)
GO

ALTER TABLE chi_tiet_voucher
    ADD CONSTRAINT fk_ctv_hd FOREIGN KEY (id_hoa_don) REFERENCES hoa_don(id),
        CONSTRAINT fk_ctv_v FOREIGN KEY (id_voucher) REFERENCES voucher(id)
GO

ALTER TABLE tai_khoan_voucher
    ADD CONSTRAINT fk_tkv_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id),
        CONSTRAINT fk_tkv_v FOREIGN KEY (id_voucher) REFERENCES voucher(id)
GO

ALTER TABLE lich_su_hoa_don
    ADD CONSTRAINT fk_lshd_nv FOREIGN KEY (id_nhan_vien) REFERENCES nhan_vien(id),
        CONSTRAINT fk_lshd_hd FOREIGN KEY (id_hoa_don) REFERENCES hoa_don(id)
GO

ALTER TABLE chi_tiet_tra_hang
    ADD CONSTRAINT fk_ctth_ctsp FOREIGN KEY (id_ctsp) REFERENCES chi_tiet_san_pham(id),
        CONSTRAINT fk_ctth_hd FOREIGN KEY (id_hoa_don) REFERENCES hoa_don(id)
GO

ALTER TABLE thong_bao
    ADD CONSTRAINT fk_tb_tk FOREIGN KEY (id_tai_khoan) REFERENCES tai_khoan(id),
        CONSTRAINT fk_tb_hd FOREIGN KEY (id_hoa_don) REFERENCES hoa_don(id)
GO

-- ============================================================
-- ADMIN ACCOUNT
-- Password: admin123 (BCrypt hashed)
-- vai_tro: 2 = ADMIN, trang_thai: 1 = active
-- ============================================================

INSERT INTO tai_khoan (ma_tai_khoan, email, mat_khau, vai_tro, trang_thai, ngay_tao, ngay_cap_nhat)
VALUES (
    'TK001',
    'admin@sneaker.com',
    '$2a$12$aMXFdsfYBtEk6TiJtbdMNekmKcsOYhieMljvVQg6FWelMpLUmtZdK',
    2,
    1,
    GETDATE(),
    GETDATE()
)
GO

INSERT INTO nhan_vien (id_tai_khoan, ma_nhan_vien, ho_ten, sdt, trang_thai, ngay_tao, ngay_cap_nhat)
VALUES (
    1,
    'NV001',
    N'Admin',
    '0900000000',
    1,
    GETDATE(),
    GETDATE()
)
GO
