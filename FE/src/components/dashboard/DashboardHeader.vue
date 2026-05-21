<!-- <template>
  <div class="mb-8">
    <div class="flex flex-col md:flex-row md:items-center md:justify-between">
      <div>
        <h1 class="text-3xl font-bold text-gray-900 mb-2">Dashboard Thống Kê Sneaker</h1>
        <div class="flex items-center space-x-4">
          <p class="text-gray-600">Tổng quan kinh doanh và phân tích dữ liệu chi tiết</p>
          <StatusIndicator :status="apiStatus" />
        </div>
        <p v-if="lastUpdated" class="text-sm text-gray-500 mt-1">
          Cập nhật lần cuối: {{ formatDateTime(lastUpdated) }}
        </p>
      </div>
      <div class="flex items-center space-x-4 mt-4 md:mt-0">
        <select 
          :value="selectedPeriod"
          @change="$emit('periodChange', $event.target.value)"
          class="px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent"
        >
          <option value="7days">7 ngày qua</option>
          <option value="30days">30 ngày qua</option>
          <option value="90days">3 tháng qua</option>
          <option value="12months">12 tháng qua</option>
        </select>
        <button 
          @click="$emit('refresh')"
          :disabled="loading"
          class="flex items-center px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors disabled:opacity-50"
        >
          <RefreshIcon :class="{ 'animate-spin': loading }" class="w-4 h-4 mr-2" />
          Cập nhật
        </button>
      </div>
    </div>
  </div>
</template> -->
<template>
  <div class="dashboard-header">
    <div class="flex flex-col gap-4">
      <!-- Title Row -->
      <div class="flex flex-col md:flex-row md:items-center md:justify-between">
        <div>
          <div class="header-badge">DASHBOARD</div>
          <h1 class="header-title">Quản lý thống kê</h1>
          <p class="header-subtitle">Tổng quan kinh doanh & phân tích dữ liệu</p>
        </div>
        
        <div class="flex items-center gap-2 mt-3 md:mt-0">
          <span class="text-sm text-gray-500">{{ displayDateRange }}</span>
        </div>
      </div>

      <!-- Time Filter Row -->
      <div class="filter-row">
        <!-- Preset Buttons -->
        <div class="flex flex-wrap gap-2">
          <button
            v-for="p in presets"
            :key="p.value"
            @click="selectPreset(p)"
            :class="['preset-btn', activePreset === p.value ? 'preset-btn--active' : '']"
          >
            {{ p.label }}
          </button>
        </div>

        <!-- Separator -->
        <div class="hidden sm:block w-px h-8 bg-gray-200"></div>

        <!-- Custom Date Range -->
        <div class="flex items-center gap-2">
          <input 
            type="date" 
            v-model="customStart" 
            class="date-input"
            :max="customEnd || undefined"
          />
          <span class="text-gray-400 text-sm">đến</span>
          <input 
            type="date" 
            v-model="customEnd" 
            class="date-input"
            :min="customStart || undefined"
          />
          <button 
            @click="applyCustom" 
            :disabled="!customStart || !customEnd"
            class="apply-btn"
          >
            Áp dụng
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'

const props = defineProps({
  startDate: String,
  endDate: String,
  activePreset: String
})

const emit = defineEmits(['filterChange'])

const customStart = ref('')
const customEnd = ref('')

const presets = [
  { label: 'Hôm nay', value: 'today' },
  { label: 'Hôm qua', value: 'yesterday' },
  { label: '7 ngày', value: '7days' },
  { label: '30 ngày', value: '30days' },
  { label: 'Tháng này', value: 'thisMonth' },
  { label: 'Quý này', value: 'thisQuarter' },
  { label: 'Năm nay', value: 'thisYear' },
]

const formatDateVN = (str) => {
  if (!str) return ''
  const d = new Date(str)
  return d.toLocaleDateString('vi-VN')
}

const displayDateRange = computed(() => {
  if (!props.startDate || !props.endDate) return ''
  const endDisplay = new Date(props.endDate)
  endDisplay.setDate(endDisplay.getDate() - 1)
  return `${formatDateVN(props.startDate)} — ${formatDateVN(endDisplay.toISOString().split('T')[0])}`
})

const formatDate = (d) => d.toISOString().split('T')[0]
const addDays = (d, n) => { const r = new Date(d); r.setDate(r.getDate() + n); return r }

const selectPreset = (p) => {
  const now = new Date()
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  const tomorrow = addDays(today, 1)
  
  let start, end
  switch (p.value) {
    case 'today':
      start = today; end = tomorrow; break
    case 'yesterday':
      start = addDays(today, -1); end = today; break
    case '7days':
      start = addDays(today, -6); end = tomorrow; break
    case '30days':
      start = addDays(today, -29); end = tomorrow; break
    case 'thisMonth':
      start = new Date(now.getFullYear(), now.getMonth(), 1)
      end = new Date(now.getFullYear(), now.getMonth() + 1, 1); break
    case 'thisQuarter': {
      const q = Math.floor(now.getMonth() / 3) * 3
      start = new Date(now.getFullYear(), q, 1); end = tomorrow; break
    }
    case 'thisYear':
      start = new Date(now.getFullYear(), 0, 1); end = tomorrow; break
  }
  
  customStart.value = ''
  customEnd.value = ''
  
  emit('filterChange', {
    startDate: formatDate(start),
    endDate: formatDate(end),
    preset: p.value
  })
}

const applyCustom = () => {
  if (customStart.value && customEnd.value) {
    const end = new Date(customEnd.value)
    end.setDate(end.getDate() + 1)
    emit('filterChange', {
      startDate: customStart.value,
      endDate: formatDate(end),
      preset: 'custom'
    })
  }
}
</script>

<style scoped>
.dashboard-header {
  margin-bottom: 2rem;
  padding-bottom: 1.5rem;
  border-bottom: 1px solid #f0f0f0;
}

.header-badge {
  display: inline-block;
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.12em;
  color: #6366f1;
  background: linear-gradient(135deg, #eef2ff, #e0e7ff);
  padding: 0.25rem 0.75rem;
  border-radius: 9999px;
  margin-bottom: 0.75rem;
}

.header-title {
  font-size: 1.875rem;
  font-weight: 800;
  color: #111827;
  letter-spacing: -0.025em;
  line-height: 1.2;
  margin-bottom: 0.375rem;
}

.header-subtitle {
  font-size: 0.95rem;
  color: #6b7280;
  font-weight: 400;
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1rem;
  padding: 1rem 1.25rem;
  background: #f9fafb;
  border-radius: 0.75rem;
  border: 1px solid #f3f4f6;
}

.preset-btn {
  padding: 0.375rem 0.875rem;
  font-size: 0.8125rem;
  font-weight: 600;
  color: #6b7280;
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 0.5rem;
  cursor: pointer;
  transition: all 0.2s ease;
  white-space: nowrap;
}

.preset-btn:hover {
  color: #4f46e5;
  border-color: #c7d2fe;
  background: #eef2ff;
}

.preset-btn--active {
  color: #ffffff;
  background: linear-gradient(135deg, #6366f1, #4f46e5);
  border-color: transparent;
  box-shadow: 0 2px 8px rgba(99, 102, 241, 0.3);
}

.date-input {
  padding: 0.375rem 0.625rem;
  font-size: 0.8125rem;
  border: 1px solid #e5e7eb;
  border-radius: 0.5rem;
  color: #374151;
  background: #ffffff;
  outline: none;
  transition: border-color 0.2s;
}

.date-input:focus {
  border-color: #6366f1;
  box-shadow: 0 0 0 2px rgba(99, 102, 241, 0.1);
}

.apply-btn {
  padding: 0.375rem 1rem;
  font-size: 0.8125rem;
  font-weight: 600;
  color: #ffffff;
  background: linear-gradient(135deg, #6366f1, #4f46e5);
  border: none;
  border-radius: 0.5rem;
  cursor: pointer;
  transition: all 0.2s ease;
  white-space: nowrap;
}

.apply-btn:hover:not(:disabled) {
  background: linear-gradient(135deg, #4f46e5, #4338ca);
  box-shadow: 0 2px 8px rgba(99, 102, 241, 0.3);
}

.apply-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>