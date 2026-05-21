<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import axios from 'axios';

const email = ref('');
const password = ref('');
const confirmPassword = ref('');
const hoTen = ref('');
const sdt = ref('');
const diaChiChiTiet = ref('');

// GHN address
const provinces = ref([]);
const districts = ref([]);
const wards = ref([]);
const selectedProvince = ref(null);
const selectedDistrict = ref(null);
const selectedWard = ref(null);

const errorMessage = ref('');
const successMessage = ref('');
const isLoading = ref(false);
const loadingDistricts = ref(false);
const loadingWards = ref(false);

const router = useRouter();

onMounted(async () => {
    const token = localStorage.getItem('auth_token');
    if (token) router.push('/');
    await fetchProvinces();
});

const fetchProvinces = async () => {
    try {
        const res = await axios.get('http://localhost:8080/api/ghn/provinces');
        provinces.value = (res.data?.data || []).map(p => ({ id: p.ProvinceID, name: p.ProvinceName }));
    } catch (e) {
        console.error('Lỗi tải tỉnh thành:', e);
    }
};

const fetchDistricts = async (provinceId) => {
    loadingDistricts.value = true;
    try {
        const res = await axios.get(`http://localhost:8080/api/ghn/districts?province_id=${provinceId}`);
        districts.value = (res.data?.data || []).map(d => ({ id: d.DistrictID, name: d.DistrictName }));
    } catch (e) {
        console.error('Lỗi tải quận huyện:', e);
    } finally {
        loadingDistricts.value = false;
    }
};

const fetchWards = async (districtId) => {
    loadingWards.value = true;
    try {
        const res = await axios.get(`http://localhost:8080/api/ghn/wards?district_id=${districtId}`);
        wards.value = (res.data?.data || []).map(w => ({ id: w.WardCode, name: w.WardName }));
    } catch (e) {
        console.error('Lỗi tải phường xã:', e);
    } finally {
        loadingWards.value = false;
    }
};

const onProvinceChange = async (e) => {
    const id = e.target.value;
    selectedProvince.value = provinces.value.find(p => String(p.id) === String(id)) || null;
    selectedDistrict.value = null;
    selectedWard.value = null;
    districts.value = [];
    wards.value = [];
    if (selectedProvince.value) await fetchDistricts(selectedProvince.value.id);
};

const onDistrictChange = async (e) => {
    const id = e.target.value;
    selectedDistrict.value = districts.value.find(d => String(d.id) === String(id)) || null;
    selectedWard.value = null;
    wards.value = [];
    if (selectedDistrict.value) await fetchWards(selectedDistrict.value.id);
};

const onWardChange = (e) => {
    const id = e.target.value;
    selectedWard.value = wards.value.find(w => String(w.id) === String(id)) || null;
};

// Normalize phone: strip +84 prefix → 0
const normalizePhone = (phone) => {
    const s = phone.trim();
    if (s.startsWith('+84')) return '0' + s.slice(3);
    if (s.startsWith('84') && s.length === 11) return '0' + s.slice(2);
    return s;
};

const validateForm = () => {
    if (!email.value.trim()) { errorMessage.value = 'Vui lòng nhập email'; return false; }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.value)) { errorMessage.value = 'Email không hợp lệ'; return false; }
    if (!hoTen.value.trim() || hoTen.value.trim().length < 2) { errorMessage.value = 'Họ tên phải có ít nhất 2 ký tự'; return false; }
    const normalizedPhone = normalizePhone(sdt.value);
    if (!normalizedPhone || !/^(0[3|5|7|8|9])+([0-9]{8})$/.test(normalizedPhone)) {
        errorMessage.value = 'Số điện thoại không hợp lệ (VD: 0912345678 hoặc +84912345678)';
        return false;
    }
    if (!selectedProvince.value) { errorMessage.value = 'Vui lòng chọn tỉnh/thành phố'; return false; }
    if (!selectedDistrict.value) { errorMessage.value = 'Vui lòng chọn quận/huyện'; return false; }
    if (!selectedWard.value) { errorMessage.value = 'Vui lòng chọn phường/xã'; return false; }
    if (!password.value || password.value.length < 6) { errorMessage.value = 'Mật khẩu phải có ít nhất 6 ký tự'; return false; }
    if (password.value !== confirmPassword.value) { errorMessage.value = 'Mật khẩu xác nhận không khớp'; return false; }
    return true;
};

const register = async () => {
    try {
        isLoading.value = true;
        errorMessage.value = '';
        successMessage.value = '';

        if (!validateForm()) return;

        const registerData = {
            email: email.value.trim(),
            matKhau: password.value,
            vaiTro: 'USER',
            trangThai: 1,
            hoTen: hoTen.value.trim(),
            sdt: normalizePhone(sdt.value),
            diaChi: {
                maTinh: Number(selectedProvince.value.id),
                maQuan: Number(selectedDistrict.value.id),
                maPhuong: String(selectedWard.value.id),
                tenTinh: selectedProvince.value.name,
                tenQuan: selectedDistrict.value.name,
                tenPhuong: selectedWard.value.name,
                tenKhachHang: hoTen.value.trim(),
                diaChiChiTiet: diaChiChiTiet.value.trim()
            }
        };

        const response = await axios.post('http://localhost:8080/api/tai-khoan', registerData);
        if (response.status === 201 || response.data?.success) {
            successMessage.value = 'Đăng ký thành công! Đang chuyển hướng đến trang đăng nhập...';
            setTimeout(() => router.push('/auth/login'), 2000);
        }
    } catch (error) {
        if (error.response?.status === 409) {
            errorMessage.value = 'Email đã tồn tại trong hệ thống';
        } else if (error.response?.status === 400) {
            errorMessage.value = error.response.data?.message || 'Dữ liệu không hợp lệ. Vui lòng kiểm tra lại';
        } else {
            errorMessage.value = 'Có lỗi xảy ra. Vui lòng thử lại sau';
        }
    } finally {
        isLoading.value = false;
    }
};
</script>

<template>
    <div class="min-h-screen register-bg flex items-center justify-center py-10 px-4">
        <div class="register-wrapper w-full max-w-2xl">
            <!-- Header card -->
            <div class="register-header-card rounded-t-3xl px-8 py-7 text-center">
                <div class="flex items-center justify-center mb-3">
                    <svg viewBox="0 0 48 36" fill="none" xmlns="http://www.w3.org/2000/svg" class="w-12 h-auto mr-3">
                        <path d="M3 18C3 9.716 9.716 3 18 3H30C38.284 3 45 9.716 45 18C45 26.284 38.284 33 30 33H18C9.716 33 3 26.284 3 18Z" fill="white" fill-opacity="0.25"/>
                        <path d="M18 10H30V26H18V10Z" fill="white"/>
                    </svg>
                    <span class="text-white text-2xl font-bold tracking-wide">SneakerShop</span>
                </div>
                <h1 class="text-white text-3xl font-bold mb-1">Tạo tài khoản</h1>
                <p class="text-orange-100 text-sm">Tham gia cùng hàng nghìn khách hàng yêu giày sneaker</p>
            </div>

            <!-- Form card -->
            <div class="bg-white rounded-b-3xl shadow-2xl px-8 py-8">

                <!-- Success message -->
                <div v-if="successMessage" class="mb-5 flex items-center gap-3 px-4 py-3 bg-green-50 border border-green-200 rounded-xl text-green-700">
                    <i class="pi pi-check-circle text-green-500 text-lg"></i>
                    <span class="text-sm font-medium">{{ successMessage }}</span>
                </div>

                <!-- Error message -->
                <div v-if="errorMessage" class="mb-5 flex items-center gap-3 px-4 py-3 bg-red-50 border border-red-200 rounded-xl text-red-700">
                    <i class="pi pi-exclamation-triangle text-red-500 text-lg"></i>
                    <span class="text-sm font-medium">{{ errorMessage }}</span>
                </div>

                <form @submit.prevent="register" novalidate>

                    <!-- Row 1: Email + Họ tên -->
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-4 mb-4">
                        <div>
                            <label class="form-label">
                                <i class="pi pi-envelope mr-1 text-orange-500"></i> Email <span class="text-red-500">*</span>
                            </label>
                            <InputText
                                v-model="email"
                                type="email"
                                placeholder="example@email.com"
                                class="w-full"
                                autocomplete="email"
                            />
                        </div>
                        <div>
                            <label class="form-label">
                                <i class="pi pi-user mr-1 text-orange-500"></i> Họ và tên <span class="text-red-500">*</span>
                            </label>
                            <InputText
                                v-model="hoTen"
                                type="text"
                                placeholder="Nguyễn Văn A"
                                class="w-full"
                                autocomplete="name"
                            />
                        </div>
                    </div>

                    <!-- Row 2: SĐT -->
                    <div class="mb-4">
                        <label class="form-label">
                            <i class="pi pi-phone mr-1 text-orange-500"></i> Số điện thoại <span class="text-red-500">*</span>
                        </label>
                        <InputText
                            v-model="sdt"
                            type="tel"
                            placeholder="0912 345 678"
                            class="w-full"
                            autocomplete="tel"
                        />
                    </div>

                    <!-- Address section -->
                    <div class="mb-4 p-4 bg-orange-50 rounded-2xl border border-orange-100">
                        <h3 class="text-sm font-semibold text-orange-700 mb-3 flex items-center gap-2">
                            <i class="pi pi-map-marker text-orange-500"></i>
                            Địa chỉ giao hàng mặc định
                        </h3>

                        <!-- Province / District / Ward -->
                        <div class="grid grid-cols-1 md:grid-cols-3 gap-3 mb-3">
                            <div>
                                <label class="form-label-sm">Tỉnh / Thành phố <span class="text-red-500">*</span></label>
                                <select
                                    class="addr-select"
                                    @change="onProvinceChange"
                                    :value="selectedProvince?.id || ''"
                                >
                                    <option value="">-- Chọn tỉnh/thành --</option>
                                    <option v-for="p in provinces" :key="p.id" :value="p.id">{{ p.name }}</option>
                                </select>
                            </div>
                            <div>
                                <label class="form-label-sm">Quận / Huyện <span class="text-red-500">*</span></label>
                                <select
                                    class="addr-select"
                                    @change="onDistrictChange"
                                    :value="selectedDistrict?.id || ''"
                                    :disabled="!selectedProvince || loadingDistricts"
                                >
                                    <option value="">{{ loadingDistricts ? 'Đang tải...' : '-- Chọn quận/huyện --' }}</option>
                                    <option v-for="d in districts" :key="d.id" :value="d.id">{{ d.name }}</option>
                                </select>
                            </div>
                            <div>
                                <label class="form-label-sm">Phường / Xã <span class="text-red-500">*</span></label>
                                <select
                                    class="addr-select"
                                    @change="onWardChange"
                                    :value="selectedWard?.id || ''"
                                    :disabled="!selectedDistrict || loadingWards"
                                >
                                    <option value="">{{ loadingWards ? 'Đang tải...' : '-- Chọn phường/xã --' }}</option>
                                    <option v-for="w in wards" :key="w.id" :value="w.id">{{ w.name }}</option>
                                </select>
                            </div>
                        </div>

                        <!-- Địa chỉ chi tiết -->
                        <div>
                            <label class="form-label-sm">Địa chỉ chi tiết (số nhà, tên đường...)</label>
                            <InputText
                                v-model="diaChiChiTiet"
                                placeholder="Ví dụ: 123 Đường Lê Lợi"
                                class="w-full"
                            />
                        </div>
                    </div>

                    <!-- Row 3: Password + Confirm -->
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-4 mb-6">
                        <div>
                            <label class="form-label">
                                <i class="pi pi-lock mr-1 text-orange-500"></i> Mật khẩu <span class="text-red-500">*</span>
                            </label>
                            <Password
                                v-model="password"
                                placeholder="Ít nhất 6 ký tự"
                                :toggleMask="true"
                                class="w-full"
                                fluid
                                :feedback="false"
                                autocomplete="new-password"
                            />
                        </div>
                        <div>
                            <label class="form-label">
                                <i class="pi pi-lock mr-1 text-orange-500"></i> Xác nhận mật khẩu <span class="text-red-500">*</span>
                            </label>
                            <Password
                                v-model="confirmPassword"
                                placeholder="Nhập lại mật khẩu"
                                :toggleMask="true"
                                class="w-full"
                                fluid
                                :feedback="false"
                                autocomplete="new-password"
                            />
                        </div>
                    </div>

                    <!-- Submit -->
                    <button
                        type="submit"
                        style="background: linear-gradient(135deg, #f97316, #ea580c); color: #ffffff; border: none; box-shadow: 0 4px 14px rgba(249,115,22,0.4);"
                        class="w-full py-3 rounded-2xl font-bold text-base tracking-wide transition-all"
                        :disabled="isLoading"
                        :style="isLoading ? 'opacity:0.65;cursor:not-allowed;background:linear-gradient(135deg,#f97316,#ea580c);color:#fff;border:none;' : 'background:linear-gradient(135deg,#f97316,#ea580c);color:#fff;border:none;box-shadow:0 4px 14px rgba(249,115,22,0.4);cursor:pointer;'"
                    >
                        <span v-if="isLoading" class="flex items-center justify-center gap-2">
                            <i class="pi pi-spin pi-spinner"></i> Đang xử lý...
                        </span>
                        <span v-else>Tạo tài khoản</span>
                    </button>
                </form>

                <!-- Login link -->
                <div class="text-center mt-6 text-sm text-gray-500">
                    Đã có tài khoản?
                    <router-link to="/auth/login" class="text-orange-500 font-semibold hover:text-orange-600 hover:underline ml-1">
                        Đăng nhập ngay
                    </router-link>
                </div>
            </div>
        </div>
    </div>
</template>

<style scoped>
.register-bg {
    background: linear-gradient(135deg, #fff7ed 0%, #ffedd5 40%, #fed7aa 100%);
}

.register-header-card {
    background: linear-gradient(135deg, #f97316 0%, #ea580c 60%, #c2410c 100%);
}

.form-label {
    display: block;
    font-size: 0.825rem;
    font-weight: 600;
    color: #374151;
    margin-bottom: 0.35rem;
}

.form-label-sm {
    display: block;
    font-size: 0.75rem;
    font-weight: 600;
    color: #6b7280;
    margin-bottom: 0.3rem;
}

.addr-select {
    width: 100%;
    padding: 0.55rem 0.75rem;
    border: 1px solid #e5e7eb;
    border-radius: 0.75rem;
    font-size: 0.85rem;
    color: #374151;
    background-color: #ffffff;
    outline: none;
    transition: border-color 0.2s, box-shadow 0.2s;
    appearance: none;
    background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='8' viewBox='0 0 12 8'%3E%3Cpath d='M1 1l5 5 5-5' stroke='%236b7280' stroke-width='1.5' fill='none' stroke-linecap='round'/%3E%3C/svg%3E");
    background-repeat: no-repeat;
    background-position: right 0.75rem center;
    padding-right: 2.25rem;
    cursor: pointer;
}

.addr-select:focus {
    border-color: #f97316;
    box-shadow: 0 0 0 3px rgba(249, 115, 22, 0.15);
}

.addr-select:disabled {
    background-color: #f9fafb;
    color: #9ca3af;
    cursor: not-allowed;
}

.submit-btn {
    background: linear-gradient(135deg, #f97316, #ea580c);
    border: none;
    box-shadow: 0 4px 14px rgba(249, 115, 22, 0.4);
    cursor: pointer;
    transition: opacity 0.2s, transform 0.1s, box-shadow 0.2s;
}

.submit-btn:hover:not(:disabled) {
    opacity: 0.92;
    transform: translateY(-1px);
    box-shadow: 0 6px 20px rgba(249, 115, 22, 0.45);
}

.submit-btn:active:not(:disabled) {
    transform: translateY(0);
}

.submit-btn:disabled {
    opacity: 0.65;
    cursor: not-allowed;
}
</style>
