<template>
  <div class="card">
    <div class="card-header">
      <h2 class="card-title">Chi Phí Vận Chuyển Theo Ngày</h2>
      <div class="flex items-center gap-2">
        <span v-if="!chartData" class="text-sm text-orange-600">Đang tải...</span>
      </div>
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

const formatDate = (dateString) => {
  if (!dateString) return ''
  const date = new Date(dateString)
  return date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' })
}

const formatCurrency = (value) => {
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    minimumFractionDigits: 0
  }).format(value).replace('₫', '').trim()
}

const fetchData = async () => {
  try {
    if (!props.startDate || !props.endDate) return

    const response = await shippingCostAPI.getShippingCostByDay(props.startDate, props.endDate)
    
    if (!response || response.length === 0) {
      chartData.value = null
      return
    }

    const dates = response.map(item => formatDate(item.date))
    const costs = response.map(item => item.totalCost)
    const orders = response.map(item => item.orderCount)

    chartData.value = { dates, costs, orders }

    // Render chart
    setTimeout(() => {
      renderChart()
    }, 0)
  } catch (error) {
    console.error('Error fetching shipping cost by day:', error)
    chartData.value = null
  }
}

const renderChart = () => {
  if (!canvasRef.value || !chartData.value) return

  // Destroy previous chart
  if (chartInstance) {
    chartInstance.destroy()
  }

  const ctx = canvasRef.value.getContext('2d')
  
  chartInstance = new Chart(ctx, {
    type: 'bar',
    data: {
      labels: chartData.value.dates,
      datasets: [
        {
          label: 'Chi Phí Vận Chuyển (₫)',
          data: chartData.value.costs,
          backgroundColor: 'rgba(239, 68, 68, 0.8)',
          borderColor: 'rgba(239, 68, 68, 1)',
          borderWidth: 2,
          borderRadius: 8,
          yAxisID: 'y'
        },
        {
          label: 'Số Đơn Hàng',
          data: chartData.value.orders,
          backgroundColor: 'rgba(59, 130, 246, 0.6)',
          borderColor: 'rgba(59, 130, 246, 1)',
          borderWidth: 2,
          borderRadius: 8,
          yAxisID: 'y1',
          type: 'line'
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      interaction: {
        mode: 'index',
        intersect: false
      },
      plugins: {
        legend: {
          display: true,
          position: 'top',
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
              const label = context.dataset.label || ''
              const value = context.parsed.y
              if (label.includes('Chi Phí')) {
                return `${label}: ${formatCurrency(value)} ₫`
              }
              return `${label}: ${value}`
            }
          }
        }
      },
      scales: {
        y: {
          type: 'linear',
          display: true,
          position: 'left',
          title: {
            display: true,
            text: 'Chi Phí Vận Chuyển (₫)',
            color: 'rgba(239, 68, 68, 1)'
          },
          ticks: {
            callback: function(value) {
              return formatCurrency(value) + ' ₫'
            }
          }
        },
        y1: {
          type: 'linear',
          display: true,
          position: 'right',
          title: {
            display: true,
            text: 'Số Đơn Hàng',
            color: 'rgba(59, 130, 246, 1)'
          },
          grid: {
            drawOnChartArea: false
          }
        },
        x: {
          grid: {
            display: false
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
