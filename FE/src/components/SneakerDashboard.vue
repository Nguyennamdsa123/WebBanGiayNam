<template>
  <div class="dashboard-root">
    <div class="max-w-[1440px] mx-auto">
      <!-- Header with Time Filter -->
      <DashboardHeader 
        :startDate="dateFilter.startDate"
        :endDate="dateFilter.endDate"
        :activePreset="dateFilter.preset"
        @filterChange="handleFilterChange"
      />

      <!-- Section Visibility Control Panel -->
      <div class="section-control-panel">
        <div class="section-control-header" @click="showControlPanel = !showControlPanel">
          <span class="section-control-icon">⚙️</span>
          <span class="section-control-title">Hiển thị / Ẩn các phần thống kê</span>
          <span class="section-control-toggle">{{ showControlPanel ? '▲' : '▼' }}</span>
        </div>
        <div v-show="showControlPanel" class="section-control-body">
          <label v-for="sec in sections" :key="sec.key" class="section-checkbox-item">
            <input type="checkbox" v-model="sec.visible" />
            <span class="section-checkbox-icon">{{ sec.icon }}</span>
            <span>{{ sec.label }}</span>
          </label>
          <div class="section-control-export">
            <button class="export-btn" :disabled="exporting" @click="handleExport">
              <span v-if="exporting" class="export-spinner"></span>
              <span v-else class="export-icon">📥</span>
              {{ exporting ? 'Đang xuất...' : 'Xuất Excel' }}
            </button>
          </div>
        </div>
      </div>

      <!-- Dashboard Content -->
      <div class="dashboard-content">

        <!-- ======= SECTION: CHỈ SỐ TỔNG QUAN ======= -->
        <div v-if="isVisible('kpi')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Chỉ Số Tổng Quan</h2>
          </div>
          <KPICards :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
        </div>

        <!-- ======= SECTION: DOANH THU & ĐƠN HÀNG ======= -->
        <div v-if="isVisible('revenue')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Doanh Thu & Trạng Thái Đơn Hàng</h2>
          </div>
          <div class="grid grid-cols-1 lg:grid-cols-2 gap-7">
            <DoanhThuTheoThang :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
            <OrderStatusList :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
          </div>
        </div>

        <!-- ======= SECTION: THƯƠNG HIỆU & PHƯƠNG THỨC THANH TOÁN ======= -->
        <div v-if="isVisible('brand')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Thương Hiệu & Phương Thức Thanh Toán</h2>
          </div>
          <div class="grid grid-cols-1 lg:grid-cols-2 gap-7">
            <BrandRevenueChart :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
            <PaymentMethodChart :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
          </div>
        </div>

        <!-- ======= SECTION: TOP SẢN PHẨM ======= -->
        <div v-if="isVisible('topProducts')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Top Sản Phẩm Bán Chạy</h2>
          </div>
          <TopProductsList :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
        </div>

        <!-- ======= SECTION: SẢN PHẨM LỖI / TỒN ======= -->
        <div v-if="isVisible('defective')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Sản Phẩm Tồn Kho / Lỗi</h2>
          </div>
          <DefectiveProductsChart />
        </div>

        <!-- ======= SECTION: VẬN CHUYỂN ======= -->
        <div v-if="isVisible('shipping')" class="dashboard-section">
          <div class="section-header">
            <h2 class="section-title">Chi Phí Vận Chuyển</h2>
          </div>
          <ShippingCostKPICards :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
          <div class="grid grid-cols-1 lg:grid-cols-2 gap-7 mt-7">
            <ShippingCostByDayChart :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
            <ShippingCostDistributionChart :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
          </div>
          <div class="mt-7">
            <ShippingCostDetailCards :startDate="dateFilter.startDate" :endDate="dateFilter.endDate" />
          </div>
        </div>

      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useDashboardExport } from '@/composables/useDashboardExport'

import DashboardHeader from '@/components/dashboard/DashboardHeader.vue'
import DoanhThuTheoThang from '@/components/dashboard/DoanhThuTheoThang.vue'
import KPICards from '@/components/dashboard/KPICards.vue'
import OrderStatusList from '@/components/dashboard/OrderStatusList.vue'
import TopProductsList from '@/components/dashboard/TopProductsList.vue'
import DefectiveProductsChart from '@/components/dashboard/DefectiveProductsChart.vue'
import BrandRevenueChart from '@/components/dashboard/BrandRevenueChart.vue'
import PaymentMethodChart from '@/components/dashboard/PaymentMethodChart.vue'
import ShippingCostKPICards from '@/components/dashboard/ShippingCostKPICards.vue'
import ShippingCostByDayChart from '@/components/dashboard/ShippingCostByDayChart.vue'
import ShippingCostDistributionChart from '@/components/dashboard/ShippingCostDistributionChart.vue'
import ShippingCostDetailCards from '@/components/dashboard/ShippingCostDetailCards.vue'

// Date filter helpers
const formatDate = (d) => d.toISOString().split('T')[0]

const getStartOfMonth = () => {
  const d = new Date()
  d.setDate(1)
  d.setHours(0, 0, 0, 0)
  return formatDate(d)
}

const getEndOfMonth = () => {
  const d = new Date()
  return formatDate(new Date(d.getFullYear(), d.getMonth() + 1, 1))
}

// Default: this month
const dateFilter = ref({
  startDate: getStartOfMonth(),
  endDate: getEndOfMonth(),
  preset: 'thisMonth'
})

const handleFilterChange = (filter) => {
  dateFilter.value = { ...filter }
}

// Section visibility control
const showControlPanel = ref(false)

const sections = ref([
  { key: 'kpi',        icon: '', label: 'Chỉ Số Tổng Quan',                        visible: true },
  { key: 'revenue',   icon: '', label: 'Doanh Thu & Trạng Thái Đơn Hàng',         visible: true },
  { key: 'brand',     icon: '', label: 'Thương Hiệu & Phương Thức Thanh Toán',    visible: true },
  { key: 'topProducts', icon: '', label: 'Top Sản Phẩm Bán Chạy',                 visible: true },
  { key: 'defective', icon: '', label: 'Sản Phẩm Tồn Kho / Lỗi',                 visible: true },
  { key: 'shipping',  icon: '', label: 'Chi Phí Vận Chuyển',                       visible: true },
])

const isVisible = (key) => sections.value.find(s => s.key === key)?.visible ?? true

// Export
const { exporting, exportToExcel } = useDashboardExport()

const handleExport = async () => {
  try {
    await exportToExcel({
      startDate: dateFilter.value.startDate,
      endDate: dateFilter.value.endDate,
      sections: sections.value,
    })
  } catch (e) {
    alert('Xuất Excel thất bại. Vui lòng thử lại!')
  }
}
</script>

<style scoped>
.dashboard-root {
  min-height: 100vh;
  background: #f8f9fb;
  padding: 2rem 2.5rem;
}

.dashboard-content {
  display: flex;
  flex-direction: column;
  gap: 2rem;
}

/* ===== Section Control Panel ===== */
.section-control-panel {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  margin-bottom: 1.5rem;
  overflow: hidden;
  box-shadow: 0 1px 4px rgba(0,0,0,0.06);
}

.section-control-header {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.75rem 1.25rem;
  cursor: pointer;
  user-select: none;
  background: #f3f4f6;
  font-weight: 600;
  font-size: 0.95rem;
  color: #374151;
  transition: background 0.15s;
}
.section-control-header:hover { background: #e9ecef; }

.section-control-icon { font-size: 1.1rem; }
.section-control-title { flex: 1; }
.section-control-toggle { font-size: 0.75rem; color: #9ca3af; }

.section-control-body {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem 1.5rem;
  padding: 1rem 1.25rem;
  border-top: 1px solid #e5e7eb;
}

.section-checkbox-item {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  cursor: pointer;
  font-size: 0.875rem;
  color: #374151;
  padding: 0.3rem 0.6rem;
  border-radius: 6px;
  transition: background 0.15s;
}
.section-checkbox-item:hover { background: #f3f4f6; }
.section-checkbox-item input[type="checkbox"] {
  width: 15px;
  height: 15px;
  cursor: pointer;
  accent-color: #4f46e5;
}
.section-checkbox-icon { font-size: 1rem; }

/* ===== Section block ===== */
.dashboard-section {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 14px;
  padding: 1.5rem;
  box-shadow: 0 1px 4px rgba(0,0,0,0.06);
}

.section-header {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  margin-bottom: 1.25rem;
  padding-bottom: 0.75rem;
  border-bottom: 2px solid #f3f4f6;
}

.section-icon {
  font-size: 1.3rem;
  line-height: 1;
}

.section-title {
  font-size: 1.125rem;
  font-weight: 700;
  color: #111827;
  letter-spacing: -0.01em;
  margin: 0;
}

/* ===== Export button ===== */
.section-control-export {
  margin-left: auto;
  display: flex;
  align-items: center;
}

.export-btn {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.5rem 1.25rem;
  background: linear-gradient(135deg, #1e3a5f 0%, #2563eb 100%);
  color: #fff;
  font-size: 0.875rem;
  font-weight: 600;
  border: none;
  border-radius: 8px;
  cursor: pointer;
  transition: opacity 0.2s, transform 0.1s;
  box-shadow: 0 2px 8px rgba(37, 99, 235, 0.35);
  white-space: nowrap;
}
.export-btn:hover:not(:disabled) {
  opacity: 0.92;
  transform: translateY(-1px);
}
.export-btn:active:not(:disabled) {
  transform: translateY(0);
}
.export-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}
.export-icon { font-size: 1rem; }

.export-spinner {
  display: inline-block;
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255,255,255,0.4);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

@media (max-width: 768px) {
  .dashboard-root { padding: 1rem; }
  .section-control-body { flex-direction: column; }
  .section-control-export { margin-left: 0; }
}
</style>