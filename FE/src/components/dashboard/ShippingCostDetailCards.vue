<template>
  <div class="grid grid-cols-1 lg:grid-cols-2 gap-7">
    <!-- Free Ship Statistics -->
    <div class="card">
      <div class="card-header">
        <h3 class="card-title">Thống Kê Free Ship</h3>
      </div>
      <div class="card-body">
        <div v-if="freeShipData" class="space-y-4">
          <div class="stat-row">
            <span class="stat-label">Đơn Free Ship:</span>
            <span class="stat-value text-green-600">{{ freeShipData.freeShipCount }} đơn</span>
          </div>
          <div class="stat-row">
            <span class="stat-label">Đơn Phải Ship:</span>
            <span class="stat-value text-blue-600">{{ freeShipData.paidShipCount }} đơn</span>
          </div>
          <div class="stat-row">
            <span class="stat-label">Tổng Đơn Hàng:</span>
            <span class="stat-value font-bold">{{ freeShipData.totalOrders }} đơn</span>
          </div>
          <div class="border-t pt-4 mt-4">
            <div class="stat-row">
              <span class="stat-label">Tỷ Lệ Free Ship:</span>
              <span class="stat-value text-lg font-bold text-purple-600">{{ freeShipData.freeShipPercentage }}</span>
            </div>
          </div>
          <div class="border-t pt-4 mt-4 bg-red-50 p-4 rounded-lg">
            <div class="stat-row">
              <span class="stat-label text-red-700">Mất Thu Nhập Do Free Ship:</span>
              <span class="stat-value text-lg font-bold text-red-600">{{ formatCurrency(freeShipData.totalLossDueToFreeShip) }}đ</span>
            </div>
          </div>
        </div>
        <div v-else class="flex items-center justify-center h-48">
          <p class="text-gray-500">Đang tải dữ liệu...</p>
        </div>
      </div>
    </div>

    <!-- Customer Shipping Cost -->
    <div class="card">
      <div class="card-header">
        <h3 class="card-title">Chi Phí Khách Hàng Trả</h3>
      </div>
      <div class="card-body">
        <div v-if="customerShippingData" class="space-y-4">
          <div class="stat-row">
            <span class="stat-label">Tổng Chi Phí Khách Trả:</span>
            <span class="stat-value text-green-600 text-lg font-bold">{{ formatCurrency(customerShippingData.totalCustomerPaid) }}đ</span>
          </div>
          <div class="stat-row">
            <span class="stat-label">Số Đơn Hàng (Phải Ship):</span>
            <span class="stat-value text-blue-600">{{ customerShippingData.orderCount }} đơn</span>
          </div>
          <div class="border-t pt-4 mt-4">
            <div class="stat-row">
              <span class="stat-label">Chi Phí Trung Bình/Đơn:</span>
              <span class="stat-value font-bold">{{ formatCurrency(customerShippingData.avgCustomerPaid) }}đ</span>
            </div>
          </div>
          <div v-if="freeShipData" class="border-t pt-4 mt-4 bg-blue-50 p-4 rounded-lg">
            <div class="stat-row">
              <span class="stat-label text-blue-700">Doanh Thu Từ Vận Chuyển:</span>
              <span class="stat-value text-lg font-bold text-blue-600">{{ formatCurrency(customerShippingData.totalCustomerPaid) }}đ</span>
            </div>
            <p class="text-xs text-gray-600 mt-2">
              Chỉ từ {{ customerShippingData.orderCount }} đơn hàng ({{ freeShipData.paidShipCount }} đơn phải trả phí ship)
            </p>
          </div>
        </div>
        <div v-else class="flex items-center justify-center h-48">
          <p class="text-gray-500">Đang tải dữ liệu...</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import shippingCostAPI from '@/services/shippingCostAPI'

const props = defineProps({
  startDate: String,
  endDate: String
})

const freeShipData = ref(null)
const customerShippingData = ref(null)

const formatCurrency = (value) => {
  if (!value) return '0'
  return new Intl.NumberFormat('vi-VN').format(value)
}

const fetchData = async () => {
  try {
    if (!props.startDate || !props.endDate) return

    const [freeShipRes, customerShippingRes] = await Promise.all([
      shippingCostAPI.getFreeShipStatistics(props.startDate, props.endDate),
      shippingCostAPI.getCustomerShippingCost(props.startDate, props.endDate)
    ])

    freeShipData.value = freeShipRes || {}
    customerShippingData.value = customerShippingRes || {}
  } catch (error) {
    console.error('Error fetching shipping data:', error)
    freeShipData.value = null
    customerShippingData.value = null
  }
}

watch(() => [props.startDate, props.endDate], () => {
  fetchData()
}, { deep: true })

onMounted(() => {
  fetchData()
})
</script>

<style scoped>
.card {
  background: white;
  border-radius: 1rem;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);
  overflow: hidden;
}

.card-header {
  padding: 1.5rem;
  border-bottom: 1px solid #e5e7eb;
}

.card-title {
  font-size: 1rem;
  font-weight: 600;
  color: #1f2937;
  margin: 0;
}

.card-body {
  padding: 1.5rem;
}

.stat-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0.75rem 0;
}

.stat-label {
  font-size: 0.9rem;
  color: #6b7280;
  font-weight: 500;
}

.stat-value {
  font-size: 1rem;
  color: #1f2937;
  font-weight: 600;
}
</style>
