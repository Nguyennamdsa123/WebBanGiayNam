<template>
  <div class="card">
    <div class="card-header">
      <h2 class="card-title">Phân Bố Chi Phí Vận Chuyển</h2>
    </div>
    <div class="card-body">
      <div v-if="chartData" ref="chartContainer" class="w-full h-96">
        <canvas ref="canvasRef"></canvas>
      </div>
      <div v-else class="flex items-center justify-center h-96">
        <p class="text-gray-500">Không có dữ liệu</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { Chart, registerables } from 'chart.js'
import shippingCostAPI from '@/services/shippingCostAPI'

Chart.register(...registerables)

const props = defineProps({
  startDate: String,
  endDate: String
})

const canvasRef = ref(null)
const chartContainer = ref(null)
const chartData = ref(null)
let chartInstance = null

const getPriceRangeLabel = (priceRange) => {
  switch(priceRange) {
    case 'other':
      return 'Khác'
    default:
      return priceRange || 'Khác'
  }
}

const fetchData = async () => {
  try {
    if (!props.startDate || !props.endDate) return

    const response = await shippingCostAPI.getShippingCostDistribution(props.startDate, props.endDate)
    
    if (!response || response.length === 0) {
      chartData.value = null
      return
    }

    const labels = response.map(item => {
      const range = item.priceRange
      if (typeof range === 'string') {
        if (range === 'other') return 'Khác (>50k)'
        return range
      }
      if (range > 40000) return `${range.toLocaleString('vi-VN')}đ+`
      return `${range.toLocaleString('vi-VN')}đ`
    })
    const orderCounts = response.map(item => item.orderCount || 0)
    const totalCosts = response.map(item => item.totalCost || 0)

    chartData.value = { labels, orderCounts, totalCosts }

    setTimeout(() => {
      renderChart()
    }, 0)
  } catch (error) {
    console.error('Error fetching shipping cost distribution:', error)
    chartData.value = null
  }
}

const renderChart = () => {
  if (!canvasRef.value || !chartData.value) return

  if (chartInstance) {
    chartInstance.destroy()
  }

  const ctx = canvasRef.value.getContext('2d')
  const colors = [
    'rgba(59, 130, 246, 0.8)',   // blue
    'rgba(34, 197, 94, 0.8)',    // green
    'rgba(239, 68, 68, 0.8)',    // red
    'rgba(249, 115, 22, 0.8)',   // orange
    'rgba(168, 85, 247, 0.8)',   // purple
    'rgba(14, 165, 233, 0.8)',   // cyan
    'rgba(236, 72, 153, 0.8)'    // pink
  ]

  chartInstance = new Chart(ctx, {
    type: 'doughnut',
    data: {
      labels: chartData.value.labels,
      datasets: [
        {
          label: 'Số Đơn Hàng',
          data: chartData.value.orderCounts,
          backgroundColor: colors.slice(0, chartData.value.labels.length),
          borderColor: 'white',
          borderWidth: 2
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: {
          position: 'bottom',
          labels: {
            font: { size: 12 },
            padding: 15,
            usePointStyle: true
          }
        },
        tooltip: {
          backgroundColor: 'rgba(0, 0, 0, 0.8)',
          padding: 12,
          borderRadius: 8,
          callbacks: {
            label: function(context) {
              const label = context.label || ''
              const value = context.parsed.y || 0
              const total = context.dataset.data.reduce((a, b) => a + b, 0)
              const percentage = ((value / total) * 100).toFixed(1)
              return `${label}: ${value} đơn (${percentage}%)`
            }
          }
        }
      }
    }
  })
}

watch(() => [props.startDate, props.endDate], () => {
  fetchData()
}, { deep: true })

onMounted(() => {
  fetchData()
})

onBeforeUnmount(() => {
  if (chartInstance) {
    chartInstance.destroy()
  }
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
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  font-size: 1.125rem;
  font-weight: 600;
  color: #1f2937;
  margin: 0;
}

.card-body {
  padding: 1.5rem;
}
</style>
