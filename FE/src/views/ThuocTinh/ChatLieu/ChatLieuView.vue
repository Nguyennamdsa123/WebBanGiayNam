<template>
    <div class="management-container">
        <Toast />
        
        <!-- Header Section -->
        <div class="page-header">
            <div class="header-content">
                <div class="header-title">
                    <i class="pi pi-th-large text-primary-500 text-3xl"></i>
                    <div class="title-text">
                        <h2 class="text-2xl font-bold text-gray-800 m-0">Quản lý Chất Liệu</h2>
                        <p class="text-sm text-gray-500 m-0 mt-1">Quản lý danh sách chất liệu sản phẩm</p>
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
                            :disabled="!selectedChatLieu || !selectedChatLieu.length" 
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
                v-model:selection="selectedChatLieu"
                :value="ListChatLieu"
                dataKey="id"
                :paginator="true"
                :rows="10"
                :filters="filters"
                paginatorTemplate="CurrentPageReport PrevPageLink PageLinks NextPageLink RowsPerPageDropdown"
                :rowsPerPageOptions="[5, 10, 25]"
                currentPageReportTemplate="{first} - {last} của {totalRecords} bản ghi"
                class="p-datatable-gridlines"
                stripedRows
                :globalFilterFields="['maChatLieu', 'tenChatLieu']"
            >
                <template #header>
                    <div class="flex flex-wrap gap-3 items-center justify-between p-3">
                        <span class="text-lg font-semibold text-gray-700">
                            Danh sách chất liệu
                        </span>
                        <IconField iconPosition="left">
                            <InputIcon>
                                <i class="pi pi-search" />
                            </InputIcon>
                            <InputText 
                                v-model="filters['global'].value" 
                                placeholder="Tìm kiếm chất liệu..." 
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
                
                <Column field="maChatLieu" header="Mã Chất Liệu" sortable style="min-width: 10rem">
                    <template #body="slotProps">
                        <div class="flex items-center gap-2">
                            <i class="pi pi-tag text-primary-500"></i>
                            <span class="font-medium text-gray-800">{{ slotProps.data.maChatLieu }}</span>
                        </div>
                    </template>
                </Column>
                
                <Column field="tenChatLieu" header="Tên Chất Liệu" sortable style="min-width: 14rem">
                    <template #body="slotProps">
                        <span class="text-gray-800">{{ slotProps.data.tenChatLieu }}</span>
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
                                @click="editChatLieu(slotProps.data)" 
                            />
                            <Button 
                                icon="pi pi-trash" 
                                severity="danger"
                                outlined 
                                rounded 
                                v-tooltip.top="'Xóa'"
                                @click="confirmDeleteChatLieu(slotProps.data)" 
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
            v-model:visible="chatLieuDialog" 
            :style="{ width: '500px' }" 
            header="Chi Tiết Chất Liệu" 
            :modal="true"
            class="p-fluid"
        >
            <template #header>
                <div class="flex items-center gap-3">
                    <i :class="chatLieu.id ? 'pi pi-pencil' : 'pi pi-plus'" class="text-primary-500 text-2xl"></i>
                    <span class="text-xl font-bold">{{ chatLieu.id ? 'Chỉnh sửa' : 'Thêm mới' }} Chất Liệu</span>
                </div>
            </template>

            <div class="flex flex-col gap-5 py-4">
                <div class="field">
                    <label for="maChatLieu" class="block font-semibold mb-2 text-gray-700">
                        Mã Chất Liệu <span class="text-red-500">*</span>
                    </label>
                    <InputText 
                        id="maChatLieu" 
                        v-model.trim="chatLieu.maChatLieu" 
                        required 
                        autofocus 
                        :invalid="submitted && !chatLieu.maChatLieu" 
                        fluid 
                        readonly
                        class="bg-gray-100"
                        placeholder="Mã tự động"
                    />
                    <small v-if="submitted && !chatLieu.maChatLieu" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Mã Chất Liệu là bắt buộc.
                    </small>
                </div>

                <div class="field">
                    <label for="tenChatLieu" class="block font-semibold mb-2 text-gray-700">
                        Tên Chất Liệu <span class="text-red-500">*</span>
                    </label>
                    <InputText 
                        id="tenChatLieu" 
                        v-model.trim="chatLieu.tenChatLieu" 
                        required 
                        :invalid="submitted && (!chatLieu.tenChatLieu || isDuplicateName)" 
                        fluid 
                        placeholder="Nhập tên chất liệu"
                    />
                    <small v-if="submitted && !chatLieu.tenChatLieu" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Tên Chất Liệu là bắt buộc.
                    </small>
                    <small v-if="submitted && isDuplicateName" class="text-red-500">
                        <i class="pi pi-exclamation-circle mr-1"></i>Tên Chất Liệu đã tồn tại.
                    </small>
                </div>

                <div class="field">
                    <label for="trangThai" class="block font-semibold mb-2 text-gray-700">
                        Trạng Thái <span class="text-red-500">*</span>
                    </label>
                    <Select 
                        id="trangThai" 
                        v-model="chatLieu.trangThai" 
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
                        :label="chatLieu.id ? 'Cập nhật' : 'Lưu'" 
                        icon="pi pi-check" 
                        severity="success"
                        @click="confirmAddDialog = true" 
                    />
                </div>
            </template>
        </Dialog>

        <!-- Delete Single Dialog -->
        <Dialog 
            v-model:visible="deleteChatLieuDialog" 
            :style="{ width: '450px' }" 
            header="Xác nhận xóa" 
            :modal="true"
        >
            <div class="flex items-start gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <div>
                    <p class="font-semibold text-lg mb-2">Bạn có chắc chắn muốn xóa?</p>
                    <p v-if="chatLieu" class="text-gray-600">
                        Chất liệu <span class="font-bold text-gray-800">"{{ chatLieu.tenChatLieu }}"</span> sẽ bị xóa vĩnh viễn.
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
                        @click="deleteChatLieuDialog = false" 
                    />
                    <Button 
                        label="Xóa" 
                        icon="pi pi-trash" 
                        severity="danger"
                        @click="deleteChatLieu" 
                    />
                </div>
            </template>
        </Dialog>

        <!-- Delete Multiple Dialog -->
        <Dialog 
            v-model:visible="deleteChatLieusDialog" 
            :style="{ width: '450px' }" 
            header="Xác nhận xóa nhiều" 
            :modal="true"
        >
            <div class="flex items-start gap-4 p-4">
                <i class="pi pi-exclamation-triangle text-5xl text-orange-500"></i>
                <div>
                    <p class="font-semibold text-lg mb-2">Bạn có chắc chắn muốn xóa?</p>
                    <p class="text-gray-600">
                        <span class="font-bold text-gray-800">{{ selectedChatLieu?.length }}</span> chất liệu đã chọn sẽ bị xóa vĩnh viễn.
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
                        @click="deleteChatLieusDialog = false" 
                    />
                    <Button 
                        label="Xóa tất cả" 
                        icon="pi pi-trash" 
                        severity="danger"
                        @click="deleteSelectedChatLieus" 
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
                    <p v-if="chatLieu" class="text-gray-600">
                        Bạn có chắc chắn muốn {{ chatLieu.id ? 'cập nhật' : 'thêm mới' }} chất liệu này không?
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
                        @click="handleAddChatLieuConfirm" 
                        :loading="loading" 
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
const ListChatLieu = ref([]);
const chatLieuDialog = ref(false);
const deleteChatLieuDialog = ref(false);
const deleteChatLieusDialog = ref(false);
const chatLieu = ref({});
const selectedChatLieu = ref();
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
    if (!chatLieu.value.tenChatLieu) return false;
    
    const trimmedName = chatLieu.value.tenChatLieu.trim().toLowerCase();
    
    return ListChatLieu.value.some(item => {
        // Skip checking against itself when editing
        if (chatLieu.value.id && item.id === chatLieu.value.id) {
            return false;
        }
        return item.tenChatLieu && item.tenChatLieu.trim().toLowerCase() === trimmedName;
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
        const res = await axios.get('http://localhost:8080/chat-lieu');
        ListChatLieu.value = res.data;
    } catch (error) {
        console.error('Error fetching data:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: 'Không thể tải danh sách chất liệu',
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
    return 'CL' + id;
}

function handleAddChatLieuConfirm() {
    saveChatLieu();
    confirmAddDialog.value = false;
}

function openNew() {
    chatLieu.value = { 
        maChatLieu: createId(),
        tenChatLieu: '',
        trangThai: 1 
    };
    submitted.value = false;
    chatLieuDialog.value = true;
}

function hideDialog() {
    chatLieuDialog.value = false;
    submitted.value = false;
}

async function saveChatLieu() {
    submitted.value = true;
    loading.value = true;

    // Check if required fields are filled and name is not duplicate
    if (chatLieu.value.maChatLieu?.trim() && chatLieu.value.tenChatLieu?.trim() && !isDuplicateName.value) {
        try {
            if (chatLieu.value.id) {
                await axios.put(`http://localhost:8080/chat-lieu/${chatLieu.value.id}`, chatLieu.value);
                toast.add({
                    severity: 'success',
                    summary: 'Thành công',
                    detail: 'Cập nhật chất liệu thành công',
                    life: 3000
                });
            } else {
                chatLieu.value.maChatLieu = chatLieu.value.maChatLieu || createId();
                await axios.post('http://localhost:8080/chat-lieu', chatLieu.value);
                toast.add({
                    severity: 'success',
                    summary: 'Thành công',
                    detail: 'Tạo chất liệu thành công',
                    life: 3000
                });
            }
            fetchData();
            chatLieuDialog.value = false;
            chatLieu.value = {};
        } catch (error) {
            console.error('Error saving chất liệu:', error);
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: error.response?.data?.message || 'Lưu chất liệu thất bại',
                life: 3000
            });
        } finally {
            loading.value = false;
        }
    } else {
        loading.value = false;
        if (isDuplicateName.value) {
            toast.add({
                severity: 'error',
                summary: 'Lỗi',
                detail: 'Tên Chất Liệu đã tồn tại, vui lòng chọn tên khác',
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

function editChatLieu(cl) {
    chatLieu.value = { ...cl };
    chatLieuDialog.value = true;
}

function confirmDeleteChatLieu(cl) {
    chatLieu.value = cl;
    deleteChatLieuDialog.value = true;
}

async function deleteChatLieu() {
    try {
        await axios.delete(`http://localhost:8080/chat-lieu/${chatLieu.value.id}`);
        fetchData();
        deleteChatLieuDialog.value = false;
        chatLieu.value = {};
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa chất liệu thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting chất liệu:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa chất liệu thất bại',
            life: 3000
        });
    }
}

function confirmDeleteSelected() {
    deleteChatLieusDialog.value = true;
}

async function deleteSelectedChatLieus() {
    try {
        for (const cl of selectedChatLieu.value) {
            await axios.delete(`http://localhost:8080/chat-lieu/${cl.id}`);
        }
        fetchData();
        deleteChatLieusDialog.value = false;
        selectedChatLieu.value = null;
        toast.add({
            severity: 'success',
            summary: 'Thành công',
            detail: 'Xóa các chất liệu thành công',
            life: 3000
        });
    } catch (error) {
        console.error('Error deleting chất liệu:', error);
        toast.add({
            severity: 'error',
            summary: 'Lỗi',
            detail: error.response?.data?.message || 'Xóa các chất liệu thất bại',
            life: 3000
        });
    }
}

async function changeStatus(cl) {
    try {
        const updatedChatLieu = { ...cl, trangThai: cl.trangThai === 1 ? 0 : 1 };
        await axios.put(`http://localhost:8080/chat-lieu/${cl.id}`, updatedChatLieu);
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
        if (!ListChatLieu.value || ListChatLieu.value.length === 0) {
            toast.add({
                severity: 'warn',
                summary: 'Cảnh báo',
                detail: 'Không có dữ liệu để xuất',
                life: 3000
            });
            return;
        }

        // Create CSV headers with Vietnamese labels
        const headers = ['STT', 'Mã Chất Liệu', 'Tên Chất Liệu', 'Trạng Thái'];
        
        // Convert data to CSV format with STT
        const csvData = ListChatLieu.value.map((item, index) => {
            return [
                index + 1, // STT
                item.maChatLieu || '',
                item.tenChatLieu || '',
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
            const filename = `ChatLieu-${dateStr}.csv`;

            link.setAttribute('download', filename);
            link.style.visibility = 'hidden';
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            
            // Show success message
            toast.add({
                severity: 'success',
                summary: 'Thành công',
                detail: `Đã xuất ${ListChatLieu.value.length} bản ghi ra file CSV`,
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