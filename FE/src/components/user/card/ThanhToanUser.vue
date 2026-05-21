<script setup>
import emailjs from '@emailjs/browser';
import axios from 'axios';
import { computed, nextTick, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

// Cấu hình EmailJS với keys của bạn
const EMAILJS_CONFIG = {
    PUBLIC_KEY: 'kTFlCJLQoDSFTVF23',
    SERVICE_ID: 'service_638ne5n', 
    // Sử dụng template đảm bảo có trường To Email: {{to_email}}
    TEMPLATE_ID: 'template_qq0g6zi'
};

// Trước khi gửi email
console.log('=== EMAIL DEBUG ===');
console.log('Service ID:', EMAILJS_CONFIG.SERVICE_ID);
console.log('Template ID:', EMAILJS_CONFIG.TEMPLATE_ID);

// Khởi tạo EmailJS
emailjs.init(EMAILJS_CONFIG.PUBLIC_KEY);

const router = useRouter();
const emit = defineEmits(['order-success', 'go-back']);

// API Configuration
const API_BASE_URL = 'http://localhost:8080';

// Default placeholder image
const DEFAULT_IMAGE = 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjQwIiBoZWlnaHQ9IjE2MCIgdmlld0JveD0iMCAwIDI0MCAxNjAiIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwL3N2ZyI+PHJlY3Qgd2lkdGg9IjI0MCIgaGVpZ2h0PSIxNjAiIGZpbGw9IiNmM2Y0ZjYiLz48dGV4dCB4PSIxMjAiIHk9IjgwIiB0ZXh0LWFuY2hvcj0ibWlkZGxlIiBmaWxsPSIjNmI3MjgwIiBmb250LXNpemU9IjE0Ij5TaG9lIEltYWdlPC90ZXh0Pjwvc3ZnPg==';

// User & Cart Data
const userInfo = ref(null);
const cartItems = ref([]);
const isLoading = ref(false);
const isLoadingCart = ref(false);
const orderSuccess = ref(false);

// Dual Mode - Guest vs Logged in
const isGuestMode = ref(false);
const orderCode = ref('');

// Guest Form Data
const guestForm = ref({
    tenNguoiDung: '',
    email: '',
    sdt: '',
    diaChiChiTiet: '',
    maTinh: '',       // GHN ProvinceID
    maQuan: '',       // GHN DistrictID
    maPhuong: '',     // GHN WardCode
    tenTinh: '',
    tenQuan: '',
    tenPhuong: '',
    ghiChu: '',
    phuongThucThanhToan: 'COD',
    phiVanChuyen: 0
});

const guestWards = ref([]);
const guestDistricts = ref([]);

const onGuestProvinceChange = async () => {
    console.log('Guest province changed to:', guestForm.value.maTinh);

    // Reset district and ward selection
    guestForm.value.maQuan = '';
    guestForm.value.tenQuan = '';
    guestForm.value.maPhuong = '';
    guestForm.value.tenPhuong = '';
    guestDistricts.value = [];
    guestWards.value = [];
    ghnShippingFee.value = null;

    if (guestForm.value.maTinh) {
        const province = provinces.value.find(p => String(p.ProvinceID) === String(guestForm.value.maTinh));
        guestForm.value.tenTinh = province?.ProvinceName || '';
        await loadGHNDistricts(guestForm.value.maTinh, 'guest');
    }
};

const onGuestDistrictChange = async () => {
    guestForm.value.maPhuong = '';
    guestForm.value.tenPhuong = '';
    guestWards.value = [];
    ghnShippingFee.value = null;

    if (guestForm.value.maQuan) {
        const district = guestDistricts.value.find(d => String(d.DistrictID) === String(guestForm.value.maQuan));
        guestForm.value.tenQuan = district?.DistrictName || '';
        await loadGHNWards(guestForm.value.maQuan, 'guest');
    }
};

const onGuestWardChange = async () => {
    if (guestForm.value.maPhuong) {
        const ward = guestWards.value.find(w => String(w.WardCode) === String(guestForm.value.maPhuong));
        guestForm.value.tenPhuong = ward?.WardName || '';
        // Tính phí ship sau khi chọn phường
        await calculateGHNShippingFee();
    }
};

// loadGuestWards giờ dùng loadGHNWards thay vì gọi riêng

// Shipping Information
const shippingInfo = ref({
    fullName: '',
    email: '',
    phone: '',
    note: ''
});

// Thêm validation check trước khi submit
const checkGuestContact = async () => {
    try {
        const response = await axios.post(`${API_BASE_URL}/hoa-don/validate-guest-contact`, {
            email: guestForm.value.email.trim(),
            sdt: guestForm.value.sdt.trim()
        });
        return response.data.valid;
    } catch (error) {
        if (error.response?.status === 409) {
            const data = error.response.data;
            showNotification('warning', 'Thông tin đã tồn tại', data.suggestion || data.error);
            return false;
        }
        console.error('Validation error:', error);
        return true; // Cho phép tiếp tục nếu API lỗi
    }
};

// Address Management
const savedAddresses = ref([]);
const selectedAddressId = ref(null);
const selectedShippingAddress = ref(null);
const showAddAddressDialog = ref(false);
const editingAddress = ref(false);

// New Address Form (Dialog) - Updated for new structure
const newAddress = ref({
    tenNguoiNhan: '',
    sdt: '',
    diaChiChiTiet: '',
    maTinh: '',       // GHN ProvinceID
    maQuan: '',       // GHN DistrictID
    maPhuong: '',     // GHN WardCode
    tenTinh: '',
    tenQuan: '',
    tenPhuong: '',
    isDefault: false
});

const isSavingAddress = ref(false);

// Discount & Voucher
const discountCode = ref('');
const discount = ref({
    value: 0,
    code: '',
    voucher: null
});
const isValidatingVoucher = ref(false);
const paymentMethod = ref('cod');

// Available Vouchers
const availableVouchers = ref([]);
const isLoadingVouchers = ref(false);
const showVoucherSelection = ref(false);

// Location Data - GHN API
const provinces = ref([]);
const newDistricts = ref([]);
const newWards = ref([]);

// GHN Shipping Fee
const ghnShippingFee = ref(null); // null = chưa tính, số = đã tính
const isCalculatingShipping = ref(false);

// Auth helpers
const getAuthToken = () => localStorage.getItem('auth_token');
const getUserId = () => {
    const userInfo = localStorage.getItem('user_info');
    return userInfo ? JSON.parse(userInfo).id : null;
};

// Guest mode helpers
const checkAuthMode = () => {
    const token = getAuthToken();
    const userId = getUserId();
    isGuestMode.value = !(token && userId);
    console.log('🔐 Auth mode:', isGuestMode.value ? 'Guest' : 'Logged in');
};

// Enrich guest cart items with DB info (ensure mã hàng from backend)
const enrichGuestItemsFromDB = async () => {
    try {
        const itemsNeedingCode = cartItems.value.filter(
            (it) => !it.code || it.code === 'SP' || it.code === 'UNKNOWN'
        );

        if (itemsNeedingCode.length === 0) return;

        const uniqueDetailIds = [...new Set(itemsNeedingCode.map((it) => it.productDetailId))].filter(Boolean);

        const responses = await Promise.all(
            uniqueDetailIds.map((id) =>
                axios
                    .get(`${API_BASE_URL}/api/san-pham-chi-tiet/${id}`)
                    .then((res) => ({ id, data: res.data }))
                    .catch((err) => {
                        console.warn('Failed to fetch detail for id', id, err);
                        return { id, data: null };
                    })
            )
        );

        const byId = new Map(responses.map((r) => [r.id, r.data]));

        let updated = false;
        cartItems.value = cartItems.value.map((it) => {
            if (!it.code || it.code === 'SP' || it.code === 'UNKNOWN') {
                const detail = byId.get(it.productDetailId);
                if (detail) {
                    updated = true;
                    return {
                        ...it,
                        code: detail.maChiTiet || it.code,
                        name: it.name || detail.sanPham?.tenSanPham || it.name,
                        size: it.size || detail.kichCo?.tenKichCo || it.size,
                        color: it.color || (detail.mauSac ? { id: detail.mauSac.id, name: detail.mauSac.tenMauSac } : it.color)
                    };
                }
            }
            return it;
        });

        if (updated) {
            // persist back to localStorage to keep consistency across pages
            try {
                const guestCart = localStorage.getItem('guest_cart');
                if (guestCart) {
                    const raw = JSON.parse(guestCart) || [];
                    const enriched = raw.map((it) => {
                        const match = cartItems.value.find((ci) => (ci.productDetailId ?? ci.idChiTietSanPham ?? ci.idSanPhamChiTiet) === (it.productDetailId ?? it.idChiTietSanPham ?? it.idSanPhamChiTiet));
                        return match ? { ...it, code: match.code, name: match.name, size: match.size, color: match.color } : it;
                    });
                    localStorage.setItem('guest_cart', JSON.stringify(enriched));
                }
            } catch (e) {
                console.warn('Failed to persist enriched guest cart:', e);
            }
        }
    } catch (e) {
        console.warn('enrichGuestItemsFromDB (checkout) error:', e);
    }
};

const loadGuestCart = async () => {
    try {
        const guestCart = localStorage.getItem('guest_cart');
        if (guestCart) {
            const raw = JSON.parse(guestCart) || [];
            // Chuẩn hóa cấu trúc item và đảm bảo có totalPrice
            cartItems.value = raw.map((it) => {
                const price = Number(it.price ?? it.giaBan ?? it.unitPrice ?? 0);
                const quantity = Number(it.quantity ?? it.soLuong ?? 1);
                return {
                    cartDetailId: it.cartDetailId ?? it.id ?? null,
                    productDetailId: it.productDetailId ?? it.idChiTietSanPham ?? it.idSanPhamChiTiet ?? it.variantId ?? null,
                    name: it.name ?? it.tenSanPham ?? it.productName ?? 'Sản phẩm',
                    code: it.code ?? it.maChiTiet ?? it.maSanPham ?? it.sku ?? '',
                    image: it.image ?? it.hinhAnh ?? it.imageUrl ?? '',
                    price,
                    quantity,
                    size: it.size ?? it.kichCo ?? it.sizeName ?? null,
                    color: it.color ?? it.mauSac ?? it.colorName ?? null,
                    stock: it.stock ?? it.soLuongTon ?? null,
                    totalPrice: Number(it.totalPrice ?? price * quantity)
                };
            });
            console.log('✅ Guest cart normalized:', cartItems.value);
            // Enrich missing or placeholder codes
            await enrichGuestItemsFromDB();
        } else {
            cartItems.value = [];
        }

        if (cartItems.value.length === 0) {
            router.push('/card');
        }
    } catch (error) {
        console.error('Error loading guest cart:', error);
        router.push('/card');
    }
};

// Guest form validation
const validateGuestForm = () => {
    if (!guestForm.value.tenNguoiDung.trim()) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng nhập họ tên người nhận');
        return false;
    }
    if (!guestForm.value.email.trim()) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng nhập email');
        return false;
    }
    // Validate email format
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(guestForm.value.email)) {
        showNotification('error', 'Lỗi thông tin', 'Email không đúng định dạng');
        return false;
    }
    if (!guestForm.value.sdt.trim()) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng nhập số điện thoại');
        return false;
    }
    // Validate phone format
    if (!/^\d{10}$/.test(guestForm.value.sdt)) {
        showNotification('error', 'Lỗi thông tin', 'Số điện thoại phải có 10 chữ số');
        return false;
    }
    if (!guestForm.value.maTinh) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng chọn tỉnh/thành phố');
        return false;
    }
    if (!guestForm.value.maPhuong) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng chọn phường/xã');
        return false;
    }
    if (!guestForm.value.diaChiChiTiet.trim()) {
        showNotification('error', 'Lỗi thông tin', 'Vui lòng nhập địa chỉ chi tiết');
        return false;
    }
    return true;
};

// Validate guest contact information (email/phone) exists in DB
const validateGuestContact = async () => {
    try {
        const response = await axios.post(
            `${API_BASE_URL}/hoa-don/validate-guest-contact`,
            {
                email: guestForm.value.email.trim(),
                sdt: guestForm.value.sdt.trim()
            }
        );
        return !!response.data?.valid;
    } catch (error) {
        if (error.response?.status === 409) {
            const data = error.response.data || {};
            showNotification(
                'warning',
                'Thông tin đã tồn tại',
                data.suggestion || data.error || 'Email hoặc số điện thoại đã tồn tại'
            );
            return false;
        }
        console.error('Validation error:', error);
        // Cho phép tiếp tục nếu API lỗi tạm thời
        return true;
    }
};

const formatGuestFullAddress = () => {
    return [
        guestForm.value.diaChiChiTiet,
        guestForm.value.tenPhuong,
        guestForm.value.tenQuan,
        guestForm.value.tenTinh
    ].filter(Boolean).join(', ');
};

// Navigation after success
const goToOrderTracking = () => {
    if (isGuestMode.value) {
        window.location.href = `/track-order?email=${encodeURIComponent(guestForm.value.email)}&code=${orderCode.value}`;
    } else {
        // Điều hướng user đã đăng nhập tới trang đơn hàng của họ
        router.push('/returnGoods');
    }
};

const continueShopping = () => {
    window.location.href = '/products';
};

// Toggle voucher selection
const toggleVoucherSelection = () => {
    showVoucherSelection.value = !showVoucherSelection.value;
    if (showVoucherSelection.value && availableVouchers.value.length === 0) {
        loadAvailableVouchers();
    }
};

// Load available vouchers from backend
// Trong loadAvailableVouchers function
const loadAvailableVouchers = async () => {
    isLoadingVouchers.value = true;
    try {
        console.log('Loading available vouchers...');

        // Sử dụng endpoint public cho cả user và guest
        const endpoint = isGuestMode.value ? '/voucher/public' : '/voucher';
        const headers = {
            'Content-Type': 'application/json'
        };

        // Chỉ thêm Authorization cho user đã login
        if (!isGuestMode.value) {
            headers.Authorization = `Bearer ${getAuthToken()}`;
        }

        const response = await axios.get(`${API_BASE_URL}${endpoint}`, { headers });

        console.log('Vouchers loaded:', response.data);
        let vouchers = response.data || [];

        // Với endpoint public, server đã filter sẵn, chỉ cần filter theo order value
        if (isGuestMode.value) {
            vouchers = vouchers.filter(voucher =>
                voucher.giaTriGiamToiThieu <= subtotal.value
            );
        } else {
            // Logic filter cũ cho user
            const currentDate = new Date();
            vouchers = vouchers.filter((voucher) => {
                if (voucher.trangThai !== 1) return false;
                const endDate = new Date(voucher.ngayKetThuc);
                if (endDate < currentDate) return false;
                const startDate = new Date(voucher.ngayBatDau);
                if (startDate > currentDate) return false;
                if (voucher.soLuong <= 0) return false;
                if (voucher.giaTriGiamToiThieu > subtotal.value) return false;
                return true;
            });
        }

        vouchers = vouchers.sort((a, b) => {
            const valueA = calculateVoucherValueForSort(a);
            const valueB = calculateVoucherValueForSort(b);
            return valueB - valueA;
        });

        availableVouchers.value = vouchers;
        console.log('Available vouchers after filter:', vouchers);

    } catch (error) {
        console.error('Error loading vouchers:', error);
        availableVouchers.value = [];
    } finally {
        isLoadingVouchers.value = false;
    }
};

// Helper function để tính voucher value cho sorting
const calculateVoucherValueForSort = (voucher) => {
    if (!voucher) return 0;

    let discountValue = 0;
    const loai = voucher.loaiGiamGia;
    if (loai === 'PHAN_TRAM' || loai === 'PERCENT') {
        let giaTriGiam = Number(voucher.giaTriGiam) || 0;
        if (giaTriGiam > 0 && giaTriGiam <= 1) giaTriGiam = giaTriGiam * 100;
        discountValue = (subtotal.value * giaTriGiam) / 100;
        if (voucher.giaTriGiamToiDa && discountValue > voucher.giaTriGiamToiDa) {
            discountValue = voucher.giaTriGiamToiDa;
        }
    } else {
        discountValue = Number(voucher.giaTriGiam) || 0;
    }

    return Math.floor(discountValue);
};

// Select voucher from dropdown
const selectVoucher = (voucher) => {
    if (!voucher) return;

    isValidatingVoucher.value = true;
    try {
        let discountValue = 0;
        const loai = voucher.loaiGiamGia;
        if (loai === 'PHAN_TRAM' || loai === 'PERCENT') {
            let giaTriGiam = Number(voucher.giaTriGiam) || 0;
            if (giaTriGiam > 0 && giaTriGiam <= 1) giaTriGiam = giaTriGiam * 100;
            discountValue = (subtotal.value * giaTriGiam) / 100;
            if (voucher.giaTriGiamToiDa && discountValue > voucher.giaTriGiamToiDa) {
                discountValue = voucher.giaTriGiamToiDa;
            }
        } else {
            discountValue = Number(voucher.giaTriGiam) || 0;
        }

        discount.value = {
            value: Math.floor(discountValue),
            code: voucher.maVoucher,
            voucher: voucher
        };

        discountCode.value = voucher.maVoucher;
        showVoucherSelection.value = false;

        showNotification('success', 'Áp dụng mã thành công!', `Bạn đã được giảm ${formatCurrency(discountValue)}đ với mã "${voucher.tenVoucher}"`);
    } catch (error) {
        console.error('Error selecting voucher:', error);
        showNotification('error', 'Lỗi', 'Không thể áp dụng voucher');
    } finally {
        isValidatingVoucher.value = false;
    }
};

// Tự động áp dụng voucher tốt nhất
const autoApplyBestVoucher = async () => {
    isValidatingVoucher.value = true;
    try {
        if (availableVouchers.value.length === 0) {
            await loadAvailableVouchers();
        }

        if (availableVouchers.value.length === 0) {
            showNotification('warning', 'Thông báo', 'Không có voucher khả dụng cho đơn hàng này');
            return;
        }

        // Vouchers already sorted by value (descending) from loadAvailableVouchers
        const bestVoucher = availableVouchers.value[0];
        selectVoucher(bestVoucher);

        showNotification('success', 'Tự động áp dụng!', `Đã chọn voucher tốt nhất: "${bestVoucher.tenVoucher}"`);
    } catch (error) {
        console.error('Error auto-applying best voucher:', error);
        showNotification('error', 'Lỗi', 'Không thể tự động áp dụng voucher');
    } finally {
        isValidatingVoucher.value = false;
    }
};

// Apply discount code
const applyDiscountCode = async () => {
    const code = discountCode.value.trim();
    if (!code) {
        showNotification('warning', 'Lỗi', 'Vui lòng nhập mã giảm giá');
        return;
    }

    isValidatingVoucher.value = true;
    try {
        console.log('Validating voucher:', code);

        if (availableVouchers.value.length === 0) {
            await loadAvailableVouchers();
        }

        const voucher = availableVouchers.value.find((v) => v.maVoucher.toLowerCase() === code.toLowerCase());

        if (!voucher) {
            throw new Error('Mã voucher không tồn tại hoặc không khả dụng');
        }

        console.log('Voucher found:', voucher);

        let discountValue = 0;
        const loai = voucher.loaiGiamGia;
        if (loai === 'PHAN_TRAM' || loai === 'PERCENT') {
            const phanTram = voucher.giaTriGiam < 1 ? voucher.giaTriGiam * 100 : voucher.giaTriGiam;
            discountValue = (subtotal.value * phanTram) / 100;
            if (voucher.giaTriGiamToiDa && discountValue > voucher.giaTriGiamToiDa) {
                discountValue = voucher.giaTriGiamToiDa;
            }
        } else {
            discountValue = voucher.giaTriGiam;
        }

        discount.value = {
            value: Math.floor(discountValue),
            code: code,
            voucher: voucher
        };

        showNotification('success', 'Áp dụng mã thành công!', `Bạn đã được giảm ${formatCurrency(discountValue)}đ với mã "${voucher.tenVoucher}"`);
    } catch (error) {
        console.error('Voucher validation error:', error);

        let errorMessage = 'Mã giảm giá không hợp lệ';
        if (error.message) {
            errorMessage = error.message;
        }

        discount.value = { value: 0, code: '', voucher: null };
        showNotification('error', 'Mã không hợp lệ', errorMessage);
    } finally {
        isValidatingVoucher.value = false;
    }
};

// Remove discount
const removeDiscount = () => {
    discount.value = { value: 0, code: '', voucher: null };
    discountCode.value = '';
    showNotification('info', 'Đã hủy', 'Đã hủy mã giảm giá');
};

// Calculate voucher value for current order
const calculateVoucherValue = (voucher) => {
    if (!voucher) return 0;

    let discountValue = 0;
    const loai = voucher.loaiGiamGia;
    if (loai === 'PHAN_TRAM' || loai === 'PERCENT') {
        let giaTriGiam = Number(voucher.giaTriGiam) || 0;
        if (giaTriGiam > 0 && giaTriGiam <= 1) giaTriGiam = giaTriGiam * 100;
        discountValue = (subtotal.value * giaTriGiam) / 100;
        if (voucher.giaTriGiamToiDa && discountValue > voucher.giaTriGiamToiDa) {
            discountValue = voucher.giaTriGiamToiDa;
        }
    } else {
        discountValue = Number(voucher.giaTriGiam) || 0;
    }

    return Math.floor(discountValue);
};

// Load provinces từ GHN API
const loadAddressData = async () => {
    console.log('Loading provinces from GHN API...');
    try {
        const response = await axios.get(`${API_BASE_URL}/api/ghn/provinces`);
        const result = response.data;

        if (result.code === 200 && result.data) {
            provinces.value = result.data.sort((a, b) =>
                (a.ProvinceName || '').localeCompare(b.ProvinceName || '', 'vi')
            );
            console.log(`Successfully loaded ${provinces.value.length} GHN provinces`);
        } else {
            throw new Error(result.message || 'GHN API error');
        }
    } catch (error) {
        console.error('Error loading GHN provinces:', error);
        showNotification('warning', 'Lỗi tải địa chỉ', 'Không thể tải danh sách tỉnh/thành phố');
    }
};

// Load districts từ GHN API
const loadGHNDistricts = async (provinceId, target = 'new') => {
    try {
        const response = await axios.get(`${API_BASE_URL}/api/ghn/districts`, {
            params: { province_id: provinceId }
        });
        const result = response.data;

        if (result.code === 200 && result.data) {
            const sortedDistricts = result.data.sort((a, b) =>
                (a.DistrictName || '').localeCompare(b.DistrictName || '', 'vi')
            );
            if (target === 'guest') {
                guestDistricts.value = sortedDistricts;
            } else {
                newDistricts.value = sortedDistricts;
            }
        }
    } catch (error) {
        console.error('Error loading GHN districts:', error);
    }
};

// Load wards từ GHN API
const loadGHNWards = async (districtId, target = 'new') => {
    try {
        const response = await axios.get(`${API_BASE_URL}/api/ghn/wards`, {
            params: { district_id: districtId }
        });
        const result = response.data;

        if (result.code === 200 && result.data) {
            const sortedWards = result.data.sort((a, b) =>
                (a.WardName || '').localeCompare(b.WardName || '', 'vi')
            );
            if (target === 'guest') {
                guestWards.value = sortedWards;
            } else {
                newWards.value = sortedWards;
            }
        }
    } catch (error) {
        console.error('Error loading GHN wards:', error);
    }
};

// Tính phí vận chuyển GHN
const calculateGHNShippingFee = async () => {
    // Xác định district_id và ward_code dựa vào mode
    let toDistrictId, toWardCode;

    if (isGuestMode.value) {
        toDistrictId = guestForm.value.maQuan;
        toWardCode = guestForm.value.maPhuong;
    } else if (selectedShippingAddress.value) {
        toDistrictId = selectedShippingAddress.value.maQuan;
        toWardCode = selectedShippingAddress.value.maPhuong;
    }

    if (!toDistrictId || !toWardCode) {
        ghnShippingFee.value = null;
        return;
    }

    isCalculatingShipping.value = true;
    try {
        // Tính cân nặng: 500g mỗi đôi giày
        const totalQuantity = cartItems.value.reduce((sum, item) => sum + (item.quantity || 1), 0);
        const weight = totalQuantity * 500; // gram

        const response = await axios.post(`${API_BASE_URL}/api/ghn/calculate-fee`, {
            to_district_id: Number(toDistrictId),
            to_ward_code: String(toWardCode),
            weight: weight,
            insurance_value: subtotal.value,
            service_type_id: 2 // Standard
        });

        const result = response.data;
        if (result.code === 200 && result.data) {
            ghnShippingFee.value = result.data.total;
            console.log('GHN shipping fee:', ghnShippingFee.value);
        } else {
            console.warn('GHN fee calc failed:', result.message);
            ghnShippingFee.value = 30000; // Fallback
        }
    } catch (error) {
        console.error('Error calculating shipping fee:', error);
        ghnShippingFee.value = 30000; // Fallback
    } finally {
        isCalculatingShipping.value = false;
    }
};

// Load saved addresses
const loadSavedAddresses = async () => {
    try {
        let taiKhoanId = null;

        if (userInfo.value?.taiKhoan?.id) {
            taiKhoanId = userInfo.value.taiKhoan.id;
        } else if (userInfo.value?.idTaiKhoan) {
            taiKhoanId = userInfo.value.idTaiKhoan;
        } else if (userInfo.value?.id) {
            taiKhoanId = userInfo.value.id;
        } else {
            const savedUser = localStorage.getItem('user_info');
            if (savedUser) {
                const user = JSON.parse(savedUser);
                taiKhoanId = user.taiKhoanId || user.id;
            }
        }

        if (!taiKhoanId) {
            console.error('Cannot find taiKhoanId');
            savedAddresses.value = [];
            return;
        }

        console.log('Loading saved addresses for taiKhoanId:', taiKhoanId);

        const response = await axios.get(`${API_BASE_URL}/api/dia-chi/tai-khoan/${taiKhoanId}`, {
            headers: {
                Authorization: `Bearer ${getAuthToken()}`,
                'Content-Type': 'application/json'
            }
        });

        console.log('Raw address data:', response.data);

        if (!response.data || !Array.isArray(response.data)) {
            console.warn('⚠️ API không trả về mảng địa chỉ:', response.data);
            savedAddresses.value = [];
            return;
        }

        console.log('📊 Raw addresses count:', response.data.length);

        // Process addresses - CHỈ hiển thị địa chỉ active (trangThai = 1)
        const processedAddresses = response.data
            .filter((addr) => {
                console.log('🔍 Filtering address:', {
                    id: addr.id,
                    trangThai: addr.trangThai,
                    isDefault: addr.isDefault,
                    diaChiChiTiet: addr.diaChiChiTiet
                });
                // Chỉ lấy địa chỉ có ID và trạng thái active
                return addr && addr.id && addr.trangThai === 1;
            })
            .map((addr) => ({
                id: addr.id,
                // FIX: Lấy từ userInfo thay vì addr
                tenNguoiNhan: userInfo.value?.hoTen || shippingInfo.value.fullName || 'Khách hàng',
                sdt: userInfo.value?.sdt || shippingInfo.value.phone || '',
                diaChiChiTiet: addr.diaChiChiTiet || '',
                maTinh: addr.maTinh || '',
                maQuan: addr.maQuan || '',
                maPhuong: addr.maPhuong || '',
                tenTinh: addr.tenTinh || '',
                tenQuan: addr.tenQuan || '',
                tenPhuong: addr.tenPhuong || '',
                trangThai: addr.trangThai,
                isDefault: Boolean(addr.isDefault)
            }))
            .sort((a, b) => {
                // Sort: isDefault trước, sau đó theo ID mới nhất
                if (a.isDefault && !b.isDefault) return -1;
                if (!a.isDefault && b.isDefault) return 1;
                return b.id - a.id;
            });

        savedAddresses.value = processedAddresses;
        console.log('📍 Processed addresses count:', savedAddresses.value.length);
        console.log('📍 Processed addresses:', savedAddresses.value);

        // Auto select default address
        if (savedAddresses.value.length > 0) {
            const defaultAddress = savedAddresses.value.find((addr) => addr.isDefault);
            if (defaultAddress) {
                selectSavedAddress(defaultAddress);
            } else {
                selectSavedAddress(savedAddresses.value[0]);
            }
            await calculateGHNShippingFee();
        }
    } catch (error) {
        console.error('Error loading saved addresses:', error);
        savedAddresses.value = [];

        if (error.response?.status === 401) {
            showNotification('error', 'Phiên đăng nhập hết hạn', 'Vui lòng đăng nhập lại');
        } else if (error.response?.status === 404) {
            console.log('No saved addresses found');
        } else {
            showNotification('warning', 'Không tải được địa chỉ', 'Vui lòng thử tải lại trang');
        }
    }
};

// Select saved address
const selectSavedAddress = (address) => {
    selectedAddressId.value = address.id;
    selectedShippingAddress.value = address;
    console.log('Selected address:', address);
};

// Load thông tin khách hàng từ backend
const loadUserInfo = async () => {
    try {
        console.log('Loading customer info from backend...');

        const response = await axios.get(`${API_BASE_URL}/api/khach-hang/current`, {
            headers: {
                Authorization: `Bearer ${getAuthToken()}`,
                'Content-Type': 'application/json'
            }
        });

        const customer = response.data.data || response.data;
        userInfo.value = customer;

        console.log('Customer info loaded:', customer);

        // Pre-fill form với thông tin khách hàng
        shippingInfo.value.fullName = customer.hoTen || '';
        shippingInfo.value.phone = customer.sdt || '';

        // Lấy email từ nhiều nguồn
        if (customer.taiKhoan?.email) {
            shippingInfo.value.email = customer.taiKhoan.email;
        } else if (customer.email) {
            shippingInfo.value.email = customer.email;
        } else {
            const savedUser = localStorage.getItem('user_info');
            if (savedUser) {
                const localUser = JSON.parse(savedUser);
                shippingInfo.value.email = localUser.email || '';
            }
        }

        console.log('Final email:', shippingInfo.value.email);

        // Pre-fill new address form
        newAddress.value.tenNguoiNhan = shippingInfo.value.fullName;
        newAddress.value.sdt = shippingInfo.value.phone;
    } catch (error) {
        console.error('Error loading customer info:', error);
        if (error.response?.status === 401) {
            showNotification('error', 'Phiên đăng nhập hết hạn', 'Vui lòng đăng nhập lại');
            setTimeout(() => router.push('/auth/login'), 2000);
        }
    }
};

// Load giỏ hàng từ backend
const loadCartFromBackend = async () => {
    if (isLoadingCart.value) return;

    try {
        isLoadingCart.value = true;
        console.log('Loading cart from backend...');

        const response = await axios.get(`${API_BASE_URL}/api/gio-hang/current`, {
            headers: {
                Authorization: `Bearer ${getAuthToken()}`,
                'Content-Type': 'application/json'
            }
        });

        console.log('Cart data received:', response.data);

        cartItems.value = response.data.map((item) => {
            const price = Number(item.price ?? item.giaBan ?? 0);
            const quantity = Number(item.quantity ?? item.soLuong ?? 1);
            const productDetailId = item.productDetailId ?? item.idChiTietSanPham ?? item.chiTietSanPhamId ?? item.idSanPhamChiTiet ?? null;
            return {
                cartDetailId: item.id ?? item.cartDetailId ?? null,
                productDetailId,
                name: item.name ?? item.tenSanPham ?? 'Sản phẩm',
                code: item.code ?? item.maSanPham ?? item.sku ?? '',
                image: buildImageUrl(item.image ?? item.hinhAnh ?? item.imageUrl),
                price,
                quantity,
                size: item.size ?? item.kichCo ?? null,
                color: item.color ?? item.mauSac ?? null,
                stock: item.stock ?? item.soLuongTon ?? null,
                points: item.points ?? 0,
                totalPrice: Number(item.totalPrice ?? price * quantity)
            };
        });

        console.log('✅ User cart normalized:', cartItems.value);

        if (cartItems.value.length === 0) {
            showNotification('warning', 'Giỏ hàng trống', 'Vui lòng thêm sản phẩm trước khi thanh toán');
            setTimeout(() => router.push('/cart'), 2000);
        }
    } catch (error) {
        console.error('Error loading cart from backend:', error);
        if (error.response?.status === 401) {
            showNotification('error', 'Phiên đăng nhập hết hạn', 'Vui lòng đăng nhập lại');
            setTimeout(() => router.push('/auth/login'), 2000);
        }
    } finally {
        isLoadingCart.value = false;
    }
};

// Build image URL
const buildImageUrl = (imagePath) => {
    if (!imagePath) return 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjQwIiBoZWlnaHQ9IjE2MCIgdmlld0Jvg9IjAiMCIyNDAgMTYwIiB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciPjxyZWN0IHdpZHRoPSIyNDAiIGhlaWdodD0iMTYwIiBmaWxsPSIjZjNmNGY2Ii8+PHRleHQgeD0iMTIwIiB5PSI4MCIgdGV4dC1hbmNob3I9Im1pZGRsZSIgZmlsbD0iIzZiNzI4MCIgZm9udC1zaXplPSIxNCI+U2hvZSBJbWFnZTwvdGV4dD48L3N2Zz4=';
    if (imagePath.startsWith('http')) return imagePath;
    return `${API_BASE_URL}${imagePath.startsWith('/') ? '' : '/'}${imagePath}`;
};

// Save new address
const saveNewAddress = async () => {
    if (!isNewAddressValid.value) return;

    isSavingAddress.value = true;
    try {
        let taiKhoanId = null;
        if (userInfo.value?.taiKhoan?.id) {
            taiKhoanId = userInfo.value.taiKhoan.id;
        } else if (userInfo.value?.idTaiKhoan) {
            taiKhoanId = userInfo.value.idTaiKhoan;
        } else {
            const savedUser = localStorage.getItem('user_info');
            if (savedUser) {
                const user = JSON.parse(savedUser);
                taiKhoanId = user.taiKhoanId || user.id;
            }
        }

        const addressData = {
            tenNguoiNhan: newAddress.value.tenNguoiNhan,
            sdt: newAddress.value.sdt,
            diaChiChiTiet: newAddress.value.diaChiChiTiet,
            maTinh: newAddress.value.maTinh,
            maQuan: newAddress.value.maQuan,
            maPhuong: newAddress.value.maPhuong,
            tenTinh: newAddress.value.tenTinh,
            tenQuan: newAddress.value.tenQuan,
            tenPhuong: newAddress.value.tenPhuong,
            trangThai: 1, // Luôn active khi tạo mới
            idTaiKhoan: taiKhoanId
        };

        let response;
        if (editingAddress.value && newAddress.value.id) {
            response = await axios.put(`${API_BASE_URL}/api/dia-chi/${newAddress.value.id}`, addressData, {
                headers: {
                    Authorization: `Bearer ${getAuthToken()}`,
                    'Content-Type': 'application/json'
                }
            });
        } else {
            response = await axios.post(`${API_BASE_URL}/api/dia-chi`, addressData, {
                headers: {
                    Authorization: `Bearer ${getAuthToken()}`,
                    'Content-Type': 'application/json'
                }
            });
        }

        if (response.data) {
            await loadSavedAddresses();

            const savedAddress = savedAddresses.value.find((addr) => addr.id === response.data.data?.id);
            if (savedAddress) {
                selectSavedAddress(savedAddress);
                await calculateGHNShippingFee();
            }

            showNotification('success', 'Thành công', editingAddress.value ? 'Đã cập nhật địa chỉ' : 'Đã lưu địa chỉ mới');
            closeAddressDialog();
        }
    } catch (error) {
        console.error('Error saving address:', error);
        showNotification('error', 'Lỗi', 'Không thể lưu địa chỉ');
    } finally {
        isSavingAddress.value = false;
    }
};

// Close address dialog
const closeAddressDialog = () => {
    showAddAddressDialog.value = false;
    editingAddress.value = false;
    newAddress.value = {
        tenNguoiNhan: shippingInfo.value.fullName,
        sdt: shippingInfo.value.phone,
        diaChiChiTiet: '',
        maTinh: '',
        maQuan: '',
        maPhuong: '',
        tenTinh: '',
        tenQuan: '',
        tenPhuong: '',
        isDefault: false
    };
    newDistricts.value = [];
    newWards.value = [];
};

// Delete address
const deleteAddress = async (addressId) => {
    if (!confirm('Bạn có chắc chắn muốn xóa địa chỉ này?')) return;

    try {
        await axios.delete(`${API_BASE_URL}/api/dia-chi/${addressId}`, {
            headers: {
                Authorization: `Bearer ${getAuthToken()}`
            }
        });

        await loadSavedAddresses();
        if (selectedAddressId.value === addressId) {
            selectedAddressId.value = null;
            selectedShippingAddress.value = null;
        }

        showNotification('success', 'Thành công', 'Đã xóa địa chỉ');
    } catch (error) {
        console.error('Error deleting address:', error);
        showNotification('error', 'Lỗi', 'Không thể xóa địa chỉ');
    }
};

// Edit address - Fixed version
const editAddress = async (address) => {
    console.log('🔧 Editing address:', address);

    editingAddress.value = true;

    // Reset trước khi set data mới
    newDistricts.value = [];
    newWards.value = [];

    // Set address data
    newAddress.value = {
        id: address.id,
        tenNguoiNhan: address.tenNguoiNhan,
        sdt: address.sdt,
        diaChiChiTiet: address.diaChiChiTiet,
        maTinh: address.maTinh,
        maQuan: '',
        maPhuong: '',
        tenTinh: address.tenTinh,
        tenQuan: address.tenQuan,
        tenPhuong: address.tenPhuong,
        isDefault: address.trangThai === 1
    };

    console.log('📋 Set newAddress (before district/ward):', newAddress.value);

    // Show dialog trước
    showAddAddressDialog.value = true;

    // Đợi DOM render xong rồi mới load districts → wards
    await nextTick();

    if (address.maTinh) {
        console.log('🌍 Loading districts for province:', address.maTinh);
        await loadGHNDistricts(address.maTinh, 'new');

        if (address.maQuan) {
            newAddress.value.maQuan = address.maQuan;
            console.log('🏘️ Loading wards for district:', address.maQuan);
            await loadGHNWards(address.maQuan, 'new');

            setTimeout(() => {
                newAddress.value.maPhuong = address.maPhuong;
                console.log('✅ Ward selected after delay:', address.maPhuong);
                newAddress.value = { ...newAddress.value };
            }, 200);
        }
    }
};

// Improved province change handler cho edit
const onNewProvinceChange = async () => {
    console.log('Province changed to:', newAddress.value.maTinh);

    // Reset district and ward
    newAddress.value.maQuan = '';
    newAddress.value.tenQuan = '';
    newAddress.value.maPhuong = '';
    newAddress.value.tenPhuong = '';
    newDistricts.value = [];
    newWards.value = [];

    if (newAddress.value.maTinh) {
        const province = provinces.value.find(p => String(p.ProvinceID) === String(newAddress.value.maTinh));
        newAddress.value.tenTinh = province?.ProvinceName || '';
        await loadGHNDistricts(newAddress.value.maTinh, 'new');
    }
};

const onNewDistrictChange = async () => {
    newAddress.value.maPhuong = '';
    newAddress.value.tenPhuong = '';
    newWards.value = [];

    if (newAddress.value.maQuan) {
        const district = newDistricts.value.find(d => String(d.DistrictID) === String(newAddress.value.maQuan));
        newAddress.value.tenQuan = district?.DistrictName || '';
        await loadGHNWards(newAddress.value.maQuan, 'new');
    }
};

const onNewWardChange = () => {
    if (newAddress.value.maPhuong) {
        const ward = newWards.value.find(w => String(w.WardCode) === String(newAddress.value.maPhuong));
        newAddress.value.tenPhuong = ward?.WardName || '';
    }
};

// ===== KIỂM TRA TỒN KHO + GIÁ + VOUCHER TRƯỚC KHI ĐẶT HÀNG =====
const validateStockAndPrices = async () => {
    const errors = [];
    let voucherChanged = false;
    let hasInactiveProducts = false;

    // 1) Kiểm tra tồn kho + đồng bộ giá real-time cho từng sản phẩm
    const priceUpdated = [];
    const itemsToRemove = [];
    for (const item of cartItems.value) {
        try {
            const res = await axios.get(`${API_BASE_URL}/api/san-pham-chi-tiet/${item.productDetailId}`);
            const serverData = res.data;

            // Kiểm tra sản phẩm có còn kinh doanh không
            if (serverData?.trangThai !== 1 || serverData?.sanPham?.trangThai !== 1) {
                itemsToRemove.push(item);
                hasInactiveProducts = true;
                continue;
            }

            const currentStock = Number(serverData?.soLuong) || 0;
            const currentPrice = Number(serverData?.giaBan) || 0;

            if (currentStock <= 0) {
                errors.push(`"${item.name}" đã hết hàng`);
                continue;
            }
            if (item.quantity > currentStock) {
                errors.push(`"${item.name}" chỉ còn ${currentStock} sản phẩm (bạn đặt ${item.quantity})`);
            }

            // 2) Tự động đồng bộ giá mới nhất từ server
            if (currentPrice > 0 && Number(item.price) !== currentPrice) {
                const oldPrice = item.price;
                item.price = currentPrice;
                item.totalPrice = currentPrice * item.quantity;
                priceUpdated.push(`"${item.name}": ${formatCurrency(oldPrice)}đ → ${formatCurrency(currentPrice)}đ`);
            }
        } catch (err) {
            console.error(`Không thể kiểm tra sản phẩm ${item.productDetailId}:`, err);
            errors.push(`Không thể kiểm tra "${item.name}". Vui lòng thử lại.`);
        }
    }

    // Xóa các sản phẩm ngừng kinh doanh khỏi giỏ hàng
    if (itemsToRemove.length > 0) {
        const removedNames = itemsToRemove.map(i => `"${i.name}"`).join(', ');
        for (const item of itemsToRemove) {
            if (!isGuestMode.value && item.cartDetailId) {
                try {
                    await axios.delete(`${API_BASE_URL}/api/gio-hang/remove/${item.cartDetailId}`, {
                        headers: { Authorization: `Bearer ${getAuthToken()}` }
                    });
                } catch (e) {
                    console.warn(`Không thể xóa item ${item.cartDetailId} khỏi giỏ:`, e);
                }
            }
            cartItems.value = cartItems.value.filter(i => i.productDetailId !== item.productDetailId);
        }
        // Cập nhật localStorage cho guest
        if (isGuestMode.value) {
            try { localStorage.setItem('guest_cart', JSON.stringify(cartItems.value)); } catch (e) {}
        }
        // Lưu thông báo để hiển thị sau khi chuyển trang
        try {
            sessionStorage.setItem('inactive_cart_message', `${removedNames} đã ngừng kinh doanh và được xóa khỏi giỏ hàng.`);
        } catch (e) {}
    }

    // Lưu lại giá mới vào localStorage nếu là guest
    if (priceUpdated.length > 0) {
        if (isGuestMode.value) {
            try { localStorage.setItem('guest_cart', JSON.stringify(cartItems.value)); } catch (e) {}
        }
        showNotification('info', 'Đã cập nhật giá', `Giá sản phẩm đã thay đổi:\n${priceUpdated.join(', ')}`);
    }

    // 3) Kiểm tra voucher real-time từ server
    if (discount.value.voucher && discount.value.voucher.id) {
        const v = discount.value.voucher;
        try {
            const endpoint = isGuestMode.value ? '/voucher/public' : '/voucher';
            const headers = { 'Content-Type': 'application/json' };
            if (!isGuestMode.value) headers.Authorization = `Bearer ${getAuthToken()}`;

            const vRes = await axios.get(`${API_BASE_URL}${endpoint}`, { headers });
            const serverVouchers = vRes.data || [];
            const serverVoucher = serverVouchers.find(sv => sv.id === v.id);
            const now = new Date();

            if (!serverVoucher) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                showNotification('error', '⛔ Voucher không tồn tại',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) không còn tồn tại trong hệ thống.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else if (serverVoucher.trangThai !== 1) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                showNotification('error', '🚫 Voucher đã bị vô hiệu hóa',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã bị quản trị viên vô hiệu hóa và không thể sử dụng.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else if (serverVoucher.ngayKetThuc && new Date(serverVoucher.ngayKetThuc) < now) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                const expiredDate = new Date(serverVoucher.ngayKetThuc).toLocaleDateString('vi-VN');
                showNotification('error', '⏰ Voucher đã hết hạn',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã hết hạn vào ngày ${expiredDate}.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else if (serverVoucher.soLuong !== undefined && serverVoucher.soLuong <= 0) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                showNotification('error', '🔢 Voucher đã hết lượt sử dụng',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã được sử dụng hết số lượng cho phép.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else if (serverVoucher.giaTriGiamToiThieu && subtotal.value < serverVoucher.giaTriGiamToiThieu) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                showNotification('warning', '💰 Đơn hàng chưa đủ điều kiện',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) yêu cầu đơn tối thiểu ${formatCurrency(serverVoucher.giaTriGiamToiThieu)}đ.\n` +
                    `Đơn hàng hiện tại: ${formatCurrency(subtotal.value)}đ (thiếu ${formatCurrency(serverVoucher.giaTriGiamToiThieu - subtotal.value)}đ).\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else {
                // Voucher vẫn hợp lệ — kiểm tra xem giá trị có thay đổi không
                const oldDiscountValue = discount.value.value;
                const newDiscountValue = calculateVoucherValue(serverVoucher);

                if (Number(serverVoucher.giaTriGiam) !== Number(v.giaTriGiam) ||
                    serverVoucher.loaiGiamGia !== v.loaiGiamGia ||
                    Number(serverVoucher.giaTriGiamToiDa) !== Number(v.giaTriGiamToiDa)) {
                    discount.value = {
                        value: newDiscountValue,
                        code: serverVoucher.maVoucher,
                        voucher: serverVoucher
                    };
                    voucherChanged = true;
                    const diff = Math.abs(newDiscountValue - oldDiscountValue);
                    if (newDiscountValue < oldDiscountValue) {
                        showNotification('warning', '📉 Giá trị voucher đã giảm',
                            `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã được cập nhật bởi hệ thống:\n` +
                            `• Giảm giá cũ: ${formatCurrency(oldDiscountValue)}đ\n` +
                            `• Giảm giá mới: ${formatCurrency(newDiscountValue)}đ (giảm ${formatCurrency(diff)}đ)\n` +
                            `→ Tổng tiền phải thanh toán đã được tính lại. Vui lòng kiểm tra lại trước khi đặt hàng.`
                        );
                    } else {
                        showNotification('info', '📈 Giá trị voucher đã tăng',
                            `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã được cập nhật bởi hệ thống:\n` +
                            `• Giảm giá cũ: ${formatCurrency(oldDiscountValue)}đ\n` +
                            `• Giảm giá mới: ${formatCurrency(newDiscountValue)}đ (tăng thêm ${formatCurrency(diff)}đ)\n` +
                            `→ Tổng tiền phải thanh toán đã được tính lại.`
                        );
                    }
                }
            }
        } catch (vErr) {
            console.warn('Không thể kiểm tra voucher từ server:', vErr);
            // Fallback: kiểm tra bằng dữ liệu local
            const now = new Date();
            if (v.ngayKetThuc && new Date(v.ngayKetThuc) < now) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                const expiredDate = new Date(v.ngayKetThuc).toLocaleDateString('vi-VN');
                showNotification('error', '⏰ Voucher đã hết hạn',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã hết hạn vào ngày ${expiredDate}.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            } else if (v.soLuong !== undefined && v.soLuong <= 0) {
                discount.value = { value: 0, code: '', voucher: null };
                voucherChanged = true;
                showNotification('error', '🔢 Voucher đã hết lượt sử dụng',
                    `Mã voucher "${v.maVoucher}" (${v.tenVoucher}) đã được sử dụng hết số lượng cho phép.\n` +
                    `→ Đã tự động hủy voucher. Tổng tiền được tính lại: ${formatCurrency(subtotal.value)}đ.`
                );
            }
        }
    }

    // 4) Kiểm tra tổng thanh toán hợp lệ
    if (total.value <= 0 && subtotal.value > 0) {
        errors.push('Tổng thanh toán không hợp lệ (≤ 0). Vui lòng kiểm tra lại voucher/khuyến mãi.');
    }

    return { errors, voucherChanged, hasInactiveProducts };
};

// ===== POPUP XÁC NHẬN ĐẶT HÀNG =====
const showOrderConfirmDialog = ref(false);
const orderConfirmLoading = ref(false);

const requestOrderConfirm = async () => {
    // Validate form trước
    if (isGuestMode.value) {
        if (!validateGuestForm()) return;
        if (!validateCart()) return;
        const contactValid = await validateGuestContact();
        if (!contactValid) return;
    } else {
        if (!validateForm()) return;
        if (!validateCart()) return;
    }

    // Kiểm tra tồn kho + giá + voucher
    orderConfirmLoading.value = true;
    try {
        const { errors: validationErrors, voucherChanged, hasInactiveProducts } = await validateStockAndPrices();
        if (hasInactiveProducts) {
            // Sản phẩm ngừng kinh doanh đã được xóa khỏi giỏ, chuyển về trang sản phẩm
            router.push('/products');
            return;
        }
        if (validationErrors.length > 0) {
            showNotification('error', 'Không thể đặt hàng', validationErrors.join('. '));
            return;
        }
        if (voucherChanged) {
            // Thông báo chi tiết đã được hiển thị bên trong validateStockAndPrices
            // Chỉ dừng lại để user xem lại giá mới trước khi xác nhận
            return;
        }
        // Mọi thứ OK → hiện popup xác nhận
        showOrderConfirmDialog.value = true;
    } catch (err) {
        console.error('Validation error:', err);
        showNotification('error', 'Lỗi', 'Không thể kiểm tra đơn hàng. Vui lòng thử lại.');
    } finally {
        orderConfirmLoading.value = false;
    }
};

const confirmAndSubmitOrder = async () => {
    showOrderConfirmDialog.value = false;

    // Re-validate tại thời điểm nhấn xác nhận (giá, tồn kho, voucher có thể đã thay đổi)
    orderConfirmLoading.value = true;
    try {
        const { errors: reErrors, voucherChanged: reVoucherChanged, hasInactiveProducts: reInactive } = await validateStockAndPrices();
        if (reInactive) {
            router.push('/products');
            return;
        }
        if (reErrors.length > 0) {
            showNotification('error', 'Không thể đặt hàng', reErrors.join('. '));
            return;
        }
        if (reVoucherChanged) {
            // Hiện lại dialog để khách xem giá mới trước khi xác nhận
            showOrderConfirmDialog.value = true;
            return;
        }
    } catch (e) {
        console.error('Re-validate error:', e);
    } finally {
        orderConfirmLoading.value = false;
    }

    if (isGuestMode.value) {
        await submitGuestOrderWithEmail();
    } else {
        await submitUserOrderWithEmail();
    }
};

const sendOrderConfirmationEmail = async (orderData, isGuest = false) => {
    try {
        console.log('Đang gửi email xác nhận đơn hàng...');

        // QUAN TRỌNG: Sử dụng field names đúng với EmailJS template
        const emailParams = {
            // EmailJS cần field 'to_email' cho recipient
            to_email: isGuest ? guestForm.value.email : shippingInfo.value.email,
            
            // Thông tin khách hàng - sử dụng tên field đơn giản
            customer_name: isGuest ? guestForm.value.tenNguoiDung : shippingInfo.value.fullName,
            customer_phone: isGuest ? guestForm.value.sdt : shippingInfo.value.phone,
            
            // Thông tin đơn hàng
            order_code: orderData.maHoaDon || orderCode.value,
            order_date: new Date().toLocaleDateString('vi-VN', {
                weekday: 'long',
                year: 'numeric',
                month: 'long', 
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            }),
            order_status: 'Chờ xác nhận',
            
            // Địa chỉ và thanh toán
            shipping_address: isGuest ? formatGuestFullAddress() : formatFullAddress(selectedShippingAddress.value),
            payment_method: isGuest ? 
                (guestForm.value.phuongThucThanhToan === 'COD' ? 'Thanh toán khi nhận hàng (COD)' : 'Thanh toán online (VNPay)') :
                (paymentMethod.value === 'cod' ? 'Thanh toán khi nhận hàng (COD)' : 'Chuyển khoản ngân hàng'),
            
            // Ghi chú
            order_note: isGuest ? (guestForm.value.ghiChu || 'Không có') : (shippingInfo.value.note || 'Không có'),
            
            // Số tiền (format đơn giản)
            subtotal: formatCurrency(subtotal.value) + 'đ',
            discount_amount: formatCurrency(discount.value.value || 0) + 'đ',
            shipping_fee: shippingFee.value === 0 ? 'Miễn phí' : formatCurrency(shippingFee.value) + 'đ',
            total_amount: formatCurrency(total.value) + 'đ',
            
            // Danh sách sản phẩm (format đơn giản cho email)
            product_list: cartItems.value.map((item, index) => 
                `${index + 1}. ${item.name} (${item.code}) - Size: ${item.size} - Số lượng: ${item.quantity} - Giá: ${formatCurrency(item.totalPrice)}đ`
            ).join('\n'),
            
            // Link theo dõi đơn hàng
            tracking_link: isGuest ? 
                `${window.location.origin}/track-order?email=${encodeURIComponent(guestForm.value.email)}&code=${orderCode.value}` :
                `${window.location.origin}/order-tracking/${orderCode.value}`,
            
            // Thông tin shop
            shop_name: 'SHOP GIÀY THỂ THAO',
            shop_email: 'support@sportshoesshop.com',
            shop_phone: '0123-456-789',
            shop_address: '123 Đường Nguyễn Văn Linh, Quận 7, TP.HCM',
            
            // Thông tin gửi email
            from_name: 'SHOP GIÀY THỂ THAO'
        };

        // LOG để debug
        console.log('Email sẽ gửi đến:', emailParams.to_email);
        console.log('Tên khách hàng:', emailParams.customer_name);
        console.log('Full email params:', emailParams);

        // Kiểm tra email có hợp lệ không
        if (!emailParams.to_email || !emailParams.to_email.includes('@')) {
            throw new Error('Email không hợp lệ: ' + emailParams.to_email);
        }

        // Gửi email qua EmailJS
        const response = await emailjs.send(
            EMAILJS_CONFIG.SERVICE_ID,
            EMAILJS_CONFIG.TEMPLATE_ID,
            emailParams
        );

        if (response.status === 200) {
            console.log('✅ Email xác nhận đã được gửi thành công!');
            return true;
        } else {
            console.warn('⚠️ Không thể gửi email xác nhận');
            return false;
        }

    } catch (error) {
        console.error('❌ Lỗi gửi email:', error);
        
        // Log chi tiết lỗi để debug
        if (error.text) {
            console.error('EmailJS Error Details:', error.text);
        }
        if (error.status) {
            console.error('EmailJS Status Code:', error.status);
        }
        
        return false;
    }
};

// Guest order submission
const submitGuestOrderWithEmail = async () => {
    if (!validateGuestForm()) return;
    if (!validateCart()) return;

    const contactValid = await validateGuestContact();
    if (!contactValid) return;

    isLoading.value = true;
    try {
        const maHoaDon = `GU${Date.now()}`;

        // DEBUG CART before building order
        console.log('=== ORDER DEBUG (GUEST) ===');
        console.log('Cart items:', JSON.parse(JSON.stringify(cartItems.value)));
        console.log('Subtotal:', subtotal.value, 'Shipping:', shippingFee.value, 'Total:', total.value);

        // Chuẩn bị thông tin voucher đầy đủ
        const voucherData = discount.value.voucher ? {
            voucherId: discount.value.voucher.id,
            maVoucher: discount.value.code,
            tenVoucher: discount.value.voucher.tenVoucher,
            loaiGiamGia: discount.value.voucher.loaiGiamGia,
            giaTriGiam: discount.value.voucher.giaTriGiam,
            giaTriGiamToiDa: discount.value.voucher.giaTriGiamToiDa,
            giaTriGiamToiThieu: discount.value.voucher.giaTriGiamToiThieu,
            giaTriVoucher: discount.value.value
        } : {
            voucherId: null,
            maVoucher: null,
            tenVoucher: null,
            loaiGiamGia: null,
            giaTriGiam: 0,
            giaTriGiamToiDa: null,
            giaTriGiamToiThieu: 0,
            giaTriVoucher: 0
        };

        const orderData = {
            khachHangId: null,
            tenNguoiDung: guestForm.value.tenNguoiDung,
            email: guestForm.value.email,
            sdt: guestForm.value.sdt,
            diaChi: formatGuestFullAddress(),
            maHoaDon: maHoaDon,
            ghiChu: guestForm.value.ghiChu || '',
            phuongThucThanhToan: guestForm.value.phuongThucThanhToan === 'COD' ? 'COD' : 'VNPAY',
            loaiHoaDon: 'ONLINE',
            trangThaiHoaDon: 'PENDING',
            tongTien: subtotal.value,
            phiVanChuyen: shippingFee.value,
            tongThanhToan: total.value,
            ngayTao: new Date().toISOString(),

            // Phí vận chuyển thực tế (lưu MongoDB thống kê)
            phiVanChuyenThuc: actualShippingFee.value,
            freeShip: isFreeShip.value,
            toDistrictId: Number(guestForm.value.maQuan) || null,
            toWardCode: String(guestForm.value.maPhuong) || null,
            shippingWeight: cartItems.value.reduce((sum, item) => sum + (item.quantity || 1), 0) * 500,
            
            // Thông tin voucher đầy đủ
            voucherId: voucherData.voucherId,
            maVoucher: voucherData.maVoucher,
            tenVoucher: voucherData.tenVoucher,
            loaiGiamGia: voucherData.loaiGiamGia,
            giaTriGiam: voucherData.giaTriGiam,
            giaTriGiamToiDa: voucherData.giaTriGiamToiDa,
            giaTriGiamToiThieu: voucherData.giaTriGiamToiThieu,
            giaTriVoucher: voucherData.giaTriVoucher,
            
            chiTietSanPham: cartItems.value.map((item) => ({
                idChiTietSanPham: item.productDetailId,
                soLuong: item.quantity,
                giaBan: item.price
            }))
        };
        console.log('Order data to submit (GUEST):', JSON.parse(JSON.stringify(orderData)));

        if (guestForm.value.phuongThucThanhToan === 'VNPAY') {
            // VNPay - lưu data và chuyển hướng
            sessionStorage.setItem('pending_guest_order_data', JSON.stringify(orderData));

            const vnpayRequest = {
                orderId: maHoaDon,
                amount: total.value,
                orderInfo: `Thanh toan don hang guest ${maHoaDon}`
            };

            const vnpayResponse = await axios.post(`${API_BASE_URL}/api/vnpay/create-payment`, vnpayRequest, {
                headers: { 'Content-Type': 'application/json' }
            });

            if (vnpayResponse.data.success && vnpayResponse.data.paymentUrl) {
                showNotification('info', 'Đang chuyển đến VNPay...', 'Vui lòng đợi trong giây lát');
                setTimeout(() => {
                    window.location.href = vnpayResponse.data.paymentUrl;
                }, 1200);
                return;
            } else {
                throw new Error(vnpayResponse.data.message || 'Không thể tạo thanh toán VNPay');
            }
        } else {
            // COD - tạo đơn hàng và gửi email ngay
            const response = await axios.post(`${API_BASE_URL}/hoa-don/create`, orderData, {
                headers: { 'Content-Type': 'application/json' }
            });

            if (response.data && response.data.success) {
                const hoaDon = response.data.data;
                orderCode.value = hoaDon.maHoaDon || maHoaDon;
                orderSuccess.value = true;

                // GỬI EMAIL XÁC NHẬN
                const emailSent = await sendOrderConfirmationEmail(orderData, true);
                
                localStorage.removeItem('guest_cart');

                if (emailSent) {
                    showNotification('success', 'Đặt hàng thành công!', 
                        `Mã hóa đơn: ${orderCode.value}. Email xác nhận đã được gửi đến ${guestForm.value.email}!`);
                } else {
                    showNotification('success', 'Đặt hàng thành công!', 
                        `Mã hóa đơn: ${orderCode.value}. (Không thể gửi email xác nhận, vui lòng liên hệ shop)`);
                }
            }
        }

    } catch (error) {
        console.error('Error submitting guest order:', error);
        let errorMessage = 'Không thể tạo hóa đơn. Vui lòng thử lại!';
        if (error.response?.data?.message) {
            errorMessage = error.response.data.message;
        }
        showNotification('error', 'Lỗi đặt hàng', errorMessage);
    } finally {
        isLoading.value = false;
    }
};

// Xử lý VNPay return cho guest (dùng chung logic)
const handleGuestVNPaySuccess = async () => {
    try {
        // Lấy dữ liệu đơn hàng đã lưu
        const pendingOrderData = sessionStorage.getItem('pending_guest_order_data');
        if (!pendingOrderData) {
            throw new Error('Không tìm thấy thông tin đơn hàng');
        }

        const orderData = JSON.parse(pendingOrderData);

        // Tạo đơn hàng sau khi thanh toán thành công bằng API hiện có
        const response = await axios.post(`${API_BASE_URL}/hoa-don/create`, orderData, {
            headers: {
                'Content-Type': 'application/json'
            }
        });

        if (response.data && response.data.success) {
            const hoaDon = response.data.data;

            // Xóa dữ liệu tạm thời
            sessionStorage.removeItem('pending_guest_order_data');

            // Clear guest cart
            localStorage.removeItem('guest_cart');

            // Hiển thị thành công
            orderCode.value = hoaDon.maHoaDon;
            orderSuccess.value = true;

            showNotification('success', 'Thanh toán thành công!', `Mã đơn hàng: ${orderCode.value}`);
        }

    } catch (error) {
        console.error('Error processing VNPay success for guest:', error);
        showNotification('error', 'Lỗi xử lý thanh toán', 'Vui lòng liên hệ hỗ trợ');
    }
};

// User order submission
const submitUserOrderWithEmail = async () => {
    if (!validateForm()) return;
    if (!validateCart()) return;

    isLoading.value = true;
    try {
        const maHoaDon = `HD${Date.now()}`;

        // DEBUG CART before building order
        console.log('=== ORDER DEBUG (USER) ===');
        console.log('Cart items:', JSON.parse(JSON.stringify(cartItems.value)));
        console.log('Subtotal:', subtotal.value, 'Shipping:', shippingFee.value, 'Total:', total.value);

        // Chuẩn bị thông tin voucher đầy đủ
        const voucherData = discount.value.voucher ? {
            voucherId: discount.value.voucher.id,
            maVoucher: discount.value.code,
            tenVoucher: discount.value.voucher.tenVoucher,
            loaiGiamGia: discount.value.voucher.loaiGiamGia,
            giaTriGiam: discount.value.voucher.giaTriGiam,
            giaTriGiamToiDa: discount.value.voucher.giaTriGiamToiDa,
            giaTriGiamToiThieu: discount.value.voucher.giaTriGiamToiThieu,
            giaTriVoucher: discount.value.value
        } : {
            voucherId: null,
            maVoucher: null,
            tenVoucher: null,
            loaiGiamGia: null,
            giaTriGiam: 0,
            giaTriGiamToiDa: null,
            giaTriGiamToiThieu: 0,
            giaTriVoucher: 0
        };

        const orderData = {
            khachHangId: userInfo.value.id,
            tenNguoiDung: selectedShippingAddress.value.tenNguoiNhan,
            email: shippingInfo.value.email,
            sdt: selectedShippingAddress.value.sdt,
            diaChi: formatFullAddress(selectedShippingAddress.value),
            maHoaDon: maHoaDon,
            ghiChu: shippingInfo.value.note || '',
            phuongThucThanhToan: paymentMethod.value === 'cod' ? 'COD' : 'VNPAY',
            loaiHoaDon: 'ONLINE',
            trangThaiHoaDon: 'PENDING',
            tongTien: subtotal.value,
            phiVanChuyen: shippingFee.value,
            tongThanhToan: total.value,
            ngayTao: new Date().toISOString(),

            // Phí vận chuyển thực tế (lưu MongoDB thống kê)
            phiVanChuyenThuc: actualShippingFee.value,
            freeShip: isFreeShip.value,
            toDistrictId: selectedShippingAddress.value ? Number(selectedShippingAddress.value.maQuan) || null : null,
            toWardCode: selectedShippingAddress.value ? String(selectedShippingAddress.value.maPhuong) || null : null,
            shippingWeight: cartItems.value.reduce((sum, item) => sum + (item.quantity || 1), 0) * 500,
            
            // Thông tin voucher đầy đủ
            voucherId: voucherData.voucherId,
            maVoucher: voucherData.maVoucher,
            tenVoucher: voucherData.tenVoucher,
            loaiGiamGia: voucherData.loaiGiamGia,
            giaTriGiam: voucherData.giaTriGiam,
            giaTriGiamToiDa: voucherData.giaTriGiamToiDa,
            giaTriGiamToiThieu: voucherData.giaTriGiamToiThieu,
            giaTriVoucher: voucherData.giaTriVoucher,
            
            chiTietSanPham: cartItems.value.map((item) => ({
                idChiTietSanPham: item.productDetailId,
                soLuong: item.quantity,
                giaBan: item.price
            }))
        };
        console.log('Order data to submit (USER):', JSON.parse(JSON.stringify(orderData)));

        if (paymentMethod.value === 'bank_transfer') {
            // VNPay - lưu data và chuyển hướng
            sessionStorage.setItem('pending_order_data', JSON.stringify(orderData));

            const vnpayRequest = {
                orderId: maHoaDon,
                amount: total.value,
                orderInfo: `Thanh toan don hang ${maHoaDon}`
            };

            const vnpayResponse = await axios.post(`${API_BASE_URL}/api/vnpay/create-payment`, vnpayRequest, {
                headers: {
                    Authorization: `Bearer ${getAuthToken()}`,
                    'Content-Type': 'application/json'
                }
            });

            if (vnpayResponse.data.success && vnpayResponse.data.paymentUrl) {
                showNotification('info', 'Đang chuyển đến VNPay...', 'Vui lòng đợi trong giây lát');
                setTimeout(() => {
                    window.location.href = vnpayResponse.data.paymentUrl;
                }, 1200);
                return;
            } else {
                throw new Error(vnpayResponse.data.message || 'Không thể tạo thanh toán VNPay');
            }
        } else {
            // COD - tạo đơn hàng và gửi email ngay
            const response = await axios.post(`${API_BASE_URL}/hoa-don/create`, orderData, {
                headers: {
                    Authorization: `Bearer ${getAuthToken()}`,
                    'Content-Type': 'application/json'
                }
            });

            if (response.data) {
                orderSuccess.value = true;

                // GỬI EMAIL XÁC NHẬN
                const emailSent = await sendOrderConfirmationEmail(orderData, false);

                // Lưu dữ liệu hiển thị cho OrderSuccess.vue
                try {
                    const successData = buildOrderSuccessData(orderData, cartItems.value, paymentMethod.value);
                    sessionStorage.setItem('order_success_data', JSON.stringify(successData));
                } catch (e) {
                    console.warn('Failed to store order_success_data:', e);
                }

                await clearCartAfterOrder();

                if (emailSent) {
                    showNotification('success', 'Đặt hàng thành công!', 
                        `Mã hóa đơn: ${response.data.maHoaDon || maHoaDon}. Email xác nhận đã được gửi đến ${shippingInfo.value.email}!`);
                } else {
                    showNotification('success', 'Đặt hàng thành công!', 
                        `Mã hóa đơn: ${response.data.maHoaDon || maHoaDon}. (Không thể gửi email xác nhận, vui lòng liên hệ shop)`);
                }

                // Không điều hướng nữa, hiển thị modal tại trang
                orderSuccess.value = true;
                orderCode.value = response.data.maHoaDon || maHoaDon;
            }
        }
    } catch (error) {
        console.error('Order creation error:', error);
        let errorMessage = 'Không thể tạo hóa đơn. Vui lòng thử lại!';
        if (error.response?.data?.message) {
            errorMessage = error.response.data.message;
        }
        showNotification('error', 'Lỗi đặt hàng', errorMessage);
    } finally {
        isLoading.value = false;
    }
};

// Xử lý VNPay success callback với email
const handleVNPaySuccessWithEmail = async () => {
    try {
        const pendingOrderData = sessionStorage.getItem('pending_order_data') || sessionStorage.getItem('pending_guest_order_data');
        const isGuest = !sessionStorage.getItem('pending_order_data');
        
        if (!pendingOrderData) {
            throw new Error('Không tìm thấy thông tin đơn hàng');
        }

        const orderData = JSON.parse(pendingOrderData);

        const response = await axios.post(`${API_BASE_URL}/hoa-don/create`, orderData, {
            headers: {
                'Content-Type': 'application/json',
                ...(isGuest ? {} : { Authorization: `Bearer ${getAuthToken()}` })
            }
        });

        if (response.data && response.data.success) {
            const hoaDon = response.data.data;

            // GỬI EMAIL XÁC NHẬN SAU KHI THANH TOÁN VNPAY THÀNH CÔNG
            const emailSent = await sendOrderConfirmationEmail(orderData, isGuest);

            // Clear data
            sessionStorage.removeItem('pending_order_data');
            sessionStorage.removeItem('pending_guest_order_data');
            
            if (isGuest) {
                localStorage.removeItem('guest_cart');
                orderCode.value = hoaDon.maHoaDon;
                orderSuccess.value = true;
            } else {
                // Lưu dữ liệu hiển thị cho OrderSuccess.vue
                try {
                    const successData = buildOrderSuccessData(orderData, cartItems.value, paymentMethod.value);
                    sessionStorage.setItem('order_success_data', JSON.stringify(successData));
                } catch (e) {
                    console.warn('Failed to store order_success_data:', e);
                }

                await clearCartAfterOrder();
            }

            if (emailSent) {
                showNotification('success', 'Thanh toán thành công!', 
                    `Mã đơn hàng: ${hoaDon.maHoaDon}. Email xác nhận đã được gửi!`);
            } else {
                showNotification('success', 'Thanh toán thành công!', 
                    `Mã đơn hàng: ${hoaDon.maHoaDon}. (Không thể gửi email xác nhận, vui lòng liên hệ shop)`);
            }
            
            // Không điều hướng: Hiển thị modal thành công ngay tại trang cho cả USER
            if (!isGuest) {
                orderCode.value = hoaDon.maHoaDon;
                orderSuccess.value = true;
            }
        }

    } catch (error) {
        console.error('Error processing VNPay success:', error);
        showNotification('error', 'Lỗi xử lý thanh toán', 'Vui lòng liên hệ hỗ trợ');
    }
};

// Hàm test email (để kiểm tra kết nối)
const testEmailConnection = async () => {
    try {
        const testParams = {
            to_email: 'test@example.com',
            customer_name: 'Test Customer',
            order_code: 'TEST123',
            order_date: new Date().toLocaleDateString('vi-VN'),
            shop_name: 'Test Shop',
            shop_email: 'support@testshop.com'
        };

        const response = await emailjs.send(
            EMAILJS_CONFIG.SERVICE_ID,
            EMAILJS_CONFIG.TEMPLATE_ID,
            testParams
        );

        if (response.status === 200) {
            console.log('✅ EmailJS connection test successful!');
            return true;
        }
        return false;
    } catch (error) {
        console.error('❌ EmailJS connection test failed:', error);
        return false;
    }
};

// FE no longer reduces stock; backend should handle stock at order creation/payment confirmation.

// Clear cart after order
const clearCartAfterOrder = async () => {
    try {
        await axios.delete(`${API_BASE_URL}/api/gio-hang/clear`, {
            headers: {
                Authorization: `Bearer ${getAuthToken()}`
            }
        });

        localStorage.removeItem('cart');
        window.dispatchEvent(new StorageEvent('storage', { key: 'cart', newValue: null }));
        window.dispatchEvent(new CustomEvent('cartUpdated'));
    } catch (error) {
        console.error('Error clearing cart:', error);
    }
};

// Validate cart before submit
const validateCart = () => {
    if (!Array.isArray(cartItems.value) || cartItems.value.length === 0) {
        showNotification('warning', 'Giỏ hàng trống', 'Vui lòng thêm sản phẩm trước khi thanh toán');
        console.warn('⚠️ Cart empty, aborting submit');
        return false;
    }
    const invalid = cartItems.value.filter((it) => !it.productDetailId || !it.quantity || it.quantity <= 0 || (!it.price && !it.totalPrice));
    if (invalid.length > 0) {
        console.error('❌ Found invalid cart items:', invalid);
        showNotification('error', 'Lỗi giỏ hàng', 'Có sản phẩm thiếu thông tin (ID/giá/số lượng). Vui lòng thử lại.');
        return false;
    }
    return true;
};

// Computed properties
const subtotal = computed(() => {
    return cartItems.value.reduce((sum, item) => {
        const price = Number(item.price ?? 0);
        const qty = Number(item.quantity ?? 1);
        const line = Number(item.totalPrice ?? price * qty);
        return sum + line;
    }, 0);
});

const FREE_SHIP_THRESHOLD = 500000; // Miễn phí ship cho đơn >= 500k

const shippingFee = computed(() => {
    // Chưa tính phí GHN → chưa có phí
    if (ghnShippingFee.value === null) return 0;
    // Đơn hàng >= 500k → miễn phí ship cho khách
    if (subtotal.value >= FREE_SHIP_THRESHOLD) return 0;
    return ghnShippingFee.value;
});

// Phí vận chuyển thực tế từ GHN (luôn giữ để lưu thống kê)
const actualShippingFee = computed(() => {
    return ghnShippingFee.value || 0;
});

const isFreeShip = computed(() => {
    return ghnShippingFee.value !== null && subtotal.value >= FREE_SHIP_THRESHOLD;
});

const total = computed(() => {
    return Math.max(0, subtotal.value - discount.value.value + shippingFee.value);
});

const isNewAddressValid = computed(() => {
    return newAddress.value.tenNguoiNhan && newAddress.value.sdt && newAddress.value.diaChiChiTiet && newAddress.value.maTinh && newAddress.value.maQuan && newAddress.value.maPhuong;
});

// Format address for select option
const formatAddressOption = (address) => {
    const name = address.tenNguoiNhan || shippingInfo.value.fullName;
    const phone = address.sdt || shippingInfo.value.phone;
    const parts = [address.diaChiChiTiet, address.tenPhuong, address.tenQuan].filter(Boolean);
    const shortAddress = parts.join(', ');
    const isDefault = address.isDefault ? ' (Mặc định)' : '';
    return `${name} - ${phone} - ${shortAddress}${isDefault}`;
};

// Handle address selection from dropdown
const onAddressSelect = async () => {
    const address = savedAddresses.value.find((addr) => addr.id === selectedAddressId.value);
    if (address) {
        selectSavedAddress(address);
        await calculateGHNShippingFee();
    }
};

// Format full address (2 cấp)
const formatFullAddress = (address) => {
    if (!address) return '';
    return [address.diaChiChiTiet, address.tenPhuong, address.tenQuan, address.tenTinh].filter(Boolean).join(', ');
};

const formatCurrency = (amount) => {
    return new Intl.NumberFormat('vi-VN').format(amount);
};

const validateForm = () => {
    if (!shippingInfo.value.fullName) {
        showNotification('error', 'Lỗi', 'Vui lòng nhập họ tên');
        return false;
    }
    if (!shippingInfo.value.phone) {
        showNotification('error', 'Lỗi', 'Vui lòng nhập số điện thoại');
        return false;
    }
    if (!/^\d{10}$/.test(shippingInfo.value.phone)) {
        showNotification('error', 'Lỗi', 'Số điện thoại phải có 10 chữ số');
        return false;
    }
    if (!shippingInfo.value.email) {
        showNotification('error', 'Lỗi', 'Vui lòng nhập email');
        return false;
    }
    if (!selectedShippingAddress.value) {
        showNotification('error', 'Lỗi', 'Vui lòng chọn địa chỉ giao hàng');
        return false;
    }
    return true;
};

// Handle image error
const handleImageError = (event) => {
    event.target.src =
        'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iNjQiIGhlaWdodD0iNjQiIHZpZXdCb3g9IjAgMCA2NCA2NCIgZmlsbD0ibm9uZSIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj4KPHJlY3Qgd2lkdGg9IjY0IiBoZWlnaHQ9IjY0IiBmaWxsPSIjRjNGNEY2Ii8+CjxwYXRoIGQ9Ik0yMCAyMEg0NFY0NEgyMFYyMFoiIHN0cm9rZT0iIzlDQTNBRiIgc3Ryb2tlLXdpZHRoPSIyIiBzdHJva2UtbGluZWNhcD0icm91bmQiIHN0cm9rZS1saW5lam9pbj0icm91bmQiLz4KPHBhdGggZD0iTTI4IDI4TDM2IDM2TDQwIDMyIiBzdHJva2U9IiM5Q0EzQUYiIHN0cm9rZS13aWR0aD0iMiIgc3Ryb2tlLWxpbmVjYXA9InJvdW5kIiBzdHJva2UtbGluZWpvaW49InJvdW5kIi8+Cjwvc3ZnPgo=';
};

// Go back to cart
const goBackToCart = () => {
    if (isGuestMode.value) {
        window.location.href = '/card';
    } else {
        emit('go-back');
    }
};

// Check auth
const checkAuth = () => {
    if (!getAuthToken()) {
        showNotification('error', 'Chưa đăng nhập', 'Vui lòng đăng nhập để thanh toán');
        setTimeout(() => router.push('/auth/login'), 2000);
        return false;
    }
    return true;
};

// Notification system
const notification = ref({
    show: false,
    type: 'success',
    title: '',
    message: ''
});

const showNotification = (type, title, message) => {
    notification.value = { show: true, type, title, message };
    setTimeout(() => {
        notification.value.show = false;
    }, 3000);
};

// Watch for ward selection to update name
watch(
    () => newAddress.value.maPhuong,
    (newWardId) => {
        if (newWardId) {
            const ward = newWards.value.find((w) => w.code === newWardId);
            newAddress.value.tenPhuong = ward?.name || '';
            console.log('👁️ Ward watcher triggered:', newWardId, ward?.name);
        }
    }
);

// Watch newAddress changes for debugging
watch(
    () => newAddress.value,
    (newVal) => {
        console.log('👁️ NewAddress changed:', {
            maTinh: newVal.maTinh,
            maPhuong: newVal.maPhuong,
            tenTinh: newVal.tenTinh,
            tenPhuong: newVal.tenPhuong
        });
    },
    { deep: true }
);

// Watch wards array changes
watch(
    () => newWards.value,
    (wards) => {
        console.log('👁️ Wards changed:', wards.length, 'wards loaded');
        if (wards.length > 0) {
            console.log('First few wards:', wards.slice(0, 3));
        }
    }
);

// Watch subtotal changes to reload vouchers
watch(
    () => subtotal.value,
    (newSubtotal) => {
        if (newSubtotal > 0 && showVoucherSelection.value) {
            loadAvailableVouchers();
        }
    }
);

// Initialize checkout with API v2
const initializeCheckout = async () => {
    console.log('Initializing checkout with dual mode...');

    // Check authentication mode
    checkAuthMode();

    try {
        // LOAD PROVINCES CHO CẢ USER VÀ GUEST
        console.log('Step 1: Loading address data from API v2...');
        await loadAddressData();

        if (isGuestMode.value) {
            // Guest mode - load from localStorage
            console.log('Step 2: Loading guest cart...');
            loadGuestCart();
            console.log('Guest checkout initialization completed');
        } else {
            // Logged in mode - load from backend
            if (!checkAuth()) {
                console.error('Authentication failed');
                return;
            }

            console.log('Step 2: Loading user info...');
            await loadUserInfo();

            console.log('Step 3: Loading cart...');
            await loadCartFromBackend();

            console.log('Step 4: Loading saved addresses...');
            await loadSavedAddresses();

            if (subtotal.value > 0) {
                console.log('Step 5: Loading vouchers...');
                await loadAvailableVouchers();

                // Tự động áp dụng voucher tốt nhất nếu chưa có
                if (!discount.value?.voucher) {
                    await autoApplyBestVoucher();
                }
            }

            console.log('User checkout initialization completed with API v2');
        }
    } catch (error) {
        console.error('Checkout initialization failed:', error);
        showNotification('error', 'Lỗi khởi tạo', 'Không thể tải dữ liệu trang thanh toán');
    }
};

// Initialize
onMounted(() => {
    window.timer = null;
    console.log('Checkout component mounted - Testing EmailJS connection...');
    
    // Test EmailJS connection
    testEmailConnection().then(success => {
        if (success) {
            console.log('EmailJS ready to send emails');
        } else {
            console.warn('EmailJS connection failed - emails may not work');
        }
    });
    
    initializeCheckout();
});
</script>
<template>
    <!-- Notification -->
    <Transition name="slide-fade">
        <div
            v-if="notification.show"
            :class="[
                'fixed right-6 top-20 z-50 max-w-sm rounded-lg p-4 shadow-lg',
                notification.type === 'success' ? 'bg-green-500 text-white' : notification.type === 'warning' ? 'bg-yellow-500 text-white' : notification.type === 'info' ? 'bg-blue-500 text-white' : 'bg-red-500 text-white'
            ]"
        >
            <h4 class="font-bold">{{ notification.title }}</h4>
            <p class="text-sm">{{ notification.message }}</p>
        </div>
    </Transition>

    <!-- Loading State -->
    <div v-if="isLoadingCart" class="mx-auto max-w-7xl py-12 text-center">
        <div class="mx-auto mb-4 h-12 w-12 animate-spin rounded-full border-b-2 border-orange-500"></div>
        <p class="text-gray-600">Đang tải thông tin thanh toán...</p>
    </div>

    <div v-else class="mx-auto max-w-7xl">
        <h1 class="mb-8 text-3xl font-bold text-gray-800">💳 Thanh toán</h1>

        <div class="grid grid-cols-1 gap-8 lg:grid-cols-3">
            <!-- Left Column - Shipping Information -->
            <div class="lg:col-span-2">
                <!-- Guest Form -->
                <div v-if="isGuestMode" class="mb-6 rounded-lg bg-white p-6 shadow-md">
    <h2 class="mb-4 flex items-center text-xl font-semibold">
        <span class="mr-2 text-2xl">👤</span>
        THÔNG TIN KHÁCH HÀNG
    </h2>
    <p class="mb-4 text-sm text-gray-600">Vui lòng điền thông tin để hoàn tất đặt hàng</p>

    <div class="space-y-4">
        <!-- Họ tên -->
        <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">
                Họ tên người nhận <span class="text-red-500">*</span>
            </label>
            <input
                v-model="guestForm.tenNguoiDung"
                type="text"
                required
                class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                placeholder="Nhập họ tên đầy đủ"
            />
        </div>

        <!-- Email và SĐT -->
        <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div>
                <label class="mb-2 block text-sm font-medium text-gray-700">
                    Email <span class="text-red-500">*</span>
                </label>
                <input
                    v-model="guestForm.email"
                    type="email"
                    required
                    class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                    placeholder="email@example.com"
                />
            </div>
            <div>
                <label class="mb-2 block text-sm font-medium text-gray-700">
                    Số điện thoại <span class="text-red-500">*</span>
                </label>
                <input
                    v-model="guestForm.sdt"
                    type="tel"
                    required
                    maxlength="10"
                    class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                    placeholder="Số điện thoại (10 số)"
                />
            </div>
        </div>

        <!-- ĐỊA CHỈ GIAO HÀNG - DROPDOWN SELECTION -->
        <div class="border-t pt-4">
            <h3 class="mb-4 text-lg font-medium text-gray-800">📍 Địa chỉ giao hàng</h3>

            <!-- Tỉnh/Thành phố, Quận/Huyện, Phường/Xã -->
            <div class="grid grid-cols-1 gap-4 md:grid-cols-3 mb-4">
                <div>
                    <label class="mb-2 block text-sm font-medium text-gray-700">
                        Tỉnh/Thành phố <span class="text-red-500">*</span>
                    </label>
                    <select
                        v-model="guestForm.maTinh"
                        @change="onGuestProvinceChange"
                        class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                    >
                        <option value="">Chọn tỉnh/thành phố</option>
                        <option v-for="province in provinces" :key="province.ProvinceID" :value="province.ProvinceID">
                            {{ province.ProvinceName }}
                        </option>
                    </select>
                </div>

                <div>
                    <label class="mb-2 block text-sm font-medium text-gray-700">
                        Quận/Huyện <span class="text-red-500">*</span>
                    </label>
                    <select
                        v-model="guestForm.maQuan"
                        @change="onGuestDistrictChange"
                        class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                        :disabled="!guestForm.maTinh"
                    >
                        <option value="">Chọn quận/huyện</option>
                        <option v-for="district in guestDistricts" :key="district.DistrictID" :value="district.DistrictID">
                            {{ district.DistrictName }}
                        </option>
                    </select>
                </div>

                <div>
                    <label class="mb-2 block text-sm font-medium text-gray-700">
                        Phường/Xã <span class="text-red-500">*</span>
                    </label>
                    <select
                        v-model="guestForm.maPhuong"
                        @change="onGuestWardChange"
                        class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                        :disabled="!guestForm.maQuan"
                    >
                        <option value="">Chọn phường/xã</option>
                        <option v-for="ward in guestWards" :key="ward.WardCode" :value="ward.WardCode">
                            {{ ward.WardName }}
                        </option>
                    </select>
                </div>
            </div>

            <!-- Địa chỉ chi tiết -->
            <div>
                <label class="mb-2 block text-sm font-medium text-gray-700">
                    Địa chỉ chi tiết <span class="text-red-500">*</span>
                </label>
                <input
                    v-model="guestForm.diaChiChiTiet"
                    type="text"
                    required
                    class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                    placeholder="Số nhà, tên đường..."
                />
            </div>

            <!-- Preview địa chỉ đầy đủ -->
            <div v-if="guestForm.diaChiChiTiet && guestForm.tenPhuong && guestForm.tenQuan && guestForm.tenTinh"
                 class="mt-3 rounded-lg border border-blue-200 bg-blue-50 p-3">
                <p class="text-sm font-medium text-blue-800">📍 Địa chỉ giao hàng:</p>
                <p class="text-sm text-blue-700">{{ formatGuestFullAddress() }}</p>
            </div>
        </div>

        <!-- Ghi chú -->
        <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">Ghi chú (tùy chọn)</label>
            <textarea
                v-model="guestForm.ghiChu"
                class="w-full rounded-lg border border-gray-300 px-4 py-3 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                rows="2"
                placeholder="Ghi chú cho đơn hàng"
            ></textarea>
        </div>

        <!-- Phương thức thanh toán -->
        <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">Phương thức thanh toán</label>
            <div class="space-y-3">
                <label class="flex cursor-pointer items-center rounded-lg border border-gray-300 p-4 transition hover:border-blue-400 hover:bg-blue-50">
                    <input
                        v-model="guestForm.phuongThucThanhToan"
                        type="radio"
                        value="COD"
                        class="mr-3 text-blue-500 focus:ring-blue-500"
                    />
                    <div class="flex-1">
                        <p class="font-medium">💰 Thanh toán khi nhận hàng (COD)</p>
                        <p class="text-sm text-gray-600">Thanh toán bằng tiền mặt khi nhận hàng</p>
                    </div>
                </label>

                <label class="flex cursor-pointer items-center rounded-lg border border-gray-300 p-4 transition hover:border-blue-400 hover:bg-blue-50">
                    <input
                        v-model="guestForm.phuongThucThanhToan"
                        type="radio"
                        value="VNPAY"
                        class="mr-3 text-blue-500 focus:ring-blue-500"
                    />
                    <div class="flex-1">
                        <p class="font-medium">🏦 Thanh toán online (VNPay)</p>
                        <p class="text-sm text-gray-600">Thanh toán qua thẻ ATM, Visa, MasterCard</p>
                    </div>
                </label>
            </div>
        </div>
    </div>
</div>

                <!-- User Shipping Information Card -->
                <div v-else class="mb-6 rounded-lg bg-white p-6 shadow-md">
                    <h2 class="mb-4 flex items-center text-xl font-semibold">
                        <span class="mr-2 text-2xl">📦</span>
                        THÔNG TIN GIAO HÀNG
                    </h2>

                    <!-- Customer Info -->
                    <div class="space-y-4">
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> HỌ VÀ TÊN <span class="text-red-500">*</span> </label>
                            <input v-model="shippingInfo.fullName" type="text" class="w-full rounded-lg border border-orange-300 px-4 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500" placeholder="Nhập họ và tên" />
                        </div>

                        <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
                            <div>
                                <label class="mb-2 block text-sm font-medium text-gray-700"> EMAIL <span class="text-red-500">*</span> </label>
                                <input
                                    v-model="shippingInfo.email"
                                    type="email"
                                    class="w-full rounded-lg border border-orange-300 px-4 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                                    placeholder="email@example.com"
                                />
                            </div>
                            <div>
                                <label class="mb-2 block text-sm font-medium text-gray-700"> SỐ ĐIỆN THOẠI <span class="text-red-500">*</span> </label>
                                <input
                                    v-model="shippingInfo.phone"
                                    type="tel"
                                    class="w-full rounded-lg border border-orange-300 px-4 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                                    placeholder="Số điện thoại (10 số)"
                                />
                            </div>
                        </div>

                        <!-- Address Selection Section -->
                        <div class="border-t pt-4">
                            <div class="mb-4 flex items-center justify-between">
                                <h3 class="text-lg font-medium text-gray-800">📍 Địa chỉ giao hàng</h3>
                            </div>

                            <!-- Compact Address Selection -->
                            <div class="space-y-4">
                                <!-- Dropdown Select for Saved Addresses -->
                                <div v-if="savedAddresses.length > 0">
                                    <select v-model="selectedAddressId" @change="onAddressSelect" class="w-full rounded-lg border border-orange-300 bg-white px-4 py-3 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500">
                                        <option value="" disabled>-- Chọn địa chỉ giao hàng --</option>
                                        <option v-for="address in savedAddresses" :key="address.id" :value="address.id">
                                            {{ formatAddressOption(address) }}
                                        </option>
                                    </select>

                                    <!-- Selected Address Display -->
                                    <div v-if="selectedShippingAddress" class="mt-3 rounded-lg border border-orange-200 bg-orange-50 p-3">
                                        <div class="flex items-start justify-between">
                                            <div class="flex-1">
                                                <p class="font-medium text-gray-800">
                                                    {{ selectedShippingAddress.tenNguoiNhan || shippingInfo.fullName }} - {{ selectedShippingAddress.sdt || shippingInfo.phone }}
                                                    <span v-if="selectedShippingAddress.isDefault" class="ml-2 rounded-full bg-green-100 px-2 py-0.5 text-xs text-green-800">Mặc định</span>
                                                </p>
                                                <p class="mt-1 text-sm text-gray-600">{{ selectedShippingAddress.diaChiChiTiet }}, {{ selectedShippingAddress.tenPhuong }}, {{ selectedShippingAddress.tenQuan }}, {{ selectedShippingAddress.tenTinh }}</p>
                                            </div>
                                            <div class="ml-3 flex gap-2">
                                                <button @click="editAddress(selectedShippingAddress)" class="text-blue-600 hover:text-blue-800" title="Sửa">
                                                    <i class="pi pi-pencil text-sm"></i>
                                                </button>
                                                <button v-if="!selectedShippingAddress.isDefault && savedAddresses.length > 1" @click="deleteAddress(selectedShippingAddress.id)" class="text-red-600 hover:text-red-800" title="Xóa">
                                                    <i class="pi pi-trash text-sm"></i>
                                                </button>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- No Address Message -->
                                <div v-else class="rounded-lg bg-gray-50 py-6 text-center">
                                    <i class="pi pi-map-marker mb-2 text-2xl text-gray-400"></i>
                                    <p class="mb-3 text-gray-600">Bạn chưa có địa chỉ giao hàng nào</p>
                                </div>

                                <!-- Add New Address Button -->
                                <button @click="showAddAddressDialog = true" class="flex w-full items-center justify-center gap-2 rounded-lg border border-dashed border-orange-400 py-2.5 text-orange-600 transition hover:bg-orange-50">
                                    <i class="pi pi-plus text-sm"></i>
                                    Thêm địa chỉ mới
                                </button>
                            </div>
                        </div>

                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700">Ghi chú giao hàng (tùy chọn)</label>
                            <textarea
                                v-model="shippingInfo.note"
                                rows="3"
                                class="w-full rounded-lg border border-orange-300 px-4 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                                placeholder="Ghi chú cho người giao hàng..."
                            ></textarea>
                        </div>
                    </div>
                </div>

                <!-- Payment Method Card -->
                <div v-if="!isGuestMode" class="rounded-lg bg-white p-6 shadow-md">
                    <h2 class="mb-4 flex items-center text-xl font-semibold">
                        <span class="mr-2 text-2xl">💳</span>
                        PHƯƠNG THỨC THANH TOÁN
                    </h2>
                    <div class="space-y-3">
                        <label class="flex cursor-pointer items-center rounded-lg border border-orange-300 p-4 transition hover:border-orange-400 hover:bg-orange-50">
                            <input v-model="paymentMethod" type="radio" value="cod" class="mr-3 text-orange-500 focus:ring-orange-500" />
                            <div class="flex-1">
                                <p class="font-medium">💰 Thanh toán khi nhận hàng (COD)</p>
                                <p class="text-sm text-gray-600">Thanh toán bằng tiền mặt khi nhận hàng</p>
                            </div>
                        </label>
                        <label class="flex cursor-pointer items-center rounded-lg border border-orange-300 p-4 transition hover:border-orange-400 hover:bg-orange-50">
                            <input v-model="paymentMethod" type="radio" value="bank_transfer" class="mr-3 text-orange-500 focus:ring-orange-500" />
                            <div class="flex-1">
                                <p class="font-medium">🏦 Chuyển khoản ngân hàng</p>
                                <p class="text-sm text-gray-600">Chuyển khoản qua tài khoản ngân hàng</p>
                            </div>
                        </label>
                    </div>
                </div>
            </div>

            <!-- Right Column - Order Summary -->
            <div class="lg:col-span-1">
                <div class="sticky top-6 rounded-lg bg-white p-6 shadow-md">
                    <h2 class="mb-4 text-xl font-semibold">📋 TÓM TẮT ĐƠN HÀNG</h2>

                    <!-- Cart Items Summary -->
                    <div class="mb-4 max-h-64 space-y-3 overflow-y-auto">
                        <div v-for="item in cartItems" :key="item.cartDetailId || item.productDetailId" class="flex gap-3 border-b pb-3 last:border-0">
                            <img :src="item.image || DEFAULT_IMAGE" :alt="item.name" class="h-16 w-16 rounded object-cover" @error="handleImageError" />
                            <div class="flex-1">
                                <h4 class="line-clamp-1 text-sm font-medium">{{ item.name }}</h4>
                                <p class="text-xs text-gray-500">
                                    {{ item.code }} | Size: {{ item.size }}
                                    <span v-if="item.color"> | {{ item.color.name || item.color }}</span>
                                </p>
                                <div class="mt-1 flex items-center justify-between">
                                    <span class="text-xs text-gray-600">SL: {{ item.quantity }}</span>
                                    <span class="text-sm font-medium text-orange-600">{{ formatCurrency(item.totalPrice) }}đ</span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Discount Code -->
                    <div class="mb-4">
                        <div class="mb-2 flex items-center justify-between">
                            <label class="block text-sm font-medium text-gray-700">🎟️ MÃ GIẢM GIÁ</label>
                            <div class="flex gap-2">
                                <button @click="toggleVoucherSelection" class="text-xs font-medium text-orange-600 hover:text-orange-700">
                                    {{ showVoucherSelection ? 'Ẩn danh sách' : 'Chọn từ danh sách' }}
                                </button>
                            </div>
                        </div>

                        <!-- Voucher Selection Dropdown -->
                        <div v-if="showVoucherSelection" class="mb-3 rounded-lg border bg-gray-50 p-4">
                            <div v-if="isLoadingVouchers" class="py-4 text-center">
                                <div class="mx-auto mb-2 h-6 w-6 animate-spin rounded-full border-b-2 border-orange-500"></div>
                                <p class="text-sm text-gray-600">Đang tải voucher...</p>
                            </div>

                            <div v-else-if="availableVouchers.length === 0" class="py-4 text-center">
                                <i class="pi pi-gift mb-2 text-2xl text-gray-400"></i>
                                <p class="text-sm text-gray-600">Không có voucher khả dụng</p>
                            </div>

                            <div v-else class="max-h-48 space-y-2 overflow-y-auto">
                                <div v-for="voucher in availableVouchers" :key="voucher.id" @click="selectVoucher(voucher)" class="group cursor-pointer rounded-lg border border-gray-200 p-3 transition hover:border-orange-400 hover:bg-white">
                                    <div class="flex items-center justify-between">
                                        <div class="flex-1">
                                            <div class="mb-1 flex items-center gap-2">
                                                <span class="text-sm font-semibold text-orange-600">{{ voucher.maVoucher }}</span>
                                                <span v-if="voucher.loaiGiamGia === 'PHAN_TRAM' || voucher.loaiGiamGia === 'PERCENT'" class="rounded-full bg-red-100 px-2 py-0.5 text-xs text-red-600"> -{{ voucher.giaTriGiam < 1 ? voucher.giaTriGiam * 100 : voucher.giaTriGiam }}% </span>
                                                <span v-else class="rounded-full bg-green-100 px-2 py-0.5 text-xs text-green-600"> -{{ formatCurrency(voucher.giaTriGiam) }}đ </span>
                                            </div>
                                            <p class="text-xs font-medium text-gray-700">{{ voucher.tenVoucher }}</p>
                                            <div class="mt-1 flex items-center gap-4 text-xs text-gray-500">
                                                <span>Tối thiểu: {{ formatCurrency(voucher.giaTriGiamToiThieu) }}đ</span>
                                                <span v-if="voucher.giaTriGiamToiDa">Tối đa: {{ formatCurrency(voucher.giaTriGiamToiDa) }}đ</span>
                                            </div>
                                        </div>
                                        <div class="text-right">
                                            <div class="text font-bold text-green-600">-{{ formatCurrency(calculateVoucherValue(voucher)) }}đ</div>
                                            <div class="text-xs text-gray-500">cho đơn này</div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- Manual Input -->
                        <div class="flex gap-2">
                            <input
                                v-model="discountCode"
                                type="text"
                                class="flex-1 rounded border border-orange-300 px-3 py-2 text-sm focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                                placeholder="Nhập mã giảm giá"
                                @keypress.enter="applyDiscountCode"
                                :disabled="isValidatingVoucher"
                            />
                            <button
                                @click="applyDiscountCode"
                                :disabled="isValidatingVoucher || !discountCode.trim()"
                                class="rounded bg-gray-800 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700 disabled:cursor-not-allowed disabled:opacity-50"
                            >
                                <span v-if="isValidatingVoucher">⏳</span>
                                <span v-else>SỬ DỤNG</span>
                            </button>
                        </div>

                        <!-- Applied Voucher Display -->
                        <div v-if="discount.voucher" class="mt-3 rounded-lg border border-green-200 bg-green-50 p-3">
                            <div class="flex items-center justify-between">
                                <div class="flex-1">
                                    <p class="text-sm font-medium text-green-800">✅ {{ discount.voucher.tenVoucher }}</p>
                                    <p class="text-xs text-green-600">
                                        Mã: {{ discount.code.toUpperCase() }} • Giảm: {{ formatCurrency(discount.value) }}đ
                                        <span v-if="discount.voucher.loaiGiamGia === 'PHAN_TRAM' || discount.voucher.loaiGiamGia === 'PERCENT'"> ({{ discount.voucher.giaTriGiam < 1 ? discount.voucher.giaTriGiam * 100 : discount.voucher.giaTriGiam }}%) </span>
                                    </p>
                                </div>
                                <button @click="removeDiscount" class="ml-2 text-green-600 hover:text-green-800" title="Hủy mã giảm giá">
                                    <i class="pi pi-times text-sm"></i>
                                </button>
                            </div>
                        </div>

                        <p class="mt-1 text-xs text-gray-500">💡 Chọn từ danh sách hoặc nhập mã giảm giá</p>
                    </div>

                    <!-- Order Total -->
                    <div class="space-y-2 border-t pt-4">
                        <div class="flex justify-between text-sm">
                            <span class="text-gray-600">Tạm tính:</span>
                            <span>{{ formatCurrency(subtotal) }}đ</span>
                        </div>
                        <div v-if="discount.value > 0" class="flex justify-between text-sm text-green-600">
                            <span>
                                🎁 {{ discount.voucher?.tenVoucher || 'Giảm giá' }} <span v-if="discount.code" class="text-xs">({{ discount.code.toUpperCase() }})</span>:
                            </span>
                            <span>-{{ formatCurrency(discount.value) }}đ</span>
                        </div>
                        <div class="flex justify-between text-sm">
                            <span class="text-gray-600">🚚 Phí vận chuyển:</span>
                            <span v-if="isCalculatingShipping" class="text-orange-500">
                                <i class="pi pi-spin pi-spinner mr-1"></i>Đang tính...
                            </span>
                            <span v-else-if="ghnShippingFee === null" class="text-gray-400 italic">
                                Chọn địa chỉ để tính phí
                            </span>
                            <span v-else-if="isFreeShip" class="text-green-600">
                                <span class="line-through text-gray-400 mr-1">{{ formatCurrency(actualShippingFee) }}đ</span>
                                Miễn phí
                            </span>
                            <span v-else>
                                {{ formatCurrency(shippingFee) }}đ
                            </span>
                        </div>
                        <div v-if="ghnShippingFee !== null && !isFreeShip && subtotal > 0" class="rounded bg-green-50 p-2 text-xs text-green-600">
                            🎁 Đơn hàng từ {{ formatCurrency(500000) }}đ được <strong>miễn phí vận chuyển</strong>
                        </div>
                        <div class="flex justify-between border-t pt-2 text-lg font-bold">
                            <span>💰 THÀNH TIỀN:</span>
                            <span class="text-orange-600">{{ formatCurrency(total) }}đ</span>
                        </div>
                    </div>

                    <!-- Selected Address Display -->
                    <div v-if="selectedShippingAddress" class="mt-4 rounded-lg bg-blue-50 p-3">
                        <h4 class="mb-2 text-sm font-medium text-blue-800">📍 Giao đến:</h4>
                        <p class="text-sm text-blue-700">{{ selectedShippingAddress.tenNguoiNhan || shippingInfo.fullName }} - {{ selectedShippingAddress.sdt || shippingInfo.phone }}</p>
                        <p class="text-xs text-blue-600">{{ formatFullAddress(selectedShippingAddress) }}</p>
                    </div>

                    <!-- Action Buttons -->
                    <div class="mt-6 space-y-3">
                        <button @click="goBackToCart" class="flex w-full items-center justify-center gap-2 rounded-lg border border-gray-300 py-3 font-medium transition hover:bg-gray-50">← QUAY LẠI GIỎ HÀNG</button>
                        <button
                            @click="requestOrderConfirm"
                            :disabled="isLoading || orderConfirmLoading || cartItems.length === 0 || (isGuestMode ? false : !selectedShippingAddress)"
                            class="flex w-full items-center justify-center gap-2 rounded-lg bg-red-600 py-3 font-medium text-white transition hover:bg-red-700 disabled:cursor-not-allowed disabled:opacity-50"
                        >
                            <span v-if="isLoading || orderConfirmLoading">⏳</span>
                            <span v-else>🛒</span>
                            {{ isLoading ? 'ĐANG XỬ LÝ...' : orderConfirmLoading ? 'ĐANG KIỂM TRA...' : 'HOÀN TẤT ĐƠN HÀNG' }}
                        </button>
                    </div>

                    <!-- Security Badge -->
                    <div class="mt-4 text-center">
                        <p class="flex items-center justify-center gap-1 text-xs text-gray-500">🔒 Thông tin của bạn được bảo mật</p>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- Add Address Dialog -->
    <div v-if="showAddAddressDialog" class="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50 p-4">
        <div class="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-lg bg-white shadow-xl">
            <div class="p-6">
                <div class="mb-6 flex items-center justify-between">
                    <h3 class="text-xl font-semibold">📍 {{ editingAddress ? 'Chỉnh sửa' : 'Thêm' }} địa chỉ</h3>
                    <button @click="closeAddressDialog" class="rounded-full p-2 hover:bg-gray-100">
                        <i class="pi pi-times"></i>
                    </button>
                </div>

                <div class="space-y-4">
                    <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> Tên người nhận <span class="text-red-500">*</span> </label>
                            <input v-model="newAddress.tenNguoiNhan" type="text" class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500" />
                        </div>
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> Số điện thoại <span class="text-red-500">*</span> </label>
                            <input v-model="newAddress.sdt" type="tel" class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500" />
                        </div>
                    </div>

                    <div>
                        <label class="mb-2 block text-sm font-medium text-gray-700"> Địa chỉ cụ thể <span class="text-red-500">*</span> </label>
                        <input
                            v-model="newAddress.diaChiChiTiet"
                            type="text"
                            placeholder="Số nhà, tên đường..."
                            class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                        />
                    </div>

                    <!-- Simplified Address Selection: Province, District and Ward -->
                    <div class="grid grid-cols-1 gap-4 md:grid-cols-3">
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> Tỉnh/Thành phố <span class="text-red-500">*</span> </label>
                            <select v-model="newAddress.maTinh" @change="onNewProvinceChange" class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500">
                                <option value="">Chọn tỉnh/thành phố</option>
                                <option v-for="province in provinces" :key="province.ProvinceID" :value="province.ProvinceID">
                                    {{ province.ProvinceName }}
                                </option>
                            </select>
                        </div>
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> Quận/Huyện <span class="text-red-500">*</span> </label>
                            <select v-model="newAddress.maQuan" @change="onNewDistrictChange" class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500" :disabled="!newAddress.maTinh">
                                <option value="">Chọn quận/huyện</option>
                                <option v-for="district in newDistricts" :key="district.DistrictID" :value="district.DistrictID">
                                    {{ district.DistrictName }}
                                </option>
                            </select>
                        </div>
                        <div>
                            <label class="mb-2 block text-sm font-medium text-gray-700"> Phường/Xã <span class="text-red-500">*</span> </label>
                            <select
                                v-model="newAddress.maPhuong"
                                @change="onNewWardChange"
                                class="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-orange-500 focus:outline-none focus:ring-2 focus:ring-orange-500"
                                :disabled="!newAddress.maQuan"
                            >
                                <option value="">Chọn phường/xã</option>
                                <option v-for="ward in newWards" :key="ward.WardCode" :value="ward.WardCode">
                                    {{ ward.WardName }}
                                </option>
                            </select>
                        </div>
                    </div>

                    <div class="flex items-center gap-2">
                        <input v-model="newAddress.isDefault" type="checkbox" class="text-orange-500" />
                        <label class="text-sm text-gray-700">Đặt làm địa chỉ mặc định</label>
                    </div>
                </div>

                <div class="mt-6 flex gap-3">
                    <button @click="closeAddressDialog" class="flex-1 rounded-lg border border-gray-300 py-2 transition hover:bg-gray-50">Hủy</button>
                    <button @click="saveNewAddress" :disabled="!isNewAddressValid || isSavingAddress" class="flex-1 rounded-lg bg-orange-600 py-2 text-white transition hover:bg-orange-700 disabled:opacity-50">
                        {{ isSavingAddress ? 'Đang lưu...' : editingAddress ? 'Cập nhật' : 'Lưu địa chỉ' }}
                    </button>
                </div>
            </div>
        </div>
    </div>

    <!-- Order Success Modal (for both guest and user) -->
    <!-- Popup Xác Nhận Đặt Hàng -->
    <div v-if="showOrderConfirmDialog" class="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
        <div class="mx-4 w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
            <div class="mb-4 text-center">
                <div class="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-orange-100">
                    <svg class="h-7 w-7 text-orange-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-2.5L13.732 4c-.77-.833-1.964-.833-2.732 0L4.082 16.5c-.77.833.192 2.5 1.732 2.5z"></path>
                    </svg>
                </div>
                <h3 class="text-lg font-semibold text-gray-900">Xác nhận đặt hàng</h3>
                <p class="mt-1 text-sm text-gray-500">Vui lòng kiểm tra lại thông tin đơn hàng trước khi xác nhận</p>
            </div>

            <div class="mb-4 space-y-2 rounded-lg bg-gray-50 p-4 text-sm">
                <div class="flex justify-between">
                    <span class="text-gray-600">Số sản phẩm:</span>
                    <span class="font-medium">{{ cartItems.length }} sản phẩm</span>
                </div>
                <div class="flex justify-between">
                    <span class="text-gray-600">Tạm tính:</span>
                    <span class="font-medium">{{ formatCurrency(subtotal) }}đ</span>
                </div>
                <div v-if="discount.value > 0" class="flex justify-between text-green-600">
                    <span>Giảm giá ({{ discount.code }}):</span>
                    <span>-{{ formatCurrency(discount.value) }}đ</span>
                </div>
                <div class="flex justify-between">
                    <span class="text-gray-600">Phí vận chuyển:</span>
                    <span class="font-medium">{{ shippingFee === 0 ? 'Miễn phí' : formatCurrency(shippingFee) + 'đ' }}</span>
                </div>
                <div class="border-t pt-2">
                    <div class="flex justify-between text-base font-bold text-red-600">
                        <span>Tổng thanh toán:</span>
                        <span>{{ formatCurrency(total) }}đ</span>
                    </div>
                </div>
                <div class="border-t pt-2">
                    <div class="flex justify-between">
                        <span class="text-gray-600">Phương thức:</span>
                        <span class="font-medium">
                            {{ isGuestMode ? (guestForm.phuongThucThanhToan === 'COD' ? 'Thanh toán khi nhận hàng' : 'VNPay') : (paymentMethod === 'cod' ? 'Thanh toán khi nhận hàng' : 'VNPay') }}
                        </span>
                    </div>
                </div>
            </div>

            <div class="flex gap-3">
                <button @click="showOrderConfirmDialog = false" class="flex-1 rounded-lg border border-gray-300 py-2.5 font-medium text-gray-700 transition hover:bg-gray-50">
                    Quay lại
                </button>
                <button @click="confirmAndSubmitOrder" :disabled="isLoading" class="flex-1 rounded-lg bg-red-600 py-2.5 font-medium text-white transition hover:bg-red-700 disabled:opacity-50">
                    {{ isLoading ? 'Đang xử lý...' : 'Xác nhận đặt hàng' }}
                </button>
            </div>
        </div>
    </div>

    <div v-if="orderSuccess" class="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
        <div class="mx-4 max-w-md rounded-lg bg-white p-6 shadow-xl">
            <div class="text-center">
                <div class="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-green-100">
                    <svg class="h-8 w-8 text-green-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"></path>
                    </svg>
                </div>
                <h3 class="mb-2 text-xl font-semibold text-gray-900">Đặt hàng thành công!</h3>
                <p class="mb-4 text-gray-600">Cảm ơn bạn đã mua hàng. Chúng tôi sẽ liên hệ với bạn sớm nhất.</p>
                <div class="mb-4 rounded-lg bg-gray-100 p-3">
                    <p class="text-sm text-gray-600">Mã đơn hàng:</p>
                    <p class="text-lg font-bold text-gray-900">{{ orderCode }}</p>
                </div>
                <div class="space-y-2">
                    <button @click="goToOrderTracking" class="w-full rounded-lg bg-blue-600 py-2 text-white transition hover:bg-blue-700">Theo dõi đơn hàng</button>
                    <button @click="continueShopping" class="w-full rounded-lg border border-gray-300 py-2 text-gray-700 transition hover:bg-gray-50">Tiếp tục mua sắm</button>
                </div>
            </div>
        </div>
    </div>
</template>

<style scoped>
/* Remove default browser outline */
input:focus,
select:focus,
textarea:focus {
    outline: none !important;
    box-shadow: none !important;
}

/* Line clamp utility */
.line-clamp-1 {
    display: -webkit-box;
    -webkit-line-clamp: 1;
    -webkit-box-orient: vertical;
    overflow: hidden;
}

/* Transitions */
.slide-fade-enter-active {
    transition: all 0.3s ease-out;
}

.slide-fade-leave-active {
    transition: all 0.3s ease-in;
}

.slide-fade-enter-from {
    transform: translateX(20px);
    opacity: 0;
}

.slide-fade-leave-to {
    transform: translateX(20px);
    opacity: 0;
}

/* Custom scrollbar */
.overflow-y-auto::-webkit-scrollbar {
    width: 6px;
}

.overflow-y-auto::-webkit-scrollbar-track {
    background: #f1f1f1;
    border-radius: 10px;
}

.overflow-y-auto::-webkit-scrollbar-thumb {
    background: #c1c1c1;
    border-radius: 10px;
}

.overflow-y-auto::-webkit-scrollbar-thumb:hover {
    background: #a8a8a8;
}

/* Loading animation */
@keyframes spin {
    to {
        transform: rotate(360deg);
    }
}

.animate-spin {
    animation: spin 1s linear infinite;
}

/* Additional CSS classes for better styling */
.max-w-7xl {
    max-width: 80rem;
}
.mx-auto {
    margin-left: auto;
    margin-right: auto;
}
.text-3xl {
    font-size: 1.875rem;
    line-height: 2.25rem;
}
.font-bold {
    font-weight: 700;
}
.text-gray-800 {
    color: #1f2937;
}
.mb-8 {
    margin-bottom: 2rem;
}
.grid {
    display: grid;
}
.grid-cols-1 {
    grid-template-columns: repeat(1, minmax(0, 1fr));
}
.gap-8 {
    gap: 2rem;
}
.bg-white {
    background-color: #ffffff;
}
.rounded-lg {
    border-radius: 0.5rem;
}
.shadow-md {
    box-shadow:
        0 4px 6px -1px rgba(0, 0, 0, 0.1),
        0 2px 4px -1px rgba(0, 0, 0, 0.06);
}
.p-6 {
    padding: 1.5rem;
}
.mb-6 {
    margin-bottom: 1.5rem;
}
.text-xl {
    font-size: 1.25rem;
    line-height: 1.75rem;
}
.font-semibold {
    font-weight: 600;
}
.mb-4 {
    margin-bottom: 1rem;
}
.flex {
    display: flex;
}
.items-center {
    align-items: center;
}
.text-2xl {
    font-size: 1.5rem;
    line-height: 2rem;
}
.mr-2 {
    margin-right: 0.5rem;
}
.space-y-4 > :not([hidden]) ~ :not([hidden]) {
    margin-top: 1rem;
}
.block {
    display: block;
}
.text-sm {
    font-size: 0.875rem;
    line-height: 1.25rem;
}
.font-medium {
    font-weight: 500;
}
.text-gray-700 {
    color: #374151;
}
.mb-2 {
    margin-bottom: 0.5rem;
}
.text-red-500 {
    color: #ef4444;
}
.w-full {
    width: 100%;
}
.px-4 {
    padding-left: 1rem;
    padding-right: 1rem;
}
.py-2 {
    padding-top: 0.5rem;
    padding-bottom: 0.5rem;
}
.border {
    border-width: 1px;
}
.border-orange-300 {
    border-color: #fed7aa;
}
.focus\:ring-2:focus {
    box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.5);
}
.focus\:ring-orange-500:focus {
    box-shadow: 0 0 0 2px rgba(249, 115, 22, 0.5);
}
.focus\:border-orange-500:focus {
    border-color: #f97316;
}
.focus\:outline-none:focus {
    outline: none;
}

/* Responsive design */
@media (min-width: 768px) {
    .md\:grid-cols-2 {
        grid-template-columns: repeat(2, minmax(0, 1fr));
    }
}

@media (min-width: 1024px) {
    .lg\:grid-cols-3 {
        grid-template-columns: repeat(3, minmax(0, 1fr));
    }
    .lg\:col-span-2 {
        grid-column: span 2 / span 2;
    }
    .lg\:col-span-1 {
        grid-column: span 1 / span 1;
    }
}

/* Custom styles for the new address system */
.border-t {
    border-top-width: 1px;
}
.pt-4 {
    padding-top: 1rem;
}
.text-lg {
    font-size: 1.125rem;
    line-height: 1.75rem;
}
.justify-between {
    justify-content: space-between;
}
.px-3 {
    padding-left: 0.75rem;
    padding-right: 0.75rem;
}
.py-3 {
    padding-top: 0.75rem;
    padding-bottom: 0.75rem;
}
.bg-orange-50 {
    background-color: #fff7ed;
}
.border-orange-200 {
    border-color: #fed7aa;
}
.text-green-800 {
    color: #166534;
}
.bg-green-100 {
    background-color: #dcfce7;
}
.text-xs {
    font-size: 0.75rem;
    line-height: 1rem;
}
.px-2 {
    padding-left: 0.5rem;
    padding-right: 0.5rem;
}
.py-0\.5 {
    padding-top: 0.125rem;
    padding-bottom: 0.125rem;
}
.rounded-full {
    border-radius: 9999px;
}
.ml-2 {
    margin-left: 0.5rem;
}
.text-gray-600 {
    color: #4b5563;
}
.mt-1 {
    margin-top: 0.25rem;
}
.flex-1 {
    flex: 1 1 0%;
}
.gap-2 {
    gap: 0.5rem;
}
.ml-3 {
    margin-left: 0.75rem;
}
.text-blue-600 {
    color: #2563eb;
}
.hover\:text-blue-800:hover {
    color: #1e40af;
}
.hover\:text-red-800:hover {
    color: #991b1b;
}
.text-center {
    text-align: center;
}
.py-6 {
    padding-top: 1.5rem;
    padding-bottom: 1.5rem;
}
.bg-gray-50 {
    background-color: #f9fafb;
}
.text-gray-400 {
    color: #9ca3af;
}
.mb-3 {
    margin-bottom: 0.75rem;
}
.py-2\.5 {
    padding-top: 0.625rem;
    padding-bottom: 0.625rem;
}
.border-dashed {
    border-style: dashed;
}
.border-orange-400 {
    border-color: #fb923c;
}
.text-orange-600 {
    color: #ea580c;
}
.hover\:bg-orange-50:hover {
    background-color: #fff7ed;
}
.transition {
    transition-property: color, background-color, border-color, text-decoration-color, fill, stroke, opacity, box-shadow, transform, filter, backdrop-filter;
    transition-timing-function: cubic-bezier(0.4, 0, 0.2, 1);
    transition-duration: 150ms;
}
.justify-center {
    justify-content: center;
}
.gap-2 {
    gap: 0.5rem;
}
</style>
