<template>
  <div class="chart-card">
    <div class="chart-card__header">
      <div class="flex items-center gap-2.5">
        <div class="chart-card__dot" style="background: linear-gradient(135deg, #3b82f6, #2563eb)"></div>
        <h3 class="chart-card__title">Phương thức thanh toán</h3>
      </div>
    </div>

    <div v-if="noData" class="flex items-center justify-center h-[350px] text-gray-400">
      Không có dữ liệu trong khoảng thời gian này
    </div>
    <div v-else class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <!-- Doughnut Chart -->
      <div class="h-[300px] flex items-center justify-center">
        <canvas ref="chartRef"></canvas>
      </div>
      <!-- Stats List -->
      <div class="flex flex-col justify-center gap-3">
        <div
          v-for="(item, index) in statsData"
          :key="index"
          class="flex items-center justify-between p-3 rounded-lg bg-gray-50 hover:bg-gray-100 transition"
        >
          <div class="flex items-center gap-3">
            <div class="w-3 h-3 rounded-full" :style="{ background: item.color }"></div>
            <span class="text-sm font-semibold text-gray-700">{{ item.label }}</span>
          </div>
          <div class="text-right">
            <div class="text-sm font-bold text-gray-900">{{ item.soLuong }} đơn</div>
            <div class="text-xs text-gray-500">{{ formatCurrencyCompact(item.doanhThu) }}</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import axios from "axios";
import { Chart, registerables } from "chart.js";
import { onMounted, ref, watch } from "vue";

Chart.register(...registerables);

const props = defineProps({
  startDate: String,
  endDate: String
});

const chartRef = ref(null);
const noData = ref(false);
const statsData = ref([]);
let chartInstance = null;

const colorMap = {
  'COD': '#22c55e',
  'VNPAY': '#3b82f6',
  'TIEN_MAT': '#f59e0b',
  'Tiền mặt': '#f59e0b',
  'Chuyển khoản': '#8b5cf6',
  'Khác': '#94a3b8'
};

const labelMap = {
  'COD': 'Thanh toán khi nhận hàng',
  'VNPAY': 'VNPay',
  'TIEN_MAT': 'Tiền mặt',
  'Tiền mặt': 'Tiền mặt',
  'Chuyển khoản': 'Chuyển khoản'
};

const formatCurrencyCompact = (value) => {
  if (!value) return '0 ₫';
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(value);
};

const fetchData = async () => {
  if (!props.startDate || !props.endDate) return;
  try {
    const res = await axios.get("http://localhost:8080/thong-ke/phuong-thuc-thanh-toan", {
      params: { startDate: props.startDate, endDate: props.endDate }
    });
    const data = res.data;
    noData.value = !data || data.length === 0;
    if (!noData.value) {
      statsData.value = data.map((d, i) => ({
        label: labelMap[d.phuongThuc] || d.phuongThuc,
        soLuong: d.soLuong,
        doanhThu: d.doanhThu,
        color: colorMap[d.phuongThuc] || `hsl(${i * 60}, 60%, 55%)`
      }));
      renderChart(data);
    }
  } catch (err) {
    console.error("Lỗi khi tải thống kê PTTT:", err);
    noData.value = true;
  }
};

const renderChart = (data) => {
  if (!chartRef.value) return;
  if (chartInstance) chartInstance.destroy();

  const labels = data.map(d => labelMap[d.phuongThuc] || d.phuongThuc);
  const values = data.map(d => d.doanhThu);
  const bgColors = data.map(d => colorMap[d.phuongThuc] || '#94a3b8');

  chartInstance = new Chart(chartRef.value, {
    type: 'doughnut',
    data: {
      labels,
      datasets: [{
        data: values,
        backgroundColor: bgColors,
        borderColor: '#ffffff',
        borderWidth: 3,
        hoverOffset: 14,
        spacing: 2
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      cutout: '62%',
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: "#1e1b4b",
          titleFont: { size: 13, weight: '600' },
          bodyFont: { size: 13, weight: '600' },
          titleColor: "#e0e7ff",
          bodyColor: "#fbbf24",
          cornerRadius: 10,
          padding: 14,
          callbacks: {
            label: (ctx) => {
              const total = ctx.dataset.data.reduce((a, b) => a + b, 0);
              const pct = ((ctx.raw / total) * 100).toFixed(1);
              return ' ' + formatCurrencyCompact(ctx.raw) + ` (${pct}%)`;
            }
          }
        }
      },
      animation: {
        animateScale: true,
        animateRotate: true,
        duration: 800,
        easing: 'easeOutQuart'
      }
    }
  });
};

watch(() => [props.startDate, props.endDate], () => {
  fetchData();
});

onMounted(fetchData);
</script>

<style scoped>
.chart-card {
  background: #ffffff;
  border-radius: 1rem;
  border: 1px solid #f3f4f6;
  padding: 1.75rem;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04), 0 1px 2px rgba(0,0,0,0.02);
  transition: box-shadow 0.3s ease;
}

.chart-card:hover {
  box-shadow: 0 8px 24px rgba(0,0,0,0.06);
}

.chart-card__header {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  margin-bottom: 1.25rem;
}

.chart-card__dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
}

.chart-card__title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #1f2937;
  letter-spacing: -0.01em;
}
</style>
