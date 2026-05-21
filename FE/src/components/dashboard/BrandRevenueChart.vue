<template>
  <div class="chart-card">
    <div class="chart-card__header">
      <div class="flex items-center gap-2.5">
        <div class="chart-card__dot" style="background: linear-gradient(135deg, #f59e0b, #d97706)"></div>
        <h3 class="chart-card__title">Doanh thu theo thương hiệu</h3>
      </div>
    </div>

    <div v-if="noData" class="flex items-center justify-center h-[350px] text-gray-400">
      Không có dữ liệu trong khoảng thời gian này
    </div>
    <div v-else class="h-[350px] w-full">
      <canvas ref="chartRef"></canvas>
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
let chartInstance = null;

const colors = [
  '#6366f1', '#22c55e', '#f59e0b', '#ef4444', '#3b82f6',
  '#8b5cf6', '#ec4899', '#14b8a6', '#f97316', '#06b6d4'
];

const fetchData = async () => {
  if (!props.startDate || !props.endDate) return;
  try {
    const res = await axios.get("http://localhost:8080/thong-ke/doanh-thu-thuong-hieu", {
      params: { startDate: props.startDate, endDate: props.endDate }
    });
    const data = res.data;
    noData.value = !data || data.length === 0;
    if (!noData.value) renderChart(data);
  } catch (err) {
    console.error("Lỗi khi tải doanh thu thương hiệu:", err);
    noData.value = true;
  }
};

const renderChart = (data) => {
  if (!chartRef.value) return;
  if (chartInstance) chartInstance.destroy();

  chartInstance = new Chart(chartRef.value, {
    type: 'bar',
    data: {
      labels: data.map(d => d.thuongHieu),
      datasets: [
        {
          label: 'Doanh thu (VNĐ)',
          data: data.map(d => d.doanhThu),
          backgroundColor: data.map((_, i) => colors[i % colors.length]),
          borderRadius: 8,
          maxBarThickness: 50,
          borderSkipped: false
        }
      ]
    },
    options: {
      indexAxis: 'y',
      responsive: true,
      maintainAspectRatio: false,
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
              const item = data[ctx.dataIndex];
              return [
                ' ' + new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 }).format(ctx.raw),
                ' Đã bán: ' + (item.soLuong || 0) + ' SP'
              ];
            }
          }
        }
      },
      scales: {
        x: {
          beginAtZero: true,
          grid: { color: 'rgba(0,0,0,0.04)' },
          border: { display: false },
          ticks: {
            font: { size: 11 },
            color: '#9ca3af',
            callback: (v) => new Intl.NumberFormat("vi-VN", { notation: 'compact', maximumFractionDigits: 1 }).format(v)
          }
        },
        y: {
          grid: { display: false },
          border: { display: false },
          ticks: { font: { size: 12, weight: '600' }, color: '#374151' }
        }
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
