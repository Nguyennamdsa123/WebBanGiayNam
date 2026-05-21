<script setup>
import { useToast } from 'primevue/usetoast';
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';

// Router & Toast
const router = useRouter();
const toast = useToast();
const uploadedImages = ref([]);
const productImages = ref({}); // Lưu ảnh theo từng sản phẩm: {productId: [files]}
const maxImages = computed(() => {
    // Tính tổng số lượng sản phẩm đang được chọn để trả
    const totalQuantity = currentTotalReturnQuantity.value;
    return Math.max(1, Math.min(totalQuantity, 10)); // Tối thiểu 1, tối đa 10 ảnh
});
const isUploadingImages = ref(false);
const uploadProgress = ref({});
const currentUploadingFile = ref('');
const fileInput = ref(null);
const currentEditingProduct = ref(null); // Sản phẩm đang chỉnh sửa ảnh

// ===== REACTIVE STATE =====
const orders = ref([]);
const isLoading = ref(false);
const isLoadingProducts = ref(false);
const isLoadingReturns = ref(false);
const isLoadingOrderDetail = ref(false);
const isSubmitting = ref(false);

// Filter states
const searchKeyword = ref('');
const selectedStatus = ref(null);
const selectedDate = ref(null);

// Pagination
const first = ref(0);
const itemsPerPage = ref(6);

// Modal states
const showProductModal = ref(false);
const showReturnForm = ref(false);
const showQuickEditModal = ref(false);
const showReturnHistoryModal = ref(false);
const showOrderDetailModal = ref(false);
const showConfirmSubmitModal = ref(false);
const showEvidenceViewer = ref(false);

// Cancel order dialog
const showCancelOrderDialog = ref(false);
const cancelOrderReason = ref('');
const cancelOrderTarget = ref(null);

// Evidence viewer states
const selectedEvidenceImage = ref(null);
const selectedEvidenceProduct = ref(null);

// Selected order and products
const selectedOrder = ref(null);
const selectedOrderDetail = ref(null);
const orderProducts = ref([]);
const orderDetailProducts = ref([]);
const returnHistory = ref([]);
const existingReturns = ref([]);
const existingReturnsDetail = ref([]);

// Return form
const returnReason = ref('');
const customReason = ref('');
const additionalNote = ref('');
const refundMethod = ref('original');
const editingProduct = ref(null);
const isFromDetailModal = ref(false);

// ===== API CONFIGURATION =====
const API_BASE_URL = 'http://localhost:8080';

const getAuthToken = () =>
    localStorage.getItem('auth_token') ||
    localStorage.getItem('token') ||
    localStorage.getItem('accessToken') ||
    sessionStorage.getItem('auth_token') ||
    sessionStorage.getItem('token');

const getAuthHeaders = () => {
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };
    const token = getAuthToken();
    if (token) {
        const cleanToken = token.replace(/^Bearer\s+/i, '');
        headers.Authorization = `Bearer ${cleanToken}`;
        headers['X-Auth-Token'] = cleanToken;
    }
    return headers;
};

// ===== COMPUTED PROPERTIES =====
const filteredOrders = computed(() => {
    let filtered = [...orders.value];

    if (searchKeyword.value.trim()) {
        const keyword = searchKeyword.value.toLowerCase();
        filtered = filtered.filter((order) => order.maHoaDon.toLowerCase().includes(keyword) || order.tenKhachHang?.toLowerCase().includes(keyword));
    }

    if (selectedStatus.value) {
        filtered = filtered.filter((order) => order.trangThaiHoaDon === selectedStatus.value);
    }

    if (selectedDate.value) {
        const filterDate = new Date(selectedDate.value).toDateString();
        filtered = filtered.filter((order) => {
            const orderDate = new Date(order.ngayTao).toDateString();
            return orderDate === filterDate;
        });
    }

    return filtered.sort((a, b) => new Date(b.ngayTao) - new Date(a.ngayTao));
});

const paginatedOrders = computed(() => {
    const start = first.value;
    const end = start + itemsPerPage.value;
    return filteredOrders.value.slice(start, end);
});

const returnableProducts = computed(() => {
    return orderProducts.value.filter((product) => canReturnProduct(product));
});

const selectedProductsForReturn = computed(() => {
    return orderProducts.value.filter((product) => product.returnQuantity && product.returnQuantity > 0);
});

const selectedProductsCount = computed(() => {
    return selectedProductsForReturn.value.length;
});

const totalReturnAmount = computed(() => {
    return selectedProductsForReturn.value.reduce((total, product) => {
        return total + (product.donGiaHoanTra || product.giaBan) * product.returnQuantity;
    }, 0);
});

const totalReturnQuantity = computed(() => {
    return selectedProductsForReturn.value.reduce((total, product) => {
        return total + product.returnQuantity;
    }, 0);
});

// For detail modal
const returnableProductsDetail = computed(() => {
    return orderDetailProducts.value.filter((product) => canReturnProductDetail(product));
});

const selectedProductsForReturnDetail = computed(() => {
    return orderDetailProducts.value.filter((product) => product.returnQuantity && product.returnQuantity > 0);
});

const selectedProductsCountDetail = computed(() => {
    return selectedProductsForReturnDetail.value.length;
});

const totalReturnAmountDetail = computed(() => {
    return selectedProductsForReturnDetail.value.reduce((total, product) => {
        return total + (product.donGiaHoanTra || product.giaBan) * product.returnQuantity;
    }, 0);
});

const totalReturnQuantityDetail = computed(() => {
    return selectedProductsForReturnDetail.value.reduce((total, product) => {
        return total + product.returnQuantity;
    }, 0);
});

// Current selected for form (from detail or selection modal)
const currentSelectedProducts = computed(() => {
    return isFromDetailModal.value ? selectedProductsForReturnDetail.value : selectedProductsForReturn.value;
});

const currentTotalReturnAmount = computed(() => {
    return isFromDetailModal.value ? totalReturnAmountDetail.value : totalReturnAmount.value;
});

const currentTotalReturnQuantity = computed(() => {
    return isFromDetailModal.value ? totalReturnQuantityDetail.value : totalReturnQuantity.value;
});

// Computed cho lịch sử trả hàng đã gộp
const groupedReturnHistory = computed(() => {
    return groupReturnsByProduct(returnHistory.value);
});

const canSubmitReturn = computed(() => {
    const hasProducts = currentSelectedProducts.value.length > 0;
    const hasReason = returnReason.value && (returnReason.value !== 'Khác' || customReason.value.trim());
    return hasProducts && hasReason && !isSubmitting.value;
});

const uploadReturnImages = async (files) => {
    if (!files || files.length === 0) return [];

    isUploadingImages.value = true;
    uploadProgress.value = {};
    const uploadedPaths = [];
    const failedUploads = [];

    try {
        for (let i = 0; i < files.length; i++) {
            const file = files[i];
            const fileKey = `${file.name}_${i}`;

            // Cập nhật tiến trình bắt đầu upload
            currentUploadingFile.value = file.name;
            uploadProgress.value[fileKey] = {
                fileName: file.name,
                status: 'uploading',
                progress: 0,
                error: null
            };

            try {
                // Tạm thời bỏ qua việc upload lên server
                // Chỉ tạo một URL tạm thời cho file
                const tempUrl = URL.createObjectURL(file);

                // Giả lập tiến trình upload
                for (let progress = 0; progress <= 100; progress += 10) {
                    uploadProgress.value[fileKey].progress = progress;
                    await new Promise((resolve) => setTimeout(resolve, 50));
                }

                // Tạo đường dẫn tạm thời
                const tempPath = `temp_${Date.now()}_${file.name}`;
                uploadedPaths.push(tempPath);
                uploadProgress.value[fileKey].status = 'success';
                uploadProgress.value[fileKey].progress = 100;

                console.log(`✅ Upload thành công ảnh ${i + 1}: ${file.name} (tạm thời)`);

                // Cleanup temp URL
                URL.revokeObjectURL(tempUrl);
            } catch (fileError) {
                uploadProgress.value[fileKey].status = 'error';
                uploadProgress.value[fileKey].error = fileError.message;
                console.error(`❌ Lỗi xử lý ảnh ${i + 1}: ${file.name}`, fileError);
                failedUploads.push({
                    fileName: file.name,
                    error: fileError.message || 'Lỗi xử lý file'
                });
            }
        }

        // Hiển thị thông báo kết quả upload
        if (failedUploads.length > 0) {
            const failedNames = failedUploads.map((f) => f.fileName).join(', ');
            toast.add({
                severity: 'warn',
                summary: 'Cảnh báo',
                detail: `Xử lý thất bại ${failedUploads.length} ảnh: ${failedNames}`,
                life: 5000
            });
        }

        if (uploadedPaths.length > 0) {
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã chuẩn bị ${uploadedPaths.length}/${files.length} ảnh minh chứng`,
                life: 3000
            });
        }

        return uploadedPaths;
    } catch (error) {
        console.error('Error processing images:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi nghiêm trọng',
            detail: 'Có lỗi xảy ra khi xử lý ảnh: ' + error.message,
            life: 5000
        });
        throw new Error('Lỗi xử lý ảnh: ' + error.message);
    } finally {
        isUploadingImages.value = false;
        currentUploadingFile.value = '';
        // Giữ progress data trong 5 giây để user có thể xem kết quả
        setTimeout(() => {
            uploadProgress.value = {};
        }, 5000);
    }
};

// ===== API FUNCTIONS =====
async function fetchWithErrorHandling(url, options = {}) {
    try {
        const response = await fetch(url, {
            headers: {
                ...getAuthHeaders(),
                ...options.headers
            },
            ...options
        });

        if (!response.ok) {
            if (response.status === 401) {
                throw new Error('Phiên đăng nhập đã hết hạn');
            }
            const errorData = await response.json().catch(() => ({}));
            throw new Error(errorData.message || errorData.error || `HTTP ${response.status}`);
        }

        return await response.json();
    } catch (error) {
        console.error(`API Error for ${url}:`, error);
        throw error;
    }
}

const loadOrders = async () => {
    isLoading.value = true;
    try {
        const token = getAuthToken();
        const userInfo = JSON.parse(localStorage.getItem('user_info') || '{}');

        console.log('🔑 Auth token:', token ? 'Present' : 'Missing');
        console.log('👤 User info:', userInfo);
        console.log('🌐 API URL:', `${API_BASE_URL}/hoa-don/my-orders`);

        // Thử các endpoint khác nhau để lấy hóa đơn cá nhân
        let response;
        try {
            // Thử endpoint với user ID nếu có
            if (userInfo.id) {
                console.log('🔄 Trying with user ID:', userInfo.id);
                response = await fetchWithErrorHandling(`${API_BASE_URL}/hoa-don/user/${userInfo.id}`);
            } else {
                throw new Error('No user ID');
            }
        } catch (error) {
            console.log('🔄 Fallback to my-orders endpoint');
            response = await fetchWithErrorHandling(`${API_BASE_URL}/hoa-don/my-orders`);
        }
        console.log('📦 API Response:', response);

        if (Array.isArray(response)) {
            orders.value = response;
            console.log('✅ Orders loaded (array):', response.length);
        } else if (response.data && Array.isArray(response.data)) {
            orders.value = response.data;
            console.log('✅ Orders loaded (data):', response.data.length);
        } else {
            orders.value = [];
            console.log('⚠️ No orders found');
        }

        console.log('📋 Final orders:', orders.value);
    } catch (error) {
        console.error('❌ Error loading orders:', error);
        handleApiError(error);
    } finally {
        isLoading.value = false;
    }
};

const loadOrderData = async (orderId, isDetailModal = false) => {
    const loadingState = isDetailModal ? isLoadingOrderDetail : isLoadingProducts;
    loadingState.value = true;
    try {
        const response = await fetchWithErrorHandling(`${API_BASE_URL}/hoa-don/${orderId}/chi-tiet`);

        if (response.success && response.data) {
            // Lấy thông tin hóa đơn để tính tiền hoàn trả (sau voucher)
            const hoaDon = response.data.hoaDon || response.data;
            const chiTietSanPhamRaw = response.data.chiTietSanPham || [];
            const chiTietVoucherList = response.data.chiTietVoucher || hoaDon?.chiTietVoucherList || [];

            // Tính tỷ lệ giảm voucher từ chi tiết voucher (không dùng tongTien vì bị thay đổi sau trả hàng)
            let tyLeGiamVoucher = 0;
            if (chiTietVoucherList.length > 0) {
                const cv = chiTietVoucherList[0];
                const tongTienGoc = Number(cv.giaTriDonHang) || 0;
                let tongGiam = Number(cv.soTienGiam) || 0;
                // Fallback nếu soTienGiam = 0 nhưng có voucher
                if (tongGiam <= 0 && tongTienGoc > 0 && cv.giaTriGiam) {
                    if (cv.loaiGiamGia === 'PHAN_TRAM' || cv.loaiGiamGia === 'PERCENT') {
                        let phanTram = cv.giaTriGiam;
                        if (phanTram > 0 && phanTram <= 1) phanTram *= 100;
                        tongGiam = tongTienGoc * phanTram / 100;
                        if (cv.giaTriGiamToiDa && tongGiam > cv.giaTriGiamToiDa) tongGiam = cv.giaTriGiamToiDa;
                    } else {
                        tongGiam = Math.min(cv.giaTriGiam, tongTienGoc);
                    }
                }
                if (tongGiam > 0 && tongTienGoc > 0) {
                    tyLeGiamVoucher = tongGiam / tongTienGoc;
                }
            }

            const mapProducts = (products) =>
                products.map((product) => {
                    // Phân bổ voucher theo tỷ lệ giá: refund = giaBan × (1 - tỷ lệ giảm)
                    const giaBan = product.giaBan || 0;
                    const donGiaHoanTra = tyLeGiamVoucher > 0
                        ? Math.floor(giaBan * (1 - tyLeGiamVoucher))
                        : giaBan;
                    return {
                        ...product,
                        returnQuantity: 0,
                        hinhAnh: createImageUrl(product.hinhAnh),
                        donGiaHoanTra
                    };
                });

            if (isDetailModal) {
                selectedOrderDetail.value = response.data.hoaDon || response.data;
                orderDetailProducts.value = mapProducts(chiTietSanPhamRaw);
                await loadExistingReturnsDetail(orderId);
            } else {
                selectedOrder.value = response.data.hoaDon || response.data;
                orderProducts.value = mapProducts(chiTietSanPhamRaw);
                await loadExistingReturns(orderId);
            }
        }
    } catch (error) {
        console.error('Error loading order data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: `Không thể tải ${isDetailModal ? 'chi tiết đơn hàng' : 'danh sách sản phẩm'}`,
            life: 3000
        });
    } finally {
        loadingState.value = false;
    }
};

const loadOrderDetail = async (orderId) => {
    await loadOrderData(orderId, true);
};

const loadOrderProducts = async (orderId) => {
    await loadOrderData(orderId, false);
};

const loadExistingReturns = async (orderId) => {
    try {
        const response = await fetchWithErrorHandling(`${API_BASE_URL}/api/chi-tiet-tra-hang/by-hoa-don/${orderId}`);

        if (response.success && response.data) {
            // KHÔNG gộp - hiển thị từng bản ghi riêng biệt như trong database
            existingReturns.value = response.data; // Giữ nguyên để tính toán
            
            // Xử lý từng bản ghi riêng biệt, thêm ảnh minh chứng nếu có
            returnHistory.value = response.data.map(returnItem => ({
                ...returnItem,
                // Xử lý ảnh minh chứng - có thể là string hoặc array
                anhMinhChung: returnItem.duongDanAnh ? 
                    (Array.isArray(returnItem.duongDanAnh) ? returnItem.duongDanAnh : [returnItem.duongDanAnh]) : 
                    []
            }));
            
            console.log('📋 Loaded individual return records:', returnHistory.value.length);
        } else {
            existingReturns.value = [];
            returnHistory.value = [];
        }
    } catch (error) {
        console.error('Error loading returns:', error);
        existingReturns.value = [];
        returnHistory.value = [];
    }
};

const loadExistingReturnsDetail = async (orderId) => {
    try {
        const response = await fetchWithErrorHandling(`${API_BASE_URL}/api/chi-tiet-tra-hang/by-hoa-don/${orderId}`);

        if (response.success && response.data) {
            existingReturnsDetail.value = response.data; // Giữ nguyên để tính toán
        } else {
            existingReturnsDetail.value = [];
        }
    } catch (error) {
        console.error('Error loading returns for detail:', error);
        existingReturnsDetail.value = [];
    }
};

// ===== SỬA ĐỔI THEO YÊU CẦU - CHO PHÉP TRẢ 100% VÀ NHIỀU ẢNH =====
const submitReturnRequest = async () => {
    if (!canSubmitReturn.value) return;

    console.log('=== STARTING RETURN REQUEST SUBMISSION ===');

    isSubmitting.value = true;

    try {
        // Làm mới dữ liệu trả hàng hiện có để đảm bảo tính toán maxReturn chính xác
        if (selectedOrder.value?.id) {
            if (isFromDetailModal.value) {
                await loadExistingReturnsDetail(selectedOrder.value.id);
            } else {
                await loadExistingReturns(selectedOrder.value.id);
            }
        }

        const productsToReturn = currentSelectedProducts.value;
        const finalReason = returnReason.value === 'Khác' ? customReason.value : returnReason.value;
        const fullReason = finalReason + (additionalNote.value ? ` - ${additionalNote.value}` : '');

        console.log('Submitting return request:', {
            orderId: selectedOrder.value.id,
            reason: fullReason,
            products: productsToReturn.map((p) => ({
                id: p.chiTietSanPhamId,
                name: p.tenSanPham,
                quantity: p.returnQuantity,
                purchased: p.soLuong
            })),
            totalImages: uploadedImages.value.length
        });

        // Re-validate số lượng theo dữ liệu mới nhất
        for (const product of productsToReturn) {
            const maxQty = isFromDetailModal.value ? getMaxReturnQuantityDetail(product) : getMaxReturnQuantity(product);
            if (product.returnQuantity > maxQty) {
                const purchased = product.soLuong || 0;
                const returned = isFromDetailModal.value ? getReturnedQuantityDetail(product) : getReturnedQuantity(product);
                
                toast.add({
                    severity: 'warn',
                    summary: 'Số lượng vượt quá giới hạn',
                    detail: `Sản phẩm "${product.tenSanPham}": Đã mua ${purchased}, đã trả ${returned}, chỉ có thể trả thêm ${maxQty}. Vui lòng điều chỉnh lại.`,
                    life: 7000
                });
                return; // Dừng submit để người dùng chỉnh lại
            }
        }

        const requests = [];

        for (const product of productsToReturn) {
            const productId = product.chiTietSanPhamId;
            const productImages = getProductImages(productId);
            const productQuantity = product.returnQuantity;

            console.log(`Creating request for product ${productId}:`, {
                name: product.tenSanPham,
                quantity: productQuantity,
                productImages: productImages.length,
                totalSharedImages: uploadedImages.value.length
            });

            // Tạo request riêng cho từng đơn vị sản phẩm
            for (let i = 0; i < productQuantity; i++) {
                const formData = new FormData();
                formData.append('chiTietSanPhamId', productId.toString());
                formData.append('soLuong', '1'); // Mỗi request chỉ trả 1 sản phẩm
                formData.append('lyDo', fullReason);
                formData.append('hoaDonId', selectedOrder.value.id.toString());

                // Thêm ảnh cho sản phẩm này (nếu có)
                if (productImages.length > i) {
                    const imageFile = productImages[i];
                    formData.append('anhMinhChung', imageFile, imageFile.name);
                    console.log(`Added product image ${i + 1}: ${imageFile.name} for product ${productId}`);
                } else if (uploadedImages.value.length > 0) {
                    // Fallback: dùng ảnh chung nếu không có ảnh riêng
                    const sharedImageIndex = i % uploadedImages.value.length;
                    const sharedImage = uploadedImages.value[sharedImageIndex];
                    formData.append('anhMinhChung', sharedImage, sharedImage.name);
                    console.log(`Added shared image ${sharedImageIndex + 1}: ${sharedImage.name} for product ${productId}`);
                }

                const requestPromise = fetch(`${API_BASE_URL}/api/chi-tiet-tra-hang/create-with-image`, {
                    method: 'POST',
                    headers: {
                        Authorization: `Bearer ${getAuthToken()}`
                    },
                    body: formData
                }).then(async (response) => {
                    const text = await response.text();
                    console.log(`Response for product ${productId} unit ${i + 1}:`, {
                        status: response.status,
                        text: text
                    });

                    if (!response.ok) {
                        throw new Error(`HTTP ${response.status}: ${text}`);
                    }

                    try {
                        return JSON.parse(text);
                    } catch (e) {
                        return { success: true, message: text };
                    }
                });

                requests.push(requestPromise);
            }
        }

        const results = await Promise.allSettled(requests);

        console.log('Results:', results);

        const successful = results.filter((r) => r.status === 'fulfilled').length;
        const failed = results.filter((r) => r.status === 'rejected').length;

        const errors = results.filter((r) => r.status === 'rejected').map((r) => r.reason.message || r.reason.toString());

        if (successful > 0) {
            const totalProductImages = getTotalProductImages();
            const totalSharedImages = uploadedImages.value.length;
            const totalImages = totalProductImages + totalSharedImages;
            
            const imageText = totalImages > 0 ? ` với ${totalImages} ảnh minh chứng` : '';
            const productText = productsToReturn.length > 1 ? ` cho ${productsToReturn.length} loại sản phẩm` : '';
            
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã tạo ${successful} yêu cầu trả hàng thành công${productText}${failed > 0 ? `, ${failed} yêu cầu thất bại` : ''}${imageText}`,
                life: 5000
            });

            resetReturnForm();
            showReturnForm.value = false;

            if (isFromDetailModal.value) {
                closeOrderDetailModal();
            } else {
                closeProductModal();
            }

            await loadOrders();
        } else {
            throw new Error('Không thể tạo yêu cầu trả hàng: ' + errors.join(', '));
        }
    } catch (error) {
        console.error('Error submitting return request:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.message || 'Có lỗi xảy ra khi gửi yêu cầu',
            life: 8000
        });
    } finally {
        isSubmitting.value = false;
    }
};

// ===== SỬA ĐỔI CÁC HÀM KIỂM TRA SỐ LƯỢNG =====
const getMaxReturnQuantity = (product) => {
    const purchased = product.soLuong || 0;
    const returned = getReturnedQuantity(product);
    // Backend không cho trả 100%, luôn phải giữ lại ít nhất 1 sản phẩm
    // Trừ khi đã có yêu cầu trả trước đó được duyệt
    const maxReturn = Math.max(0, purchased - returned);

    console.log(`Max return calculation for product ${product.chiTietSanPhamId}:`, {
        purchased,
        returned,
        maxReturn,
        note: 'Backend may restrict 100% returns'
    });

    return maxReturn;
};

const getMaxReturnQuantityDetail = (product) => {
    const purchased = product.soLuong || 0;
    const returned = getReturnedQuantityDetail(product);
    const maxReturn = Math.max(0, purchased - returned);

    console.log(`Max return detail calculation for product ${product.chiTietSanPhamId}:`, {
        purchased,
        returned,
        maxReturn,
        note: 'Backend may restrict 100% returns'
    });

    return maxReturn;
};

// ===== SỬA ĐỔI VALIDATION =====
const updateProductSelection = (product) => {
    const maxReturn = getMaxReturnQuantity(product);

    if (product.returnQuantity < 0) {
        product.returnQuantity = 0;
    }
    if (product.returnQuantity > maxReturn) {
        product.returnQuantity = maxReturn;

        toast.add({
            severity: 'warn',
            summary: 'Giới hạn số lượng',
            detail: `Sản phẩm "${product.tenSanPham}" chỉ có thể trả tối đa ${maxReturn} sản phẩm`,
            life: 3000
        });
    }

    // BỎ HẾT các warning về trả 100%
};

const updateProductSelectionDetail = (product) => {
    const maxReturn = getMaxReturnQuantityDetail(product);

    if (product.returnQuantity < 0) {
        product.returnQuantity = 0;
    }
    if (product.returnQuantity > maxReturn) {
        product.returnQuantity = maxReturn;

        toast.add({
            severity: 'warn',
            summary: 'Giới hạn số lượng',
            detail: `Sản phẩm "${product.tenSanPham}" chỉ có thể trả tối đa ${maxReturn} sản phẩm`,
            life: 3000
        });
    }

    // BỎ HẾT các warning về trả 100%
};

// ===== SỬA ĐỔI CALCULATION FUNCTIONS =====
const getReturnedQuantity = (product) => {
    // Tính tất cả yêu cầu trả hàng không bị từ chối/hủy để khớp logic backend
    const returned = existingReturns.value
        .filter((r) => {
            const sameProduct = r.chiTietSanPhamId === product.chiTietSanPhamId;
            const status = r.trangThaiHoaDon || r.trangThai;
            // Các trạng thái KHÔNG được tính vào tổng (đã bị từ chối/hủy)
            const excludedStatuses = ['REJECTED', 'CANCELLED', 'DENIED', 'DA_HUY', 'HUY'];
            const isCountable = !excludedStatuses.includes(status);

            console.log(`Return check for product ${product.chiTietSanPhamId}:`, {
                returnId: r.id,
                sameProduct,
                status,
                isCountable,
                quantity: r.soLuong
            });

            return sameProduct && isCountable;
        })
        .reduce((sum, r) => sum + (r.soLuong || 0), 0);

    console.log(`Total COUNTABLE returned for product ${product.chiTietSanPhamId}: ${returned}`);
    return returned;
};

const getReturnedQuantityDetail = (product) => {
    // Tính tất cả yêu cầu trả hàng không bị từ chối/hủy để khớp logic backend
    const returned = existingReturnsDetail.value
        .filter((r) => {
            const sameProduct = r.chiTietSanPhamId === product.chiTietSanPhamId;
            const status = r.trangThaiHoaDon || r.trangThai;
            const excludedStatuses = ['REJECTED', 'CANCELLED', 'DENIED', 'DA_HUY', 'HUY'];
            const isCountable = !excludedStatuses.includes(status);
            return sameProduct && isCountable;
        })
        .reduce((sum, r) => sum + (r.soLuong || 0), 0);

    console.log(`Total COUNTABLE returned for product detail ${product.chiTietSanPhamId}: ${returned}`);
    return returned;
};

// ===== ĐƠN GIẢN HÓA BUSINESS LOGIC =====
const canReturnProduct = (product) => {
    const totalReturned = getReturnedQuantity(product);
    return totalReturned < product.soLuong; // Đơn giản: chỉ check không vượt quá số đã mua
};

const canReturnProductDetail = (product) => {
    const totalReturned = getReturnedQuantityDetail(product);
    return totalReturned < product.soLuong; // Đơn giản: chỉ check không vượt quá số đã mua
};

const getProductReturnStatus = (product) => {
    const totalReturned = getReturnedQuantity(product);

    if (totalReturned >= product.soLuong) {
        // Kiểm tra có yêu cầu nào đang chờ xử lý không
        const pendingStatuses = ['CHO_XU_LY', 'PENDING', 'CHO_XAC_NHAN'];
        const hasPending = existingReturns.value.some(r => {
            const sameProduct = r.chiTietSanPhamId === product.chiTietSanPhamId;
            const status = r.trangThaiHoaDon || r.trangThai;
            return sameProduct && pendingStatuses.includes(status);
        });
        if (hasPending) {
            return { status: 'pending', message: 'Chờ xử lý', canReturn: false };
        }
        return { status: 'completed', message: 'Đã trả hết', canReturn: false };
    }

    return { status: 'available', message: 'Có thể trả', canReturn: true };
};

const getProductReturnStatusDetail = (product) => {
    const totalReturned = getReturnedQuantityDetail(product);

    if (totalReturned >= product.soLuong) {
        const pendingStatuses = ['CHO_XU_LY', 'PENDING', 'CHO_XAC_NHAN'];
        const hasPending = existingReturnsDetail.value.some(r => {
            const sameProduct = r.chiTietSanPhamId === product.chiTietSanPhamId;
            const status = r.trangThaiHoaDon || r.trangThai;
            return sameProduct && pendingStatuses.includes(status);
        });
        if (hasPending) {
            return { status: 'pending', message: 'Chờ xử lý', canReturn: false };
        }
        return { status: 'completed', message: 'Đã trả hết', canReturn: false };
    }

    return { status: 'available', message: 'Có thể trả', canReturn: true };
};

const triggerFileSelect = () => {
    if (fileInput.value) {
        fileInput.value.click();
    }
};

const handleImageUpload = (event) => {
    try {
        const files = Array.from(event.target.files || event.files || []);

        if (files.length === 0) return;

        // Kiểm tra số lượng file có vượt quá giới hạn không
        const currentMaxImages = maxImages.value;
        const currentImageCount = uploadedImages.value.length;
        const availableSlots = currentMaxImages - currentImageCount;

        if (files.length > availableSlots) {
            toast.add({
                severity: 'warn',
                summary: 'Cảnh báo',
                detail: `Chỉ có thể thêm ${availableSlots} ảnh nữa. Tổng số lượng sản phẩm trả: ${currentTotalReturnQuantity.value}`,
                life: 4000
            });
            return;
        }

        // Validate và thêm từng file
        const validFiles = [];
        for (const file of files) {
            if (validateImageFile(file)) {
                // Tạo preview URL cho file
                file.preview = URL.createObjectURL(file);
                validFiles.push(file);
            }
        }

        // Thêm các file hợp lệ vào danh sách
        uploadedImages.value.push(...validFiles);

        if (validFiles.length > 0) {
            console.log(`✅ Đã thêm ${validFiles.length} file hợp lệ`);
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã chọn ${validFiles.length} ảnh minh chứng`,
                life: 2000
            });
        }

        // Reset input để có thể chọn lại file nếu cần
        if (event.target) {
            event.target.value = '';
        }
    } catch (error) {
        console.error('❌ Lỗi xử lý upload ảnh:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi nghiêm trọng',
            detail: 'Có lỗi xảy ra khi xử lý ảnh: ' + error.message,
            life: 5000
        });
    }
};

const validateImageFile = (file) => {
    try {
        // Kiểm tra file có tồn tại không
        if (!file) {
            console.error('❌ File không tồn tại');
            return false;
        }

        // Kiểm tra loại file
        const allowedTypes = ['image/jpeg', 'image/jpg', 'image/png', 'image/gif', 'image/webp'];
        if (!allowedTypes.includes(file.type)) {
            console.error(`❌ Loại file không được hỗ trợ: ${file.type} cho file ${file.name}`);
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: `File "${file.name}" không phải là ảnh hợp lệ. Chỉ chấp nhận JPG, PNG, GIF, WebP`,
                life: 4000
            });
            return false;
        }

        // Kiểm tra kích thước (5MB)
        const maxSize = 5 * 1024 * 1024; // 5MB
        if (file.size > maxSize) {
            const fileSizeMB = (file.size / 1024 / 1024).toFixed(2);
            console.error(`❌ File quá lớn: ${fileSizeMB}MB cho file ${file.name}`);
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: `File "${file.name}" quá lớn (${fileSizeMB}MB). Kích thước tối đa là 5MB`,
                life: 4000
            });
            return false;
        }

        // Kiểm tra file có rỗng không
        if (file.size === 0) {
            console.error(`❌ File rỗng: ${file.name}`);
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: `File "${file.name}" bị rỗng hoặc hỏng`,
                life: 4000
            });
            return false;
        }

        console.log(`✅ File hợp lệ: ${file.name} (${file.type}, ${(file.size / 1024 / 1024).toFixed(2)}MB)`);
        return true;
    } catch (error) {
        console.error(`❌ Lỗi validate file ${file?.name || 'unknown'}:`, error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: `Lỗi kiểm tra file: ${error.message}`,
            life: 4000
        });
        return false;
    }
};

const removeImage = (index) => {
    const file = uploadedImages.value[index];

    // Cleanup object URL để tránh memory leak
    if (file && file.preview) {
        URL.revokeObjectURL(file.preview);
    }

    uploadedImages.value.splice(index, 1);
    toast.add({
        severity: 'info',
        summary: 'Đã xóa',
        detail: 'Đã xóa ảnh minh chứng',
        life: 2000
    });
};

const getImagePreview = (file) => {
    if (!file) return null;
    // Nếu đã có preview URL, ưu tiên dùng preview
    if (file.preview) {
        return file.preview;
    }
    // Nếu là File, tạo preview nếu chưa có
    if (file instanceof File) {
        if (!file.preview) {
            file.preview = URL.createObjectURL(file);
        }
        return file.preview;
    }
    // Nếu đã có URL sẵn
    if (typeof file === 'string') {
        return file;
    }
    return null;
};

const confirmSubmitReturn = () => {
    showConfirmSubmitModal.value = true;
};

const submitReturnRequestWithConfirm = async () => {
    showConfirmSubmitModal.value = false;
    await submitReturnRequest();
};

// ===== UTILITY FUNCTIONS =====
const createImageUrl = (imagePath) => {
    if (!imagePath) return null;
    if (imagePath.startsWith('http://') || imagePath.startsWith('https://')) {
        return imagePath;
    }
    return `${API_BASE_URL}/${imagePath.replace(/^\//, '')}`;
};

const getProductImage = (item) => {
    return item.hinhAnh || getPlaceholderImage(item);
};

const getPlaceholderImage = (item) => {
    const productName = item?.tenSanPham || 'Sản phẩm';
    // Escape HTML entities để tránh lỗi trong SVG
    const safeName = productName.substring(0, 10).replace(/[<>&"']/g, '');
    
    const svgContent = `<svg width="120" height="120" xmlns="http://www.w3.org/2000/svg">
<rect width="120" height="120" fill="#f3f4f6"/>
<text x="60" y="55" text-anchor="middle" dominant-baseline="middle" font-family="Arial" font-size="12" fill="#9ca3af">${safeName}</text>
<text x="60" y="75" text-anchor="middle" dominant-baseline="middle" font-family="Arial" font-size="10" fill="#9ca3af">No Image</text>
</svg>`;
    
    try {
        return `data:image/svg+xml;base64,${btoa(unescape(encodeURIComponent(svgContent)))}`;
    } catch (error) {
        console.error('Error creating placeholder image:', error);
        // Fallback to simple data URL
        return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svgContent)}`;
    }
};

const handleImageError = (event) => {
    event.target.src = getPlaceholderImage({ tenSanPham: 'Sản phẩm' });
};

const formatDate = (date) => {
    if (!date) return 'Chưa có';

    try {
        let parsedDate;

        if (typeof date === 'string') {
            if (date.includes('/') && date.includes(' ')) {
                const [datePart, timePart] = date.split(' ');
                const [day, month, year] = datePart.split('/');
                const [hour, minute, second] = timePart.split(':');

                const dateString = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}T${hour.padStart(2, '0')}:${minute.padStart(2, '0')}:${(second || '00').padStart(2, '0')}`;
                parsedDate = new Date(dateString);
                parsedDate.setTime(parsedDate.getTime() + 7 * 60 * 60 * 1000);
            } else {
                parsedDate = new Date(date);
                parsedDate.setTime(parsedDate.getTime() + 7 * 60 * 60 * 1000);
            }
        } else {
            parsedDate = new Date(date);
            parsedDate.setTime(parsedDate.getTime() + 7 * 60 * 60 * 1000);
        }

        if (isNaN(parsedDate.getTime())) {
            return 'Ngày không hợp lệ';
        }

        return parsedDate.toLocaleDateString('vi-VN', {
            year: 'numeric',
            month: '2-digit',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (error) {
        console.error('Error formatting date:', error, 'Input:', date);
        return 'Ngày không hợp lệ';
    }
};

const formatCurrency = (amount) => {
    if (!amount && amount !== 0) return '0₫';
    return new Intl.NumberFormat('vi-VN').format(amount) + '₫';
};

const handleApiError = (error) => {
    if (error.message.includes('hết hạn')) {
        toast.add({
            severity: 'error',
            summary: 'Phiên đăng nhập hết hạn',
            detail: 'Vui lòng đăng nhập lại',
            life: 5000
        });
        router.push('/login');
    } else {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.message || 'Có lỗi xảy ra',
            life: 3000
        });
    }
};

// ===== STATUS FUNCTIONS =====
const getStatusLabel = (status) => {
    const statusMap = {
        CHO_XAC_NHAN: 'Chờ xác nhận',
        PENDING: 'Chờ xác nhận',
        DA_XAC_NHAN: 'Đã xác nhận',
        CONFIRMED: 'Đã xác nhận',
        DANG_GIAO: 'Đang giao',
        SHIPPING: 'Đang giao',
        DA_GIAO: 'Đã giao',
        DELIVERED: 'Đã giao',
        HOAN_THANH: 'Hoàn thành',
        COMPLETED: 'Hoàn thành',
        DA_HUY: 'Đã hủy',
        CANCELLED: 'Đã hủy'
    };
    return statusMap[status] || status;
};

const getStatusSeverity = (status) => {
    const severityMap = {
        CHO_XAC_NHAN: 'warning',
        PENDING: 'warning',
        DA_XAC_NHAN: 'info',
        CONFIRMED: 'info',
        DANG_GIAO: null,
        SHIPPING: null,
        DA_GIAO: 'success',
        DELIVERED: 'success',
        HOAN_THANH: 'success',
        COMPLETED: 'success',
        DA_HUY: 'danger',
        CANCELLED: 'danger'
    };
    return severityMap[status] || 'secondary';
};

const getReturnStatusLabel = (status) => {
    const statusMap = {
        PENDING: 'Chờ xử lý',
        APPROVED: 'Đã chấp nhận',
        REJECTED: 'Đã từ chối'
    };
    return statusMap[status] || status;
};

const getReturnStatusSeverity = (status) => {
    const severityMap = {
        PENDING: 'warning',
        APPROVED: 'success',
        REJECTED: 'danger'
    };
    return severityMap[status] || 'secondary';
};

// ===== BUSINESS LOGIC =====

const getVoucherTotal = () => {
    if (!selectedOrderDetail.value) return 0;
    const od = selectedOrderDetail.value;
    if (od.tongTienVoucher) return Number(od.tongTienVoucher) || 0;
    if (od.tongTietKiemVoucher) return Number(od.tongTietKiemVoucher) || 0;
    // Tính từ tổng tiền hàng (giaBan) - tongThanhToan + phiVanChuyen
    const tongHang = orderDetailProducts.value.reduce((s, p) => s + (p.giaBan || 0) * (p.soLuong || 0), 0);
    const tongTT = Number(od.tongThanhToan || od.tongTien || 0);
    const phi = Number(od.phiVanChuyen || 0);
    const diff = tongHang + phi - tongTT;
    return diff > 0 ? diff : 0;
};

const getStatusBarColor = (status) => {
    const colors = {
        CHO_XAC_NHAN: 'linear-gradient(135deg, #f59e0b, #d97706)',
        DA_XAC_NHAN: 'linear-gradient(135deg, #3b82f6, #2563eb)',
        DANG_GIAO: 'linear-gradient(135deg, #8b5cf6, #7c3aed)',
        DA_GIAO: 'linear-gradient(135deg, #10b981, #059669)',
        HOAN_THANH: 'linear-gradient(135deg, #10b981, #059669)',
        COMPLETED: 'linear-gradient(135deg, #10b981, #059669)',
        DA_HUY: 'linear-gradient(135deg, #ef4444, #dc2626)',
        CANCELLED: 'linear-gradient(135deg, #ef4444, #dc2626)',
    };
    return colors[status] || 'linear-gradient(135deg, #6366f1, #4f46e5)';
};

const canReturnOrder = (order) => {
    if (!order) return false;
    const allowedStatuses = ['DA_GIAO', 'HOAN_THANH', 'COMPLETED', 'DELIVERED'];
    return allowedStatuses.includes(order.trangThaiHoaDon);
};

// Cho phép hủy đơn cho KH: khi Chờ xác nhận hoặc Đã xác nhận
const canCancelOrder = (order) => {
  if (!order) return false;
  const status = (order.trangThaiHoaDon || '').toString().toUpperCase();
  return ['CHO_XAC_NHAN', 'PENDING', 'CONFIRMED', 'DA_XAC_NHAN'].includes(status);
};

const getReturnNotice = (order) => {
    const statusMessages = {
        CHO_XAC_NHAN: 'Đơn hàng chờ xác nhận',
        PENDING: 'Đơn hàng chờ xác nhận',
        DA_XAC_NHAN: 'Đơn hàng chưa được giao', 
        CONFIRMED: 'Đơn hàng chưa được giao',
        DANG_GIAO: 'Đơn hàng đang được giao',
        SHIPPING: 'Đơn hàng đang được giao',
        DA_HUY: 'Đơn hàng đã bị hủy',
        CANCELLED: 'Đơn hàng đã bị hủy'
    };

    const orderDate = new Date(order.ngayTao);
    const currentDate = new Date();
    const diffDays = (currentDate - orderDate) / (1000 * 60 * 60 * 24);

    if (diffDays > 7 && ['DA_GIAO', 'HOAN_THANH', 'COMPLETED', 'DELIVERED'].includes(order.trangThaiHoaDon)) {
        return 'Đơn hàng đã quá 7 ngày, không thể trả';
    }
    return statusMessages[order.trangThaiHoaDon] || 'Không thể trả hàng';
};

const isProductSelected = (product) => {
    return product.returnQuantity > 0;
};

// ===== PRODUCT MANAGEMENT =====
const increaseQuantity = (product) => {
    if (product.returnQuantity < getMaxReturnQuantity(product)) {
        product.returnQuantity++;
        updateProductSelection(product);
    }
};

const decreaseQuantity = (product) => {
    if (product.returnQuantity > 0) {
        product.returnQuantity--;
        updateProductSelection(product);
    }
};

const increaseQuantityDetail = (product) => {
    if (product.returnQuantity < getMaxReturnQuantityDetail(product)) {
        product.returnQuantity++;
        updateProductSelectionDetail(product);
    }
};

const decreaseQuantityDetail = (product) => {
    if (product.returnQuantity > 0) {
        product.returnQuantity--;
        updateProductSelectionDetail(product);
    }
};

// ===== EVENT HANDLERS =====
const onSearch = () => {
    first.value = 0;
};

const onFilterChange = () => {
    first.value = 0;
};

const clearFilters = () => {
    searchKeyword.value = '';
    selectedStatus.value = null;
    selectedDate.value = null;
    first.value = 0;
};

const onPageChange = (event) => {
    first.value = event.first;
};

const viewOrderDetails = async (order) => {
    selectedOrderDetail.value = order;
    isFromDetailModal.value = true;
    showOrderDetailModal.value = true;
    await loadOrderDetail(order.id);
};

const selectOrderForReturn = async (order) => {
    selectedOrder.value = order;
    isFromDetailModal.value = false;
    showProductModal.value = true;
    await loadOrderProducts(order.id);
};

const proceedToReturnFormFromDetail = async () => {
    if (selectedProductsCountDetail.value === 0) {
        toast.add({
            severity: 'warn',
            summary: 'Cảnh báo',
            detail: 'Vui lòng chọn ít nhất một sản phẩm để trả',
            life: 3000
        });
        return;
    }

    selectedOrder.value = selectedOrderDetail.value;
    showReturnForm.value = true;
    showOrderDetailModal.value = false;
};

const closeProductModal = () => {
    showProductModal.value = false;
    selectedOrder.value = null;
    orderProducts.value = [];
    returnHistory.value = [];
    existingReturns.value = [];
};

const closeOrderDetailModal = () => {
    showOrderDetailModal.value = false;
    selectedOrderDetail.value = null;
    orderDetailProducts.value = [];
    existingReturnsDetail.value = [];
    orderDetailProducts.value.forEach((product) => {
        product.returnQuantity = 0;
    });
};

const proceedToReturnForm = () => {
    if (selectedProductsCount.value === 0) {
        toast.add({
            severity: 'warn',
            summary: 'Cảnh báo',
            detail: 'Vui lòng chọn ít nhất một sản phẩm để trả',
            life: 3000
        });
        return;
    }

    showReturnForm.value = true;
};

const closeReturnForm = () => {
    showReturnForm.value = false;
    resetReturnForm();
};

const goBackToProductSelection = () => {
    showReturnForm.value = false;
    if (isFromDetailModal.value) {
        showOrderDetailModal.value = true;
    } else {
        showProductModal.value = true;
    }
};

const resetReturnForm = () => {
    returnReason.value = '';
    customReason.value = '';
    additionalNote.value = '';
    refundMethod.value = 'original';
    uploadedImages.value = [];
    productImages.value = {};
    currentEditingProduct.value = null;
};

// ===== PRODUCT IMAGE MANAGEMENT =====
const getProductImages = (productId) => {
    return productImages.value[productId] || [];
};

const setProductImages = (productId, images) => {
    productImages.value[productId] = images;
};

const addProductImage = (productId, image) => {
    if (!productImages.value[productId]) {
        productImages.value[productId] = [];
    }
    productImages.value[productId].push(image);
};

const removeProductImage = (productId, imageIndex) => {
    if (productImages.value[productId]) {
        const removedImage = productImages.value[productId][imageIndex];
        if (removedImage && removedImage.preview) {
            URL.revokeObjectURL(removedImage.preview);
        }
        productImages.value[productId].splice(imageIndex, 1);
        
        if (productImages.value[productId].length === 0) {
            delete productImages.value[productId];
        }
    }
};

const getTotalProductImages = () => {
    return Object.values(productImages.value).reduce((total, images) => total + images.length, 0);
};

// ===== GROUP RETURNS BY PRODUCT =====
const groupReturnsByProduct = (returns) => {
    if (!returns || returns.length === 0) return [];

    const grouped = {};
    
    returns.forEach(returnItem => {
        const key = `${returnItem.chiTietSanPhamId}_${returnItem.hoaDonId}`;
        
        if (!grouped[key]) {
            // Tạo item gộp mới
            grouped[key] = {
                ...returnItem,
                soLuong: 0,
                originalReturns: [], // Lưu các yêu cầu gốc
                trangThaiList: [], // Lưu các trạng thái
                ngayTaoList: [], // Lưu các ngày tạo
                lyDoList: [], // Lưu các lý do
                anhMinhChungList: [] // Lưu các ảnh
            };
        }
        
        // Cộng dồn số lượng
        grouped[key].soLuong += returnItem.soLuong || 0;
        
        // Lưu thông tin chi tiết
        grouped[key].originalReturns.push(returnItem);
        grouped[key].trangThaiList.push(returnItem.trangThaiHoaDon);
        grouped[key].ngayTaoList.push(returnItem.ngayTao);
        
        if (returnItem.lyDo && !grouped[key].lyDoList.includes(returnItem.lyDo)) {
            grouped[key].lyDoList.push(returnItem.lyDo);
        }
        
        if (returnItem.duongDanAnh && !grouped[key].anhMinhChungList.includes(returnItem.duongDanAnh)) {
            grouped[key].anhMinhChungList.push(returnItem.duongDanAnh);
        }
        
        // Cập nhật trạng thái tổng hợp (ưu tiên: APPROVED > PENDING > REJECTED)
        const currentStatus = grouped[key].trangThaiHoaDon;
        const newStatus = returnItem.trangThaiHoaDon;
        
        if (!currentStatus || 
            (newStatus === 'APPROVED' && currentStatus !== 'APPROVED') ||
            (newStatus === 'PENDING' && currentStatus === 'REJECTED')) {
            grouped[key].trangThaiHoaDon = newStatus;
        }
        
        // Cập nhật ngày tạo mới nhất
        if (!grouped[key].ngayTao || new Date(returnItem.ngayTao) > new Date(grouped[key].ngayTao)) {
            grouped[key].ngayTao = returnItem.ngayTao;
        }
    });
    
    // Chuyển về array và sắp xếp theo ngày tạo
    return Object.values(grouped).sort((a, b) => new Date(b.ngayTao) - new Date(a.ngayTao));
};

// ===== HELPER FUNCTIONS FOR GROUPED RETURNS =====
const getGroupedStatusLabel = (groupedReturn) => {
    if (!groupedReturn.trangThaiList) return 'Không xác định';
    
    const statusCounts = {};
    groupedReturn.trangThaiList.forEach(status => {
        statusCounts[status] = (statusCounts[status] || 0) + 1;
    });
    
    const statusLabels = [];
    if (statusCounts.APPROVED) statusLabels.push(`${statusCounts.APPROVED} đã duyệt`);
    if (statusCounts.PENDING) statusLabels.push(`${statusCounts.PENDING} chờ xử lý`);
    if (statusCounts.REJECTED) statusLabels.push(`${statusCounts.REJECTED} từ chối`);
    
    return statusLabels.join(', ') || 'Không xác định';
};

const getGroupedStatusSeverity = (groupedReturn) => {
    const status = groupedReturn.trangThaiHoaDon;
    switch (status) {
        case 'APPROVED': return 'success';
        case 'PENDING': return 'warning';
        case 'REJECTED': return 'danger';
        default: return 'info';
    }
};

const getGroupedReasonText = (groupedReturn) => {
    if (!groupedReturn.lyDoList || groupedReturn.lyDoList.length === 0) return 'Không có lý do';
    if (groupedReturn.lyDoList.length === 1) return groupedReturn.lyDoList[0];
    return `${groupedReturn.lyDoList[0]} (+${groupedReturn.lyDoList.length - 1} lý do khác)`;
};

const getGroupedImageCount = (groupedReturn) => {
    return groupedReturn.anhMinhChungList ? groupedReturn.anhMinhChungList.length : 0;
};

const goBack = () => {
    router.back();
};

const viewReturnHistory = async (order) => {
    selectedOrder.value = order;
    isLoadingReturns.value = true;
    showReturnHistoryModal.value = true;

    try {
        await loadExistingReturns(order.id);
    } catch (error) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Không thể tải lịch sử trả hàng',
            life: 3000
        });
    } finally {
        isLoadingReturns.value = false;
    }
};

const viewReturnHistoryFromDetail = async () => {
    if (selectedOrderDetail.value) {
        closeOrderDetailModal();
        await viewReturnHistory(selectedOrderDetail.value);
    }
};

// ===== CANCEL ORDER (HỦY ĐƠN) =====
const cancelOrder = (order) => {
    if (!order) return;
    cancelOrderTarget.value = order;
    cancelOrderReason.value = '';
    showCancelOrderDialog.value = true;
};

const confirmCancelOrder = async () => {
    if (!cancelOrderReason.value || !cancelOrderReason.value.trim()) {
        toast.add({ severity: 'warn', summary: 'Cảnh báo', detail: 'Vui lòng nhập lý do hủy đơn', life: 3000 });
        return;
    }

    const order = cancelOrderTarget.value;
    const reason = cancelOrderReason.value.trim();
    showCancelOrderDialog.value = false;
    let lastError = null;

    // 1) Khách hàng: POST /hoa-don/{id}/cancel (không có body)
    try {
        const resCancel = await fetch(`${API_BASE_URL}/hoa-don/${order.id}/cancel`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (resCancel.ok) {
            const text = await resCancel.text();
            let data; try { data = JSON.parse(text); } catch { data = { success: true, data: null }; }

            let updatedOrder = data?.data || null;
            if (!updatedOrder) updatedOrder = { trangThaiHoaDon: 'CANCELLED' };

            const idx = orders.value.findIndex((o) => o.id === order.id);
            if (idx !== -1) orders.value[idx] = { ...orders.value[idx], ...updatedOrder };
            if (selectedOrder.value && selectedOrder.value.id === order.id) {
                selectedOrder.value = { ...selectedOrder.value, ...updatedOrder };
            }
            if (selectedOrderDetail.value && selectedOrderDetail.value.id === order.id) {
                selectedOrderDetail.value = { ...selectedOrderDetail.value, ...updatedOrder };
            }

            toast.add({ severity: 'success', summary: 'Thành công', detail: 'Đã hủy đơn hàng thành công', life: 3000 });
            return;
        } else if (resCancel.status === 403) {
            lastError = new Error('Không có quyền truy cập tài nguyên này');
            // Không thử tiếp nếu backend rõ ràng cấm quyền
            console.error('Cancel by customer forbidden (403)');
            // Nhưng vẫn thử admin endpoint như fallback nếu tài khoản là admin đăng nhập ở giao diện KH
        } else {
            const txt = await resCancel.text();
            lastError = new Error(txt || `HTTP ${resCancel.status}`);
        }
    } catch (e) {
        lastError = e;
    }

    // 2) Fallback: PUT /hoa-don/{id}/huy (thường cho admin/nhân viên) với body {lyDo}
    try {
        const resHuy = await fetch(`${API_BASE_URL}/hoa-don/${order.id}/huy`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify({ lyDo: reason })
        });
        const txt = await resHuy.text();
        if (!resHuy.ok) {
            if (resHuy.status === 403) {
                lastError = new Error('Không có quyền truy cập tài nguyên này');
            } else {
                lastError = new Error(txt || `HTTP ${resHuy.status}`);
            }
        } else {
            let data; try { data = JSON.parse(txt); } catch { data = { success: true, data: null }; }
            let updatedOrder = data?.data || null;
            if (!updatedOrder) updatedOrder = { trangThaiHoaDon: 'CANCELLED' };

            const idx = orders.value.findIndex((o) => o.id === order.id);
            if (idx !== -1) orders.value[idx] = { ...orders.value[idx], ...updatedOrder };
            if (selectedOrder.value && selectedOrder.value.id === order.id) {
                selectedOrder.value = { ...selectedOrder.value, ...updatedOrder };
            }
            if (selectedOrderDetail.value && selectedOrderDetail.value.id === order.id) {
                selectedOrderDetail.value = { ...selectedOrderDetail.value, ...updatedOrder };
            }

            toast.add({ severity: 'success', summary: 'Thành công', detail: 'Đã hủy đơn hàng thành công', life: 3000 });
            return;
        }
    } catch (e) {
        lastError = e;
    }

    console.error('Error cancelling order:', lastError);
    toast.add({
        severity: 'error',
        summary: 'Lỗi',
        detail: `Không thể hủy đơn hàng: ${lastError?.message || 'Lỗi không xác định'}`,
        life: 4000
    });
};

const closeCancelOrderDialog = () => {
    showCancelOrderDialog.value = false;
    cancelOrderReason.value = '';
    cancelOrderTarget.value = null;
};

const closeReturnHistoryModal = () => {
    showReturnHistoryModal.value = false;
    selectedOrder.value = null;
    returnHistory.value = [];
};

// ===== EVIDENCE VIEWER FUNCTIONS =====
const viewEvidenceImage = (imageUrl, returnItem) => {
    selectedEvidenceImage.value = createImageUrl(imageUrl);
    selectedEvidenceProduct.value = returnItem;
    showEvidenceViewer.value = true;
};

const closeEvidenceViewer = () => {
    showEvidenceViewer.value = false;
    selectedEvidenceImage.value = null;
    selectedEvidenceProduct.value = null;
};

// ===== RETURN HISTORY STATISTICS =====
const getTotalRefundAmount = () => {
    return returnHistory.value.reduce((total, item) => total + (item.tienHoan || 0), 0);
};

const getPendingReturnsCount = () => {
    return returnHistory.value.filter(item => item.trangThaiHoaDon === 'PENDING').length;
};

const getApprovedReturnsCount = () => {
    return returnHistory.value.filter(item => item.trangThaiHoaDon === 'APPROVED').length;
};

const getRejectedReturnsCount = () => {
    return returnHistory.value.filter(item => item.trangThaiHoaDon === 'REJECTED').length;
};

// Tổng số lượng sản phẩm trả (từng bản ghi riêng biệt)
const getTotalReturnQuantity = () => {
    return returnHistory.value.reduce((total, item) => total + (item.soLuong || 0), 0);
};

// ===== EXPORT FUNCTION =====
const exportReturnHistory = () => {
    try {
        const headers = ['STT', 'Mã yêu cầu', 'Sản phẩm', 'Số lượng', 'Tiền hoàn', 'Lý do', 'Trạng thái', 'Ngày tạo'];
        const csvData = returnHistory.value.map((item, index) => [
            index + 1,
            item.maChiTietTraHang,
            item.tenSanPham,
            item.soLuong,
            item.tienHoan || 0,
            item.lyDo || 'Không có',
            getReturnStatusLabel(item.trangThaiHoaDon),
            formatDate(item.ngayTaoTraHang)
        ]);

        const csvContent = [
            headers.join(','),
            ...csvData.map(row => row.map(field => `"${field}"`).join(','))
        ].join('\n');

        const BOM = '\uFEFF';
        const blob = new Blob([BOM + csvContent], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        const url = URL.createObjectURL(blob);

        const now = new Date();
        const dateStr = now.toISOString().split('T')[0];
        const filename = `LichSu_TraHang_${selectedOrder.value?.maHoaDon}_${dateStr}.csv`;

        link.setAttribute('href', url);
        link.setAttribute('download', filename);
        link.style.visibility = 'hidden';
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);

        toast.add({
            severity: 'success',
            summary: 'Xuất báo cáo thành công',
            detail: `Đã xuất lịch sử trả hàng của đơn ${selectedOrder.value?.maHoaDon}`,
            life: 3000
        });
    } catch (error) {
        console.error('Error exporting return history:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi xuất báo cáo',
            detail: 'Có lỗi xảy ra khi xuất file',
            life: 3000
        });
    }
};

// ===== DEBUG FUNCTION =====
const debugReturnLogic = (product) => {
    console.group(`🔍 Debug Return Logic: ${product.tenSanPham}`);
    console.log('Product info:', {
        id: product.chiTietSanPhamId,
        purchased: product.soLuong,
        currentReturnQuantity: product.returnQuantity
    });

    const approvedReturned = getReturnedQuantity(product);
    const maxCanReturn = product.soLuong - approvedReturned;

    console.log('Return calculation:', {
        approvedReturned,
        maxCanReturn,
        canReturnAll: maxCanReturn === product.soLuong,
        isValid: product.returnQuantity <= maxCanReturn
    });

    console.groupEnd();
};

// ===== CONSTANTS =====
const statusOptions = [
    { label: 'Tất cả trạng thái', value: null },
    { label: 'Chờ xác nhận', value: 'CHO_XAC_NHAN' },
    { label: 'Đã xác nhận', value: 'DA_XAC_NHAN' },
    { label: 'Đang giao', value: 'DANG_GIAO' },
    { label: 'Đã giao', value: 'DA_GIAO' },
    { label: 'Hoàn thành', value: 'HOAN_THANH' },
    { label: 'Đã hủy', value: 'DA_HUY' }
];

const returnReasons = [
    { label: 'Sản phẩm bị lỗi', value: 'Sản phẩm bị lỗi' },
    { label: 'Không đúng mô tả', value: 'Không đúng mô tả' },
    { label: 'Không vừa size', value: 'Không vừa size' },
    { label: 'Không ưng ý', value: 'Không ưng ý' },
    { label: 'Giao nhầm sản phẩm', value: 'Giao nhầm sản phẩm' },
    { label: 'Sản phẩm bị hư hỏng trong vận chuyển', value: 'Sản phẩm bị hư hỏng trong vận chuyển' },
    { label: 'Thay đổi ý định', value: 'Thay đổi ý định' },
    { label: 'Khác', value: 'Khác' }
];

// ===== LIFECYCLE =====
onMounted(() => {
    loadOrders();
});
</script>
<template>
    <div class="customer-order-return-page">
        <Toast />

        <!-- Header Section -->
        <div class="rg-page-header">
            <div class="rg-header-content">
                <div class="rg-header-left">
                    <div class="rg-header-icon">
                        <i class="pi pi-shopping-bag"></i>
                    </div>
                    <div>
                        <h1 class="rg-page-title">Đơn hàng của tôi</h1>
                        <p class="rg-page-subtitle">Chọn đơn hàng và sản phẩm bạn muốn xem</p>
                    </div>
                </div>
                <Button @click="goBack" outlined class="rg-back-btn">
                    <i class="pi pi-arrow-left mr-2"></i>
                    Quay lại
                </Button>
            </div>
        </div>

        <!-- Loading State -->
        <div v-if="isLoading" class="loading-container">
            <ProgressSpinner style="width: 50px; height: 50px" />
            <p class="loading-text">Đang tải danh sách đơn hàng...</p>
        </div>

        <!-- Main Content -->
        <div v-else class="main-content">
            <!-- Filter Section -->
            <div class="rg-filter-bar">
                <div class="rg-search-wrapper">
                    <i class="pi pi-search rg-search-icon"></i>
                    <InputText v-model="searchKeyword" placeholder="Tìm kiếm mã đơn hàng, tên khách hàng..." class="rg-search-input" @input="onSearch" />
                </div>
                <div class="rg-filter-actions">
                    <Dropdown v-model="selectedStatus" :options="statusOptions" optionLabel="label" optionValue="value" placeholder="Trạng thái" class="rg-status-dropdown" @change="onFilterChange" />
                    <Button @click="clearFilters" outlined severity="secondary" size="small" class="rg-clear-btn">
                        <i class="pi pi-filter-slash mr-1"></i>
                        Xóa bộ lọc
                    </Button>
                </div>
            </div>

            <!-- Orders List -->
            <div class="orders-container">
                <!-- Empty State -->
                <div v-if="filteredOrders.length === 0" class="empty-state">
                    <i class="pi pi-inbox empty-icon"></i>
                    <h3 class="empty-title">Không tìm thấy đơn hàng</h3>
                    <p class="empty-text">
                        {{ searchKeyword || selectedStatus || selectedDate ? 'Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm' : 'Bạn chưa có đơn hàng nào có thể trả hàng' }}
                    </p>
                </div>

                <!-- Orders Grid -->
                <div v-else class="rg-orders-list">
                    <div v-for="order in paginatedOrders" :key="order.id" class="rg-order-card" :class="{ 'rg-returnable': canReturnOrder(order) }">
                        <div class="rg-order-top">
                            <div class="rg-order-id">
                                <span class="rg-order-code">{{ order.maHoaDon }}</span>
                                <span class="rg-order-date">{{ formatDate(order.ngayTao) }}</span>
                            </div>
                            <Tag :value="getStatusLabel(order.trangThaiHoaDon)" :severity="getStatusSeverity(order.trangThaiHoaDon)" />
                        </div>

                        <div class="rg-order-body">
                            <div v-if="order.tenKhachHang" class="rg-customer">
                                <i class="pi pi-user"></i>
                                <span>{{ order.tenKhachHang }}</span>
                            </div>
                            <div class="rg-order-stats">
                                <div class="rg-order-stat">
                                    <span class="rg-stat-label">Thành tiền</span>
                                    <span class="rg-stat-value rg-stat-price">{{ formatCurrency(order.tongThanhToan || order.tongTien) }}</span>
                                </div>
                                <div v-if="order.soLuongSanPham" class="rg-order-stat">
                                    <span class="rg-stat-label">Số sản phẩm</span>
                                    <span class="rg-stat-value">{{ order.soLuongSanPham }}</span>
                                </div>
                            </div>
                        </div>

                        <div class="rg-order-notice" :class="canReturnOrder(order) ? 'rg-notice-ok' : 'rg-notice-warn'">
                            <i :class="canReturnOrder(order) ? 'pi pi-check-circle' : 'pi pi-info-circle'"></i>
                            <span>{{ canReturnOrder(order) ? 'Có thể tạo yêu cầu trả hàng' : getReturnNotice(order) }}</span>
                        </div>

                        <div class="rg-order-actions">
                            <Button @click="viewOrderDetails(order)" outlined size="small" class="rg-act-btn">
                                <i class="pi pi-eye mr-1"></i>
                                Chi tiết
                            </Button>
                            <!-- <Button @click="viewReturnHistory(order)" outlined severity="info" size="small" class="rg-act-btn">
                                <i class="pi pi-history mr-1"></i>
                                Lịch sử trả
                            </Button> -->
                            <Button v-if="canCancelOrder(order)" @click="cancelOrder(order)" outlined severity="danger" size="small" class="rg-act-btn">
                                <i class="pi pi-times mr-1"></i>
                                Hủy đơn
                            </Button>
                            <Button v-if="canReturnOrder(order)" @click="selectOrderForReturn(order)" severity="warning" size="small" class="rg-act-btn rg-act-return">
                                <i class="pi pi-undo mr-1"></i>
                                Trả hàng
                            </Button>
                        </div>
                    </div>
                </div>

                <!-- Pagination -->
                <div v-if="filteredOrders.length > itemsPerPage" class="pagination-container">
                    <Paginator
                        :first="first"
                        :rows="itemsPerPage"
                        :totalRecords="filteredOrders.length"
                        :rowsPerPageOptions="[6, 12, 24]"
                        @page="onPageChange"
                        template="FirstPageLink PrevPageLink PageLinks NextPageLink LastPageLink RowsPerPageDropdown"
                    />
                </div>
            </div>
        </div>

        <!-- Order Detail Modal -->
        <Dialog v-model:visible="showOrderDetailModal" modal :style="{ width: '95vw', maxWidth: '780px' }" :maximizable="true" class="od-modal">
            <template #header>
                <div class="od-header">
                    <div class="od-header-icon">
                        <i class="pi pi-file-text"></i>
                    </div>
                    <div class="od-header-text">
                        <span class="od-header-title">Chi tiết đơn hàng</span>
                        <span class="od-header-code">{{ selectedOrderDetail?.maHoaDon }}</span>
                    </div>
                </div>
            </template>

            <div class="od-body">
                <!-- Loading State -->
                <div v-if="isLoadingOrderDetail" class="od-loading">
                    <ProgressSpinner style="width: 40px; height: 40px" />
                    <p>Đang tải chi tiết đơn hàng...</p>
                </div>

                <!-- Order Detail Info -->
                <div v-else-if="selectedOrderDetail" class="od-content">

                    <!-- ===== TRẠNG THÁI ĐƠN HÀNG ===== -->
                    <div class="od-status-bar" :style="{ background: getStatusBarColor(selectedOrderDetail.trangThaiHoaDon) }">
                        <div class="od-status-bar-inner">
                            <i class="pi pi-check-circle"></i>
                            <span>{{ getStatusLabel(selectedOrderDetail.trangThaiHoaDon) }}</span>
                        </div>
                        <span class="od-status-date">{{ formatDate(selectedOrderDetail.ngayTao) }}</span>
                    </div>

                    <!-- ===== THÔNG TIN GIAO HÀNG ===== -->
                    <div class="od-section od-shipping-section">
                        <div class="od-section-title">
                            <i class="pi pi-map-marker"></i>
                            <span>Thông tin giao hàng</span>
                        </div>
                        <div class="od-shipping-info">
                            <div class="od-shipping-row">
                                <i class="pi pi-user"></i>
                                <strong>{{ selectedOrderDetail.tenKhachHang || selectedOrderDetail.tenNguoiDung || 'Khách lẻ' }}</strong>
                                <span v-if="selectedOrderDetail.sdt" class="od-phone-tag">
                                    <i class="pi pi-phone"></i>
                                    {{ selectedOrderDetail.sdt }}
                                </span>
                            </div>
                            <div v-if="selectedOrderDetail.email" class="od-shipping-row">
                                <i class="pi pi-envelope"></i>
                                <span>{{ selectedOrderDetail.email }}</span>
                            </div>
                            <div v-if="selectedOrderDetail.diaChi" class="od-shipping-row">
                                <i class="pi pi-home"></i>
                                <span>{{ selectedOrderDetail.diaChi }}</span>
                            </div>
                            <div v-if="selectedOrderDetail.phuongThucThanhToan" class="od-shipping-row">
                                <i class="pi pi-credit-card"></i>
                                <span>{{ selectedOrderDetail.phuongThucThanhToan }}</span>
                            </div>
                        </div>
                    </div>

                    <!-- ===== DANH SÁCH SẢN PHẨM ===== -->
                    <div class="od-section">
                        <div class="od-section-title">
                            <i class="pi pi-shopping-bag"></i>
                            <span>Sản phẩm ({{ orderDetailProducts.length }})</span>
                        </div>

                        <div v-if="orderDetailProducts.length > 0" class="od-products-compact">
                            <div v-for="(product, index) in orderDetailProducts" :key="product.chiTietSanPhamId || product.id" class="od-product-row">
                                <div class="od-product-img-sm">
                                    <img :src="getProductImage(product)" :alt="product.tenSanPham" @error="handleImageError" />
                                </div>
                                <div class="od-product-detail">
                                    <div class="od-product-name-row">
                                        <span class="od-product-name-text">{{ product.tenSanPham }}</span>
                                    </div>
                                    <div class="od-product-variant">
                                        <Tag v-if="product.mauSac && product.mauSac !== 'N/A'" :value="product.mauSac" severity="info" size="small" />
                                        <Tag v-if="product.kichThuoc && product.kichThuoc !== 'N/A'" :value="product.kichThuoc" severity="success" size="small" />
                                    </div>
                                    <div class="od-product-price-row">
                                        <div class="od-product-prices">
                                            <span class="od-price-current">{{ formatCurrency(product.giaBan) }}</span>
                                            <span v-if="product.giaGoc && product.giaGoc > product.giaBan" class="od-price-original">{{ formatCurrency(product.giaGoc) }}</span>
                                            <span v-if="product.giaGoc && product.giaGoc > product.giaBan" class="od-price-discount">-{{ Math.round((1 - product.giaBan / product.giaGoc) * 100) }}%</span>
                                        </div>
                                        <span class="od-product-qty">x{{ product.soLuong }}</span>
                                    </div>
                                </div>
                                <div class="od-product-line-total">
                                    {{ formatCurrency(product.giaBan * product.soLuong) }}
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- ===== THÔNG TIN HOÀN TRẢ ===== -->
                    <div v-if="orderDetailProducts.some(p => getReturnedQuantityDetail(p) > 0)" class="od-section od-return-info-section">
                        <div class="od-section-title">
                            <i class="pi pi-replay"></i>
                            <span>Thông tin hoàn trả</span>
                        </div>
                        <div class="od-return-summary-list">
                            <div v-for="product in orderDetailProducts.filter(p => getReturnedQuantityDetail(p) > 0)" :key="'ret-' + product.chiTietSanPhamId" class="od-return-item">
                                <span class="od-return-item-name">{{ product.tenSanPham }} ({{ product.mauSac }}/{{ product.kichThuoc }})</span>
                                <div class="od-return-item-stats">
                                    <Tag :value="'Đã trả: ' + getReturnedQuantityDetail(product)" severity="danger" size="small" />
                                    <Tag v-if="getMaxReturnQuantityDetail(product) > 0" :value="'Có thể trả: ' + getMaxReturnQuantityDetail(product)" severity="success" size="small" />
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- ===== TỔNG THANH TOÁN (RECEIPT STYLE) ===== -->
                    <div class="od-section od-payment-section">
                        <div class="od-section-title">
                            <i class="pi pi-calculator"></i>
                            <span>Chi tiết thanh toán</span>
                        </div>
                        <div class="od-payment-rows">
                            <div class="od-payment-row">
                                <span>Tổng tiền hàng ({{ orderDetailProducts.reduce((s, p) => s + (p.soLuong || 0), 0) }} sản phẩm)</span>
                                <span>{{ formatCurrency(orderDetailProducts.reduce((s, p) => s + (p.giaGoc || p.giaBan || 0) * (p.soLuong || 0), 0)) }}</span>
                            </div>
                            <div v-if="orderDetailProducts.some(p => p.giaGoc && p.giaGoc > p.giaBan)" class="od-payment-row od-payment-discount">
                                <span>Giảm giá sản phẩm</span>
                                <span>-{{ formatCurrency(orderDetailProducts.reduce((s, p) => s + ((p.giaGoc || p.giaBan) - p.giaBan) * (p.soLuong || 0), 0)) }}</span>
                            </div>
                            <div v-if="getVoucherTotal() > 0" class="od-payment-row od-payment-discount">
                                <span>
                                    <i class="pi pi-ticket" style="font-size: 0.8rem; margin-right: 4px;"></i>
                                    Voucher giảm giá
                                </span>
                                <span>-{{ formatCurrency(getVoucherTotal()) }}</span>
                            </div>
                            <div class="od-payment-row">
                                <span>
                                    <i class="pi pi-car" style="font-size: 0.8rem; margin-right: 4px;"></i>
                                    Phí vận chuyển
                                </span>
                                <span>{{ formatCurrency(selectedOrderDetail.phiVanChuyen || 0) }}</span>
                            </div>
                            <div class="od-payment-row od-payment-total">
                                <strong>Thành tiền</strong>
                                <strong class="od-price">{{ formatCurrency(selectedOrderDetail.tongThanhToan || selectedOrderDetail.tongTien) }}</strong>
                            </div>
                        </div>
                    </div>

                    <!-- ===== GHI CHÚ ===== -->
                    <div v-if="selectedOrderDetail.ghiChu" class="od-section">
                        <div class="od-section-title">
                            <i class="pi pi-pencil"></i>
                            <span>Ghi chú</span>
                        </div>
                        <p style="margin: 0; color: #666; font-size: 0.9rem;">{{ selectedOrderDetail.ghiChu }}</p>
                    </div>
                </div>
            </div>

            <template #footer>
                <div class="od-footer">
                    <Button @click="closeOrderDetailModal" outlined severity="secondary" class="od-footer-btn">
                        <i class="pi pi-times mr-2"></i>
                        Đóng
                    </Button>
                </div>
            </template>
        </Dialog>

        <!-- Product Selection Modal -->
        <!-- Product Selection Modal (Redesigned) -->
        <Dialog v-model:visible="showProductModal" modal :style="{ width: '95vw', maxWidth: '680px' }" :maximizable="true" class="ps-modal">
            <template #header>
                <div class="ps-header">
                    <div class="ps-header-icon"><i class="pi pi-shopping-cart"></i></div>
                    <div class="ps-header-text">
                        <span class="ps-header-title">Chọn sản phẩm trả hàng</span>
                        <span class="ps-header-code">{{ selectedOrder?.maHoaDon }}</span>
                    </div>
                </div>
            </template>

            <div class="ps-body">
                <!-- Loading Products -->
                <div v-if="isLoadingProducts" class="od-loading">
                    <ProgressSpinner style="width: 40px; height: 40px" />
                    <p>Đang tải danh sách sản phẩm...</p>
                </div>

                <!-- Products List -->
                <div v-else-if="orderProducts.length > 0">
                    <div class="ps-title-row">
                        <h4 class="ps-title">Chọn sản phẩm muốn trả</h4>
                        <span class="ps-count-badge">{{ returnableProducts.length }}/{{ orderProducts.length }} có thể trả</span>
                    </div>

                    <div class="ps-products-list">
                        <div
                            v-for="product in orderProducts"
                            :key="product.chiTietSanPhamId || product.id"
                            class="ps-product-card"
                            :class="{
                                'ps-returnable': canReturnProduct(product),
                                'ps-selected': isProductSelected(product),
                                'ps-disabled': !canReturnProduct(product)
                            }"
                        >
                            <!-- Product row: image + info -->
                            <div class="ps-product-row">
                                <div class="ps-product-img-wrap">
                                    <img :src="getProductImage(product)" :alt="product.tenSanPham" @error="handleImageError" />
                                    <div v-if="isProductSelected(product)" class="ps-check-badge"><i class="pi pi-check"></i></div>
                                </div>
                                <div class="ps-product-detail">
                                    <h5 class="ps-product-name">{{ product.tenSanPham }}</h5>
                                    <div class="ps-product-tags">
                                        <Tag v-if="product.mauSac" :value="product.mauSac" severity="info" size="small" />
                                        <Tag v-if="product.kichThuoc" :value="product.kichThuoc" severity="success" size="small" />
                                    </div>
                                    <span class="ps-product-price">
                                        {{ formatCurrency(product.donGiaHoanTra || product.giaBan) }}
                                        <small v-if="product.donGiaHoanTra && product.donGiaHoanTra < product.giaBan" style="text-decoration: line-through; color: #999; margin-left: 4px;">{{ formatCurrency(product.giaBan) }}</small>
                                    </span>
                                </div>
                            </div>

                            <!-- Stats -->
                            <div class="ps-product-stats">
                                <div class="ps-pstat"><span class="ps-pstat-label">Đã mua</span><strong class="ps-pstat-val ps-blue">{{ product.soLuong }}</strong></div>
                                <div class="ps-pstat"><span class="ps-pstat-label">Có thể trả</span><strong class="ps-pstat-val ps-green">{{ getMaxReturnQuantity(product) }}</strong></div>
                            </div>

                            <!-- Controls or Status -->
                            <div v-if="canReturnProduct(product)" class="ps-controls">
                                <div class="ps-qty-row">
                                    <label>Số lượng trả:</label>
                                    <div class="ps-qty-group">
                                        <Button @click="decreaseQuantity(product)" :disabled="product.returnQuantity <= 0" outlined size="small" severity="secondary" class="od-qty-btn"><i class="pi pi-minus"></i></Button>
                                        <InputNumber v-model="product.returnQuantity" :min="0" :max="getMaxReturnQuantity(product)" @input="updateProductSelection(product)" class="od-qty-input" :useGrouping="false" />
                                        <Button @click="increaseQuantity(product)" :disabled="product.returnQuantity >= getMaxReturnQuantity(product)" outlined size="small" severity="secondary" class="od-qty-btn"><i class="pi pi-plus"></i></Button>
                                    </div>
                                </div>
                                <div v-if="isProductSelected(product)" class="ps-refund-line">
                                    <i class="pi pi-arrow-circle-left"></i>
                                    <span>Tiền hoàn: <strong>{{ formatCurrency((product.donGiaHoanTra || product.giaBan) * product.returnQuantity) }}</strong></span>
                                </div>
                            </div>
                            <div v-else class="od-status-badge" :class="getProductReturnStatus(product).status">
                                <i v-if="getProductReturnStatus(product).status === 'pending'" class="pi pi-clock"></i>
                                <i v-else-if="getProductReturnStatus(product).status === 'completed'" class="pi pi-times-circle"></i>
                                <i v-else class="pi pi-check-circle"></i>
                                {{ getProductReturnStatus(product).message }}
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <template #footer>
                <div class="ps-footer">
                    <div class="ps-footer-stats">
                        <i class="pi pi-shopping-bag"></i>
                        <span>{{ selectedProductsCount }} sản phẩm</span>
                        <span v-if="totalReturnAmount > 0" class="ps-footer-refund">{{ formatCurrency(totalReturnAmount) }}</span>
                    </div>
                    <div class="ps-footer-actions">
                        <Button @click="closeProductModal" outlined severity="secondary" class="od-footer-btn">
                            <i class="pi pi-times mr-2"></i>Hủy
                        </Button>
                        <Button @click="proceedToReturnForm" severity="warning" :disabled="selectedProductsCount === 0" class="ps-continue-btn">
                            <i class="pi pi-arrow-right mr-2"></i>Tiếp tục ({{ selectedProductsCount }})
                        </Button>
                    </div>
                </div>
            </template>
        </Dialog>

        <!-- Return Form Modal (Redesigned) -->
        <Dialog v-model:visible="showReturnForm" modal :style="{ width: '95vw', maxWidth: '700px' }" :maximizable="true" class="rf-modal">
            <template #header>
                <div class="ps-header">
                    <div class="ps-header-icon" style="background: linear-gradient(135deg, #f59e0b, #d97706);"><i class="pi pi-undo"></i></div>
                    <div class="ps-header-text">
                        <span class="ps-header-title">Tạo yêu cầu trả hàng</span>
                        <span class="ps-header-code">{{ selectedOrder?.maHoaDon }}</span>
                    </div>
                </div>
            </template>

            <div class="rf-body">
                <!-- Selected Products Summary -->
                <div class="rf-section">
                    <div class="rf-section-head">
                        <i class="pi pi-shopping-bag"></i>
                        <span>Sản phẩm trả hàng ({{ currentSelectedProducts.length }})</span>
                    </div>
                    <div class="rf-products">
                        <div v-for="product in currentSelectedProducts" :key="product.chiTietSanPhamId" class="rf-product-row">
                            <img :src="getProductImage(product)" :alt="product.tenSanPham" class="rf-product-img" @error="handleImageError" />
                            <div class="rf-product-info">
                                <span class="rf-product-name">{{ product.tenSanPham }}</span>
                                <div class="rf-product-meta">
                                    <Tag v-if="product.mauSac" :value="product.mauSac" severity="info" size="small" />
                                    <Tag v-if="product.kichThuoc" :value="product.kichThuoc" severity="success" size="small" />
                                </div>
                            </div>
                            <div class="rf-product-qty">
                                <span class="rf-qty-num">x{{ product.returnQuantity }}</span>
                                <span class="rf-qty-price">{{ formatCurrency((product.donGiaHoanTra || product.giaBan) * product.returnQuantity) }}</span>
                            </div>
                        </div>
                    </div>
                    <div class="rf-total-bar">
                        <span>Tổng tiền hoàn dự kiến</span>
                        <strong>{{ formatCurrency(currentTotalReturnAmount) }}</strong>
                    </div>
                </div>

                <!-- Return Reason Section -->
                <div class="rf-section">
                    <div class="rf-section-head">
                        <i class="pi pi-comment"></i>
                        <span>Lý do trả hàng <span class="rf-required">*</span></span>
                    </div>
                    <Dropdown v-model="returnReason" :options="returnReasons" optionLabel="label" optionValue="value" placeholder="Chọn lý do trả hàng" class="rf-dropdown" :class="{ 'p-invalid': !returnReason }" />
                    <div v-if="returnReason === 'Khác'" class="rf-custom-reason">
                        <label class="rf-label">Lý do cụ thể: <span class="rf-required">*</span></label>
                        <Textarea v-model="customReason" rows="3" placeholder="Vui lòng mô tả chi tiết lý do trả hàng..." class="rf-textarea" maxlength="500" />
                        <small class="rf-char-count">{{ customReason.length }}/500</small>
                    </div>
                </div>

                <!-- Image Upload Section -->
                <div class="rf-section">
                    <div class="rf-section-head">
                        <i class="pi pi-camera"></i>
                        <span>Ảnh minh chứng</span>
                        <small class="rf-section-hint">Tùy chọn - tối đa {{ maxImages }} ảnh</small>
                    </div>

                    <div class="main-upload-container">
                        <div class="upload-preview-container" :class="{ 'upload-disabled': uploadedImages.length >= maxImages }">
                            <div v-if="uploadedImages.length === 0" class="no-image-state">
                                <div class="upload-placeholder">
                                    <i class="pi pi-cloud-upload upload-icon"></i>
                                    <p class="upload-text">Chọn ảnh minh chứng</p>
                                    <p class="upload-subtext">JPG, PNG, GIF, WebP (tối đa 5MB/ảnh)</p>
                                </div>
                            </div>
                            <div v-else class="images-preview-grid">
                                <div v-for="(image, index) in uploadedImages" :key="index" class="preview-card">
                                    <div class="image-container">
                                        <img :src="getImagePreview(image)" :alt="`Ảnh minh chứng ${index + 1}`" class="main-preview-img" />
                                        <button @click="removeImage(index)" class="remove-image-btn" type="button"><i class="pi pi-times"></i></button>
                                    </div>
                                    <div class="image-details">
                                        <span class="image-filename">{{ image.name }}</span>
                                        <span class="image-size">{{ (image.size / 1024 / 1024).toFixed(2) }}MB</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div class="upload-actions">
                            <Button @click="triggerFileSelect" :disabled="uploadedImages.length >= maxImages || isUploadingImages" icon="pi pi-upload" :label="uploadedImages.length === 0 ? 'Chọn ảnh' : `Thêm ảnh (${uploadedImages.length}/${maxImages})`" class="select-file-btn" severity="secondary" />
                            <Button v-if="uploadedImages.length > 0" @click="uploadedImages.forEach((file, index) => removeImage(index)); uploadedImages = [];" icon="pi pi-trash" label="Xóa tất cả" class="remove-all-btn" severity="danger" />
                        </div>
                        <input ref="fileInput" type="file" accept="image/*" :multiple="true" @change="handleImageUpload" style="display: none" />
                    </div>

                    <!-- Upload Progress -->
                    <div v-if="isUploadingImages || Object.keys(uploadProgress).length > 0" class="upload-progress">
                        <div v-if="currentUploadingFile" class="current-upload">
                            <i class="pi pi-cloud-upload mr-2"></i>
                            <span>Đang upload: {{ currentUploadingFile }}</span>
                        </div>
                        <div v-for="(progress, key) in uploadProgress" :key="key" class="file-progress">
                            <div class="file-info">
                                <span class="file-name">{{ progress.fileName }}</span>
                                <span class="file-status" :class="progress.status">
                                    <i v-if="progress.status === 'uploading'" class="pi pi-spin pi-spinner mr-1"></i>
                                    <i v-else-if="progress.status === 'success'" class="pi pi-check mr-1"></i>
                                    <i v-else-if="progress.status === 'error'" class="pi pi-times mr-1"></i>
                                    {{ progress.status === 'uploading' ? 'Đang upload...' : progress.status === 'success' ? 'Thành công' : 'Thất bại' }}
                                </span>
                            </div>
                            <div v-if="progress.status === 'uploading'" class="progress-bar-container">
                                <ProgressBar :value="progress.progress" :showValue="false" style="height: 4px" />
                                <span class="progress-percent">{{ progress.progress }}%</span>
                            </div>
                            <div v-if="progress.status === 'error' && progress.error" class="error-message">
                                <i class="pi pi-exclamation-triangle mr-1"></i>
                                {{ progress.error }}
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Additional Note -->
                <div class="rf-section">
                    <div class="rf-section-head">
                        <i class="pi pi-pencil"></i>
                        <span>Ghi chú thêm</span>
                        <small class="rf-section-hint">Tùy chọn</small>
                    </div>
                    <Textarea v-model="additionalNote" rows="2" placeholder="Thêm ghi chú nếu cần..." class="rf-textarea" maxlength="300" />
                    <small class="rf-char-count">{{ additionalNote.length }}/300</small>
                </div>

                <!-- Policy Notice -->
                <div class="rf-notice">
                    <div class="rf-notice-head"><i class="pi pi-info-circle"></i> Lưu ý quan trọng</div>
                    <ul>
                        <li>Yêu cầu trả hàng sẽ được xem xét trong vòng 1-2 ngày làm việc</li>
                        <li>Sản phẩm cần giữ nguyên tình trạng ban đầu khi trả</li>
                        <li>Ảnh minh chứng giúp xử lý yêu cầu nhanh chóng hơn</li>
                        <li>Bạn sẽ nhận được thông báo qua email khi yêu cầu được duyệt</li>
                    </ul>
                </div>
            </div>

            <template #footer>
                <div class="rf-footer">
                    <Button @click="goBackToProductSelection" outlined severity="secondary" class="od-footer-btn">
                        <i class="pi pi-arrow-left mr-2"></i>Quay lại
                    </Button>
                    <div class="rf-footer-actions">
                        <Button @click="closeReturnForm" outlined severity="secondary" class="od-footer-btn">
                            <i class="pi pi-times mr-2"></i>Hủy
                        </Button>
                        <Button @click="confirmSubmitReturn" severity="warning" :loading="isSubmitting" :disabled="!canSubmitReturn" class="rf-submit-btn">
                            <i class="pi pi-send mr-2" v-if="!isSubmitting"></i>
                            {{ isSubmitting ? 'Đang gửi...' : 'Gửi yêu cầu trả hàng' }}
                        </Button>
                    </div>
                </div>
            </template>
        </Dialog>

        <!-- Confirm Submit Modal (Redesigned) -->
        <Dialog v-model:visible="showConfirmSubmitModal" modal :style="{ width: '95vw', maxWidth: '460px' }" class="cf-modal">
            <template #header>
                <div class="ps-header">
                    <div class="ps-header-icon" style="background: linear-gradient(135deg, #f59e0b, #ea580c);"><i class="pi pi-exclamation-triangle"></i></div>
                    <div class="ps-header-text">
                        <span class="ps-header-title">Xác nhận trả hàng</span>
                        <span class="ps-header-code">Kiểm tra thông tin trước khi gửi</span>
                    </div>
                </div>
            </template>

            <div class="cf-body">
                <div class="cf-items">
                    <div class="cf-row">
                        <span class="cf-label">Số sản phẩm</span>
                        <span class="cf-value">{{ currentSelectedProducts.length }} sản phẩm</span>
                    </div>
                    <div class="cf-row">
                        <span class="cf-label">Tổng số lượng</span>
                        <span class="cf-value">{{ currentTotalReturnQuantity }} cái</span>
                    </div>
                    <div class="cf-row cf-row-highlight">
                        <span class="cf-label">Tổng tiền hoàn</span>
                        <strong class="cf-value cf-price">{{ formatCurrency(currentTotalReturnAmount) }}</strong>
                    </div>
                    <div class="cf-row">
                        <span class="cf-label">Lý do</span>
                        <span class="cf-value cf-reason">{{ returnReason === 'Khác' ? customReason : returnReason }}</span>
                    </div>
                    <div v-if="uploadedImages.length > 0" class="cf-row">
                        <span class="cf-label">Ảnh minh chứng</span>
                        <span class="cf-value">{{ uploadedImages.length }} ảnh</span>
                    </div>
                </div>
                <div class="cf-warning">
                    <i class="pi pi-info-circle"></i>
                    <span>Sau khi gửi, bạn không thể chỉnh sửa yêu cầu này.</span>
                </div>
            </div>

            <template #footer>
                <div class="cf-footer">
                    <Button @click="showConfirmSubmitModal = false" outlined severity="secondary" class="od-footer-btn">
                        <i class="pi pi-times mr-2"></i>Hủy
                    </Button>
                    <Button @click="submitReturnRequestWithConfirm" severity="warning" class="ps-continue-btn">
                        <i class="pi pi-check mr-2"></i>Xác nhận gửi
                    </Button>
                </div>
            </template>
        </Dialog>

        <!-- Return History Modal -->
        <Dialog v-model:visible="showReturnHistoryModal" modal :style="{ width: '95vw', maxWidth: '720px' }" class="rh-modal">
            <template #header>
                <div class="rh-header">
                    <div class="rh-header-icon">
                        <i class="pi pi-history"></i>
                    </div>
                    <div class="rh-header-text">
                        <span class="rh-header-title">Lịch sử trả hàng</span>
                        <span class="rh-header-code">{{ selectedOrder?.maHoaDon }}</span>
                    </div>
                    <Badge v-if="returnHistory.length > 0" :value="returnHistory.length.toString()" severity="info" class="rh-header-badge" />
                </div>
            </template>

            <div class="rh-body">
                <div v-if="isLoadingReturns" class="rh-loading">
                    <ProgressSpinner style="width: 44px; height: 44px" strokeWidth="6" />
                    <p>Đang tải lịch sử...</p>
                </div>

                <div v-else-if="returnHistory.length === 0" class="rh-empty">
                    <i class="pi pi-inbox"></i>
                    <p>Chưa có yêu cầu trả hàng nào</p>
                </div>

                <template v-else>
                    <!-- Summary Banner -->
                    <div class="rh-summary">
                        <div class="rh-summary-item">
                            <span class="rh-summary-label">Tổng yêu cầu trả:</span>
                            <span class="rh-summary-value">{{ returnHistory.length }} yêu cầu</span>
                        </div>
                        <div class="rh-summary-divider"></div>
                        <div class="rh-summary-item">
                            <span class="rh-summary-label">Tổng số lượng:</span>
                            <span class="rh-summary-value">{{ getTotalReturnQuantity() }} sản phẩm</span>
                        </div>
                        <div class="rh-summary-divider"></div>
                        <div class="rh-summary-item">
                            <span class="rh-summary-label">Tổng tiền hoàn:</span>
                            <span class="rh-summary-value rh-price">{{ formatCurrency(getTotalRefundAmount()) }}</span>
                        </div>
                        <div class="rh-summary-divider"></div>
                        <div class="rh-summary-item">
                            <span class="rh-summary-label">Trạng thái:</span>
                            <div class="rh-status-tags">
                                <Tag v-if="getPendingReturnsCount() > 0" :value="`${getPendingReturnsCount()} chờ xử lý`" severity="warning" />
                                <Tag v-if="getApprovedReturnsCount() > 0" :value="`${getApprovedReturnsCount()} đã duyệt`" severity="success" />
                                <Tag v-if="getRejectedReturnsCount() > 0" :value="`${getRejectedReturnsCount()} từ chối`" severity="danger" />
                            </div>
                        </div>
                    </div>

                    <!-- Section Title -->
                    <div class="rh-section-title">
                        <i class="pi pi-list"></i>
                        <span>Chi tiết từng yêu cầu trả hàng ({{ returnHistory.length }} yêu cầu)</span>
                    </div>

                    <!-- Return Cards -->
                    <div class="rh-cards">
                        <div v-for="(returnItem, index) in returnHistory" :key="returnItem.id" class="rh-card">
                            <!-- Card Header -->
                            <div class="rh-card-header">
                                <div class="rh-card-left">
                                    <span class="rh-card-number">#{{ index + 1 }}</span>
                                    <div class="rh-card-meta">
                                        <span class="rh-card-code">{{ returnItem.maChiTietTraHang }}</span>
                                        <span class="rh-card-date">{{ formatDate(returnItem.ngayTaoTraHang) }}</span>
                                    </div>
                                </div>
                                <Tag :value="getReturnStatusLabel(returnItem.trangThaiHoaDon)" :severity="getReturnStatusSeverity(returnItem.trangThaiHoaDon)" />
                            </div>

                            <!-- Product Row -->
                            <div class="rh-product">
                                <img
                                    :src="createImageUrl(returnItem.hinhAnh) || getPlaceholderImage({ tenSanPham: returnItem.tenSanPham })"
                                    :alt="returnItem.tenSanPham"
                                    class="rh-product-img"
                                    @error="handleImageError"
                                />
                                <div class="rh-product-info">
                                    <span class="rh-product-name">{{ returnItem.tenSanPham }}</span>
                                    <div class="rh-product-attrs">
                                        <Tag v-if="returnItem.mauSac" :value="returnItem.mauSac" severity="info" size="small" />
                                        <Tag v-if="returnItem.kichThuoc" :value="returnItem.kichThuoc" severity="success" size="small" />
                                    </div>
                                    <span class="rh-product-code">Mã SP: {{ returnItem.maSanPham || 'N/A' }}</span>
                                </div>
                            </div>

                            <!-- Stats Row -->
                            <div class="rh-stats">
                                <div class="rh-stat">
                                    <i class="pi pi-shopping-cart"></i>
                                    <span class="rh-stat-label">Số lượng trả:</span>
                                    <span class="rh-stat-value">{{ returnItem.soLuong }}</span>
                                </div>
                                <div class="rh-stat">
                                    <i class="pi pi-wallet"></i>
                                    <span class="rh-stat-label">Tiền hoàn:</span>
                                    <span class="rh-stat-value rh-price">{{ formatCurrency(returnItem.tienHoan || 0) }}</span>
                                </div>
                            </div>

                            <!-- Evidence Images -->
                            <div v-if="returnItem.anhMinhChung && returnItem.anhMinhChung.length > 0" class="rh-evidence">
                                <div class="rh-evidence-header">
                                    <i class="pi pi-camera"></i>
                                    <span>Ảnh minh chứng ({{ returnItem.anhMinhChung.length }})</span>
                                </div>
                                <div class="rh-evidence-gallery">
                                    <div
                                        v-for="(image, imgIndex) in returnItem.anhMinhChung"
                                        :key="imgIndex"
                                        class="rh-evidence-thumb"
                                        @click="viewEvidenceImage(image, returnItem)"
                                    >
                                        <img :src="createImageUrl(image)" :alt="`Ảnh ${imgIndex + 1}`" @error="handleImageError" />
                                        <div class="rh-evidence-overlay"><i class="pi pi-search-plus"></i></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Reason -->
                            <div v-if="returnItem.lyDo" class="rh-reason">
                                <i class="pi pi-comment"></i>
                                <span>{{ returnItem.lyDo }}</span>
                            </div>

                            <!-- Notes -->
                            <div v-if="returnItem.ghiChu" class="rh-notes">
                                <i class="pi pi-file-edit"></i>
                                <span>{{ returnItem.ghiChu }}</span>
                            </div>

                            <!-- Timeline -->
                            <div class="rh-timeline">
                                <div class="rh-tl-dot rh-tl-created"></div>
                                <span class="rh-tl-text">Tạo: {{ formatDate(returnItem.ngayTaoTraHang) }}</span>
                                <template v-if="returnItem.ngayXuLy">
                                    <div class="rh-tl-line"></div>
                                    <div class="rh-tl-dot rh-tl-processed"></div>
                                    <span class="rh-tl-text">Xử lý: {{ formatDate(returnItem.ngayXuLy) }}</span>
                                </template>
                            </div>
                        </div>
                    </div>
                </template>
            </div>

            <template #footer>
                <div class="rh-footer">
                    <Button @click="exportReturnHistory" severity="info" outlined class="rh-footer-btn">
                        <i class="pi pi-download mr-1"></i>
                        Xuất báo cáo
                    </Button>
                    <Button @click="closeReturnHistoryModal" outlined severity="secondary" class="rh-footer-btn">
                        <i class="pi pi-times mr-1"></i>
                        Đóng
                    </Button>
                </div>
            </template>
        </Dialog>

        <!-- Evidence Image Viewer Modal -->
        <Dialog v-model:visible="showEvidenceViewer" modal :style="{ width: '800px' }" header="Xem ảnh minh chứng">
            <div v-if="selectedEvidenceImage" class="evidence-viewer">
                <div class="evidence-info mb-3">
                    <h6>{{ selectedEvidenceProduct?.tenSanPham }}</h6>
                    <p class="text-muted">Mã yêu cầu: {{ selectedEvidenceProduct?.maChiTietTraHang }}</p>
                </div>
                <div class="evidence-image-container">
                    <img 
                        :src="selectedEvidenceImage" 
                        alt="Ảnh minh chứng" 
                        class="evidence-full-image"
                        @error="handleImageError"
                    />
                </div>
            </div>
            <template #footer>
                <Button @click="closeEvidenceViewer" outlined>
                    <i class="pi pi-times mr-1"></i>
                    Đóng
                </Button>
            </template>
        </Dialog>

        <!-- Hủy đơn hàng dialog -->
        <Dialog v-model:visible="showCancelOrderDialog" modal :style="{ width: '440px' }" header="🚫 Hủy đơn hàng">
            <div class="p-3">
                <div v-if="cancelOrderTarget" class="mb-3">
                    <span class="fw-semibold">Mã đơn:</span>
                    <span class="ms-2 text-primary">{{ cancelOrderTarget.maHoaDon }}</span>
                </div>
                <div class="mb-3">
                    <label class="form-label fw-semibold">Lý do hủy <span class="text-danger">*</span></label>
                    <textarea
                        v-model="cancelOrderReason"
                        class="form-control"
                        rows="3"
                        placeholder="Nhập lý do hủy đơn hàng..."
                        maxlength="500"
                    ></textarea>
                    <div class="text-muted text-end" style="font-size:0.75rem">{{ (cancelOrderReason || '').length }}/500</div>
                </div>
            </div>
            <template #footer>
                <Button @click="closeCancelOrderDialog" outlined severity="secondary">
                    <i class="pi pi-times mr-1"></i>
                    Hủy bỏ
                </Button>
                <Button @click="confirmCancelOrder" severity="danger" :disabled="!cancelOrderReason || !cancelOrderReason.trim()">
                    <i class="pi pi-ban mr-1"></i>
                    Xác nhận hủy
                </Button>
            </template>
        </Dialog>
    </div>
</template>
<style scoped>
/* Base Styles */
.customer-order-return-page {
    min-height: 100vh;
    background: #f8fafc;
    font-family:
        'Inter',
        -apple-system,
        BlinkMacSystemFont,
        sans-serif;
}

/* Header */
/* ========== Page Header (Redesigned) ========== */
.rg-page-header {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    color: white;
    padding: 1.75rem 2rem;
    margin-bottom: 1.75rem;
    border-radius: 0 0 16px 16px;
}

.rg-header-content {
    max-width: 1200px;
    margin: 0 auto;
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.rg-header-left {
    display: flex;
    align-items: center;
    gap: 1rem;
}

.rg-header-icon {
    width: 48px;
    height: 48px;
    background: rgba(255, 255, 255, 0.2);
    backdrop-filter: blur(8px);
    border-radius: 14px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.3rem;
}

.rg-page-title {
    font-size: 1.75rem;
    font-weight: 700;
    margin: 0 0 0.2rem 0;
    letter-spacing: -0.3px;
}

.rg-page-subtitle {
    font-size: 0.92rem;
    opacity: 0.85;
    margin: 0;
}

.rg-back-btn {
    color: white !important;
    border-color: rgba(255, 255, 255, 0.5) !important;
    border-radius: 10px !important;
    transition: all 0.2s ease !important;
}

.rg-back-btn:hover {
    background: rgba(255, 255, 255, 0.15) !important;
    border-color: white !important;
}

/* Loading States */
.loading-container,
.loading-products,
.loading-returns,
.loading-order-detail {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 4rem 2rem;
    color: #64748b;
}

.loading-text {
    margin-top: 1rem;
    font-size: 1.1rem;
}

/* Main Content */
.main-content {
    max-width: 1200px;
    margin: 0 auto;
    padding: 0 1rem;
}

/* ========== Filter Bar (Redesigned) ========== */
.rg-filter-bar {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    background: white;
    border: 1px solid #e5e7eb;
    border-radius: 14px;
    padding: 0.6rem 0.75rem;
    margin-bottom: 1.75rem;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.04);
    flex-wrap: wrap;
}

.rg-search-wrapper {
    flex: 1;
    min-width: 220px;
    position: relative;
    display: flex;
    align-items: center;
}

.rg-search-icon {
    position: absolute;
    left: 0.85rem;
    color: #94a3b8;
    font-size: 0.9rem;
    pointer-events: none;
    z-index: 1;
}

.rg-search-input {
    width: 100%;
    padding-left: 2.5rem !important;
    border: 1px solid transparent !important;
    border-radius: 10px !important;
    background: #f8fafc !important;
    font-size: 0.88rem !important;
    height: 40px !important;
    transition: all 0.2s ease !important;
}

.rg-search-input:focus {
    background: white !important;
    border-color: #818cf8 !important;
    box-shadow: 0 0 0 3px rgba(129, 140, 248, 0.15) !important;
}

.rg-filter-actions {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    flex-shrink: 0;
}

.rg-status-dropdown {
    min-width: 160px;
    border-radius: 10px !important;
}

.rg-status-dropdown .p-dropdown {
    border-radius: 10px !important;
    border-color: #e2e8f0 !important;
}

.rg-clear-btn {
    border-radius: 10px !important;
    white-space: nowrap;
}

/* Orders Grid */
.orders-container {
    margin-bottom: 2rem;
}

/* ========== Orders List (Redesigned) ========== */
.rg-orders-list {
    display: flex;
    flex-direction: column;
    gap: 1rem;
    margin-bottom: 2rem;
}

.rg-order-card {
    background: white;
    border: 1px solid #e5e7eb;
    border-radius: 14px;
    overflow: hidden;
    transition: all 0.2s ease;
}

.rg-order-card:hover {
    border-color: #c7d2fe;
    box-shadow: 0 4px 16px rgba(99, 102, 241, 0.08);
}

.rg-order-card.rg-returnable {
    border-left: 4px solid #22c55e;
}

/* Order Top (code + status) */
.rg-order-top {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    padding: 1rem 1.25rem 0.75rem;
}

.rg-order-id {
    display: flex;
    flex-direction: column;
    gap: 0.15rem;
}

.rg-order-code {
    font-size: 1.05rem;
    font-weight: 700;
    color: #1e293b;
    font-family: 'Courier New', monospace;
    letter-spacing: 0.3px;
}

.rg-order-date {
    font-size: 0.78rem;
    color: #94a3b8;
}

/* Order Body */
.rg-order-body {
    padding: 0 1.25rem 0.75rem;
}

.rg-customer {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    font-size: 0.85rem;
    color: #64748b;
    margin-bottom: 0.75rem;
}

.rg-customer i {
    font-size: 0.8rem;
    color: #94a3b8;
}

.rg-order-stats {
    display: flex;
    gap: 1.5rem;
}

.rg-order-stat {
    display: flex;
    flex-direction: column;
    gap: 0.1rem;
}

.rg-stat-label {
    font-size: 0.7rem;
    text-transform: uppercase;
    letter-spacing: 0.4px;
    color: #94a3b8;
    font-weight: 600;
}

.rg-stat-value {
    font-size: 1.05rem;
    font-weight: 700;
    color: #1e293b;
}

.rg-stat-price {
    color: #dc2626;
}

/* Order Notice */
.rg-order-notice {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.55rem 1.25rem;
    font-size: 0.8rem;
    font-weight: 500;
    border-top: 1px solid #f1f5f9;
}

.rg-notice-ok {
    background: #f0fdf4;
    color: #16a34a;
}

.rg-notice-warn {
    background: #fef7f0;
    color: #ea580c;
}

/* Order Actions */
.rg-order-actions {
    display: flex;
    gap: 0.5rem;
    padding: 0.75rem 1.25rem;
    border-top: 1px solid #f1f5f9;
    background: #fafbfc;
}

.rg-act-btn {
    flex: 1;
    min-width: 0;
    border-radius: 8px !important;
    font-size: 0.82rem !important;
    padding: 0.45rem 0.5rem !important;
    justify-content: center;
}

.rg-act-return {
    box-shadow: 0 2px 6px rgba(245, 158, 11, 0.25) !important;
}

/* Empty State */
.empty-state {
    text-align: center;
    padding: 4rem 2rem;
    color: #64748b;
}

.empty-icon {
    font-size: 3rem;
    margin-bottom: 1rem;
    color: #94a3b8;
}

.empty-title {
    font-size: 1.5rem;
    font-weight: 600;
    margin-bottom: 0.5rem;
}

.empty-text {
    font-size: 1rem;
}

/* Pagination */
.pagination-container {
    margin-top: 2rem;
    display: flex;
    justify-content: center;
}

/* Modal Header */
.modal-header {
    display: flex;
    align-items: center;
    font-size: 1.25rem;
    font-weight: 600;
    color: #1e293b;
}

/* ========== Order Detail Modal ========== */
.od-modal .p-dialog-content {
    padding: 0 !important;
}

.od-header {
    display: flex;
    align-items: center;
    gap: 0.75rem;
}

.od-header-icon {
    width: 38px;
    height: 38px;
    background: linear-gradient(135deg, #6366f1, #4f46e5);
    border-radius: 10px;
    display: flex;
    align-items: center;
    justify-content: center;
    color: white;
    font-size: 1rem;
    flex-shrink: 0;
    box-shadow: 0 2px 8px rgba(99, 102, 241, 0.3);
}

.od-header-text {
    display: flex;
    flex-direction: column;
    line-height: 1.35;
}

.od-header-title {
    font-size: 1.05rem;
    font-weight: 700;
    color: #1e293b;
}

.od-header-code {
    font-size: 0.78rem;
    color: #6366f1;
    font-family: 'Courier New', monospace;
    font-weight: 600;
}

.od-body {
    padding: 1.25rem 1.25rem 0.75rem;
    max-height: 65vh;
    overflow-y: auto;
}

.od-body::-webkit-scrollbar { width: 4px; }
.od-body::-webkit-scrollbar-thumb { background: #c7d2fe; border-radius: 10px; }

.od-loading {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 3rem 1rem;
    gap: 1rem;
    color: #64748b;
}

/* Order Info Banner */
.od-info-banner {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    background: linear-gradient(135deg, #eef2ff, #f8faff);
    border: 1px solid #c7d2fe;
    border-radius: 14px;
    overflow: hidden;
    margin-bottom: 1.25rem;
}

.od-info-item {
    display: flex;
    align-items: center;
    gap: 0.65rem;
    padding: 0.85rem 1rem;
    border-right: 1px solid #c7d2fe;
}

.od-info-item:last-child { border-right: none; }

.od-info-item > i {
    width: 32px;
    height: 32px;
    background: white;
    border-radius: 8px;
    display: flex;
    align-items: center;
    justify-content: center;
    color: #6366f1;
    font-size: 0.9rem;
    flex-shrink: 0;
    box-shadow: 0 1px 4px rgba(99,102,241,0.12);
}

.od-info-item > div {
    display: flex;
    flex-direction: column;
    gap: 0.1rem;
    min-width: 0;
}

.od-info-label {
    font-size: 0.68rem;
    text-transform: uppercase;
    letter-spacing: 0.6px;
    color: #6366f1;
    font-weight: 700;
}

.od-info-value {
    font-size: 0.85rem;
    font-weight: 700;
    color: #1e293b;
    word-break: break-all;
}

.od-price { color: #dc2626; font-size: 0.9rem; }
.od-info-divider { display: none; }

/* Status Bar */
.od-status-bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0.75rem 1.1rem;
    border-radius: 12px;
    color: white;
    margin-bottom: 1rem;
}
.od-status-bar-inner {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    font-weight: 700;
    font-size: 0.95rem;
}
.od-status-date {
    font-size: 0.8rem;
    opacity: 0.9;
}

/* Sections */
.od-section {
    margin-bottom: 1rem;
    background: #fff;
    border: 1px solid #e5e7eb;
    border-radius: 12px;
    padding: 1rem;
}
.od-section-title {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    font-size: 0.9rem;
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 0.75rem;
    padding-bottom: 0.5rem;
    border-bottom: 1px solid #f1f5f9;
}
.od-section-title i {
    color: #6366f1;
    font-size: 1rem;
}

/* Shipping Info */
.od-shipping-section { background: #fafbff; border-color: #e0e7ff; }
.od-shipping-info { display: flex; flex-direction: column; gap: 0.55rem; }
.od-shipping-row {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    font-size: 0.88rem;
    color: #334155;
}
.od-shipping-row > i {
    color: #6366f1;
    width: 18px;
    text-align: center;
    flex-shrink: 0;
}
.od-phone-tag {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    background: #eef2ff;
    color: #4f46e5;
    padding: 0.15rem 0.6rem;
    border-radius: 20px;
    font-size: 0.82rem;
    font-weight: 600;
    margin-left: 0.5rem;
}

/* Compact Product Row */
.od-products-compact {
    display: flex;
    flex-direction: column;
    gap: 0;
}
.od-product-row {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    padding: 0.7rem 0;
    border-bottom: 1px solid #f1f5f9;
}
.od-product-row:last-child { border-bottom: none; }
.od-product-img-sm {
    width: 56px;
    height: 56px;
    border-radius: 8px;
    overflow: hidden;
    flex-shrink: 0;
    border: 1px solid #e5e7eb;
}
.od-product-img-sm img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}
.od-product-detail {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 0.2rem;
}
.od-product-name-text {
    font-size: 0.88rem;
    font-weight: 600;
    color: #1e293b;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
.od-product-variant {
    display: flex;
    gap: 0.3rem;
    flex-wrap: wrap;
}
.od-product-price-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.5rem;
}
.od-product-prices {
    display: flex;
    align-items: center;
    gap: 0.4rem;
}
.od-price-current {
    font-size: 0.88rem;
    font-weight: 700;
    color: #dc2626;
}
.od-price-original {
    font-size: 0.78rem;
    color: #9ca3af;
    text-decoration: line-through;
}
.od-price-discount {
    font-size: 0.72rem;
    background: #fef2f2;
    color: #dc2626;
    padding: 0.08rem 0.35rem;
    border-radius: 4px;
    font-weight: 600;
}
.od-product-qty {
    font-size: 0.82rem;
    color: #64748b;
    font-weight: 500;
}
.od-product-line-total {
    font-size: 0.88rem;
    font-weight: 700;
    color: #1e293b;
    white-space: nowrap;
    flex-shrink: 0;
}

/* Return Info Section */
.od-return-info-section { background: #fefce8; border-color: #fde68a; }
.od-return-summary-list { display: flex; flex-direction: column; gap: 0.5rem; }
.od-return-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.5rem;
    padding: 0.4rem 0;
}
.od-return-item-name {
    font-size: 0.85rem;
    color: #334155;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    flex: 1;
    min-width: 0;
}
.od-return-item-stats {
    display: flex;
    gap: 0.35rem;
    flex-shrink: 0;
}

/* Payment Section (Receipt Style) */
.od-payment-section { background: #f8fafc; }
.od-payment-rows { display: flex; flex-direction: column; gap: 0; }
.od-payment-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0.5rem 0;
    font-size: 0.88rem;
    color: #475569;
    border-bottom: 1px dashed #e2e8f0;
}
.od-payment-row:last-child { border-bottom: none; }
.od-payment-discount span:last-child { color: #16a34a; }
.od-payment-total {
    border-top: 2px solid #cbd5e1;
    border-bottom: none !important;
    padding-top: 0.75rem;
    margin-top: 0.25rem;
    font-size: 1rem;
}
.od-payment-total strong.od-price {
    color: #dc2626;
    font-size: 1.15rem;
}

/* Products Section */
.od-products-section { margin-bottom: 1.25rem; }

.od-section-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 0.85rem;
    padding-bottom: 0.65rem;
    border-bottom: 2px solid #e0e7ff;
}

.od-section-header h4 {
    font-size: 0.95rem;
    font-weight: 700;
    color: #312e81;
    margin: 0;
    display: flex;
    align-items: center;
    gap: 0.45rem;
}

.od-section-header h4 i { color: #6366f1; }

.od-selected-badge {
    display: inline-flex;
    align-items: center;
    gap: 0.35rem;
    background: linear-gradient(135deg, #f59e0b, #d97706);
    color: white;
    font-size: 0.73rem;
    padding: 0.28rem 0.7rem;
    border-radius: 20px;
    font-weight: 700;
    box-shadow: 0 2px 6px rgba(245,158,11,0.3);
}

.od-products-list {
    display: flex;
    flex-direction: column;
    gap: 0.85rem;
    max-height: 340px;
    overflow-y: auto;
    padding-right: 0.2rem;
}

.od-products-list::-webkit-scrollbar { width: 4px; }
.od-products-list::-webkit-scrollbar-thumb { background: #c7d2fe; border-radius: 10px; }

/* Product Card */
.od-product-card {
    background: #fff;
    border: 1.5px solid #e5e7eb;
    border-radius: 14px;
    overflow: hidden;
    transition: box-shadow 0.2s, border-color 0.2s;
    box-shadow: 0 1px 4px rgba(0,0,0,0.04);
}

.od-product-card:hover {
    border-color: #a5b4fc;
    box-shadow: 0 4px 14px rgba(99, 102, 241, 0.1);
}

.od-product-card.od-product-selected {
    border-color: #6ee7b7;
    box-shadow: 0 0 0 2px #6ee7b7, 0 4px 14px rgba(16,185,129,0.1);
}

.od-product-top {
    display: flex;
    align-items: center;
    gap: 0.85rem;
    padding: 0.9rem 1rem;
}

.od-product-num {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: linear-gradient(135deg, #6366f1, #4f46e5);
    color: white;
    font-size: 0.75rem;
    font-weight: 700;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    box-shadow: 0 2px 6px rgba(99,102,241,0.25);
}

.od-product-img {
    width: 68px;
    height: 68px;
    border-radius: 10px;
    overflow: hidden;
    flex-shrink: 0;
    border: 2px solid #e0e7ff;
    box-shadow: 0 2px 6px rgba(0,0,0,0.08);
}

.od-product-img img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.od-product-info {
    flex: 1;
    min-width: 0;
}

.od-product-name {
    font-size: 0.93rem;
    font-weight: 700;
    color: #1e293b;
    margin: 0 0 0.35rem 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.od-product-tags {
    display: flex;
    gap: 0.35rem;
    flex-wrap: wrap;
    margin-bottom: 0.3rem;
}

.od-product-price {
    font-size: 0.9rem;
    font-weight: 700;
    color: #dc2626;
}

/* Product Stats Row */
.od-product-stats {
    display: flex;
    background: #f8faff;
    border-top: 1.5px solid #e0e7ff;
}

.od-stat {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 0.55rem 0.5rem;
    gap: 0.1rem;
}

.od-stat:not(:last-child) { border-right: 1px solid #e0e7ff; }

.od-stat-label {
    font-size: 0.65rem;
    text-transform: uppercase;
    letter-spacing: 0.4px;
    color: #94a3b8;
    font-weight: 700;
}

.od-stat-value {
    font-size: 1.05rem;
    font-weight: 800;
}

.od-stat-blue { color: #3b82f6; }
.od-stat-red { color: #ef4444; }
.od-stat-green { color: #10b981; }

/* Product Action Area */
.od-product-action {
    padding: 0.75rem 1rem;
    border-top: 1.5px solid #e0e7ff;
    background: #f8faff;
}

.od-return-controls {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.75rem;
    flex-wrap: wrap;
}

.od-qty-row {
    display: flex;
    align-items: center;
    gap: 0.65rem;
}

.od-qty-row label {
    font-size: 0.82rem;
    font-weight: 600;
    color: #475569;
    white-space: nowrap;
}

.od-qty-input-group {
    display: flex;
    align-items: center;
    gap: 0.3rem;
    background: white;
    border: 1.5px solid #c7d2fe;
    border-radius: 10px;
    padding: 0.2rem 0.3rem;
}

.od-qty-btn {
    width: 28px !important;
    height: 28px !important;
    padding: 0 !important;
    border: none !important;
    border-radius: 7px !important;
    flex-shrink: 0;
}

.od-qty-input { width: 52px; }
.od-qty-input .p-inputnumber-input {
    text-align: center;
    padding: 0.3rem 0.2rem;
    font-weight: 700;
    border: none !important;
    box-shadow: none !important;
    background: transparent;
}

.od-qty-hint {
    font-size: 0.7rem;
    color: #a5b4fc;
    font-weight: 600;
}

.od-refund-preview {
    display: inline-flex;
    align-items: center;
    gap: 0.45rem;
    padding: 0.4rem 0.85rem;
    background: #ecfdf5;
    border: 1px solid #6ee7b7;
    border-radius: 20px;
    font-size: 0.81rem;
    color: #065f46;
    font-weight: 600;
}

.od-refund-preview i { color: #10b981; }

.od-status-badge {
    display: inline-flex;
    align-items: center;
    gap: 0.4rem;
    font-size: 0.8rem;
    padding: 0.38rem 0.8rem;
    border-radius: 20px;
    font-weight: 600;
}

.od-status-badge.not-returnable,
.od-status-badge.completed {
    background: #fef2f2;
    color: #dc2626;
    border: 1px solid #fecaca;
}

.od-status-badge.pending {
    background: #fef3c7;
    color: #d97706;
    border: 1px solid #fde68a;
}

.od-status-badge.available {
    background: #f0fdf4;
    color: #16a34a;
    border: 1px solid #86efac;
}

/* Return Summary */
.od-summary {
    background: linear-gradient(135deg, #eef2ff, #f8faff);
    border: 1.5px solid #c7d2fe;
    border-radius: 14px;
    padding: 1rem;
    margin-top: 0.25rem;
}

.od-summary-row {
    display: flex;
    gap: 0.65rem;
}

.od-summary-item {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    padding: 0.7rem 0.5rem;
    background: white;
    border-radius: 10px;
    border: 1.5px solid #e0e7ff;
    gap: 0.15rem;
    box-shadow: 0 1px 4px rgba(99,102,241,0.06);
}

.od-summary-item i { font-size: 1rem; color: #6366f1; }

.od-summary-item.od-summary-total {
    border-color: #fcd34d;
    background: linear-gradient(135deg, #fffbeb, #fef3c7);
}

.od-summary-item.od-summary-total i { color: #d97706; }

.od-summary-label {
    font-size: 0.68rem;
    text-transform: uppercase;
    letter-spacing: 0.4px;
    color: #6366f1;
    font-weight: 700;
}

.od-summary-value { font-size: 1.1rem; font-weight: 800; color: #1e293b; }

/* Footer */
.od-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.75rem;
    padding: 0.25rem 0;
    flex-wrap: wrap;
}

.od-footer-btn { border-radius: 9px !important; font-weight: 600 !important; }

.od-footer-actions {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    flex-wrap: wrap;
}

.od-return-btn {
    background: linear-gradient(135deg, #6366f1, #4f46e5) !important;
    border: none !important;
    font-weight: 700 !important;
    padding: 0.6rem 1.3rem !important;
    border-radius: 10px !important;
    transition: all 0.25s ease !important;
    box-shadow: 0 3px 10px rgba(99, 102, 241, 0.35) !important;
    color: white !important;
}

.od-return-btn:hover:not(:disabled) {
    background: linear-gradient(135deg, #4f46e5, #4338ca) !important;
    transform: translateY(-1px) !important;
    box-shadow: 0 5px 16px rgba(99, 102, 241, 0.45) !important;
}

.od-return-btn:disabled {
    background: #e2e8f0 !important;
    color: #94a3b8 !important;
    box-shadow: none !important;
    cursor: not-allowed !important;
}

.od-no-return-notice {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.5rem 0.9rem;
    background: #fef2f2;
    color: #dc2626;
    border-radius: 9px;
    font-size: 0.81rem;
    font-weight: 600;
    border: 1.5px solid #fecaca;
}

/* ========== Product Selection Modal (Redesigned) ========== */

.ps-header {
    display: flex;
    align-items: center;
    gap: 0.75rem;
}

.ps-header-icon {
    width: 36px;
    height: 36px;
    background: linear-gradient(135deg, #6366f1, #4f46e5);
    border-radius: 10px;
    display: flex;
    align-items: center;
    justify-content: center;
    color: white;
    font-size: 1rem;
    flex-shrink: 0;
}

.ps-header-text {
    display: flex;
    flex-direction: column;
    line-height: 1.3;
}

.ps-header-title {
    font-size: 1.05rem;
    font-weight: 700;
    color: #1e293b;
}

.ps-header-code {
    font-size: 0.8rem;
    color: #64748b;
    font-family: 'Courier New', monospace;
}

.ps-body {
    padding: 1.25rem;
    overflow-y: auto;
    flex: 1;
    min-height: 0;
}

.ps-body::-webkit-scrollbar {
    width: 5px;
}

.ps-body::-webkit-scrollbar-thumb {
    background: #cbd5e1;
    border-radius: 10px;
}

.ps-title-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 1rem;
}

.ps-title {
    font-size: 1rem;
    font-weight: 700;
    color: #1e293b;
    margin: 0;
}

.ps-count-badge {
    font-size: 0.75rem;
    font-weight: 600;
    background: #ede9fe;
    color: #6d28d9;
    padding: 0.3rem 0.65rem;
    border-radius: 20px;
}

.ps-products-list {
    display: flex;
    flex-direction: column;
    gap: 0.75rem;
    padding-right: 0.25rem;
}

.ps-products-list::-webkit-scrollbar {
    width: 4px;
}

.ps-products-list::-webkit-scrollbar-thumb {
    background: #cbd5e1;
    border-radius: 10px;
}

/* Product Card (Selection) */
.ps-product-card {
    background: #fff;
    border: 1px solid #e5e7eb;
    border-radius: 12px;
    overflow: hidden;
    transition: all 0.2s ease;
}

.ps-product-card:hover {
    border-color: #c7d2fe;
    box-shadow: 0 2px 8px rgba(99, 102, 241, 0.08);
}

.ps-product-card.ps-selected {
    border-color: #86efac;
    background: linear-gradient(to right, #f0fdf4, #fff);
    box-shadow: 0 0 0 1px #86efac;
}

.ps-product-card.ps-disabled {
    opacity: 0.55;
    background: #f9fafb;
}

.ps-product-row {
    display: flex;
    align-items: center;
    gap: 0.85rem;
    padding: 0.85rem 1rem;
}

.ps-product-img-wrap {
    position: relative;
    width: 64px;
    height: 64px;
    border-radius: 8px;
    overflow: hidden;
    flex-shrink: 0;
    border: 1px solid #f1f5f9;
}

.ps-product-img-wrap img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.ps-check-badge {
    position: absolute;
    top: 4px;
    right: 4px;
    width: 20px;
    height: 20px;
    background: #22c55e;
    color: white;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 0.65rem;
}

.ps-product-detail {
    flex: 1;
    min-width: 0;
}

.ps-product-name {
    font-size: 0.92rem;
    font-weight: 600;
    color: #1e293b;
    margin: 0 0 0.25rem 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.ps-product-tags {
    display: flex;
    gap: 0.4rem;
    flex-wrap: wrap;
    margin-bottom: 0.2rem;
}

.ps-product-price {
    font-size: 0.88rem;
    font-weight: 700;
    color: #4f46e5;
}

/* Product Stats */
.ps-product-stats {
    display: flex;
    border-top: 1px solid #f1f5f9;
    background: #fafbfc;
}

.ps-pstat {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 0.45rem;
    gap: 0.1rem;
}

.ps-pstat:not(:last-child) {
    border-right: 1px solid #f1f5f9;
}

.ps-pstat-label {
    font-size: 0.65rem;
    text-transform: uppercase;
    letter-spacing: 0.3px;
    color: #94a3b8;
    font-weight: 600;
}

.ps-pstat-val {
    font-size: 0.95rem;
    font-weight: 700;
}

.ps-blue { color: #3b82f6; }
.ps-green { color: #22c55e; }

/* Controls */
.ps-controls {
    padding: 0.65rem 1rem;
    border-top: 1px solid #f1f5f9;
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
}

.ps-qty-row {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    flex-wrap: wrap;
}

.ps-qty-row label {
    font-size: 0.82rem;
    font-weight: 600;
    color: #475569;
    white-space: nowrap;
}

.ps-qty-group {
    display: flex;
    align-items: center;
    gap: 0.35rem;
}

.ps-refund-line {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.4rem 0.7rem;
    background: linear-gradient(135deg, #ecfdf5, #d1fae5);
    border-radius: 8px;
    font-size: 0.82rem;
    color: #065f46;
}

.ps-refund-line i { color: #10b981; }

/* Footer */
.ps-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.75rem;
    flex-wrap: wrap;
}

.ps-footer-stats {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    font-size: 0.88rem;
    color: #64748b;
}

.ps-footer-stats i { color: #6366f1; }

.ps-footer-refund {
    font-weight: 700;
    color: #dc2626;
    background: #fef2f2;
    padding: 0.2rem 0.55rem;
    border-radius: 6px;
    font-size: 0.85rem;
}

.ps-footer-actions {
    display: flex;
    gap: 0.5rem;
}

.ps-continue-btn {
    background: linear-gradient(135deg, #f59e0b, #d97706) !important;
    border: none !important;
    font-weight: 700 !important;
    padding: 0.6rem 1.2rem !important;
    border-radius: 10px !important;
    box-shadow: 0 2px 6px rgba(245, 158, 11, 0.25) !important;
    transition: all 0.25s ease !important;
}

.ps-continue-btn:hover:not(:disabled) {
    background: linear-gradient(135deg, #d97706, #b45309) !important;
    transform: translateY(-1px) !important;
    box-shadow: 0 4px 14px rgba(245, 158, 11, 0.4) !important;
}

.ps-continue-btn:disabled {
    background: #d1d5db !important;
    box-shadow: none !important;
}

/* ========== Return Form Modal (Redesigned) ========== */
.rf-body {
    padding: 1.25rem;
    max-height: 68vh;
    overflow-y: auto;
}

.rf-body::-webkit-scrollbar {
    width: 5px;
}

.rf-body::-webkit-scrollbar-thumb {
    background: #cbd5e1;
    border-radius: 10px;
}

.rf-section {
    background: #fff;
    border: 1px solid #e5e7eb;
    border-radius: 12px;
    padding: 1rem;
    margin-bottom: 1rem;
}

.rf-section-head {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    font-size: 0.95rem;
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 0.75rem;
}

.rf-section-head i {
    color: #6366f1;
    font-size: 1rem;
}

.rf-section-hint {
    font-size: 0.72rem;
    font-weight: 500;
    color: #94a3b8;
    margin-left: auto;
}

.rf-required {
    color: #ef4444;
}

/* Products in form */
.rf-products {
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
    margin-bottom: 0.75rem;
}

.rf-product-row {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    padding: 0.6rem 0.75rem;
    background: #f8fafc;
    border-radius: 10px;
    transition: background 0.15s ease;
}

.rf-product-row:hover {
    background: #f1f5f9;
}

.rf-product-img {
    width: 44px;
    height: 44px;
    border-radius: 8px;
    object-fit: cover;
    flex-shrink: 0;
    border: 1px solid #e5e7eb;
}

.rf-product-info {
    flex: 1;
    min-width: 0;
}

.rf-product-name {
    font-size: 0.85rem;
    font-weight: 600;
    color: #1e293b;
    display: block;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.rf-product-meta {
    display: flex;
    gap: 0.3rem;
    margin-top: 0.15rem;
}

.rf-product-qty {
    display: flex;
    flex-direction: column;
    align-items: flex-end;
    gap: 0.1rem;
    flex-shrink: 0;
}

.rf-qty-num {
    font-size: 0.82rem;
    font-weight: 700;
    color: #3b82f6;
    background: #eff6ff;
    padding: 0.15rem 0.45rem;
    border-radius: 6px;
}

.rf-qty-price {
    font-size: 0.82rem;
    font-weight: 700;
    color: #dc2626;
}

.rf-total-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 0.75rem;
    background: linear-gradient(135deg, #fffbeb, #fef3c7);
    border: 1px solid #fde68a;
    border-radius: 10px;
    font-size: 0.9rem;
    color: #92400e;
}

.rf-total-bar strong {
    font-size: 1.1rem;
    color: #dc2626;
}

/* Dropdown & Textarea */
.rf-dropdown {
    width: 100%;
    border-radius: 10px !important;
}

.rf-textarea {
    width: 100%;
    border-radius: 10px !important;
}

.rf-label {
    font-size: 0.85rem;
    font-weight: 600;
    color: #475569;
    display: block;
    margin-bottom: 0.4rem;
}

.rf-custom-reason {
    margin-top: 0.75rem;
}

.rf-char-count {
    display: block;
    text-align: right;
    font-size: 0.72rem;
    color: #94a3b8;
    margin-top: 0.2rem;
}

/* Notice */
.rf-notice {
    background: #fffbeb;
    border: 1px solid #fde68a;
    border-radius: 12px;
    padding: 1rem;
    border-left: 4px solid #f59e0b;
}

.rf-notice-head {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    font-weight: 700;
    color: #92400e;
    font-size: 0.88rem;
    margin-bottom: 0.5rem;
}

.rf-notice-head i { color: #f59e0b; }

.rf-notice ul {
    margin: 0;
    padding-left: 1.25rem;
    color: #92400e;
}

.rf-notice li {
    font-size: 0.8rem;
    line-height: 1.6;
}

.rf-notice li::marker { color: #f59e0b; }

/* Footer */
.rf-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 0.75rem;
    flex-wrap: wrap;
}

.rf-footer-actions {
    display: flex;
    gap: 0.5rem;
}

.rf-submit-btn {
    background: linear-gradient(135deg, #f59e0b, #d97706) !important;
    border: none !important;
    font-weight: 700 !important;
    padding: 0.65rem 1.25rem !important;
    border-radius: 10px !important;
    box-shadow: 0 2px 6px rgba(245, 158, 11, 0.25) !important;
    transition: all 0.25s ease !important;
    min-width: 180px !important;
}

.rf-submit-btn:hover:not(:disabled) {
    background: linear-gradient(135deg, #d97706, #b45309) !important;
    transform: translateY(-1px) !important;
    box-shadow: 0 4px 14px rgba(245, 158, 11, 0.4) !important;
}

.rf-submit-btn:disabled {
    background: #d1d5db !important;
    box-shadow: none !important;
}

/* ========== Confirm Modal (Redesigned) ========== */
.cf-body {
    padding: 1.25rem;
}

.cf-items {
    display: flex;
    flex-direction: column;
    gap: 0;
    margin-bottom: 1rem;
}

.cf-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 0.65rem 0;
    border-bottom: 1px solid #f1f5f9;
    font-size: 0.88rem;
}

.cf-row:last-child { border-bottom: none; }

.cf-row-highlight {
    background: #fffbeb;
    margin: 0 -1.25rem;
    padding: 0.65rem 1.25rem;
    border-bottom: 1px solid #fde68a;
}

.cf-label {
    color: #64748b;
    font-weight: 500;
}

.cf-value {
    color: #1e293b;
    font-weight: 600;
    text-align: right;
    max-width: 55%;
    word-break: break-word;
}

.cf-price {
    color: #dc2626;
    font-size: 1.05rem;
}

.cf-reason {
    font-size: 0.82rem;
}

.cf-warning {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.6rem 0.85rem;
    background: #fef2f2;
    color: #dc2626;
    border-radius: 10px;
    font-size: 0.82rem;
    border: 1px solid #fecaca;
}

.cf-footer {
    display: flex;
    justify-content: flex-end;
    gap: 0.5rem;
}

/* ===== SELECTED PRODUCTS SUMMARY (legacy - kept for compat) ===== */
.selected-products-summary {
    background: #f8fafc;
    border: 1px solid #e5e7eb;
    border-radius: 8px;
    padding: 1.5rem;
    margin-bottom: 2rem;
}

.products-summary-grid {
    display: flex;
    flex-direction: column;
    gap: 1rem;
    margin-bottom: 1rem;
}

.product-summary-item {
    display: flex;
    gap: 1rem;
    padding: 1rem;
    background: white;
    border-radius: 6px;
    border: 1px solid #e5e7eb;
    transition: box-shadow 0.2s ease;
}

.product-summary-item:hover {
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
}

.product-summary-img {
    width: 60px;
    height: 60px;
    object-fit: cover;
    border-radius: 4px;
    flex-shrink: 0;
    border: 1px solid #e5e7eb;
}

.product-summary-info {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
}

.product-summary-name {
    font-size: 1rem;
    font-weight: 600;
    color: #1e293b;
    margin: 0;
    line-height: 1.4;
}

.product-summary-attrs {
    display: flex;
    gap: 0.5rem;
    flex-wrap: wrap;
}

.product-summary-quantity {
    display: flex;
    gap: 1rem;
    align-items: center;
    font-size: 0.9rem;
}

.quantity-label {
    color: #64748b;
    font-weight: 500;
}

.quantity-value {
    font-weight: 600;
    color: #3b82f6;
    background: #eff6ff;
    padding: 0.25rem 0.5rem;
    border-radius: 4px;
}

.price-value {
    font-weight: 600;
    color: #dc2626;
    background: #fef2f2;
    padding: 0.25rem 0.5rem;
    border-radius: 4px;
}

.summary-total {
    border-top: 2px solid #e5e7eb;
    padding-top: 1rem;
    background: white;
    border-radius: 6px;
    padding: 1rem;
}

.total-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 1.1rem;
    font-weight: 600;
}

.total-label {
    color: #1e293b;
}

.total-value {
    color: #dc2626;
    font-size: 1.25rem;
    background: #fef2f2;
    padding: 0.5rem 1rem;
    border-radius: 6px;
    border: 1px solid #fecaca;
}

/* ===== IMAGE UPLOAD SECTION ===== */
.image-upload-section {
    background: #f8fafc;
    border: 1px solid #e5e7eb;
    border-radius: 8px;
    padding: 1.5rem;
    margin-bottom: 2rem;
}

/* Main Upload Container */
.main-upload-container {
    display: flex;
    flex-direction: column;
    gap: 1rem;
}

.upload-preview-container {
    border: 2px dashed #d1d5db;
    border-radius: 8px;
    padding: 1.5rem;
    background: #ffffff;
    min-height: 300px;
    display: flex;
    align-items: center;
    justify-content: center;
    transition: all 0.3s ease;
}

.upload-preview-container:hover {
    border-color: #3b82f6;
    background: #f8fafc;
}

.upload-preview-container.upload-disabled {
    opacity: 0.6;
    cursor: not-allowed;
}

/* No Image State */
.no-image-state {
    text-align: center;
    width: 100%;
}

.upload-placeholder {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.75rem;
}

.upload-icon {
    font-size: 3rem;
    color: #9ca3af;
}

.upload-text {
    font-size: 1.125rem;
    font-weight: 500;
    color: #374151;
    margin: 0;
}

.upload-subtext {
    font-size: 0.875rem;
    color: #6b7280;
    margin: 0;
}

/* ===== MULTIPLE IMAGES PREVIEW GRID ===== */
.images-preview-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
    gap: 1rem;
    width: 100%;
    max-height: 400px;
    overflow-y: auto;
    padding: 0.5rem;
}

.preview-card {
    background: #ffffff;
    border: 1px solid #e5e7eb;
    border-radius: 8px;
    padding: 1rem;
    box-shadow: 0 1px 3px 0 rgba(0, 0, 0, 0.1);
    transition: all 0.2s ease;
}

.preview-card:hover {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
    border-color: #3b82f6;
}

.image-container {
    position: relative;
    margin-bottom: 0.75rem;
}

.main-preview-img {
    width: 100%;
    height: 150px;
    object-fit: contain;
    border-radius: 4px;
    background: #f9fafb;
}

.remove-image-btn {
    position: absolute;
    top: 8px;
    right: 8px;
    width: 24px;
    height: 24px;
    background: #ef4444;
    color: white;
    border: none;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: all 0.2s ease;
    box-shadow: 0 2px 4px rgba(239, 68, 68, 0.3);
}

.remove-image-btn:hover {
    background: #dc2626;
    transform: scale(1.1);
}

.image-details {
    text-align: center;
}

.image-filename {
    font-size: 0.875rem;
    color: #374151;
    font-weight: 500;
    word-break: break-all;
    display: block;
    margin-bottom: 0.25rem;
}

.image-size {
    font-size: 0.75rem;
    color: #9ca3af;
}

/* Action Buttons */
.upload-actions {
    display: flex;
    gap: 0.75rem;
    justify-content: center;
}

.select-file-btn {
    min-width: 150px;
}

.remove-all-btn {
    min-width: 120px;
}

/* Upload Progress Styles */
.upload-progress {
    margin-top: 1rem;
    padding: 1rem;
    background: #ffffff;
    border: 1px solid #e5e7eb;
    border-radius: 6px;
}

.current-upload {
    display: flex;
    align-items: center;
    padding: 0.5rem;
    background: #dbeafe;
    border: 1px solid #3b82f6;
    border-radius: 4px;
    margin-bottom: 1rem;
    font-weight: 500;
    color: #1e40af;
}

.file-progress {
    margin-bottom: 0.75rem;
    padding: 0.75rem;
    background: #f9fafb;
    border: 1px solid #e5e7eb;
    border-radius: 4px;
}

.file-info {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 0.5rem;
}

.file-name {
    font-weight: 500;
    color: #374151;
    flex: 1;
    margin-right: 1rem;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.file-status {
    display: flex;
    align-items: center;
    font-size: 0.875rem;
    font-weight: 500;
}

.file-status.uploading {
    color: #3b82f6;
}

.file-status.success {
    color: #059669;
}

.file-status.error {
    color: #dc2626;
}

.progress-bar-container {
    display: flex;
    align-items: center;
    gap: 0.5rem;
}

.progress-percent {
    font-size: 0.75rem;
    font-weight: 500;
    color: #6b7280;
    min-width: 3rem;
    text-align: right;
}

.error-message {
    display: flex;
    align-items: center;
    margin-top: 0.5rem;
    padding: 0.5rem;
    background: #fef2f2;
    border: 1px solid #fecaca;
    border-radius: 4px;
    color: #dc2626;
    font-size: 0.875rem;
}

.upload-hint {
    font-size: 0.8rem;
    color: #64748b;
    font-weight: 400;
    margin-left: 0.5rem;
    font-style: italic;
}

/* Image Count Info */
.image-count-info {
    margin-top: 1rem;
    padding: 1rem;
    background: #f0f9ff;
    border: 1px solid #bfdbfe;
    border-radius: 6px;
}

.info-row {
    display: flex;
    justify-content: space-between;
    margin-bottom: 0.5rem;
    font-size: 0.9rem;
}

.info-label {
    color: #64748b;
    font-weight: 500;
}

.info-value {
    font-weight: 600;
    color: #1e293b;
}

.info-value.text-success {
    color: #16a34a;
}

.info-value.text-muted {
    color: #9ca3af;
}

.info-hint {
    font-size: 0.8rem;
    color: #64748b;
    font-style: italic;
    margin-top: 0.5rem;
    display: block;
}

/* Return Form (updated) */
.return-form-content {
    padding: 1rem;
    max-height: 70vh;
    overflow-y: auto;
}

.return-reason-section,
.additional-info-section {
    margin-bottom: 1.5rem;
}

.required-mark {
    color: #ef4444;
    font-size: 0.9rem;
    margin-left: 0.25rem;
}

.reason-selection {
    margin-bottom: 1rem;
}

.reason-dropdown {
    width: 100%;
}

.custom-reason {
    margin-top: 1rem;
}

.custom-reason-label {
    font-size: 0.9rem;
    font-weight: 500;
    color: #1e293b;
    display: block;
    margin-bottom: 0.5rem;
}

.custom-reason-input {
    width: 100%;
}

.info-item {
    margin-bottom: 1.5rem;
}

.info-label {
    font-size: 0.9rem;
    font-weight: 500;
    color: #1e293b;
    display: block;
    margin-bottom: 0.5rem;
}

.additional-note-input {
    width: 100%;
}

.form-footer {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 0.75rem;
}

.submit-actions {
    display: flex;
    gap: 0.5rem;
    flex-wrap: wrap;
}

/* Character Counter */
.char-counter {
    display: block;
    text-align: right;
    font-size: 0.75rem;
    color: #64748b;
    margin-top: 0.25rem;
    font-style: italic;
}

.char-counter.warning {
    color: #f59e0b;
}

.char-counter.danger {
    color: #ef4444;
}

/* Return Policy Notice */
.return-policy-notice {
    background: #fffbeb;
    border: 1px solid #fed7aa;
    border-radius: 8px;
    padding: 1.5rem;
    margin-top: 2rem;
    position: relative;
}

.return-policy-notice::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    width: 4px;
    height: 100%;
    background: #f59e0b;
    border-radius: 8px 0 0 8px;
}

.notice-header {
    display: flex;
    align-items: center;
    margin-bottom: 1rem;
}

.notice-icon {
    color: #f59e0b;
    font-size: 1.2rem;
    margin-right: 0.5rem;
}

.notice-title {
    font-size: 1.1rem;
    font-weight: 600;
    color: #92400e;
}

.notice-list {
    margin: 0;
    padding-left: 1.5rem;
    color: #92400e;
}

.notice-list li {
    margin-bottom: 0.5rem;
    font-size: 0.9rem;
    line-height: 1.5;
}

.notice-list li::marker {
    color: #f59e0b;
}

/* Enhanced Submit Button (updated) */
.submit-btn {
    background: linear-gradient(135deg, #f59e0b, #d97706) !important;
    border: none !important;
    font-weight: 700 !important;
    padding: 0.65rem 1.25rem !important;
    border-radius: 10px !important;
    transition: all 0.25s ease !important;
    min-width: 180px !important;
    box-shadow: 0 2px 6px rgba(245, 158, 11, 0.25) !important;
}

.submit-btn:hover:not(:disabled) {
    background: linear-gradient(135deg, #d97706, #b45309) !important;
    transform: translateY(-1px) !important;
    box-shadow: 0 4px 14px rgba(245, 158, 11, 0.4) !important;
}

.submit-btn:disabled {
    background: #d1d5db !important;
    cursor: not-allowed !important;
    box-shadow: none !important;
}

/* Confirm Modal (updated) */
.confirm-content {
    padding: 1rem;
}

.confirm-summary {
    margin-bottom: 1.5rem;
}

.confirm-title {
    font-size: 1rem;
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 0.75rem;
}

.confirm-item {
    display: flex;
    justify-content: space-between;
    padding: 0.6rem 0;
    border-bottom: 1px solid #f1f5f9;
    font-size: 0.88rem;
}

.confirm-item:last-child {
    border-bottom: none;
}

.confirm-label {
    color: #64748b;
    font-weight: 500;
}

.confirm-value {
    color: #1e293b;
    font-weight: 600;
    text-align: right;
    max-width: 55%;
    word-break: break-word;
}

.confirm-value.highlight {
    color: #dc2626;
    font-size: 1rem;
}

.confirm-warning {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.6rem 0.85rem;
    background: #fef2f2;
    border: 1px solid #fecaca;
    border-radius: 10px;
    color: #dc2626;
    font-size: 0.82rem;
}

.confirm-footer {
    display: flex;
    justify-content: flex-end;
    gap: 0.5rem;
}

/* ========== Return History Modal (rh-) ========== */
.rh-modal :deep(.p-dialog-header) {
    padding: 0 !important;
    border-bottom: none !important;
}

.rh-header {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    padding: 1rem 1.25rem;
    background: linear-gradient(135deg, #6366f1 0%, #4f46e5 100%);
    color: #fff;
    border-radius: 10px 10px 0 0;
    width: 100%;
}

.rh-header-icon {
    width: 36px;
    height: 36px;
    background: rgba(255, 255, 255, 0.2);
    border-radius: 10px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.1rem;
    flex-shrink: 0;
}

.rh-header-text {
    display: flex;
    flex-direction: column;
    gap: 0.1rem;
    min-width: 0;
}

.rh-header-title {
    font-weight: 700;
    font-size: 1.05rem;
}

.rh-header-code {
    font-size: 0.8rem;
    opacity: 0.85;
    font-family: monospace;
}

.rh-header-badge {
    margin-left: auto;
}

.rh-body {
    padding: 1rem 1.25rem;
    max-height: 65vh;
    overflow-y: auto;
}

.rh-loading {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.75rem;
    padding: 2.5rem 1rem;
    color: #64748b;
}

.rh-loading p {
    margin: 0;
    font-size: 0.9rem;
}

.rh-empty {
    text-align: center;
    padding: 2.5rem 1rem;
    color: #94a3b8;
}

.rh-empty i {
    font-size: 2.5rem;
    margin-bottom: 0.75rem;
    display: block;
}

.rh-empty p {
    margin: 0;
    font-size: 0.95rem;
}

/* Summary Banner */
.rh-summary {
    display: flex;
    align-items: stretch;
    background: #f1f5f9;
    border-radius: 10px;
    border: 1px solid #e2e8f0;
    overflow: hidden;
    margin-bottom: 1.25rem;
}

.rh-summary-item {
    flex: 1;
    padding: 0.85rem 1rem;
    display: flex;
    flex-direction: column;
    gap: 0.3rem;
    min-width: 0;
}

.rh-summary-label {
    font-size: 0.72rem;
    text-transform: uppercase;
    letter-spacing: 0.03em;
    color: #64748b;
    font-weight: 600;
}

.rh-summary-value {
    font-size: 1.05rem;
    font-weight: 700;
    color: #1e293b;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.rh-summary-value.rh-price,
.rh-stat-value.rh-price {
    color: #dc2626;
}

.rh-summary-divider {
    width: 1px;
    background: #cbd5e1;
    flex-shrink: 0;
}

.rh-status-tags {
    display: flex;
    gap: 0.35rem;
    flex-wrap: wrap;
}

/* Section Title */
.rh-section-title {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    font-size: 0.92rem;
    font-weight: 700;
    color: #334155;
    margin-bottom: 0.85rem;
}

.rh-section-title i {
    color: #6366f1;
}

/* Cards */
.rh-cards {
    display: flex;
    flex-direction: column;
    gap: 1rem;
}

.rh-card {
    background: #fff;
    border: 1px solid #e2e8f0;
    border-radius: 10px;
    overflow: hidden;
    transition: box-shadow 0.2s, border-color 0.2s;
}

.rh-card:hover {
    box-shadow: 0 4px 16px rgba(99, 102, 241, 0.1);
    border-color: #a5b4fc;
}

.rh-card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0.75rem 1rem;
    background: #f8fafc;
    border-bottom: 1px solid #f1f5f9;
}

.rh-card-left {
    display: flex;
    align-items: center;
    gap: 0.65rem;
    min-width: 0;
}

.rh-card-number {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 30px;
    height: 30px;
    background: linear-gradient(135deg, #6366f1, #4f46e5);
    color: #fff;
    border-radius: 50%;
    font-weight: 700;
    font-size: 0.78rem;
    flex-shrink: 0;
}

.rh-card-meta {
    display: flex;
    flex-direction: column;
    min-width: 0;
}

.rh-card-code {
    font-weight: 600;
    font-size: 0.88rem;
    color: #1e293b;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.rh-card-date {
    font-size: 0.78rem;
    color: #94a3b8;
}

/* Product Row */
.rh-product {
    display: flex;
    gap: 0.85rem;
    padding: 0.85rem 1rem;
    align-items: center;
    border-bottom: 1px solid #f1f5f9;
}

.rh-product-img {
    width: 60px;
    height: 60px;
    border-radius: 8px;
    object-fit: cover;
    border: 1px solid #e2e8f0;
    flex-shrink: 0;
    background: #f8fafc;
}

.rh-product-info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 0.3rem;
}

.rh-product-name {
    font-weight: 600;
    font-size: 0.92rem;
    color: #1e293b;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.rh-product-attrs {
    display: flex;
    gap: 0.35rem;
}

.rh-product-code {
    font-size: 0.78rem;
    color: #94a3b8;
}

/* Stats Row */
.rh-stats {
    display: flex;
    border-bottom: 1px solid #f1f5f9;
}

.rh-stat {
    flex: 1;
    display: flex;
    align-items: center;
    gap: 0.4rem;
    padding: 0.65rem 1rem;
    font-size: 0.85rem;
}

.rh-stat:first-child {
    border-right: 1px solid #f1f5f9;
}

.rh-stat i {
    color: #6366f1;
    font-size: 0.85rem;
}

.rh-stat-label {
    color: #64748b;
}

.rh-stat-value {
    font-weight: 700;
    color: #1e293b;
    margin-left: auto;
}

/* Evidence */
.rh-evidence {
    padding: 0.75rem 1rem;
    background: #fffbeb;
    border-bottom: 1px solid #f1f5f9;
}

.rh-evidence-header {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    font-size: 0.82rem;
    font-weight: 600;
    color: #92400e;
    margin-bottom: 0.55rem;
}

.rh-evidence-header i {
    font-size: 0.9rem;
}

.rh-evidence-gallery {
    display: flex;
    gap: 0.5rem;
    flex-wrap: wrap;
}

.rh-evidence-thumb {
    position: relative;
    width: 60px;
    height: 60px;
    border-radius: 6px;
    overflow: hidden;
    cursor: pointer;
    border: 2px solid #fde68a;
    transition: border-color 0.2s, transform 0.2s;
}

.rh-evidence-thumb:hover {
    border-color: #f59e0b;
    transform: scale(1.06);
}

.rh-evidence-thumb img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.rh-evidence-overlay {
    position: absolute;
    inset: 0;
    background: rgba(0, 0, 0, 0.45);
    display: flex;
    align-items: center;
    justify-content: center;
    opacity: 0;
    transition: opacity 0.2s;
}

.rh-evidence-thumb:hover .rh-evidence-overlay {
    opacity: 1;
}

.rh-evidence-overlay i {
    color: #fff;
    font-size: 1rem;
}

/* Reason & Notes */
.rh-reason,
.rh-notes {
    display: flex;
    align-items: flex-start;
    gap: 0.5rem;
    padding: 0.65rem 1rem;
    font-size: 0.85rem;
    color: #475569;
    border-bottom: 1px solid #f1f5f9;
    line-height: 1.5;
}

.rh-reason i {
    color: #f59e0b;
    margin-top: 0.15rem;
    flex-shrink: 0;
}

.rh-notes i {
    color: #94a3b8;
    margin-top: 0.15rem;
    flex-shrink: 0;
}

/* Timeline */
.rh-timeline {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.6rem 1rem;
    font-size: 0.78rem;
    color: #94a3b8;
    background: #fafafa;
    border-radius: 0 0 10px 10px;
}

.rh-tl-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    flex-shrink: 0;
}

.rh-tl-created {
    background: #6366f1;
}

.rh-tl-processed {
    background: #10b981;
}

.rh-tl-line {
    width: 20px;
    height: 2px;
    background: #cbd5e1;
    flex-shrink: 0;
}

.rh-tl-text {
    white-space: nowrap;
}

/* Footer */
.rh-footer {
    display: flex;
    justify-content: flex-end;
    gap: 0.5rem;
}

.rh-footer-btn {
    border-radius: 8px !important;
    font-size: 0.85rem !important;
}

/* Fix alignment issues */
.quantity-input-group .p-button,
.quantity-input-group-detail .p-button {
    padding: 0 !important;
    min-width: 32px !important;
    height: 32px !important;
    display: flex !important;
    align-items: center !important;
    justify-content: center !important;
}

.quantity-input-group .p-inputnumber,
.quantity-input-group-detail .p-inputnumber {
    width: 100%;
}

.quantity-input-group .p-inputnumber-input,
.quantity-input-group-detail .p-inputnumber-input {
    text-align: center !important;
    padding: 0.5rem !important;
    border-radius: 4px !important;
}

/* (Old return history CSS replaced by rh- styles above) */

/* Evidence Viewer Modal */
.evidence-viewer {
    text-align: center;
}

.evidence-info h6 {
    margin: 0 0 0.5rem 0;
    font-size: 1.1rem;
    font-weight: 600;
    color: #1e293b;
}

.evidence-image-container {
    display: flex;
    justify-content: center;
    align-items: center;
    min-height: 300px;
    background: #f8fafc;
    border-radius: 8px;
    border: 1px solid #e2e8f0;
}

.evidence-full-image {
    max-width: 100%;
    max-height: 500px;
    object-fit: contain;
    border-radius: 6px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

/* Responsive Design */
@media (max-width: 768px) {
    .page-title {
        font-size: 2rem;
    }
    
    .rh-summary {
        flex-direction: column;
    }

    .rh-summary-divider {
        width: 100%;
        height: 1px;
    }

    .rh-product {
        flex-wrap: wrap;
    }

    .rh-stats {
        flex-direction: column;
    }

    .rh-stat:first-child {
        border-right: none;
        border-bottom: 1px solid #f1f5f9;
    }

    .rh-timeline {
        flex-wrap: wrap;
    }

    .rh-footer {
        flex-direction: column;
    }
    
    .header-content {
        flex-direction: column;
        align-items: flex-start;
        gap: 1rem;
    }

    .rg-filter-bar {
        flex-direction: column;
        align-items: stretch;
    }

    .rg-search-wrapper {
        min-width: 100%;
    }

    .rg-filter-actions {
        width: 100%;
    }

    .rg-status-dropdown {
        flex: 1;
        min-width: 0;
    }

    .rg-order-actions {
        flex-wrap: wrap;
    }

    .rg-act-btn {
        min-width: calc(50% - 0.25rem);
    }

    .od-info-banner {
        flex-direction: column;
        gap: 0;
    }

    .od-info-divider {
        width: 100%;
        height: 1px;
    }

    .od-info-item {
        padding: 0.6rem 0.75rem;
    }

    .od-status-bar {
        flex-direction: column;
        gap: 0.3rem;
        text-align: center;
    }

    .od-shipping-row {
        font-size: 0.82rem;
    }

    .od-phone-tag {
        margin-left: 0;
        margin-top: 0.2rem;
    }

    .od-product-row {
        gap: 0.5rem;
    }

    .od-product-img-sm {
        width: 48px;
        height: 48px;
    }

    .od-product-line-total {
        font-size: 0.82rem;
    }

    .od-product-top {
        flex-wrap: wrap;
    }

    .od-product-name {
        white-space: normal;
    }

    .od-summary-row {
        flex-direction: column;
    }

    .od-footer,
    .od-footer-actions {
        flex-direction: column;
        width: 100%;
    }

    .od-footer-btn,
    .od-return-btn {
        width: 100%;
        justify-content: center;
    }

    .ps-footer,
    .ps-footer-actions,
    .rf-footer,
    .rf-footer-actions,
    .cf-footer {
        flex-direction: column;
        width: 100%;
    }

    .ps-continue-btn,
    .rf-submit-btn {
        width: 100%;
        justify-content: center;
    }

    .images-preview-grid {
        grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
    }

    .rf-section {
        margin-left: -0.25rem;
        margin-right: -0.25rem;
        border-radius: 8px;
    }

    .rf-product-row {
        flex-wrap: wrap;
    }

    .product-summary-img {
        align-self: center;
    }

    .product-summary-quantity {
        justify-content: center;
        flex-wrap: wrap;
        gap: 0.5rem;
    }
}

@media (max-width: 576px) {
    .rg-page-header {
        padding: 1.25rem;
    }

    .rg-header-icon {
        display: none;
    }

    .rg-page-title {
        font-size: 1.35rem;
    }

    .rg-order-actions {
        flex-direction: column;
    }

    .rg-act-btn {
        width: 100%;
        min-width: 100%;
    }

    .od-footer,
    .ps-footer,
    .rf-footer,
    .form-footer {
        flex-direction: column;
        gap: 0.75rem;
    }

    .od-footer-actions,
    .ps-footer-actions,
    .rf-footer-actions,
    .submit-actions {
        width: 100%;
        justify-content: center;
    }

    .return-item-details {
        flex-direction: column;
        align-items: flex-start;
    }

    .return-quantities {
        width: 100%;
        min-width: unset;
    }

    .images-preview-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .submit-btn {
        min-width: 100% !important;
    }

    .confirm-footer {
        flex-direction: column;
        gap: 0.5rem;
    }

    .notice-list {
        padding-left: 1rem;
    }

    .product-summary-quantity {
        font-size: 0.8rem;
    }

    .quantity-value,
    .price-value {
        padding: 0.2rem 0.4rem;
        font-size: 0.8rem;
    }

    .confirm-item {
        flex-direction: column;
        gap: 0.5rem;
        text-align: left;
    }

    .confirm-value {
        text-align: left;
        max-width: 100%;
    }

    .total-row {
        flex-direction: column;
        gap: 0.5rem;
        text-align: center;
    }

    .upload-actions {
        flex-direction: column;
        align-items: center;
    }

    .select-file-btn,
    .remove-all-btn {
        width: 100%;
        min-width: unset;
    }
}

/* Loading States */
.upload-button.loading .upload-placeholder {
    opacity: 0.6;
}

.upload-button.loading .upload-icon {
    animation: pulse 1.5s ease-in-out infinite;
}

@keyframes pulse {
    0%,
    100% {  
        opacity: 1;
        transform: scale(1);
    }
    50% {
        opacity: 0.7;
        transform: scale(1.05);
    }
}

/* Accessibility */
.upload-button:focus-within {
    outline: 2px solid #3b82f6;
    outline-offset: 2px;
}

.remove-image-btn:focus {
    outline: 2px solid #ef4444;
    outline-offset: 2px;
}

/* Enhanced form elements */
.custom-reason-input,
.additional-note-input {
    transition: all 0.2s ease;
}

.custom-reason-input:focus,
.additional-note-input:focus {
    transform: translateY(-1px);
    box-shadow: 0 4px 12px rgba(59, 130, 246, 0.15);
}

.reason-dropdown.p-invalid {
    animation: shake 0.5s ease-in-out;
}

@keyframes shake {
    0%,
    100% {
        transform: translateX(0);
    }
    25% {
        transform: translateX(-5px);
    }
    75% {
        transform: translateX(5px);
    }
}
</style>

<!-- Unscoped styles for PrimeVue Dialog (teleported to body) -->
<style>
.ps-modal.p-dialog {
    max-height: 90vh !important;
    display: flex !important;
    flex-direction: column !important;
}

.ps-modal .p-dialog-content,
.rf-modal .p-dialog-content,
.cf-modal .p-dialog-content {
    padding: 0 !important;
    overflow: hidden !important;
    display: flex !important;
    flex-direction: column !important;
    min-height: 0 !important;
    flex: 1 !important;
}
</style>
