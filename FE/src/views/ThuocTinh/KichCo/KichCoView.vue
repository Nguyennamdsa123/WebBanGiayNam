<template>
    <div class="management-container">
        <Toast />
        
        <!-- Header Section -->
        <div class="page-header">
            <div class="header-content">
                <div class="header-title">
                    <i class="pi pi-object-id text-primary-500 text-3xl"></i>
                    <div class="title-text">
                        <h2 class="text-2xl font-bold text-gray-800 m-0">Quản lý Kích Cỡ</h2>
                        <p class="text-sm text-gray-500 m-0 mt-1">Quản lý danh sách kích cỡ sản phẩm</p>
                    </div>
                </div>
            </div>
        </div>

        <!-- Action Toolbar -->
        <div class="card">
            <Toolbar class="mb-4 border-none bg-gray-50">
                <template #start>
                    <div class="flex gap-2">
                        <Button 
                            label="Thêm mới" 
                            icon="pi pi-plus" 
                            class="p-button-primary" 
                            @click="openNew" 
                        />
                        <Button 
                            label="Xóa đã chọn" 
                            icon="pi pi-trash" 
                            severity="danger" 
                            outlined
                            @click="confirmDeleteSelected" 
                            :disabled="!selectedKichCo || !selectedKichCo.length" 
                        />
                    </div>
                </template>
                <template #end>
                    <Button 
                        label="Xuất CSV" 
                        icon="pi pi-download" 
                        severity="success" 
                        outlined
                        @click="exportCSV" 
                    />
                </template>
            </Toolbar>

            <!-- Data Table -->
            <DataTable
                ref="dt"
                v-model:selection="selectedKichCo"
                :value="ListKichCo"
                dataKey="id"
                :paginator="true"
                :rows="10"
                :filters="filters"
                paginatorTemplate="CurrentPageReport PrevPageLink PageLinks NextPageLink RowsPerPageDropdown"
                :rowsPerPageOptions="[5, 10, 25]"
                currentPageReportTemplate="{first} - {last} của {totalRecords} bản ghi"
                class="p-datatable-gridlines"
                stripedRows
                :globalFilterFields="['maKichCo', 'tenKichCo']"
            >
                <template #header>
                    <div class="flex flex-wrap gap-3 items-center justify-between p-3">
                        <span class="text-lg font-semibold text-gray-700">
                            Danh sách kích cỡ
                        </span>
                        <IconField iconPosition="left">
                            <InputIcon>
                                <i class="pi pi-search" />
                            </InputIcon>
                            <InputText 
                                v-model="filters['global'].value" 
                                placeholder="Tìm kiếm kích cỡ..." 
                                class="w-full md:w-80"
                            />
                        </IconField>
                    </div>
                </template>

                <Column selectionMode="multiple" style="width: 3rem" :exportable="false" class="text-center"></Column>
                
                <Column field="STT" header="STT" style="min-width: 5rem" class="text-center">
                    <template #body="slotProps">
                        <span class="font-semibold text-gray-700">{{ getRowIndex(slotProps.index) }}</span>
                    </template>
                </Column>
                
                <Column field="maKichCo" header="Mã Kích Cỡ" sortable style="min-width: 10rem">
                    <template #body="slotProps">
                        <div class="flex items-center gap-2">
                            <i class="pi pi-tag text-primary-500"></i>
                            <span class="font-medium text-gray-800">{{ slotProps.data.maKichCo }}</span>
                        </div>
                    </template>
                </Column>
                
                <Column field="tenKichCo" header="Tên Kích Cỡ" sortable style="min-width: 14rem">
                    <template #body="slotProps">
                        <span class="text-gray-800">{{ slotProps.data.tenKichCo }}</span>
                    </template>
                </Column>
                
                <Column field="trangThai" header="Trạng Thái" sortable style="min-width: 10rem" class="text-center">
                    <template #body="slotProps">
                        <Tag 
                            :value="slotProps.data.trangThai === 1 ? 'Hoạt động' : 'Ngừng hoạt động'" 
                            :severity="getStatusLabel(slotProps.data.trangThai)"
                            :icon="slotProps.data.trangThai === 1 ? 'pi pi-check-circle' : 'pi pi-times-circle'"
                        />
                    </template>
                </Column>
                
                <Column header="Thao tác" :exportable="false" style="min-width: 12rem" class="text-center">
                    <template #body="slotProps">
                        <div class="flex justify-center gap-2">
                            <Button 
                                icon="pi pi-pencil" 
                                severity="info"
                                outlined 
                                rounded 
                                v-tooltip.top="'Chỉnh sửa'"
                                @click="editKichCo(slotProps.data)" 
                            />
                            <Button 
                                icon="pi pi-trash" 
                                severity="danger"
                                outlined 
                                rounded 
                                v-tooltip.top="'Xóa'"
                                @click="confirmDeleteKichCo(slotProps.data)" 
                            />
                            <Button 
                                :icon="slotProps.data.trangThai === 1 ? 'pi pi-ban' : 'pi pi-check'"
                                :severity="slotProps.data.trangThai === 1 ? 'warning' : 'success'"
                                outlined 
                                rounded 
                                v-tooltip.top="slotProps.data.trangThai === 1 ? 'Ngừng hoạt động' : 'Kích hoạt'"
                                @click="changeStatus(slotProps.data)" 
                            />
                        </div>
                    </template>
                </Column>
            </DataTable>
        </div>

        <!-- Add/Edit Dialog -->
        <Dialog 
            v-model:visible="kichCoDialog" 
            :style="{ width: '500px' }" 
            header="Chi Tiết Kích Cỡ" 
            :modal="true"
            class="p-fluid"
        >
            <template #header>
                <div class="flex items-center gap-3">
                    <i :class="kichCo.id ? 'pi pi-pencil' : 'pi pi-plus'" class="text-primary-500 text-2xl"></i>
                    <span class="text-xl font-bold">{{ kichCo.id ? 'Chỉnh sửa' : 'Thêm mới' }} Kích Cỡ</span>
                </div>
            </template>

            <div class="flex flex-col gap-5 py-4">
                <div class="field">
                    <label for="maKichCo" class="block font-semibold mb-2 text-gray-700">
                        Mã Kích Cỡ <span class="text-red-500">*</span>
                    </label>
                    <InputText 
                        id="maKichCo" 
                        v-model.trim="kichCo.maKichCo" 
                        required 
                        autofocus 
                        :invalid="submitted && !kichCo.maKichCo" 
                        fluid 
                        readonly
                        class="bg-gray-100"
                        placeholder="Mã tự động"
                    />
                    <small v-if="submitted && !kichCo.maKichCo" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Mã Kích Cỡ là bắt buộc.
                    </small>
                </div>

                <div class="field">
                    <label for="tenKichCo" class="block font-semibold mb-2 text-gray-700">
                        Tên Kích Cỡ <span class="text-red-500">*</span>
                    </label>
                    <InputText 
                        id="tenKichCo" 
                        v-model.trim="kichCo.tenKichCo" 
                        required 
                        :invalid="submitted && (!kichCo.tenKichCo || isDuplicateName || !isValidNumber)" 
                        fluid 
                        placeholder="Nhập tên kích cỡ"
                    />
                    <small v-if="submitted && !kichCo.tenKichCo" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Tên Kích Cỡ là bắt buộc.
                    </small>
                    <small v-else-if="submitted && !isValidNumber" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Tên Kích Cỡ phải là số.
                    </small>
                    <small v-else-if="submitted && isDuplicateName" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Tên Kích Cỡ đã tồn tại.
                    </small>
                </div>

                <div class="field">
                    <label for="trangThai" class="block font-semibold mb-2 text-gray-700">
                        Trạng Thái <span class="text-red-500">*</span>
                    </label>
                    <Select 
                        id="trangThai" 
                        v-model="kichCo.trangThai" 
                        :options="statuses" 
                        optionLabel="label" 
                        optionValue="value" 
                        placeholder="Chọn trạng thái" 
                        fluid
                    >
                        <template #value="slotProps">
                            <div v-if="slotProps.value !== null" class="flex items-center gap-2">
                                <i :class="slotProps.value === 1 ? 'pi pi-check-circle text-green-500' : 'pi pi-times-circle text-red-500'"></i>
                                <span>{{ slotProps.value === 1 ? 'Hoạt động' : 'Ngừng hoạt động' }}</span>
                            </div>
                            <span v-else>{{ slotProps.placeholder }}</span>
                        </template>
                        <template #option="slotProps">
                            <div class="flex items-center gap-2">
                                <i :class="slotProps.option.value === 1 ? 'pi pi-check-circle text-green-500' : 'pi pi-times-circle text-red-500'"></i>
                                <span>{{ slotProps.option.label }}</span>
                            </div>
                        </template>
                    </Select>
                </div>
            </div>

            <template #footer>
                <div class="flex justify-end gap-2">
                    <Button 
                        label="Hủy" 
                        icon="pi pi-times" 
                        severity="secondary"
                        outlined
                        @click="hideDialog" 
                    />
                    <Button 
                        label="Lưu" 
                        icon="pi pi-check" 
                        severity="success"
                        @click="confirmAddDialog = true" 
                    />
                </div>
            </template>
        </Dialog>

        <!-- Delete Single Dialog -->
        <Dialog 
            v-model:visible="deleteKichCoDialog" 
            :style="{ width: '450px' }" 
            header="Xác nhận xóa" 
            :modal="true"
        >
            <div class="flex items-start gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <div>
                    <p class="font-semibold text-lg mb-2">Bạn có chắc chắn muốn xóa?</p>
                    <p v-if="kichCo" class="text-gray-600">
                        Kích cỡ <span class="font-bold text-gray-800">"{{ kichCo.tenKichCo }}"</span> sẽ bị xóa vĩnh viễn.
                    </p>
                </div>
            </div>
            <template #footer>
                <div class="flex justify-end gap-2">
                    <Button 
                        label="Hủy" 
                        icon="pi pi-times" 
                        severity="secondary"
                        outlined
                        @click="deleteKichCoDialog = false" 
                    />
                    <Button 
                        label="Xóa" 
                        icon="pi pi-trash" 
                        severity="danger"
                        @click="deleteKichCo" 
                    />
                </div>
            </template>
        </Dialog>

        <!-- Confirm Action Dialog -->
        <Dialog 
            v-model:visible="confirmAddDialog" 
            :style="{ width: '450px' }" 
            header="Xác nhận hành động" 
            :modal="true"
        >
            <div class="flex items-start gap-4 p-4">
                <i class="pi pi-question-circle text-5xl text-primary-500"></i>
                <div>
                    <p class="font-semibold text-lg mb-2">Xác nhận thực hiện</p>
                    <p v-if="kichCo" class="text-gray-600">
                        Bạn có chắc chắn muốn {{ kichCo.id ? 'cập nhật' : 'thêm mới' }} kích cỡ này không?
                    </p>
                </div>
            </div>
            <template #footer>
                <div class="flex justify-end gap-2">
                    <Button 
                        label="Hủy" 
                        icon="pi pi-times" 
                        severity="secondary"
                        outlined
                        @click="confirmAddDialog = false" 
                        :disabled="loading" 
                    />
                    <Button 
                        label="Xác nhận" 
                        icon="pi pi-check" 
                        severity="success"
                        @click="handleAddKichCoConfirm" 
                        :loading="loading" 
                    />
                </div>
            </template>
        </Dialog>

        <!-- Delete Multiple Dialog -->
        <Dialog 
            v-model:visible="deleteKichCosDialog" 
            :style="{ width: '450px' }" 
            header="Xác nhận xóa nhiều" 
            :modal="true"
        >
            <div class="flex items-start gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <div>
                    <p class="font-semibold text-lg mb-2">Bạn có chắc chắn muốn xóa?</p>
                    <p class="text-gray-600">
                        <span class="font-bold text-gray-800">{{ selectedKichCo?.length }}</span> kích cỡ đã chọn sẽ bị xóa vĩnh viễn.
                    </p>
                </div>
            </div>
            <template #footer>
                <div class="flex justify-end gap-2">
                    <Button 
                        label="Hủy" 
                        icon="pi pi-times" 
                        severity="secondary"
                        outlined
                        @click="deleteKichCosDialog = false" 
                    />
                    <Button 
                        label="Xóa tất cả" 
                        icon="pi pi-trash" 
                        severity="danger"
                        @click="deleteSelectedKichCos" 
                    />
                </div>
            </template>
        </Dialog>
    </div>
</template>

<script setup>
import { FilterMatchMode } from '@primevue/core/api';
import axios from 'axios';
import { useToast } from 'primevue/usetoast';
import { computed, onMounted, ref } from 'vue';

const toast = useToast();
const dt = ref();
const ListKichCo = ref([]);
const kichCoDialog = ref(false);
const deleteKichCoDialog = ref(false);
const deleteKichCosDialog = ref(false);
const kichCo = ref({});
const selectedKichCo = ref();
const submitted = ref(false);
const filters = ref({
    global: { value: null, matchMode: FilterMatchMode.CONTAINS }
});
const statuses = ref([
    { label: 'Hoạt động', value: 1 },
    { label: 'Ngừng hoạt động', value: 0 }
]);

const confirmAddDialog = ref(false);
const loading = ref(false);

// Computed property to check for duplicate names
const isDuplicateName = computed(() => {
    if (!kichCo.value.tenKichCo) return false;
    
    const trimmedName = kichCo.value.tenKichCo.trim().toLowerCase();
    
    return ListKichCo.value.some(item => {
        // Skip checking against itself when editing
        if (kichCo.value.id && item.id === kichCo.value.id) {
            return false;
        }
        return item.tenKichCo && item.tenKichCo.trim().toLowerCase() === trimmedName;
    });
});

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
        const res = await axios.get('http://localhost:8080/kich-co');
        ListKichCo.value = res.data;
    } catch (error) {
        console.error('Error fetching data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Không thể tải danh sách kích cỡ',
            life: 3000
        });
    }
}

function createId() {
    let id = '';
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
    for (let i = 0; i < 8; i++) {
        id += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return 'KC' + id;
}

function openNew() {
    kichCo.value = { 
        maKichCo: createId(),
        tenKichCo: '',
        trangThai: 1 
    };
    submitted.value = false;
    kichCoDialog.value = true;
}

function hideDialog() {
    kichCoDialog.value = false;
    submitted.value = false;
}

const isValidNumber = computed(() => {
    if (!kichCo.value.tenKichCo) return true; // Cho phép rỗng để hiển thị lỗi "bắt buộc"
    
    const trimmedName = kichCo.value.tenKichCo.trim();
    // Kiểm tra xem có phải là số không (bao gồm số thập phân)
    return !isNaN(trimmedName) && !isNaN(parseFloat(trimmedName)) && trimmedName !== '';
});

async function saveKichCo() {
    submitted.value = true;
    loading.value = true;

    // Check if required fields are filled, name is valid number, and name is not duplicate
    if (kichCo.value.maKichCo?.trim() && 
        kichCo.value.tenKichCo?.trim() && 
        isValidNumber.value && 
        !isDuplicateName.value) {
        try {
            if (kichCo.value.id) {
                await axios.put(`http://localhost:8080/kich-co/${kichCo.value.id}`, kichCo.value);
                toast.add({
                    severity: 'success',
                    summary: 'Thành công',
                    detail: 'Cập nhật kích cỡ thành công',
                    life: 3000
                });
            } else {
                kichCo.value.maKichCo = kichCo.value.maKichCo || createId();
                await axios.post('http://localhost:8080/kich-co', kichCo.value);
                toast.add({
                    severity: 'success',
                    summary: 'Thành công',
                    detail: 'Tạo kích cỡ thành công',
                    life: 3000
                });
            }
            fetchData();
            kichCoDialog.value = false;
            kichCo.value = {};
        } catch (error) {
            console.error('Error saving kích cỡ:', error);
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: error.response?.data?.message || 'Lưu kích cỡ thất bại',
                life: 3000
            });
        } finally {
            loading.value = false;
        }
    } else {
        loading.value = false;
        // Hiển thị thông báo lỗi cụ thể
        if (!isValidNumber.value) {
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: 'Tên kích cỡ phải là số',
                life: 3000
            });
        } else if (isDuplicateName.value) {
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: 'Tên kích cỡ đã tồn tại, vui lòng chọn tên khác',
                life: 3000
            });
        } else {
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: 'Vui lòng nhập đầy đủ thông tin bắt buộc',
                life: 3000
            });
        }
    }
}

function editKichCo(kc) {
    kichCo.value = { ...kc };
    kichCoDialog.value = true;
}

function confirmDeleteKichCo(kc) {
    kichCo.value = kc;
    deleteKichCoDialog.value = true;
}

async function deleteKichCo() {
    try {
        await axios.delete(`http://localhost:8080/kich-co/${kichCo.value.id}`);
        fetchData();
        deleteKichCoDialog.value = false;
        kichCo.value = {};
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa kích cỡ thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting kích cỡ:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa kích cỡ thất bại',
            life: 3000
        });
    }
}

function confirmDeleteSelected() {
    deleteKichCosDialog.value = true;
}

async function deleteSelectedKichCos() {
    try {
        for (const kc of selectedKichCo.value) {
            await axios.delete(`http://localhost:8080/kich-co/${kc.id}`);
        }
        fetchData();
        deleteKichCosDialog.value = false;
        selectedKichCo.value = null;
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa các kích cỡ thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting kích cỡ:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa các kích cỡ thất bại',
            life: 3000
        });
    }
}

async function changeStatus(kc) {
    try {
        const updatedKichCo = { ...kc, trangThai: kc.trangThai === 1 ? 0 : 1 };
        await axios.put(`http://localhost:8080/kich-co/${kc.id}`, updatedKichCo);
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

function getStatusLabel(status) {
    return status === 1 ? 'success' : 'danger';
}

function exportCSV() {
    try {
        // If no data, show warning
        if (!ListKichCo.value || ListKichCo.value.length === 0) {
            toast.add({
                severity: 'warn',
                summary: 'Cảnh báo',
                detail: 'Không có dữ liệu để xuất',
                life: 3000
            });
            return;
        }

        // Create CSV headers with Vietnamese labels
        const headers = ['STT', 'Mã Kích Cỡ', 'Tên Kích Cỡ', 'Trạng Thái'];

        // Convert data to CSV format with STT
        const csvData = ListKichCo.value.map((item, index) => {
            return [
                index + 1, // STT
                // item.id || '',
                item.maKichCo || '',
                item.tenKichCo || '',
                item.trangThai === 1 ? 'Hoạt động' : 'Ngừng hoạt động'
            ];
        });

        // Combine headers and data
        const csvContent = [headers, ...csvData]
            .map(row => row.map(field => {
                // Handle fields that might contain commas or quotes
                const stringField = String(field);
                if (stringField.includes(',') || stringField.includes('"') || stringField.includes('\n')) {
                    return `"${stringField.replace(/"/g, '""')}"`;
                }
                return stringField;
            }).join(','))
            .join('\n');

        // Add BOM for proper UTF-8 encoding in Excel
        const BOM = '\uFEFF';
        const csvWithBOM = BOM + csvContent;

        // Create and download file
        const blob = new Blob([csvWithBOM], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        
        if (link.download !== undefined) {
            const url = URL.createObjectURL(blob);
            link.setAttribute('href', url);
            
            // Generate filename with current date
            const now = new Date();
            const dateStr = now.toISOString().split('T')[0]; // YYYY-MM-DD format
            const filename = `KichCo-${dateStr}.csv`;

            link.setAttribute('download', filename);
            link.style.visibility = 'hidden';
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            
            // Show success message
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã xuất ${ListKichCo.value.length} bản ghi ra file CSV`,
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

function handleAddKichCoConfirm() {
    saveKichCo();              // gọi API thêm kích cỡ
    confirmAddDialog.value = false; // tắt dialog confirm
}

function handleUpdateKichCoConfirm() {
  editKichCo();              // gọi API cập nhật kích cỡ
  confirmUpdateDialog.value = false; // tắt dialog confirm
}
</script>

<style scoped>
.management-container {
    padding: 1.5rem;
    background: linear-gradient(135deg, #f5f7fa 0%, #c3cfe2 100%);
    min-height: calc(100vh - 120px);
}

.page-header {
    background: white;
    border-radius: 12px;
    padding: 1.5rem 2rem;
    margin-bottom: 1.5rem;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.header-content {
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.header-title {
    display: flex;
    align-items: center;
    gap: 1rem;
}

.title-text {
    display: flex;
    flex-direction: column;
}

.card {
    background: white;
    border-radius: 12px;
    padding: 1.5rem;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
}

:deep(.p-datatable) {
    border-radius: 8px;
    overflow: hidden;
}

:deep(.p-datatable-header) {
    background: #f8f9fa;
    border-bottom: 2px solid #e9ecef;
}

:deep(.p-datatable-thead > tr > th) {
    background: linear-gradient(to bottom, #ffffff, #f8f9fa);
    font-weight: 600;
    color: #495057;
    border-bottom: 2px solid #dee2e6;
}

:deep(.p-datatable-tbody > tr:hover) {
    background: #f0f7ff !important;
}

/* PAGINATOR - Container chính */
:deep(.p-paginator) {
    padding: 0.75rem 1.25rem !important;
    background: #ffffff !important;
    border-top: 1px solid #dee2e6 !important;
}

/* QUAN TRỌNG: Target .p-paginator-content */
:deep(.p-paginator-content) {
    display: flex !important;
    align-items: center !important;
    justify-content: flex-start !important;
    width: 100% !important;
    gap: 0 !important;
}

/* Text bên trái - margin-right auto để đẩy controls sang phải */
:deep(.p-paginator-content .p-paginator-current) {
    margin: 0 !important;
    margin-right: auto !important;
    padding: 0 !important;
    font-size: 0.875rem !important;
    color: #495057 !important;
}

/* Nút Trước */
:deep(.p-paginator-content .p-paginator-prev) {
    margin: 0 0.5rem 0 0 !important;
}

/* Page numbers */
:deep(.p-paginator-content .p-paginator-pages) {
    display: flex !important;
    gap: 0.5rem !important;
    margin: 0 0.5rem 0 0 !important;
}

/* Nút Sau */
:deep(.p-paginator-content .p-paginator-next) {
    margin: 0 0.75rem 0 0 !important;
}

/* Dropdown */
:deep(.p-paginator-content .p-paginator-rpp-options) {
    margin: 0 !important;
}

/* Style cho các nút */
:deep(.p-paginator-page),
:deep(.p-paginator-prev),
:deep(.p-paginator-next) {
    min-width: 2.5rem !important;
    width: 2.5rem !important;
    height: 2.5rem !important;
    border: 1px solid #dee2e6 !important;
    border-radius: 6px !important;
    background: white !important;
    color: #495057 !important;
    font-weight: 400 !important;
    transition: all 0.2s ease !important;
    padding: 0 !important;
    display: inline-flex !important;
    align-items: center !important;
    justify-content: center !important;
    margin: 0 !important;
}

:deep(.p-paginator-page:hover),
:deep(.p-paginator-prev:hover),
:deep(.p-paginator-next:hover) {
    background: #f8f9fa !important;
    border-color: #adb5bd !important;
}

:deep(.p-paginator-page.p-highlight) {
    background: #3b82f6 !important;
    border-color: #3b82f6 !important;
    color: white !important;
    font-weight: 500 !important;
}

:deep(.p-paginator .p-dropdown) {
    border: 1px solid #dee2e6 !important;
    border-radius: 6px !important;
    height: 2.5rem !important;
    min-width: 4.5rem !important;
    background: white !important;
}

:deep(.p-paginator .p-dropdown:hover) {
    border-color: #adb5bd !important;
}

:deep(.p-paginator .p-dropdown .p-dropdown-label) {
    padding: 0.5rem 0.75rem !important;
    font-size: 0.875rem !important;
}

:deep(.p-button) {
    font-weight: 500;
    transition: all 0.3s ease;
}

:deep(.p-button:hover) {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
}

:deep(.p-dialog-header) {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    color: white;
    border-radius: 12px 12px 0 0;
    padding: 1.5rem;
}

:deep(.p-dialog-content) {
    padding: 2rem;
}

:deep(.p-dialog-footer) {
    padding: 1.5rem;
    background: #f8f9fa;
    border-radius: 0 0 12px 12px;
}

:deep(.p-toolbar) {
    border-radius: 8px;
    padding: 1rem;
}

:deep(.p-tag) {
    font-weight: 500;
    padding: 0.35rem 0.75rem;
}

.field {
    margin-bottom: 0;
}

:deep(.p-inputtext:focus),
:deep(.p-dropdown:focus) {
    box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.2);
}

/* Toast notification - background trắng */
:deep(.p-toast .p-toast-message) {
    background: #ffffff !important;
    border: 1px solid #dee2e6 !important;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1) !important;
}

:deep(.p-toast .p-toast-message.p-toast-message-success) {
    background: #ffffff !important;
    border-left: 4px solid #22c55e !important;
}

:deep(.p-toast .p-toast-message.p-toast-message-error) {
    background: #ffffff !important;
    border-left: 4px solid #ef4444 !important;
}

:deep(.p-toast .p-toast-message.p-toast-message-warn) {
    background: #ffffff !important;
    border-left: 4px solid #f59e0b !important;
}

:deep(.p-toast .p-toast-message.p-toast-message-info) {
    background: #ffffff !important;
    border-left: 4px solid #3b82f6 !important;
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