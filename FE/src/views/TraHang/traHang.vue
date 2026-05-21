<script setup>
import { useToast } from 'primevue/usetoast';
import { computed, onMounted, ref } from 'vue';

// ===== AUTHENTICATION & API SETUP =====
const API_BASE_URL = 'http://localhost:8080';
const API_ENDPOINTS = {
    chiTietTraHang: `${API_BASE_URL}/api/chi-tiet-tra-hang`,
    hoaDon: `${API_BASE_URL}/hoa-don`
};

function getAuthHeaders() {
    const token = localStorage.getItem('auth_token') || localStorage.getItem('token');
    if (token) {
        return {
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json',
            Accept: 'application/json'
        };
    }
    return {
        'Content-Type': 'application/json',
        Accept: 'application/json'
    };
}

async function fetchWithErrorHandling(url, options = {}) {
    try {
        const authHeaders = getAuthHeaders();
        const response = await fetch(url, {
            headers: {
                ...authHeaders,
                ...options.headers
            },
            ...options
        });

        if (!response.ok) {
            if (response.status === 401) {
                throw new Error('Authentication failed');
            }
            const errorData = await response.json().catch(() => ({}));
            throw new Error(errorData.message || `HTTP ${response.status}`);
        }

        return await response.json();
    } catch (error) {
        console.error(`API Error for ${url}:`, error);
        throw error;
    }
}

// ===== REACTIVE DATA =====
const toast = useToast();

// Main data
const invoicesWithReturns = ref([]);
const returnedProducts = ref([]);
const isLoading = ref(false);
const loadingMessage = ref('');

// Tab management
const activeTabIndex = ref(0);
const itemsPerPage = ref(10);
const currentPage = ref(0);

// Filters - Tab 1
const searchKeyword = ref('');
const returnStatusFilter = ref('');
const dateFilter = ref(null);
const showAdvancedFilter = ref(false);
const minRefund = ref(null);
const maxRefund = ref(null);
const invoiceTypeFilter = ref('');
const hasImageFilter = ref('');

// Filters - Tab 2
const productSearchKeyword = ref('');
const productStatusFilter = ref('');
const productImageFilter = ref('');

// Modals
const showReturnDetailModal = ref(false);
const showEvidenceModal = ref(false);
const showReasonModal = ref(false);
const showProcessAllModal = ref(false);
const showApprovalModal = ref(false);

// Selected items
const selectedInvoiceForReturn = ref(null);
const selectedInvoiceForProcessAll = ref(null);
const selectedEvidenceItem = ref(null);
const selectedReasonItem = ref(null);
const currentReturnItems = ref([]);
const selectedReturnForApproval = ref(null);
const approvalNote = ref('');
const restoreInventory = ref(true);

// ===== API FUNCTIONS =====

// Hàm refresh nhanh - chỉ reset loading state
function forceStopLoading() {
    console.log('🛑 Force stop loading...');
    isLoading.value = false;
    loadingMessage.value = '';
}


async function fetchAllReturnRequests() {
    try {
        console.log('🔄 Bắt đầu tải dữ liệu trả hàng...');
        
        // Fetch tất cả yêu cầu trả hàng từ tất cả hóa đơn
        const allInvoices = await fetchWithErrorHandling(API_ENDPOINTS.hoaDon);
        console.log('📋 Đã tải danh sách hóa đơn:', allInvoices?.length || 0);
        
        const allReturns = [];
        const invoiceMap = new Map();

        if (allInvoices && Array.isArray(allInvoices)) {
            let processedCount = 0;
            
            for (const invoice of allInvoices) {
                try {
                    // Lấy chi tiết trả hàng cho từng hóa đơn
                    const returnResponse = await fetchWithErrorHandling(`${API_ENDPOINTS.chiTietTraHang}/by-hoa-don/${invoice.id}`);

                    if (returnResponse && returnResponse.success && returnResponse.data && returnResponse.data.length > 0) {
                        // Sử dụng tienHoan/donGiaHoanTra đã tính đúng từ backend
                        // Backend đã phân bổ voucher theo tỷ lệ trong convertToDTO
                        const augmentedItems = returnResponse.data.map(item => {
                            // Nếu backend đã trả donGiaHoanTra đúng → tính tienHoan từ đó
                            if (item.donGiaHoanTra != null && item.donGiaHoanTra < (item.giaBan || 0)) {
                                return { ...item, tienHoan: Math.floor(item.donGiaHoanTra * (item.soLuong || 1)) };
                            }
                            // Fallback: tính từ voucher của hóa đơn nếu backend trả giá gốc
                            const voucherList = invoice.chiTietVoucherList || [];
                            if (voucherList.length > 0) {
                                const cv = voucherList[0];
                                const tongTienGoc = cv.giaTriDonHang || 0;
                                let tongGiam = cv.soTienGiam || 0;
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
                                    const tyLeGiam = tongGiam / tongTienGoc;
                                    const giaBan = item.giaBan || 0;
                                    const donGia = Math.floor(giaBan * (1 - tyLeGiam));
                                    return { ...item, donGiaHoanTra: donGia, tienHoan: Math.floor(donGia * (item.soLuong || 1)) };
                                }
                            }
                            return item;
                        });

                        // Thêm vào danh sách tổng
                        allReturns.push(...augmentedItems);

                        // Tạo invoice có trả hàng
                        if (!invoiceMap.has(invoice.id)) {
                            invoiceMap.set(invoice.id, {
                                ...invoice,
                                returnItems: []
                            });
                        }
                        invoiceMap.get(invoice.id).returnItems.push(...augmentedItems);
                    }
                    
                    processedCount++;
                    if (processedCount % 10 === 0) {
                        console.log(`📊 Đã xử lý ${processedCount}/${allInvoices.length} hóa đơn`);
                    }
                } catch (error) {
                    console.warn(`⚠️ Không thể lấy trả hàng cho hóa đơn ${invoice.id}:`, error.message);
                }
            }
        } else {
            console.warn('⚠️ Không có dữ liệu hóa đơn hoặc format không đúng:', allInvoices);
        }

        returnedProducts.value = allReturns;
        invoicesWithReturns.value = Array.from(invoiceMap.values());

        console.log('✅ Hoàn thành tải dữ liệu:', {
            totalReturns: allReturns.length,
            invoicesWithReturns: invoiceMap.size
        });

        return { returns: allReturns, invoices: Array.from(invoiceMap.values()) };
    } catch (error) {
        console.error('❌ Lỗi khi tải dữ liệu trả hàng:', error);
        
        // Reset dữ liệu khi có lỗi
        returnedProducts.value = [];
        invoicesWithReturns.value = [];
        
        throw error;
    }
}

async function fetchAllData() {
    // Đảm bảo reset loading state trước khi bắt đầu
    isLoading.value = true;
    loadingMessage.value = 'Đang tải dữ liệu trả hàng...';

    try {
        console.log('🚀 Bắt đầu fetchAllData...');
        await fetchAllReturnRequests();

        console.log('✅ fetchAllData hoàn thành thành công');
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: `Đã tải ${returnedProducts.value.length} yêu cầu trả hàng từ ${invoicesWithReturns.value.length} hóa đơn`,
            life: 3000
        });
    } catch (error) {
        console.error('❌ Lỗi trong fetchAllData:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi tải dữ liệu',
            detail: `Không thể kết nối đến server: ${error.message}`,
            life: 5000
        });

        // Sample data for development - chỉ khi cần thiết
        console.log('🔧 Tạo dữ liệu mẫu để test...');
        createSampleData();
    } finally {
        // Đảm bảo luôn tắt loading
        console.log('🔄 Tắt loading state...');
        isLoading.value = false;
        loadingMessage.value = '';
        
        // Double check sau 100ms để đảm bảo
        setTimeout(() => {
            if (isLoading.value) {
                console.warn('⚠️ Loading vẫn còn bật, force tắt...');
                isLoading.value = false;
                loadingMessage.value = '';
            }
        }, 100);
    }
}

async function approveReturn(returnItem) {
    // Mở modal để chọn cách duyệt (hoàn kho hoặc không hoàn kho)
    openApprovalModal(returnItem);
}

async function rejectReturn(returnItem) {
    const reason = prompt('Nhập lý do từ chối:');
    if (!reason || reason.trim() === '') {
        toast.add({
            severity: 'warn',
            summary: 'Cảnh báo',
            detail: 'Vui lòng nhập lý do từ chối',
            life: 3000
        });
        return;
    }

    try {
        const response = await fetchWithErrorHandling(`${API_ENDPOINTS.chiTietTraHang}/${returnItem.id}/reject`, {
            method: 'PUT',
            body: JSON.stringify({ lyDoTuChoi: reason })
        });

        if (response.success) {
            // Update local data
            const productIndex = returnedProducts.value.findIndex((p) => p.id === returnItem.id);
            if (productIndex !== -1) {
                returnedProducts.value[productIndex].trangThaiHoaDon = 'REJECTED';
            }

            // Update in current modal if open
            if (currentReturnItems.value.length > 0) {
                const modalIndex = currentReturnItems.value.findIndex((p) => p.id === returnItem.id);
                if (modalIndex !== -1) {
                    currentReturnItems.value[modalIndex].trangThaiHoaDon = 'REJECTED';
                }
            }

            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: 'Đã từ chối yêu cầu trả hàng',
                life: 3000
            });

            await refreshAllData();
        }
    } catch (error) {
        console.error('Error rejecting return:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Không thể từ chối yêu cầu trả hàng',
            life: 3000
        });
    }
}

// ===== MODAL FUNCTIONS =====
async function viewReturnDetails(invoice) {
    selectedInvoiceForReturn.value = invoice;
    currentReturnItems.value = invoice.returnItems || [];
    showReturnDetailModal.value = true;
}

function closeReturnDetailModal() {
    showReturnDetailModal.value = false;
    selectedInvoiceForReturn.value = null;
    currentReturnItems.value = [];
}

function showEvidenceImage(item) {
    selectedEvidenceItem.value = item;
    showEvidenceModal.value = true;
}

function closeEvidenceModal() {
    showEvidenceModal.value = false;
    selectedEvidenceItem.value = null;
}

function showFullReason(item) {
    selectedReasonItem.value = item;
    showReasonModal.value = true;
}

function closeReasonModal() {
    showReasonModal.value = false;
    selectedReasonItem.value = null;
}

function processAllReturns(invoice) {
    selectedInvoiceForProcessAll.value = invoice;
    showProcessAllModal.value = true;
}

function closeProcessAllModal() {
    showProcessAllModal.value = false;
    selectedInvoiceForProcessAll.value = null;
}

async function approveAllReturns() {
    if (!selectedInvoiceForProcessAll.value) return;

    const pendingItems = selectedInvoiceForProcessAll.value.returnItems.filter((item) => item.trangThaiHoaDon === 'PENDING');

    try {
        for (const item of pendingItems) {
            await approveReturn(item);
        }

        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: `Đã chấp nhận ${pendingItems.length} yêu cầu trả hàng`,
            life: 3000
        });

        closeProcessAllModal();
    } catch (error) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Có lỗi khi xử lý hàng loạt',
            life: 3000
        });
    }
}

async function rejectAllReturns() {
    const reason = prompt('Nhập lý do từ chối tất cả:');
    if (!reason || reason.trim() === '') return;

    if (!selectedInvoiceForProcessAll.value) return;

    const pendingItems = selectedInvoiceForProcessAll.value.returnItems.filter((item) => item.trangThaiHoaDon === 'PENDING');

    try {
        for (const item of pendingItems) {
            const response = await fetchWithErrorHandling(`${API_ENDPOINTS.chiTietTraHang}/${item.id}/reject`, {
                method: 'PUT',
                body: JSON.stringify({ lyDoTuChoi: reason })
            });
        }

        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: `Đã từ chối ${pendingItems.length} yêu cầu trả hàng`,
            life: 3000
        });

        closeProcessAllModal();
        await refreshAllData();
    } catch (error) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Có lỗi khi xử lý hàng loạt',
            life: 3000
        });
    }
}

// ===== APPROVAL WITH INVENTORY OPTIONS =====
function openApprovalModal(returnItem) {
    selectedReturnForApproval.value = returnItem;
    approvalNote.value = '';
    restoreInventory.value = true;
    showApprovalModal.value = true;
}

function closeApprovalModal() {
    showApprovalModal.value = false;
    selectedReturnForApproval.value = null;
    approvalNote.value = '';
    restoreInventory.value = true;
}

async function confirmApproval() {
    if (!selectedReturnForApproval.value) return;

    try {
        let endpoint = restoreInventory.value
            ? `${API_ENDPOINTS.chiTietTraHang}/${selectedReturnForApproval.value.id}/approve-with-inventory`
            : `${API_ENDPOINTS.chiTietTraHang}/${selectedReturnForApproval.value.id}/approve-no-inventory`;

        let response;
        try {
            response = await fetchWithErrorHandling(endpoint, {
                method: 'PUT',
                body: JSON.stringify({
                    ghiChu: approvalNote.value || (restoreInventory.value ? 'Đã chấp nhận trả hàng và hoàn kho' : 'Đã chấp nhận trả hàng không hoàn kho')
                })
            });
        } catch (err) {
            // Fallback to legacy approve endpoint if specialized one not available
            console.warn('Specialized approve endpoint failed, falling back to /approve. Error:', err?.message);
            endpoint = `${API_ENDPOINTS.chiTietTraHang}/${selectedReturnForApproval.value.id}/approve`;
            response = await fetchWithErrorHandling(endpoint, {
                method: 'PUT',
                body: JSON.stringify({
                    ghiChu: approvalNote.value || 'Đã chấp nhận trả hàng'
                })
            });
        }

        if (response.success) {
            // Cập nhật local state
            const id = selectedReturnForApproval.value.id;
            const idx = returnedProducts.value.findIndex((p) => p.id === id);
            if (idx !== -1) returnedProducts.value[idx].trangThaiHoaDon = 'APPROVED';

            if (currentReturnItems.value.length > 0) {
                const midx = currentReturnItems.value.findIndex((p) => p.id === id);
                if (midx !== -1) currentReturnItems.value[midx].trangThaiHoaDon = 'APPROVED';
            }

            const inventoryMsg = restoreInventory.value ? ' và đã hoàn lại kho' : ' nhưng không hoàn kho';
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã chấp nhận yêu cầu trả hàng${inventoryMsg}`,
                life: 3000
            });

            closeApprovalModal();
            await refreshAllData();
        }
    } catch (error) {
        console.error('Error approving return:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: `Không thể chấp nhận yêu cầu trả hàng: ${error?.message || 'Đã xảy ra lỗi'}`,
            life: 3000
        });
    }
}

// ===== UTILITY FUNCTIONS =====
function createImageUrl(imagePath) {
    if (!imagePath) return null;
    if (imagePath.startsWith('http://') || imagePath.startsWith('https://')) return imagePath;
    return API_BASE_URL + '/' + imagePath.replace(/^\//, '');
}

function formatDate(date) {
    if (!date) return 'N/A';

    // API trả về dạng "dd/MM/yyyy HH:mm:ss" — parse thủ công
    if (typeof date === 'string') {
        const match = date.match(/^(\d{2})\/(\d{2})\/(\d{4})\s+(\d{2}):(\d{2})/);
        if (match) {
            const [, dd, mm, yyyy, hh, mi] = match;
            return `${hh}:${mi} ${dd}/${mm}/${yyyy}`;
        }
        // Fallback: "yyyy-MM-dd HH:mm:ss"
        const match2 = date.match(/^(\d{4})-(\d{2})-(\d{2})\s+(\d{2}):(\d{2})/);
        if (match2) {
            const [, yyyy, mm, dd, hh, mi] = match2;
            return `${hh}:${mi} ${dd}/${mm}/${yyyy}`;
        }
    }

    const parsedDate = new Date(date);
    if (isNaN(parsedDate.getTime())) return 'N/A';

    const day = String(parsedDate.getDate()).padStart(2, '0');
    const month = String(parsedDate.getMonth() + 1).padStart(2, '0');
    const year = parsedDate.getFullYear();
    const hours = String(parsedDate.getHours()).padStart(2, '0');
    const minutes = String(parsedDate.getMinutes()).padStart(2, '0');

    return `${hours}:${minutes} ${day}/${month}/${year}`;
}

function formatCurrency(amount) {
    if (!amount && amount !== 0) return '0 ₫';
    return new Intl.NumberFormat('vi-VN', {
        style: 'currency',
        currency: 'VND'
    }).format(amount);
}

function getInitials(name) {
    if (!name) return 'KH';
    return name
        .split(' ')
        .map((word) => word.charAt(0))
        .join('')
        .toUpperCase()
        .slice(0, 2);
}

function getCustomerName(invoice) {
    return invoice.tenKhachHang || invoice.tenNguoiDung || 'Khách lẻ';
}

function getReturnStatusLabel(status) {
    const statusMap = {
        PENDING: 'Chờ xử lý',
        APPROVED: 'Đã chấp nhận',
        REJECTED: 'Đã từ chối'
    };
    return statusMap[status] || status;
}

function getReturnStatusSeverity(status) {
    const severityMap = {
        PENDING: 'warning',
        APPROVED: 'success',
        REJECTED: 'danger'
    };
    return severityMap[status] || 'secondary';
}

function formatReasonPreview(reason, maxLength = 50) {
    if (!reason) return 'Không có';
    if (reason.length <= maxLength) return reason;
    return reason.substring(0, maxLength) + '...';
}

function getReturnRequestCount(invoice) {
    return invoice.returnItems ? invoice.returnItems.length : 0;
}

function getTotalRefundAmount(invoice) {
    if (!invoice.returnItems) return 0;
    return invoice.returnItems
        .filter((item) => item.trangThaiHoaDon !== 'REJECTED')
        .reduce((total, item) => total + (item.tienHoan || 0), 0);
}

function getPendingCount(invoice) {
    if (!invoice.returnItems) return 0;
    return invoice.returnItems.filter((item) => item.trangThaiHoaDon === 'PENDING').length;
}

function getProcessedCount(invoice) {
    if (!invoice.returnItems) return 0;
    return invoice.returnItems.filter((item) => ['APPROVED', 'REJECTED'].includes(item.trangThaiHoaDon)).length;
}

function viewProductReturnHistory(product) {
    toast.add({
        severity: 'info',
        summary: 'Thông báo',
        detail: 'Chức năng xem lịch sử sản phẩm đang phát triển',
        life: 3000
    });
}

function getPlaceholderImage() {
    return 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjAwIiBoZWlnaHQ9IjIwMCIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48cmVjdCB3aWR0aD0iMjAwIiBoZWlnaHQ9IjIwMCIgZmlsbD0iI2Y4ZjlmYSIvPjx0ZXh0IHg9IjUwJSIgeT0iNTAlIiB0ZXh0LWFuY2hvcj0ibWlkZGxlIiBkeT0iLjNlbSIgZm9udC1mYW1pbHk9IkFyaWFsLCBzYW5zLXNlcmlmIiBmb250LXNpemU9IjE0IiBmaWxsPSIjNmM3NTdkIj5Ow6RuZyBjw7MgYW5oPC90ZXh0Pjwvc3ZnPg==';
}

function handleImageError(event) {
    event.target.src = getPlaceholderImage();
}

// ===== FILTER FUNCTIONS =====
function onSearch() {
    // Auto trigger filter
}

function onProductSearch() {
    // Auto trigger filter
}

function applyFilters() {
    // Filters will be applied through computed properties
}

function applyProductFilters() {
    // Filters will be applied through computed properties
}

function clearAllFilters() {
    searchKeyword.value = '';
    returnStatusFilter.value = '';
    dateFilter.value = null;
    minRefund.value = null;
    maxRefund.value = null;
    invoiceTypeFilter.value = '';
    hasImageFilter.value = '';
}

function clearProductFilters() {
    productSearchKeyword.value = '';
    productStatusFilter.value = '';
    productImageFilter.value = '';
}

function onTabChange(event) {
    activeTabIndex.value = event.index;
}

async function refreshAllData() {
    await fetchAllData();
}

function exportData() {
    try {
        const headers = ['Mã HĐ', 'Khách hàng', 'Số yêu cầu', 'Tiền hoàn', 'Trạng thái'];
        const csvData = filteredInvoicesWithReturns.value.map((invoice) => [
            invoice.maHoaDon,
            getCustomerName(invoice),
            getReturnRequestCount(invoice),
            getTotalRefundAmount(invoice),
            `${getPendingCount(invoice)} chờ, ${getProcessedCount(invoice)} xong`
        ]);

        const csvContent = [headers.join(','), ...csvData.map((row) => row.map((field) => `"${field}"`).join(','))].join('\n');

        const BOM = '\uFEFF';
        const blob = new Blob([BOM + csvContent], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        const url = URL.createObjectURL(blob);

        const now = new Date();
        const dateStr = now.toISOString().split('T')[0];
        const filename = `DonHang_TraHang_${dateStr}.csv`;

        link.setAttribute('href', url);
        link.setAttribute('download', filename);
        link.style.visibility = 'hidden';
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);

        toast.add({
            severity: 'success',
            summary: 'Xuất dữ liệu thành công',
            detail: `Đã xuất ${filteredInvoicesWithReturns.value.length} đơn hàng`,
            life: 3000
        });
    } catch (error) {
        console.error('Error exporting data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi xuất dữ liệu',
            detail: 'Có lỗi xảy ra khi xuất file',
            life: 3000
        });
    }
}

function exportProductData() {
    try {
        const headers = ['Sản phẩm', 'Mã HĐ', 'Khách hàng', 'SL trả', 'Tiền hoàn', 'Lý do', 'Trạng thái'];
        const csvData = filteredReturnedProducts.value.map((product) => [product.tenSanPham, product.maHoaDon, product.tenKhachHang, product.soLuong, product.tienHoan, product.lyDo || 'Không có', getReturnStatusLabel(product.trangThaiHoaDon)]);

        const csvContent = [headers.join(','), ...csvData.map((row) => row.map((field) => `"${field}"`).join(','))].join('\n');

        const BOM = '\uFEFF';
        const blob = new Blob([BOM + csvContent], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        const url = URL.createObjectURL(blob);

        const now = new Date();
        const dateStr = now.toISOString().split('T')[0];
        const filename = `SanPham_TraHang_${dateStr}.csv`;

        link.setAttribute('href', url);
        link.setAttribute('download', filename);
        link.style.visibility = 'hidden';
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);

        toast.add({
            severity: 'success',
            summary: 'Xuất dữ liệu thành công',
            detail: `Đã xuất ${filteredReturnedProducts.value.length} sản phẩm`,
            life: 3000
        });
    } catch (error) {
        console.error('Error exporting product data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi xuất dữ liệu',
            detail: 'Có lỗi xảy ra khi xuất file',
            life: 3000
        });
    }
}

// ===== COMPUTED PROPERTIES =====
const filteredInvoicesWithReturns = computed(() => {
    let filtered = [...invoicesWithReturns.value];

    // Search filter
    if (searchKeyword.value.trim()) {
        const keyword = searchKeyword.value.toLowerCase();
        filtered = filtered.filter((invoice) => invoice.maHoaDon.toLowerCase().includes(keyword) || getCustomerName(invoice).toLowerCase().includes(keyword));
    }

    // Status filter
    if (returnStatusFilter.value) {
        filtered = filtered.filter((invoice) => invoice.returnItems.some((item) => item.trangThaiHoaDon === returnStatusFilter.value));
    }

    // Date filter
    if (dateFilter.value) {
        const filterDate = new Date(dateFilter.value).toDateString();
        filtered = filtered.filter((invoice) => {
            const invoiceDate = new Date(invoice.ngayTao).toDateString();
            return invoiceDate === filterDate;
        });
    }

    // Advanced filters
    if (minRefund.value || maxRefund.value) {
        filtered = filtered.filter((invoice) => {
            const refundAmount = getTotalRefundAmount(invoice);
            const min = minRefund.value || 0;
            const max = maxRefund.value || Infinity;
            return refundAmount >= min && refundAmount <= max;
        });
    }

    if (invoiceTypeFilter.value) {
        filtered = filtered.filter((invoice) => invoice.loaiHoaDon === invoiceTypeFilter.value);
    }

    if (hasImageFilter.value) {
        const hasImage = hasImageFilter.value === 'true';
        filtered = filtered.filter((invoice) => invoice.returnItems.some((item) => (hasImage ? item.duongDanAnh : !item.duongDanAnh)));
    }

    return filtered;
});

const filteredReturnedProducts = computed(() => {
    let filtered = [...returnedProducts.value];

    // Search filter
    if (productSearchKeyword.value.trim()) {
        const keyword = productSearchKeyword.value.toLowerCase();
        filtered = filtered.filter((product) => product.tenSanPham.toLowerCase().includes(keyword) || product.maSanPham.toLowerCase().includes(keyword) || (product.maSKU && product.maSKU.toLowerCase().includes(keyword)));
    }

    // Status filter
    if (productStatusFilter.value) {
        filtered = filtered.filter((product) => product.trangThaiHoaDon === productStatusFilter.value);
    }

    // Image filter
    if (productImageFilter.value) {
        const hasImage = productImageFilter.value === 'true';
        filtered = filtered.filter((product) => (hasImage ? product.duongDanAnh : !product.duongDanAnh));
    }

    return filtered;
});

const paginatedReturnedProducts = computed(() => {
    const start = currentPage.value * itemsPerPage.value;
    const end = start + itemsPerPage.value;
    return filteredReturnedProducts.value.slice(start, end);
});

// Statistics
const totalReturnRequests = computed(() => returnedProducts.value.length);

const pendingReturns = computed(() => returnedProducts.value.filter((p) => p.trangThaiHoaDon === 'PENDING').length);

const processedReturns = computed(() => returnedProducts.value.filter((p) => ['APPROVED', 'REJECTED'].includes(p.trangThaiHoaDon)).length);

const totalRefundAmount = computed(() => returnedProducts.value.filter((p) => p.trangThaiHoaDon === 'APPROVED').reduce((total, p) => total + (p.tienHoan || 0), 0));

const totalReturnProducts = computed(() => returnedProducts.value.reduce((total, p) => total + (p.soLuong || 0), 0));

const uniqueProductCount = computed(() => {
    const productIds = new Set(returnedProducts.value.map((p) => p.chiTietSanPhamId));
    return productIds.size;
});

const processingRate = computed(() => {
    if (totalReturnRequests.value === 0) return 0;
    return Math.round((processedReturns.value / totalReturnRequests.value) * 100);
});

// ===== SAMPLE DATA FUNCTION =====
function createSampleData() {
    // Sample data for development/testing
    const sampleReturns = [
        {
            id: 1,
            hoaDonId: 1,
            maHoaDon: 'HD001',
            tenKhachHang: 'Nguyễn Văn A',
            sdtKhachHang: '0912345671',
            tenSanPham: 'Giày Nike Air Max',
            maSanPham: 'SP001',
            soLuong: 1,
            tienHoan: 1200000,
            lyDo: 'Sản phẩm không đúng size',
            trangThaiHoaDon: 'PENDING',
            ngayTaoTraHang: new Date(),
            duongDanAnh: null
        }
    ];

    returnedProducts.value = sampleReturns;

    // Group sample data
    const invoiceMap = new Map();
    sampleReturns.forEach((item) => {
        if (!invoiceMap.has(item.hoaDonId)) {
            invoiceMap.set(item.hoaDonId, {
                id: item.hoaDonId,
                maHoaDon: item.maHoaDon,
                tenKhachHang: item.tenKhachHang,
                sdt: item.sdtKhachHang,
                ngayTao: new Date(),
                tongTien: 2400000,
                returnItems: []
            });
        }
        invoiceMap.get(item.hoaDonId).returnItems.push(item);
    });

    invoicesWithReturns.value = Array.from(invoiceMap.values());
}

// ===== LIFECYCLE HOOKS =====
onMounted(() => {
    fetchAllData();
});
</script>

<template>
    <div class="tr-page">
        <Toast />

        <!-- Loading -->
        <div v-if="isLoading" class="tr-loading">
            <ProgressSpinner style="width: 48px; height: 48px" strokeWidth="5" />
            <span class="tr-loading-text">{{ loadingMessage }}</span>
        </div>

        <!-- Page Header -->
        <div class="tr-header">
            <div class="tr-header-top">
                <div>
                    <h1 class="tr-title">Quản Lý Trả Hàng</h1>
                    <p class="tr-subtitle">Theo dõi và xử lý yêu cầu trả hàng từ khách hàng</p>
                </div>
                <div class="tr-header-actions">
                    <button @click="refreshAllData" :disabled="isLoading" class="tr-btn tr-btn--outline">
                        <i :class="isLoading ? 'pi pi-spinner pi-spin' : 'pi pi-refresh'"></i>
                        <span>{{ isLoading ? 'Đang tải...' : 'Làm mới' }}</span>
                    </button>
                    <button @click="exportData" class="tr-btn tr-btn--primary">
                        <i class="pi pi-download"></i>
                        <span>Xuất dữ liệu</span>
                    </button>
                </div>
            </div>

            <!-- Tabs -->
            <div class="tr-tabs">
                <button class="tr-tab" :class="{ 'tr-tab--active': activeTabIndex === 0 }" @click="activeTabIndex = 0">
                    <i class="pi pi-shopping-cart"></i>
                    <span>Đơn hàng có trả</span>
                    <span class="tr-tab-badge">{{ invoicesWithReturns.length }}</span>
                </button>
                <button class="tr-tab" :class="{ 'tr-tab--active': activeTabIndex === 1 }" @click="activeTabIndex = 1">
                    <i class="pi pi-box"></i>
                    <span>Sản phẩm trả về</span>
                    <span class="tr-tab-badge">{{ totalReturnProducts }}</span>
                </button>
            </div>
        </div>

        <!-- Stats -->
        <div class="tr-stats">
            <div class="tr-stat">
                <div class="tr-stat-icon tr-stat-icon--amber">
                    <i class="pi pi-refresh"></i>
                </div>
                <div class="tr-stat-body">
                    <span class="tr-stat-label">Tổng yêu cầu</span>
                    <span class="tr-stat-value">{{ totalReturnRequests }}</span>
                    <div class="tr-stat-tags">
                        <span class="tr-badge tr-badge--red">Chờ: {{ pendingReturns }}</span>
                        <span class="tr-badge tr-badge--green">Xong: {{ processedReturns }}</span>
                    </div>
                </div>
            </div>
            <div class="tr-stat">
                <div class="tr-stat-icon tr-stat-icon--red">
                    <i class="pi pi-wallet"></i>
                </div>
                <div class="tr-stat-body">
                    <span class="tr-stat-label">Tiền hoàn</span>
                    <span class="tr-stat-value">{{ formatCurrency(totalRefundAmount) }}</span>
                    <span class="tr-badge tr-badge--gray">{{ processedReturns }} đơn</span>
                </div>
            </div>
            <div class="tr-stat">
                <div class="tr-stat-icon tr-stat-icon--blue">
                    <i class="pi pi-box"></i>
                </div>
                <div class="tr-stat-body">
                    <span class="tr-stat-label">Sản phẩm trả</span>
                    <span class="tr-stat-value">{{ totalReturnProducts }}</span>
                    <span class="tr-badge tr-badge--indigo">{{ uniqueProductCount }} loại</span>
                </div>
            </div>
            <div class="tr-stat">
                <div class="tr-stat-icon tr-stat-icon--green">
                    <i class="pi pi-chart-pie"></i>
                </div>
                <div class="tr-stat-body">
                    <span class="tr-stat-label">Tỷ lệ xử lý</span>
                    <span class="tr-stat-value">{{ processingRate }}%</span>
                    <span class="tr-badge tr-badge--amber">{{ pendingReturns }} chờ</span>
                </div>
            </div>
        </div>

        <!-- ===== TAB 1: Orders ===== -->
        <div v-if="activeTabIndex === 0" class="tr-panel">
            <!-- Filters -->
            <div class="tr-filter">
                <div class="tr-filter-row">
                    <div class="tr-field tr-field--grow">
                        <label class="tr-label">Tìm kiếm</label>
                        <div class="tr-input-icon">
                            <i class="pi pi-search"></i>
                            <input v-model="searchKeyword" @input="onSearch" class="tr-input" placeholder="Mã hóa đơn, khách hàng..." />
                        </div>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Trạng thái</label>
                        <select v-model="returnStatusFilter" @change="applyFilters" class="tr-select">
                            <option value="">Tất cả</option>
                            <option value="PENDING">Chờ xử lý</option>
                            <option value="APPROVED">Đã chấp nhận</option>
                            <option value="REJECTED">Đã từ chối</option>
                        </select>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Ngày tạo</label>
                        <Calendar v-model="dateFilter" @date-select="applyFilters" placeholder="Chọn ngày" dateFormat="dd/mm/yy" class="tr-calendar" />
                    </div>
                    <div class="tr-field tr-field--actions">
                        <button @click="clearAllFilters" class="tr-btn tr-btn--ghost">
                            <i class="pi pi-filter-slash"></i> Xóa lọc
                        </button>
                        <button @click="showAdvancedFilter = !showAdvancedFilter" class="tr-btn tr-btn--ghost">
                            <i class="pi pi-filter"></i> Nâng cao
                        </button>
                    </div>
                </div>

                <!-- Advanced -->
                <div v-if="showAdvancedFilter" class="tr-filter-advanced">
                    <div class="tr-field">
                        <label class="tr-label">Khoảng tiền hoàn</label>
                        <div class="tr-range">
                            <InputNumber v-model="minRefund" placeholder="Từ" mode="currency" currency="VND" locale="vi-VN" />
                            <span class="tr-range-sep">—</span>
                            <InputNumber v-model="maxRefund" placeholder="Đến" mode="currency" currency="VND" locale="vi-VN" />
                        </div>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Loại hóa đơn</label>
                        <select v-model="invoiceTypeFilter" class="tr-select">
                            <option value="">Tất cả</option>
                            <option value="ONLINE">Online</option>
                            <option value="OFFLINE">POS</option>
                        </select>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Ảnh minh chứng</label>
                        <select v-model="hasImageFilter" class="tr-select">
                            <option value="">Tất cả</option>
                            <option value="true">Có ảnh</option>
                            <option value="false">Không có ảnh</option>
                        </select>
                    </div>
                </div>
            </div>

            <!-- Table -->
            <div class="tr-table-wrap">
                <DataTable
                    :value="filteredInvoicesWithReturns"
                    dataKey="id"
                    :paginator="true"
                    :rows="itemsPerPage"
                    :loading="isLoading"
                    paginatorTemplate="FirstPageLink PrevPageLink PageLinks NextPageLink LastPageLink CurrentPageReport RowsPerPageDropdown"
                    :rowsPerPageOptions="[10, 25, 50, 100]"
                    currentPageReportTemplate="Hiển thị {first} đến {last} trong tổng số {totalRecords} đơn hàng"
                    class="tr-datatable"
                    responsiveLayout="scroll"
                >
                    <Column field="maHoaDon" header="Mã HĐ" sortable style="min-width: 10rem">
                        <template #body="{ data }">
                            <span class="tr-code">{{ data.maHoaDon }}</span>
                        </template>
                    </Column>

                    <Column field="tenKhachHang" header="Khách hàng" style="min-width: 14rem">
                        <template #body="{ data }">
                            <div class="tr-customer">
                                <div class="tr-avatar">{{ getInitials(getCustomerName(data)) }}</div>
                                <div>
                                    <div class="tr-customer-name">{{ getCustomerName(data) }}</div>
                                    <div v-if="data.sdt" class="tr-customer-phone"><i class="pi pi-phone"></i> {{ data.sdt }}</div>
                                </div>
                            </div>
                        </template>
                    </Column>

                    <Column field="ngayTao" header="Ngày đặt" sortable style="min-width: 11rem">
                        <template #body="{ data }">
                            <span class="tr-date">{{ formatDate(data.ngayTao) }}</span>
                        </template>
                    </Column>

                    <Column field="tongTien" header="Tổng tiền" sortable style="min-width: 10rem">
                        <template #body="{ data }">
                            <span class="tr-price tr-price--green">{{ formatCurrency(data.tongTien) }}</span>
                        </template>
                    </Column>

                    <Column header="Yêu cầu trả" style="min-width: 8rem">
                        <template #body="{ data }">
                            <span class="tr-badge tr-badge--amber">
                                <i class="pi pi-refresh"></i> {{ getReturnRequestCount(data) }}
                            </span>
                        </template>
                    </Column>

                    <Column header="Tiền hoàn" style="min-width: 10rem">
                        <template #body="{ data }">
                            <span class="tr-price tr-price--red">{{ formatCurrency(getTotalRefundAmount(data)) }}</span>
                        </template>
                    </Column>

                    <Column header="Trạng thái" style="min-width: 10rem">
                        <template #body="{ data }">
                            <div class="tr-status-group">
                                <span v-if="getPendingCount(data) > 0" class="tr-status tr-status--pending">{{ getPendingCount(data) }} chờ</span>
                                <span v-if="getProcessedCount(data) > 0" class="tr-status tr-status--done">{{ getProcessedCount(data) }} xong</span>
                            </div>
                        </template>
                    </Column>

                    <Column header="Thao tác" style="min-width: 10rem">
                        <template #body="{ data }">
                            <div class="tr-actions">
                                <button @click="viewReturnDetails(data)" class="tr-icon-btn" title="Xem chi tiết">
                                    <i class="pi pi-eye"></i>
                                </button>
                                <button v-if="getPendingCount(data) > 0" @click="processAllReturns(data)" class="tr-icon-btn tr-icon-btn--warn" title="Xử lý tất cả">
                                    <i class="pi pi-cog"></i>
                                </button>
                            </div>
                        </template>
                    </Column>

                    <template #empty>
                        <div class="tr-empty">
                            <i class="pi pi-inbox"></i>
                            <h4>Chưa có đơn hàng trả</h4>
                            <p>Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm</p>
                        </div>
                    </template>
                </DataTable>
            </div>
        </div>

        <!-- ===== TAB 2: Products ===== -->
        <div v-if="activeTabIndex === 1" class="tr-panel">
            <!-- Filters -->
            <div class="tr-filter">
                <div class="tr-filter-row">
                    <div class="tr-field tr-field--grow">
                        <label class="tr-label">Tìm kiếm sản phẩm</label>
                        <div class="tr-input-icon">
                            <i class="pi pi-search"></i>
                            <input v-model="productSearchKeyword" @input="onProductSearch" class="tr-input" placeholder="Tên sản phẩm, mã..." />
                        </div>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Trạng thái</label>
                        <select v-model="productStatusFilter" @change="applyProductFilters" class="tr-select">
                            <option value="">Tất cả</option>
                            <option value="PENDING">Chờ xử lý</option>
                            <option value="APPROVED">Đã chấp nhận</option>
                            <option value="REJECTED">Đã từ chối</option>
                        </select>
                    </div>
                    <div class="tr-field">
                        <label class="tr-label">Ảnh minh chứng</label>
                        <select v-model="productImageFilter" @change="applyProductFilters" class="tr-select">
                            <option value="">Tất cả</option>
                            <option value="true">Có ảnh</option>
                            <option value="false">Không có ảnh</option>
                        </select>
                    </div>
                    <div class="tr-field tr-field--actions">
                        <button @click="clearProductFilters" class="tr-btn tr-btn--ghost"><i class="pi pi-filter-slash"></i> Xóa lọc</button>
                        <button @click="exportProductData" class="tr-btn tr-btn--ghost"><i class="pi pi-download"></i> Xuất SP</button>
                    </div>
                </div>
            </div>

            <!-- Section header -->
            <div class="tr-section-head">
                <h3 class="tr-section-title">
                    <i class="pi pi-list"></i>
                    Yêu cầu trả hàng
                    <span class="tr-section-count">{{ filteredReturnedProducts.length }}</span>
                </h3>
            </div>

            <!-- Product Cards Grid -->
            <div class="tr-grid">
                <div v-for="(item, idx) in paginatedReturnedProducts" :key="item.id" class="tr-card">
                    <!-- Card top -->
                    <div class="tr-card-top">
                        <div class="tr-card-index">{{ (currentPage * itemsPerPage) + idx + 1 }}</div>
                        <div class="tr-card-meta">
                            <span class="tr-card-id">{{ item.maChiTietTraHang || `TH-${item.id}` }}</span>
                            <span class="tr-card-date"><i class="pi pi-calendar"></i> {{ formatDate(item.ngayTaoTraHang) }}</span>
                        </div>
                        <Tag :value="getReturnStatusLabel(item.trangThaiHoaDon)" :severity="getReturnStatusSeverity(item.trangThaiHoaDon)" class="tr-card-tag" />
                    </div>

                    <!-- Product row -->
                    <div class="tr-card-product">
                        <div class="tr-card-img-wrap">
                            <img :src="createImageUrl(item.hinhAnhSanPham) || getPlaceholderImage()" :alt="item.tenSanPham" class="tr-card-img" @error="handleImageError" />
                            <span v-if="item.duongDanAnh" class="tr-card-evidence" @click="showEvidenceImage(item)">
                                <i class="pi pi-camera"></i>
                            </span>
                        </div>
                        <div class="tr-card-product-info">
                            <h4 class="tr-card-name">{{ item.tenSanPham }}</h4>
                            <span class="tr-card-sku"><i class="pi pi-tag"></i> {{ item.maSKU || item.maSanPham }}</span>
                            <div class="tr-card-attrs">
                                <span v-if="item.mauSac" class="tr-mini-tag tr-mini-tag--blue">{{ item.mauSac }}</span>
                                <span v-if="item.kichThuoc" class="tr-mini-tag tr-mini-tag--green">{{ item.kichThuoc }}</span>
                            </div>
                        </div>
                    </div>

                    <!-- Order + Customer -->
                    <div class="tr-card-order">
                        <div class="tr-card-info-row">
                            <i class="pi pi-file"></i>
                            <span>Đơn hàng:</span>
                            <strong>{{ item.maHoaDon }}</strong>
                        </div>
                        <div class="tr-card-info-row">
                            <i class="pi pi-user"></i>
                            <span>{{ item.tenKhachHang }}</span>
                            <small v-if="item.sdtKhachHang">{{ item.sdtKhachHang }}</small>
                        </div>
                    </div>

                    <!-- Amounts -->
                    <div class="tr-card-amounts">
                        <div class="tr-card-amount">
                            <i class="pi pi-shopping-cart"></i>
                            <div>
                                <small>Số lượng</small>
                                <strong>{{ item.soLuong }}</strong>
                            </div>
                        </div>
                        <div class="tr-card-amount tr-card-amount--red">
                            <i class="pi pi-wallet"></i>
                            <div>
                                <small>Tiền hoàn</small>
                                <strong>{{ formatCurrency(item.tienHoan) }}</strong>
                            </div>
                        </div>
                    </div>

                    <!-- Reason -->
                    <div v-if="item.lyDo" class="tr-card-reason">
                        <div class="tr-card-reason-head"><i class="pi pi-comment"></i> Lý do trả hàng</div>
                        <p>{{ formatReasonPreview(item.lyDo, 100) }}</p>
                        <button v-if="item.lyDo.length > 100" @click="showFullReason(item)" class="tr-link">Xem đầy đủ</button>
                    </div>

                    <!-- Actions -->
                    <div class="tr-card-actions">
                        <button v-if="item.duongDanAnh" @click="showEvidenceImage(item)" class="tr-btn tr-btn--sm tr-btn--ghost">
                            <i class="pi pi-image"></i> Xem ảnh
                        </button>
                        <div v-if="item.trangThaiHoaDon === 'PENDING'" class="tr-card-approve">
                            <button @click="approveReturn(item)" class="tr-btn tr-btn--sm tr-btn--success">
                                <i class="pi pi-check"></i> Duyệt
                            </button>
                            <button @click="rejectReturn(item)" class="tr-btn tr-btn--sm tr-btn--danger-outline">
                                <i class="pi pi-times"></i> Từ chối
                            </button>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Pagination -->
            <div v-if="filteredReturnedProducts.length > itemsPerPage" class="tr-pagination">
                <Paginator
                    v-model:first="currentPage"
                    :rows="itemsPerPage"
                    :totalRecords="filteredReturnedProducts.length"
                    :rowsPerPageOptions="[10, 25, 50]"
                    template="FirstPageLink PrevPageLink PageLinks NextPageLink LastPageLink CurrentPageReport RowsPerPageDropdown"
                    currentPageReportTemplate="Hiển thị {first} đến {last} / {totalRecords}"
                />
            </div>

            <!-- Empty -->
            <div v-if="filteredReturnedProducts.length === 0" class="tr-empty">
                <i class="pi pi-inbox"></i>
                <h4>Không tìm thấy yêu cầu trả hàng</h4>
                <p>Thử thay đổi bộ lọc hoặc từ khóa</p>
            </div>
        </div>

        <!-- ===== MODAL: Return Details ===== -->
        <Dialog v-model:visible="showReturnDetailModal" modal :style="{ width: '880px', maxWidth: '95vw' }" :maximizable="true">
            <template #header>
                <div class="tr-modal-header">
                    <i class="pi pi-list"></i>
                    <span>Chi tiết trả hàng — {{ selectedInvoiceForReturn?.maHoaDon }}</span>
                </div>
            </template>

            <div v-if="selectedInvoiceForReturn" class="tr-modal-body">
                <!-- Invoice info -->
                <div class="tr-modal-info">
                    <div class="tr-modal-info-item"><span>Mã HĐ</span><strong>{{ selectedInvoiceForReturn.maHoaDon }}</strong></div>
                    <div class="tr-modal-info-item"><span>Khách hàng</span><strong>{{ getCustomerName(selectedInvoiceForReturn) }}</strong></div>
                    <div class="tr-modal-info-item"><span>Tổng tiền</span><strong class="tr-price--green">{{ formatCurrency(selectedInvoiceForReturn.tongTien) }}</strong></div>
                    <div class="tr-modal-info-item"><span>Ngày tạo</span><strong>{{ formatDate(selectedInvoiceForReturn.ngayTao) }}</strong></div>
                </div>

                <!-- Return items -->
                <h4 class="tr-modal-section-title">
                    <i class="pi pi-list"></i>
                    Sản phẩm trả ({{ currentReturnItems.length }})
                </h4>

                <div class="tr-modal-items">
                    <div v-for="item in currentReturnItems" :key="item.id" class="tr-modal-item">
                        <div class="tr-modal-item-top">
                            <div>
                                <h5>{{ item.tenSanPham }}</h5>
                                <span class="tr-date">{{ item.maSKU || item.maSanPham }}</span>
                            </div>
                            <Tag :value="getReturnStatusLabel(item.trangThaiHoaDon)" :severity="getReturnStatusSeverity(item.trangThaiHoaDon)" />
                        </div>

                        <div class="tr-modal-item-details">
                            <div><span>Số lượng:</span> <strong>{{ item.soLuong }}</strong></div>
                            <div><span>Giá bán:</span> <strong>{{ formatCurrency(item.giaBan) }}</strong></div>
                            <div v-if="item.donGiaHoanTra && item.donGiaHoanTra < item.giaBan">
                                <span>Đơn giá hoàn (đã trừ voucher):</span> <strong class="tr-price--red">{{ formatCurrency(item.donGiaHoanTra) }}</strong>
                            </div>
                            <div><span>Tiền hoàn:</span> <strong class="tr-price--red">{{ formatCurrency(item.tienHoan) }}</strong></div>
                        </div>

                        <div v-if="item.duongDanAnh" class="tr-modal-item-evidence">
                            <span>Ảnh minh chứng:</span>
                            <img :src="createImageUrl(item.duongDanAnh)" alt="Evidence" @click="showEvidenceImage(item)" />
                        </div>

                        <div v-if="item.lyDo" class="tr-modal-item-reason">
                            <span><i class="pi pi-comment"></i> Lý do:</span>
                            <p>{{ formatReasonPreview(item.lyDo, 80) }}</p>
                            <button v-if="item.lyDo.length > 80" @click="showFullReason(item)" class="tr-link">Xem đầy đủ</button>
                        </div>

                        <div v-if="item.trangThaiHoaDon === 'PENDING'" class="tr-modal-item-actions">
                            <button @click="approveReturn(item)" class="tr-btn tr-btn--sm tr-btn--success"><i class="pi pi-check"></i> Chấp nhận</button>
                            <button @click="rejectReturn(item)" class="tr-btn tr-btn--sm tr-btn--danger-outline"><i class="pi pi-times"></i> Từ chối</button>
                        </div>
                    </div>
                </div>
            </div>

            <template #footer>
                <button @click="closeReturnDetailModal" class="tr-btn tr-btn--ghost"><i class="pi pi-times"></i> Đóng</button>
            </template>
        </Dialog>

        <!-- ===== MODAL: Approval ===== -->
        <Dialog v-model:visible="showApprovalModal" modal :style="{ width: '580px', maxWidth: '95vw' }">
            <template #header>
                <div class="tr-modal-header"><i class="pi pi-check-circle"></i><span>Xác nhận duyệt trả hàng</span></div>
            </template>

            <div v-if="selectedReturnForApproval" class="tr-modal-body">
                <div class="tr-approval-product">
                    <h5>{{ selectedReturnForApproval.tenSanPham }}</h5>
                    <div class="tr-approval-meta">
                        <span>{{ selectedReturnForApproval.maChiTietTraHang || ('TH-' + selectedReturnForApproval.id) }}</span>
                        <span v-if="selectedReturnForApproval.maSKU">SKU: {{ selectedReturnForApproval.maSKU }}</span>
                        <span>{{ formatDate(selectedReturnForApproval.ngayTaoTraHang) }}</span>
                        <span>SL trả: <strong>{{ selectedReturnForApproval.soLuong }}</strong></span>
                        <span>Hoàn tiền: <strong>{{ formatCurrency(selectedReturnForApproval.tienHoan) }}</strong></span>
                    </div>
                </div>

                <div class="tr-form-group">
                    <label class="tr-label">Chọn phương thức xử lý kho</label>

                    <div class="tr-inventory-options">
                        <label class="tr-inventory-option" :class="{ 'tr-inventory-option--active': restoreInventory }">
                            <input type="radio" :value="true" v-model="restoreInventory" />
                            <div class="tr-inventory-option-content">
                                <div class="tr-inventory-option-icon" style="color: #22c55e"><i class="pi pi-replay"></i></div>
                                <div>
                                    <strong>Hoàn kho</strong>
                                    <p>Sản phẩm còn tốt → cộng lại số lượng vào kho, trừ doanh thu tương ứng</p>
                                </div>
                            </div>
                        </label>

                        <label class="tr-inventory-option" :class="{ 'tr-inventory-option--active': !restoreInventory }">
                            <input type="radio" :value="false" v-model="restoreInventory" />
                            <div class="tr-inventory-option-content">
                                <div class="tr-inventory-option-icon" style="color: #ef4444"><i class="pi pi-exclamation-triangle"></i></div>
                                <div>
                                    <strong>Không hoàn kho (Sản phẩm lỗi)</strong>
                                    <p>Sản phẩm lỗi → lưu vào danh sách hàng lỗi, trừ doanh thu nhưng không cộng kho</p>
                                </div>
                            </div>
                        </label>
                    </div>
                </div>

                <div class="tr-form-group">
                    <label class="tr-label">Ghi chú</label>
                    <input v-model="approvalNote" type="text" class="tr-input-full" :placeholder="restoreInventory ? 'Nhập ghi chú (không bắt buộc)' : 'Mô tả lỗi sản phẩm (không bắt buộc)'" />
                </div>

                <div class="tr-modal-btns">
                    <button @click="confirmApproval" class="tr-btn tr-btn--success"><i class="pi pi-check"></i> Xác nhận</button>
                    <button @click="closeApprovalModal" class="tr-btn tr-btn--ghost"><i class="pi pi-times"></i> Hủy</button>
                </div>
            </div>
        </Dialog>

        <!-- ===== MODAL: Evidence ===== -->
        <Dialog v-model:visible="showEvidenceModal" modal :style="{ width: '600px', maxWidth: '95vw' }">
            <template #header>
                <div class="tr-modal-header"><i class="pi pi-image"></i><span>Ảnh minh chứng</span></div>
            </template>

            <div v-if="selectedEvidenceItem" class="tr-modal-body tr-evidence-view">
                <div class="tr-evidence-info">
                    <h5>{{ selectedEvidenceItem.tenSanPham }}</h5>
                    <span>{{ selectedEvidenceItem.maChiTietTraHang }} · {{ formatDate(selectedEvidenceItem.ngayTaoTraHang) }}</span>
                </div>
                <div class="tr-evidence-img-wrap">
                    <img :src="createImageUrl(selectedEvidenceItem.duongDanAnh)" :alt="'Ảnh minh chứng'" />
                </div>
                <div v-if="selectedEvidenceItem.lyDo" class="tr-evidence-reason">
                    <strong><i class="pi pi-comment"></i> Lý do trả hàng:</strong>
                    <p>{{ selectedEvidenceItem.lyDo }}</p>
                </div>
            </div>

            <template #footer>
                <button @click="closeEvidenceModal" class="tr-btn tr-btn--ghost"><i class="pi pi-times"></i> Đóng</button>
            </template>
        </Dialog>

        <!-- ===== MODAL: Reason ===== -->
        <Dialog v-model:visible="showReasonModal" modal :style="{ width: '480px', maxWidth: '95vw' }">
            <template #header>
                <div class="tr-modal-header"><i class="pi pi-comment"></i><span>Chi tiết lý do</span></div>
            </template>

            <div v-if="selectedReasonItem" class="tr-modal-body">
                <div class="tr-reason-head">
                    <h5>{{ selectedReasonItem.tenSanPham }}</h5>
                    <span>{{ selectedReasonItem.maChiTietTraHang }} · {{ formatDate(selectedReasonItem.ngayTaoTraHang) }}</span>
                </div>
                <div class="tr-reason-box">{{ selectedReasonItem.lyDo }}</div>
            </div>

            <template #footer>
                <button @click="closeReasonModal" class="tr-btn tr-btn--ghost"><i class="pi pi-times"></i> Đóng</button>
            </template>
        </Dialog>

        <!-- ===== MODAL: Process All ===== -->
        <Dialog v-model:visible="showProcessAllModal" modal :style="{ width: '520px', maxWidth: '95vw' }">
            <template #header>
                <div class="tr-modal-header"><i class="pi pi-cog"></i><span>Xử lý hàng loạt</span></div>
            </template>

            <div v-if="selectedInvoiceForProcessAll" class="tr-modal-body tr-process-all">
                <div class="tr-process-info">
                    <h4>{{ selectedInvoiceForProcessAll.maHoaDon }}</h4>
                    <p>Có <strong>{{ getPendingCount(selectedInvoiceForProcessAll) }}</strong> yêu cầu chờ xử lý</p>
                </div>

                <div class="tr-modal-btns">
                    <button @click="approveAllReturns" class="tr-btn tr-btn--success"><i class="pi pi-check-circle"></i> Chấp nhận tất cả</button>
                    <button @click="rejectAllReturns" class="tr-btn tr-btn--danger-outline"><i class="pi pi-times-circle"></i> Từ chối tất cả</button>
                </div>

                <p class="tr-process-note"><i class="pi pi-info-circle"></i> Khi chấp nhận, sản phẩm sẽ được hoàn lại kho hàng.</p>
            </div>

            <template #footer>
                <button @click="closeProcessAllModal" class="tr-btn tr-btn--ghost"><i class="pi pi-times"></i> Hủy</button>
            </template>
        </Dialog>
    </div>
</template>

<style scoped>
/* ===== BASE ===== */
.tr-page { padding: 1.25rem; min-height: 100vh; background: #f1f5f9; font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif; }

/* Loading */
.tr-loading { position: fixed; inset: 0; z-index: 9999; background: rgba(255,255,255,.92); backdrop-filter: blur(4px); display: flex; flex-direction: column; align-items: center; justify-content: center; gap: .75rem; }
.tr-loading-text { font-size: .9rem; color: #64748b; font-weight: 500; }

/* ===== HEADER ===== */
.tr-header { background: linear-gradient(135deg, #ef4444 0%, #f97316 100%); border-radius: 16px; padding: 1.5rem 1.75rem 0; margin-bottom: 1.25rem; color: #fff; }
.tr-header-top { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 1.25rem; }
.tr-title { font-size: 1.5rem; font-weight: 800; margin: 0 0 .25rem; letter-spacing: -.02em; }
.tr-subtitle { font-size: .85rem; opacity: .85; margin: 0; }
.tr-header-actions { display: flex; gap: .5rem; }

/* Buttons */
.tr-btn { display: inline-flex; align-items: center; gap: .4rem; padding: .5rem 1rem; border-radius: 8px; font-size: .82rem; font-weight: 600; border: none; cursor: pointer; transition: all .15s; white-space: nowrap; }
.tr-btn i { font-size: .85rem; }
.tr-btn--primary { background: #fff; color: #ef4444; }
.tr-btn--primary:hover { background: #fef2f2; }
.tr-btn--outline { background: rgba(255,255,255,.15); color: #fff; border: 1.5px solid rgba(255,255,255,.4); }
.tr-btn--outline:hover { background: rgba(255,255,255,.25); }
.tr-btn--ghost { background: transparent; color: #64748b; }
.tr-btn--ghost:hover { background: #f1f5f9; color: #334155; }
.tr-btn--success { background: #10b981; color: #fff; }
.tr-btn--success:hover { background: #059669; }
.tr-btn--danger-outline { background: transparent; color: #ef4444; border: 1.5px solid #fca5a5; }
.tr-btn--danger-outline:hover { background: #fef2f2; }
.tr-btn--sm { padding: .35rem .7rem; font-size: .78rem; }

/* Tabs */
.tr-tabs { display: flex; gap: .25rem; }
.tr-tab { display: flex; align-items: center; gap: .45rem; padding: .65rem 1.25rem; border: none; background: rgba(255,255,255,.12); color: rgba(255,255,255,.75); border-radius: 10px 10px 0 0; font-size: .85rem; font-weight: 600; cursor: pointer; transition: all .15s; }
.tr-tab:hover { background: rgba(255,255,255,.2); color: #fff; }
.tr-tab--active { background: #f1f5f9; color: #ef4444; }
.tr-tab-badge { display: inline-flex; align-items: center; justify-content: center; min-width: 20px; height: 20px; padding: 0 6px; border-radius: 10px; background: rgba(255,255,255,.25); font-size: .72rem; font-weight: 700; }
.tr-tab--active .tr-tab-badge { background: #fef2f2; color: #ef4444; }

/* ===== STATS ===== */
.tr-stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 1rem; margin-bottom: 1.25rem; }
.tr-stat { background: #fff; border-radius: 12px; padding: 1.15rem; display: flex; align-items: flex-start; gap: 1rem; box-shadow: 0 1px 3px rgba(0,0,0,.06); border: 1px solid #e2e8f0; transition: transform .2s, box-shadow .2s; }
.tr-stat:hover { transform: translateY(-2px); box-shadow: 0 6px 20px rgba(0,0,0,.08); }
.tr-stat-icon { width: 44px; height: 44px; border-radius: 12px; display: flex; align-items: center; justify-content: center; font-size: 1.15rem; flex-shrink: 0; }
.tr-stat-icon--amber { background: #fef3c7; color: #d97706; }
.tr-stat-icon--red { background: #fee2e2; color: #dc2626; }
.tr-stat-icon--blue { background: #dbeafe; color: #2563eb; }
.tr-stat-icon--green { background: #d1fae5; color: #059669; }
.tr-stat-body { display: flex; flex-direction: column; gap: .15rem; min-width: 0; }
.tr-stat-label { font-size: .78rem; color: #64748b; font-weight: 500; }
.tr-stat-value { font-size: 1.35rem; font-weight: 800; color: #0f172a; letter-spacing: -.02em; }
.tr-stat-tags { display: flex; gap: .35rem; flex-wrap: wrap; }

/* Badges */
.tr-badge { display: inline-flex; align-items: center; gap: .25rem; padding: .2rem .55rem; border-radius: 6px; font-size: .72rem; font-weight: 600; }
.tr-badge--red { background: #fee2e2; color: #dc2626; }
.tr-badge--green { background: #d1fae5; color: #059669; }
.tr-badge--amber { background: #fef3c7; color: #d97706; }
.tr-badge--indigo { background: #e0e7ff; color: #4338ca; }
.tr-badge--gray { background: #f1f5f9; color: #64748b; }

/* ===== PANEL ===== */
.tr-panel { background: #fff; border-radius: 14px; box-shadow: 0 1px 3px rgba(0,0,0,.06); border: 1px solid #e2e8f0; overflow: hidden; }

/* ===== FILTER ===== */
.tr-filter { padding: 1rem 1.25rem; border-bottom: 1px solid #f1f5f9; }
.tr-filter-row { display: flex; gap: .75rem; align-items: flex-end; flex-wrap: wrap; }
.tr-filter-advanced { display: flex; gap: .75rem; align-items: flex-end; flex-wrap: wrap; margin-top: .75rem; padding-top: .75rem; border-top: 1px dashed #e2e8f0; }
.tr-field { display: flex; flex-direction: column; gap: .3rem; min-width: 140px; }
.tr-field--grow { flex: 1; min-width: 200px; }
.tr-field--actions { flex-direction: row; align-items: flex-end; gap: .5rem; }
.tr-label { font-size: .76rem; font-weight: 600; color: #475569; text-transform: uppercase; letter-spacing: .04em; }
.tr-input-icon { position: relative; }
.tr-input-icon i { position: absolute; left: .75rem; top: 50%; transform: translateY(-50%); color: #94a3b8; font-size: .85rem; }
.tr-input-icon .tr-input { padding-left: 2.25rem; }
.tr-input { width: 100%; padding: .55rem .85rem; border: 1.5px solid #e2e8f0; border-radius: 8px; font-size: .84rem; color: #1e293b; background: #f8fafc; transition: border-color .15s; outline: none; }
.tr-input:focus { border-color: #f97316; background: #fff; }
.tr-select { padding: .55rem .85rem; border: 1.5px solid #e2e8f0; border-radius: 8px; font-size: .84rem; color: #1e293b; background: #f8fafc; cursor: pointer; outline: none; }
.tr-select:focus { border-color: #f97316; }
.tr-range { display: flex; align-items: center; gap: .4rem; }
.tr-range-sep { color: #94a3b8; font-weight: 600; }
.tr-calendar { width: 100%; }

/* ===== TABLE ===== */
.tr-table-wrap { overflow-x: auto; }
.tr-datatable { font-size: .84rem; }
.tr-code { font-family: 'JetBrains Mono', monospace; font-size: .8rem; color: #475569; background: #f1f5f9; padding: .2rem .5rem; border-radius: 5px; }
.tr-customer { display: flex; align-items: center; gap: .6rem; }
.tr-avatar { width: 32px; height: 32px; border-radius: 8px; background: linear-gradient(135deg, #ef4444, #f97316); color: #fff; display: flex; align-items: center; justify-content: center; font-size: .7rem; font-weight: 700; flex-shrink: 0; }
.tr-customer-name { font-weight: 600; color: #1e293b; font-size: .84rem; }
.tr-customer-phone { font-size: .75rem; color: #94a3b8; display: flex; align-items: center; gap: .25rem; }
.tr-customer-phone i { font-size: .65rem; }
.tr-date { font-size: .8rem; color: #64748b; }
.tr-price { font-weight: 700; font-size: .84rem; }
.tr-price--green { color: #059669; }
.tr-price--red { color: #dc2626; }
.tr-status-group { display: flex; flex-direction: column; gap: .3rem; }
.tr-status { display: inline-block; padding: .2rem .6rem; border-radius: 6px; font-size: .75rem; font-weight: 600; text-align: center; }
.tr-status--pending { background: #fee2e2; color: #dc2626; }
.tr-status--done { background: #d1fae5; color: #059669; }
.tr-actions { display: flex; gap: .35rem; }
.tr-icon-btn { width: 32px; height: 32px; border-radius: 8px; border: 1.5px solid #e2e8f0; background: #fff; color: #64748b; display: flex; align-items: center; justify-content: center; cursor: pointer; transition: all .15s; }
.tr-icon-btn:hover { background: #f1f5f9; color: #1e293b; border-color: #cbd5e1; }
.tr-icon-btn--warn { color: #d97706; border-color: #fde68a; }
.tr-icon-btn--warn:hover { background: #fffbeb; color: #b45309; }

/* Empty */
.tr-empty { text-align: center; padding: 3rem 1rem; color: #94a3b8; }
.tr-empty i { font-size: 3rem; margin-bottom: .75rem; display: block; }
.tr-empty h4 { color: #64748b; margin: 0 0 .35rem; font-size: 1.05rem; }
.tr-empty p { margin: 0; font-size: .85rem; }

/* ===== PRODUCT CARDS ===== */
.tr-section-head { padding: 1rem 1.25rem; }
.tr-section-title { display: flex; align-items: center; gap: .5rem; font-size: 1.05rem; font-weight: 700; color: #1e293b; margin: 0; }
.tr-section-title i { color: #f97316; }
.tr-section-count { background: #fef3c7; color: #d97706; padding: .15rem .5rem; border-radius: 6px; font-size: .78rem; }

.tr-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(380px, 1fr)); gap: 1rem; padding: 0 1.25rem 1.25rem; }
.tr-card { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 1.15rem; transition: all .2s; position: relative; overflow: hidden; }
.tr-card::before { content: ''; position: absolute; top: 0; left: 0; width: 3px; height: 100%; background: linear-gradient(180deg, #ef4444, #f97316); }
.tr-card:hover { border-color: #f97316; box-shadow: 0 4px 16px rgba(249,115,22,.1); transform: translateY(-1px); }

.tr-card-top { display: flex; align-items: center; gap: .6rem; padding-bottom: .75rem; border-bottom: 1px solid #f1f5f9; margin-bottom: .75rem; }
.tr-card-index { width: 28px; height: 28px; border-radius: 50%; background: linear-gradient(135deg, #ef4444, #f97316); color: #fff; display: flex; align-items: center; justify-content: center; font-size: .75rem; font-weight: 700; flex-shrink: 0; }
.tr-card-meta { flex: 1; min-width: 0; }
.tr-card-id { font-weight: 700; color: #1e293b; font-size: .88rem; display: block; }
.tr-card-date { font-size: .76rem; color: #94a3b8; display: flex; align-items: center; gap: .25rem; }
.tr-card-date i { font-size: .7rem; }

.tr-card-product { display: flex; gap: .75rem; margin-bottom: .75rem; padding: .75rem; background: #f8fafc; border-radius: 8px; }
.tr-card-img-wrap { position: relative; flex-shrink: 0; }
.tr-card-img { width: 64px; height: 64px; object-fit: cover; border-radius: 8px; border: 1.5px solid #e2e8f0; }
.tr-card-evidence { position: absolute; top: -4px; right: -4px; width: 22px; height: 22px; background: #f59e0b; color: #fff; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: .65rem; cursor: pointer; box-shadow: 0 2px 4px rgba(0,0,0,.15); }
.tr-card-evidence:hover { background: #d97706; transform: scale(1.1); }
.tr-card-product-info { flex: 1; min-width: 0; }
.tr-card-name { margin: 0 0 .25rem; font-size: .92rem; font-weight: 700; color: #1e293b; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.tr-card-sku { font-size: .78rem; color: #64748b; display: flex; align-items: center; gap: .25rem; margin-bottom: .35rem; }
.tr-card-sku i { font-size: .7rem; }
.tr-card-attrs { display: flex; gap: .3rem; flex-wrap: wrap; }
.tr-mini-tag { font-size: .7rem; font-weight: 600; padding: .15rem .4rem; border-radius: 4px; }
.tr-mini-tag--blue { background: #dbeafe; color: #2563eb; }
.tr-mini-tag--green { background: #d1fae5; color: #059669; }

.tr-card-order { display: flex; flex-direction: column; gap: .4rem; margin-bottom: .75rem; font-size: .82rem; }
.tr-card-info-row { display: flex; align-items: center; gap: .4rem; color: #64748b; }
.tr-card-info-row i { font-size: .78rem; color: #94a3b8; }
.tr-card-info-row strong { color: #1e293b; }
.tr-card-info-row small { color: #94a3b8; margin-left: auto; }

.tr-card-amounts { display: grid; grid-template-columns: 1fr 1fr; gap: .6rem; margin-bottom: .75rem; }
.tr-card-amount { display: flex; align-items: center; gap: .5rem; padding: .55rem .65rem; background: #f8fafc; border-radius: 8px; border: 1px solid #e2e8f0; }
.tr-card-amount i { font-size: .9rem; color: #94a3b8; }
.tr-card-amount small { font-size: .72rem; color: #94a3b8; display: block; }
.tr-card-amount strong { font-size: .88rem; color: #1e293b; }
.tr-card-amount--red i { color: #dc2626; }
.tr-card-amount--red strong { color: #dc2626; }

.tr-card-reason { background: #fffbeb; border-left: 3px solid #f59e0b; border-radius: 0 8px 8px 0; padding: .6rem .75rem; margin-bottom: .75rem; }
.tr-card-reason-head { font-size: .78rem; font-weight: 600; color: #92400e; display: flex; align-items: center; gap: .35rem; margin-bottom: .25rem; }
.tr-card-reason-head i { font-size: .75rem; }
.tr-card-reason p { margin: 0; font-size: .82rem; color: #78350f; line-height: 1.45; }
.tr-link { background: none; border: none; color: #f97316; font-size: .78rem; font-weight: 600; cursor: pointer; padding: 0; }
.tr-link:hover { text-decoration: underline; }

.tr-card-actions { display: flex; align-items: center; justify-content: space-between; gap: .5rem; padding-top: .65rem; border-top: 1px solid #f1f5f9; }
.tr-card-approve { display: flex; gap: .4rem; margin-left: auto; }

.tr-pagination { padding: 1rem 1.25rem; border-top: 1px solid #f1f5f9; }

/* ===== MODALS ===== */
.tr-modal-header { display: flex; align-items: center; gap: .5rem; font-weight: 700; color: #1e293b; }
.tr-modal-header i { color: #f97316; font-size: 1.1rem; }
.tr-modal-body { padding: .5rem 0; }

.tr-modal-info { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: .75rem; padding: 1rem; background: #f8fafc; border-radius: 10px; border: 1px solid #e2e8f0; margin-bottom: 1.25rem; }
.tr-modal-info-item { display: flex; flex-direction: column; gap: .15rem; }
.tr-modal-info-item span { font-size: .75rem; color: #94a3b8; text-transform: uppercase; letter-spacing: .04em; font-weight: 600; }
.tr-modal-info-item strong { font-size: .92rem; color: #1e293b; }

.tr-modal-section-title { display: flex; align-items: center; gap: .5rem; font-size: .95rem; font-weight: 700; color: #1e293b; margin: 0 0 .75rem; }
.tr-modal-section-title i { color: #f97316; }

.tr-modal-items { display: flex; flex-direction: column; gap: .75rem; }
.tr-modal-item { padding: 1rem; background: #fff; border: 1px solid #e2e8f0; border-radius: 10px; }
.tr-modal-item-top { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: .6rem; }
.tr-modal-item-top h5 { margin: 0 0 .15rem; font-size: .92rem; font-weight: 700; color: #1e293b; }
.tr-modal-item-details { display: flex; gap: 1.5rem; margin-bottom: .6rem; font-size: .84rem; color: #475569; }
.tr-modal-item-details span { color: #94a3b8; }
.tr-modal-item-evidence { margin-bottom: .6rem; }
.tr-modal-item-evidence span { font-size: .78rem; color: #94a3b8; display: block; margin-bottom: .35rem; }
.tr-modal-item-evidence img { width: 80px; height: 60px; object-fit: cover; border-radius: 6px; border: 1.5px solid #e2e8f0; cursor: pointer; transition: border-color .15s; }
.tr-modal-item-evidence img:hover { border-color: #f97316; }
.tr-modal-item-reason { background: #fffbeb; border-radius: 6px; padding: .5rem .65rem; margin-bottom: .6rem; }
.tr-modal-item-reason span { font-size: .78rem; font-weight: 600; color: #92400e; display: flex; align-items: center; gap: .3rem; margin-bottom: .2rem; }
.tr-modal-item-reason span i { font-size: .75rem; }
.tr-modal-item-reason p { margin: 0; font-size: .82rem; color: #78350f; }
.tr-modal-item-actions { display: flex; gap: .5rem; padding-top: .5rem; border-top: 1px solid #f1f5f9; }

.tr-modal-btns { display: flex; justify-content: center; gap: .75rem; margin-top: 1.25rem; }

/* Approval modal */
.tr-approval-product { margin-bottom: 1rem; }
.tr-approval-product h5 { margin: 0 0 .25rem; font-weight: 700; color: #1e293b; }
.tr-approval-meta { display: flex; gap: 1rem; font-size: .82rem; color: #94a3b8; }
.tr-form-group { margin-bottom: 1rem; }
.tr-input-full { width: 100%; padding: .55rem .85rem; border: 1.5px solid #e2e8f0; border-radius: 8px; font-size: .84rem; color: #1e293b; outline: none; }
.tr-input-full:focus { border-color: #f97316; }
.tr-switch-row { display: flex; align-items: center; gap: .65rem; font-size: .85rem; color: #475569; }

/* Inventory options radio cards */
.tr-inventory-options { display: flex; flex-direction: column; gap: .6rem; }
.tr-inventory-option { display: block; cursor: pointer; border: 2px solid #e2e8f0; border-radius: 10px; padding: .75rem 1rem; transition: all .2s; }
.tr-inventory-option:hover { border-color: #cbd5e1; background: #f8fafc; }
.tr-inventory-option--active { border-color: #f97316; background: #fff7ed; }
.tr-inventory-option input[type="radio"] { display: none; }
.tr-inventory-option-content { display: flex; align-items: flex-start; gap: .75rem; }
.tr-inventory-option-icon { font-size: 1.3rem; padding-top: .1rem; }
.tr-inventory-option-content strong { display: block; font-size: .9rem; color: #1e293b; margin-bottom: .15rem; }
.tr-inventory-option-content p { margin: 0; font-size: .78rem; color: #64748b; line-height: 1.35; }

/* Defective badge */
.tr-tab-badge--red { background: #fef2f2; color: #ef4444; }

/* Evidence modal */
.tr-evidence-view { text-align: center; }
.tr-evidence-info { margin-bottom: .75rem; }
.tr-evidence-info h5 { margin: 0 0 .2rem; font-weight: 700; }
.tr-evidence-info span { font-size: .82rem; color: #94a3b8; }
.tr-evidence-img-wrap { margin-bottom: 1rem; }
.tr-evidence-img-wrap img { max-width: 100%; max-height: 400px; border-radius: 10px; border: 1.5px solid #e2e8f0; object-fit: contain; }
.tr-evidence-reason { text-align: left; background: #f8fafc; border-radius: 8px; padding: .75rem; }
.tr-evidence-reason strong { font-size: .82rem; color: #64748b; display: flex; align-items: center; gap: .3rem; margin-bottom: .35rem; }
.tr-evidence-reason strong i { font-size: .78rem; color: #f59e0b; }
.tr-evidence-reason p { margin: 0; font-size: .84rem; color: #475569; line-height: 1.5; }

/* Reason modal */
.tr-reason-head { margin-bottom: .75rem; }
.tr-reason-head h5 { margin: 0 0 .2rem; font-weight: 700; }
.tr-reason-head span { font-size: .82rem; color: #94a3b8; }
.tr-reason-box { background: #f8fafc; padding: 1rem; border-radius: 8px; border: 1px solid #e2e8f0; font-size: .88rem; color: #334155; line-height: 1.6; max-height: 300px; overflow-y: auto; word-wrap: break-word; }

/* Process All modal */
.tr-process-all { text-align: center; }
.tr-process-info { margin-bottom: 1.25rem; }
.tr-process-info h4 { margin: 0 0 .35rem; font-weight: 800; color: #1e293b; }
.tr-process-info p { margin: 0; color: #64748b; }
.tr-process-note { font-size: .78rem; color: #94a3b8; margin-top: 1rem; display: flex; align-items: center; justify-content: center; gap: .3rem; }
.tr-process-note i { color: #f59e0b; }

/* ===== RESPONSIVE ===== */
@media (max-width: 1024px) {
    .tr-stats { grid-template-columns: repeat(2, 1fr); }
    .tr-grid { grid-template-columns: 1fr; }
}
@media (max-width: 640px) {
    .tr-page { padding: .75rem; }
    .tr-header { padding: 1rem 1rem 0; border-radius: 12px; }
    .tr-header-top { flex-direction: column; gap: .75rem; }
    .tr-title { font-size: 1.25rem; }
    .tr-stats { grid-template-columns: 1fr 1fr; gap: .6rem; }
    .tr-stat { padding: .85rem; }
    .tr-stat-value { font-size: 1.1rem; }
    .tr-filter-row { flex-direction: column; }
    .tr-grid { padding: 0 .75rem .75rem; }
    .tr-card-amounts { grid-template-columns: 1fr; }
    .tr-modal-info { grid-template-columns: 1fr 1fr; }
}
</style>
