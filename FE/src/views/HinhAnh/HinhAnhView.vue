<script setup>
import { FilterMatchMode } from '@primevue/core/api';
import axios from 'axios';
import { useToast } from 'primevue/usetoast';
import { onMounted, ref } from 'vue';

const toast = useToast();
const dt = ref();
const ListHinhAnh = ref([]);
const hinhAnhDialog = ref(false);
const deleteHinhAnhDialog = ref(false);
const deleteHinhAnhsDialog = ref(false);
const hinhAnh = ref({});
const selectedHinhAnh = ref();
const submitted = ref(false);
const filters = ref({
    global: { value: null, matchMode: FilterMatchMode.CONTAINS }
});
const statuses = ref([
    { label: 'Đã load', value: 1 },
    { label: 'Đang load', value: 0 }
]);

const confirmAddDialog = ref(false);


// CÁC REF CHO UPLOAD FILE
const fileInput = ref();
const selectedFile = ref(null);
const selectedFileName = ref('');
const imagePreview = ref('');
const uploading = ref(false);

// CÁC REF CHO PREVIEW HÌNH ẢNH
const imagePreviewDialog = ref(false);
const previewImageSrc = ref('');
const previewImageName = ref('');
const previewImagePath = ref('');

onMounted(() => {
    fetchData();
});

// Hàm tính toán số thứ tự với pagination
function getRowIndex(index) {
    // Lấy thông tin pagination từ DataTable
    const currentPage = dt.value ? dt.value.d_first / dt.value.d_rows : 0;
    const rowsPerPage = dt.value ? dt.value.d_rows : 10;
    return currentPage * rowsPerPage + index + 1;
}

async function fetchData() {
    try {
        const res = await axios.get('http://localhost:8080/hinh-anh');
        ListHinhAnh.value = res.data;
    } catch (error) {
        console.error('Error fetching data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Không thể tải danh sách hình ảnh',
            life: 3000
        });
    }
}

// Hàm tự động gen mã hình ảnh
function createId() {
    let id = '';
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
    for (let i = 0; i < 8; i++) {
        id += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return 'HA' + id;
}

function handleAddHinhAnhConfirm() {
  saveHinhAnh();              // gọi API thêm hình ảnh
  confirmAddDialog.value = false; // tắt dialog confirm
}
function handleUpdateHinhAnhConfirm() {
  editHinhAnh();              // gọi API cập nhật hình ảnh
  confirmUpdateDialog.value = false; // tắt dialog confirm
}

// HÀM openNew ĐƠN GIẢN
function openNew() {
    hinhAnh.value = {
        maHinhAnh: createId(),
        tenHinhAnh: '',
        trangThai: 1
    };

    clearFile();
    submitted.value = false;
    hinhAnhDialog.value = true;
}

function hideDialog() {
    hinhAnhDialog.value = false;
    submitted.value = false;
    clearFile();
}

// XỬ LÝ FILE
function handleFileSelect(event) {
    const file = event.target.files[0];
    if (!file) return;

    // Kiểm tra loại file
    if (!file.type.startsWith('image/')) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Vui lòng chọn file hình ảnh (JPG, PNG, GIF)',
            life: 3000
        });
        return;
    }

    // Kiểm tra kích thước file (5MB)
    if (file.size > 5 * 1024 * 1024) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'File không được vượt quá 5MB',
            life: 3000
        });
        return;
    }

    selectedFile.value = file;
    selectedFileName.value = file.name;

    // CHỈ TỰ ĐỘNG ĐIỀN TÊN FILE
    hinhAnh.value.tenHinhAnh = file.name;

    // Tạo preview
    const reader = new FileReader();
    reader.onload = (e) => {
        imagePreview.value = e.target.result;
    };
    reader.readAsDataURL(file);
}

function clearFile() {
    selectedFile.value = null;
    selectedFileName.value = '';
    imagePreview.value = '';
    hinhAnh.value.tenHinhAnh = '';
    if (fileInput.value) {
        fileInput.value.value = '';
    }
}

// UPLOAD FILE
async function uploadFile(file) {
    try {
        const formData = new FormData();
        formData.append('file', file);

        const response = await axios.post('http://localhost:8080/hinh-anh/upload', formData, {
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        });

        return response.data.path;
    } catch (error) {
        console.error('Error uploading file:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Upload file thất bại',
            life: 3000
        });
        return null;
    }
}

// SAVE ĐƠN GIẢN HÓA
async function saveHinhAnh() {
    submitted.value = true;

    // KIỂM TRA CƠ BẢN
    if (!hinhAnh.value.maHinhAnh?.trim()) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Mã hình ảnh là bắt buộc',
            life: 3000
        });
        return;
    }

    if (!hinhAnh.value.tenHinhAnh?.trim()) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Tên hình ảnh là bắt buộc',
            life: 3000
        });
        return;
    }

    // NẾU LÀ THÊM MỚI, BẮT BUỘC PHẢI CÓ FILE
    if (!hinhAnh.value.id && !selectedFile.value) {
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Vui lòng chọn file hình ảnh',
            life: 3000
        });
        return;
    }

    try {
        uploading.value = true;

        // NẾU CÓ FILE MỚI, UPLOAD TRƯỚC
        if (selectedFile.value) {
            const uploadedPath = await uploadFile(selectedFile.value);
            if (uploadedPath) {
                hinhAnh.value.duongDan = uploadedPath;
            } else {
                toast.add({
                    severity: 'error',
                    summary: 'Lỗi',
                    detail: 'Upload file thất bại',
                    life: 3000
                });
                return;
            }
        }

        if (hinhAnh.value.id) {
            // CẬP NHẬT
            await axios.put(`http://localhost:8080/hinh-anh/${hinhAnh.value.id}`, hinhAnh.value);
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: 'Cập nhật hình ảnh thành công',
                life: 3000
            });
        } else {
            // THÊM MỚI
            await axios.post('http://localhost:8080/hinh-anh', hinhAnh.value);
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: 'Tạo hình ảnh thành công',
                life: 3000
            });
        }

        fetchData();
        hinhAnhDialog.value = false;
        hinhAnh.value = {};
        clearFile();
    } catch (error) {
        console.error('Error saving hình ảnh:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Lưu hình ảnh thất bại',
            life: 3000
        });
    } finally {
        uploading.value = false;
    }
}

// EDIT ĐƠN GIẢN
function editHinhAnh(ha) {
    hinhAnh.value = { ...ha };

    // Reset file upload khi edit
    selectedFile.value = null;
    selectedFileName.value = '';
    imagePreview.value = '';

    // Hiển thị hình ảnh hiện có nếu có
    if (ha.duongDan) {
        imagePreview.value = `http://localhost:8080${ha.duongDan}`;
        selectedFileName.value = ha.tenHinhAnh;
    }

    hinhAnhDialog.value = true;
}

function confirmDeleteHinhAnh(ha) {
    hinhAnh.value = ha;
    deleteHinhAnhDialog.value = true;
}

async function deleteHinhAnh() {
    try {
        await axios.delete(`http://localhost:8080/hinh-anh/${hinhAnh.value.id}`);
        fetchData();
        deleteHinhAnhDialog.value = false;
        hinhAnh.value = {};
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa hình ảnh thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting hình ảnh:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa hình ảnh thất bại',
            life: 3000
        });
    }
}

function confirmDeleteSelected() {
    deleteHinhAnhsDialog.value = true;
}

async function deleteSelectedHinhAnhs() {
    try {
        for (const ha of selectedHinhAnh.value) {
            await axios.delete(`http://localhost:8080/hinh-anh/${ha.id}`);
        }
        fetchData();
        deleteHinhAnhsDialog.value = false;
        selectedHinhAnh.value = null;
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa các hình ảnh thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting hình ảnh:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa các hình ảnh thất bại',
            life: 3000
        });
    }
}

async function changeStatus(ha) {
    try {
        const updatedHinhAnh = { ...ha, trangThai: ha.trangThai === 1 ? 0 : 1 };
        await axios.put(`http://localhost:8080/hinh-anh/${ha.id}`, updatedHinhAnh);
        fetchData();
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Cập nhật trạng thái thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error changing status:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Cập nhật trạng thái thất bại',
            life: 3000
        });
    }
}

// XEM HÌNH ẢNH FULL SIZE
function previewImage(imageData) {
    previewImageSrc.value = `http://localhost:8080${imageData.duongDan}`;
    previewImageName.value = imageData.tenHinhAnh;
    previewImagePath.value = imageData.duongDan;
    imagePreviewDialog.value = true;
}

function handleImageError(event) {
    event.target.src = '/images/placeholder.png';
    event.target.onerror = null;
}

function getStatusLabel(status) {
    return status === 1 ? 'success' : 'danger';
}

function exportCSV() {
    try {
        if (!ListHinhAnh.value || ListHinhAnh.value.length === 0) {
            toast.add({
                severity: 'warn',
                summary: 'Cảnh báo',
                detail: 'Không có dữ liệu để xuất',
                life: 3000
            });
            return;
        }

        const headers = ['STT', 'Mã Hình Ảnh', 'Tên File', 'Trạng Thái'];

        const csvData = ListHinhAnh.value.map((item, index) => {
            return [
                // item.id || '',
                index + 1,
                item.maHinhAnh || '',
                item.tenHinhAnh || '',
                item.trangThai === 1 ? 'Đã load' : 'Đang load'
            ];
        });

        const csvContent = [headers, ...csvData]
            .map((row) =>
                row
                    .map((field) => {
                        const stringField = String(field);
                        if (stringField.includes(',') || stringField.includes('"') || stringField.includes('\n')) {
                            return `"${stringField.replace(/"/g, '""')}"`;
                        }
                        return stringField;
                    })
                    .join(',')
            )
            .join('\n');

        const BOM = '\uFEFF';
        const csvWithBOM = BOM + csvContent;

        const blob = new Blob([csvWithBOM], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');

        if (link.download !== undefined) {
            const url = URL.createObjectURL(blob);
            link.setAttribute('href', url);

            const now = new Date();
            const dateStr = now.toISOString().split('T')[0];
            const filename = `HinhAnh-${dateStr}.csv`;

            link.setAttribute('download', filename);
            link.style.visibility = 'hidden';
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);

            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã xuất ${ListHinhAnh.value.length} bản ghi ra file CSV`,
                life: 3000
            });
        }
    } catch (error) {
        console.error('Error exporting CSV:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Xuất CSV thất bại',
            life: 3000
        });
    }
}
</script>

<template>
    <div class="management-container">
        <Toast />
        <div class="page-header">
            <div class="header-title">
                <i class="pi pi-image text-4xl text-blue-500"></i>
                <div>
                    <h1>Quản lý Hình Ảnh</h1>
                    <p class="subtitle">Manage product images and media files</p>
                </div>
            </div>
        </div>
        <div class="card">
        <Toolbar class="toolbar">
            <template #start>
                <div class="flex gap-2">
                    <Button label="Thêm mới" icon="pi pi-plus" class="p-button-primary" @click="openNew" />
                    <Button label="Xóa" icon="pi pi-trash" severity="danger" outlined @click="confirmDeleteSelected" :disabled="!selectedHinhAnh || !selectedHinhAnh.length" />
                </div>
            </template>
            <template #end>
                <Button label="Xuất CSV" icon="pi pi-download" class="p-button-success" @click="exportCSV" />
            </template>
        </Toolbar>

        <DataTable
            ref="dt"
            v-model:selection="selectedHinhAnh"
            :value="ListHinhAnh"
            dataKey="id"
            :paginator="true"
            :rows="10"
            :filters="filters"
            stripedRows
            paginatorTemplate="CurrentPageReport PrevPageLink PageLinks NextPageLink RowsPerPageDropdown"
            :rowsPerPageOptions="[5, 10, 25]"
            currentPageReportTemplate="Showing {first} to {last} of {totalRecords} images"
            tableStyle="min-width: 60rem"
        >
            <template #header>
                <div class="flex flex-wrap gap-3 items-center justify-between p-3">
                    <span class="text-lg font-semibold text-gray-700">
                        Danh sách hình ảnh
                    </span>
                    <IconField iconPosition="left">
                        <InputIcon>
                            <i class="pi pi-search" />
                        </InputIcon>
                        <InputText 
                            v-model="filters['global'].value" 
                            placeholder="Tìm kiếm hình ảnh..." 
                            class="w-full md:w-80"
                        />
                    </IconField>
                </div>
            </template>

            <Column selectionMode="multiple" style="width: 3rem" :exportable="false" class="text-center"></Column>
            <Column field="STT" header="STT" sortable style="min-width: 5rem" class="text-center">
                <template #body="slotProps">
                    {{ getRowIndex(slotProps.index) }}
                </template>
            </Column>
            <Column header="Hình ảnh" style="min-width: 10rem" class="text-center">
                <template #body="slotProps">
                    <img
                        :src="`http://localhost:8080${slotProps.data.duongDan}`"
                        :alt="slotProps.data.tenHinhAnh"
                        class="h-16 w-16 cursor-pointer rounded border object-cover shadow-sm transition-transform hover:scale-110"
                        @click="previewImage(slotProps.data)"
                        @error="handleImageError($event)"
                    />
                </template>
            </Column>
            <Column field="maHinhAnh" header="Mã hình ảnh" sortable style="min-width: 10rem">
                <template #body="slotProps">
                    <div class="flex items-center gap-2">
                        <i class="pi pi-tag text-primary-500"></i>
                        <span class="font-medium text-gray-800">{{ slotProps.data.maHinhAnh }}</span>
                    </div>
                </template>
            </Column>
            <Column field="tenHinhAnh" header="Tên file" sortable style="min-width: 15rem">
                <template #body="slotProps">
                    <span class="text-gray-800">{{ slotProps.data.tenHinhAnh }}</span>
                </template>
            </Column>
            <Column field="trangThai" header="Trạng thái" sortable style="min-width: 10rem" class="text-center">
                <template #body="slotProps">
                    <Tag 
                        :value="slotProps.data.trangThai === 1 ? 'Đã load' : 'Đang load'" 
                        :severity="getStatusLabel(slotProps.data.trangThai)"
                        :icon="slotProps.data.trangThai === 1 ? 'pi pi-check-circle' : 'pi pi-times-circle'"
                    />
                </template>
            </Column>
            <Column header="Thao tác" :exportable="false" style="min-width: 8rem" class="text-center">
                <template #body="slotProps">
                    <div class="flex justify-center gap-2">
                        <Button 
                            icon="pi pi-pencil" 
                            severity="info"
                            outlined 
                            rounded 
                            v-tooltip.top="'Chỉnh sửa'"
                            @click="editHinhAnh(slotProps.data)" 
                        />
                        <Button 
                            icon="pi pi-trash" 
                            severity="danger"
                            outlined 
                            rounded 
                            v-tooltip.top="'Xóa'"
                            @click="confirmDeleteHinhAnh(slotProps.data)" 
                        />
                    </div>
                </template>
            </Column>
        </DataTable>

        </div>

        <!-- Add/Edit Dialog -->
        <Dialog 
            v-model:visible="hinhAnhDialog" 
            :style="{ width: '550px' }" 
            header="Chi tiết hình ảnh" 
            :modal="true"
            class="p-fluid"
        >
            <template #header>
                <div class="flex items-center gap-3">
                    <i class="pi pi-image text-2xl text-white"></i>
                    <span>Chi tiết hình ảnh</span>
                </div>
            </template>
            <div class="space-y-5 p-4">
                <div>
                    <label for="maHinhAnh" class="mb-3 block font-bold">Mã Hình Ảnh</label>
                    <InputText id="maHinhAnh" v-model.trim="hinhAnh.maHinhAnh" required="true" autofocus :invalid="submitted && !hinhAnh.maHinhAnh" fluid readonly="true" />
                    <small v-if="submitted && !hinhAnh.maHinhAnh" class="text-red-500">Mã Hình Ảnh là bắt buộc.</small>
                </div>

                <!-- PHẦN UPLOAD FILE -->
                <div>
                    <label class="mb-3 block font-bold">Chọn hình ảnh</label>
                    <div class="cursor-pointer rounded-lg border-2 border-dashed border-gray-300 p-6 text-center transition-colors hover:border-blue-400" @click="$refs.fileInput.click()">
                        <input type="file" ref="fileInput" @change="handleFileSelect" accept="image/*" class="hidden" />

                        <!-- Hiển thị hình ảnh preview -->
                        <div v-if="imagePreview" class="mb-4">
                            <img :src="imagePreview" alt="Preview" class="mx-auto max-h-48 max-w-full rounded border shadow-sm" />
                            <p class="mt-2 text-sm text-gray-600">{{ selectedFileName }}</p>
                        </div>

                        <!-- Nút chọn file -->
                        <div v-else class="mb-4">
                            <i class="pi pi-cloud-upload mb-4 text-4xl text-gray-400"></i>
                            <p class="text-gray-600">Nhấn để chọn hình ảnh</p>
                            <p class="text-sm text-gray-400">JPG, PNG, GIF (Tối đa 5MB)</p>
                        </div>

                        <div class="flex justify-center gap-2" @click.stop>
                            <Button label="Chọn file" icon="pi pi-upload" @click="$refs.fileInput.click()" severity="secondary" />
                            <Button v-if="imagePreview" label="Xóa" icon="pi pi-times" @click="clearFile" severity="danger" outlined />
                        </div>
                    </div>
                </div>

                <!-- <div>
                    <label for="trangThai" class="mb-3 block font-bold">Trạng Thái</label>
                    <Select id="trangThai" v-model="hinhAnh.trangThai" :options="statuses" optionLabel="label" optionValue="value" placeholder="Chọn trạng thái" fluid />
                </div> -->
            </div>
            <template #footer>
                <div class="flex justify-between gap-2 p-4">
                    <Button label="Cancel" icon="pi pi-times" text @click="hideDialog" />
                    <Button label="Save" icon="pi pi-check" class="p-button-success" @click="confirmAddDialog = true" :loading="uploading" />
                </div>
            </template>
        </Dialog>

        <!-- DIALOG XEM HÌNH ẢNH FULL SIZE -->
        <Dialog v-model:visible="imagePreviewDialog" :style="{ width: '800px' }" header="Xem hình ảnh" :modal="true">
            <div class="text-center">
                <img :src="previewImageSrc" :alt="previewImageName" class="max-h-96 max-w-full rounded object-contain shadow" />
                <div class="mt-4 text-sm text-gray-600">
                    <p><strong>Tên file:</strong> {{ previewImageName }}</p>
                    <p><strong>Đường dẫn:</strong> {{ previewImagePath }}</p>
                </div>
            </div>
            <template #footer>
                <Button label="Đóng" icon="pi pi-times" @click="imagePreviewDialog = false" />
            </template>
        </Dialog>

        <!-- Delete Single Dialog -->
        <Dialog 
            v-model:visible="deleteHinhAnhDialog" 
            :style="{ width: '450px' }" 
            header="Delete image" 
            :modal="true"
        >
            <template #header>
                <div class="flex items-center gap-3">
                    <i class="pi pi-trash text-2xl text-white"></i>
                    <span>Delete image</span>
                </div>
            </template>
            <div class="flex items-center gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <span v-if="hinhAnh" class="text-gray-700"
                    >Are you sure you want to delete image <b>{{ hinhAnh.tenHinhAnh }}</b>?</span
                >
            </div>
            <template #footer>
                <div class="flex justify-end gap-2 p-4">
                    <Button label="Cancel" icon="pi pi-times" outlined @click="deleteHinhAnhDialog = false" />
                    <Button label="Delete" icon="pi pi-check" severity="danger" @click="deleteHinhAnh" />
                </div>
            </template>
        </Dialog>

        <Dialog v-model:visible="confirmAddDialog" header="Xác nhận" modal>
            <div class="flex items-center gap-4">
                <i class="pi pi-exclamation-triangle !text-3xl text-red-500" />
                <div>
                    <p v-if="hinhAnh" class="mb-2">
                        Bạn có chắc chắn muốn thực hiện hành động này ?
                    </p>
                </div>
            </div>
            <template #footer>
                <Button label="Hủy bỏ" icon="pi pi-times" text @click="confirmAddDialog = false" :disabled="loading" />
                <Button label="Thực hiện" icon="pi pi-check" severity="success" @click="handleAddHinhAnhConfirm" :loading="loading" />
            </template>
        </Dialog>

        <!-- Delete Multiple Dialog -->
        <Dialog 
            v-model:visible="deleteHinhAnhsDialog" 
            :style="{ width: '450px' }" 
            header="Delete images" 
            :modal="true"
        >
            <template #header>
                <div class="flex items-center gap-3">
                    <i class="pi pi-trash text-2xl text-white"></i>
                    <span>Delete images</span>
                </div>
            </template>
            <div class="flex items-center gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <div>
                    <p class="text-gray-700">Are you sure you want to delete {{ selectedHinhAnh?.length }} selected image(s)?</p>
                </div>
            </div>
            <template #footer>
                <div class="flex justify-end gap-2 p-4">
                    <Button label="Cancel" icon="pi pi-times" outlined @click="deleteHinhAnhsDialog = false" />
                    <Button label="Delete" icon="pi pi-check" severity="danger" @click="deleteSelectedHinhAnhs" />
                </div>
            </template>
        </Dialog>
    </div>
</template>

<style scoped>
.management-container {
    padding: 1.5rem;
    background: linear-gradient(135deg, #f5f7fa 0%, #c3cfe2 100%);
    min-height: 100vh;
    border-radius: 12px;
}

.page-header {
    background: white;
    border-radius: 12px;
    padding: 2rem;
    margin-bottom: 2rem;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
}

.header-title {
    display: flex;
    align-items: center;
    gap: 1rem;
}

.header-title i {
    font-size: 2.5rem;
}

.header-title h1 {
    margin: 0;
    font-size: 1.875rem;
    font-weight: 700;
    color: #1f2937;
}

.header-title .subtitle {
    margin: 0.25rem 0 0 0;
    color: #6b7280;
    font-size: 0.95rem;
}

.card {
    border: none;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
    border-radius: 12px;
    background: white;
    padding: 0;
}

.toolbar {
    border: none;
    background-color: #f9fafb !important;
    padding: 1rem !important;
    border-radius: 8px 8px 0 0;
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 1rem;
}

.toolbar :deep(.p-toolbar-group-start),
.toolbar :deep(.p-toolbar-group-end) {
    gap: 0.5rem;
}

.toolbar :deep(.p-button) {
    border-radius: 6px;
    font-weight: 500;
}

.p-button-primary {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%) !important;
    border: none !important;
    color: white !important;
}

.p-button-primary:hover {
    background: linear-gradient(135deg, #5a6fd8 0%, #6a3f94 100%) !important;
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(102, 126, 234, 0.4);
}

.p-button-success {
    background-color: #22c55e !important;
    border: none !important;
    color: white !important;
}

.p-button-success:hover {
    background-color: #16a34a !important;
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(34, 197, 94, 0.4);
}

:deep(.p-datatable) {
    border: none;
    box-shadow: none;
}

:deep(.p-datatable .p-datatable-thead > tr > th) {
    background-color: #f3f4f6;
    color: #1f2937;
    font-weight: 600;
    padding: 1rem 0.75rem;
    border: none;
    border-bottom: 2px solid #e5e7eb;
}

:deep(.p-datatable .p-datatable-tbody > tr) {
    border: none;
    border-bottom: 1px solid #e5e7eb;
}

:deep(.p-datatable .p-datatable-tbody > tr:hover) {
    background-color: #f9fafb !important;
}

:deep(.p-datatable.p-datatable-striped .p-datatable-tbody > tr:nth-child(odd)) {
    background-color: #ffffff;
}

:deep(.p-datatable.p-datatable-striped .p-datatable-tbody > tr:nth-child(even)) {
    background-color: #f9fafb;
}

:deep(.p-datatable .p-datatable-tbody > tr > td) {
    padding: 1rem 0.75rem;
    border: none;
    color: #374151;
}

:deep(.p-paginator) {
    background-color: #f9fafb;
    border: none;
    border-top: 1px solid #e5e7eb;
    padding: 1rem;
}

:deep(.p-paginator-current) {
    color: #6b7280;
    font-weight: 500;
}

:deep(.p-paginator-page) {
    color: #374151;
    background-color: white;
    border: 1px solid #d1d5db;
    border-radius: 4px;
}

:deep(.p-paginator-page:hover) {
    background-color: #f3f4f6;
}

:deep(.p-paginator-page.p-highlight) {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    border-color: #667eea;
    color: white;
}

:deep(.p-dropdown) {
    background-color: white;
    border: 1px solid #d1d5db;
    border-radius: 6px;
}

:deep(.p-dialog .p-dialog-header) {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    border: none;
    padding: 1.5rem;
    color: white;
}

:deep(.p-dialog .p-dialog-header .p-dialog-header-close) {
    color: white;
}

:deep(.p-dialog .p-dialog-header .p-dialog-header-close:hover) {
    background-color: rgba(255, 255, 255, 0.2);
}

:deep(.p-dialog .p-dialog-content) {
    padding: 0;
}

:deep(.p-tag) {
    border-radius: 6px;
    font-weight: 500;
    padding: 0.5rem 1rem;
}

:deep(.p-toast .p-toast-message) {
    border-radius: 8px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
}

:deep(.p-toast .p-toast-message.p-toast-message-success) {
    border-left: 4px solid #22c55e;
}

:deep(.p-toast .p-toast-message.p-toast-message-error) {
    border-left: 4px solid #ef4444;
}

:deep(.p-toast .p-toast-message.p-toast-message-warning) {
    border-left: 4px solid #f59e0b;
}

:deep(.p-toast .p-toast-message.p-toast-message-info) {
    border-left: 4px solid #3b82f6;
}

:deep(.p-input-icon-left > i) {
    left: 0.75rem;
    color: #9ca3af;
}

:deep(.p-input-icon-left > input) {
    padding-left: 2.5rem;
}

@media (max-width: 768px) {
    .management-container {
        padding: 1rem;
    }
    
    .page-header {
        padding: 1rem;
    }
    
    .header-title {
        flex-direction: column;
        align-items: flex-start;
        gap: 0.5rem;
    }
}
</style>
