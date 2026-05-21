<template>
  <div class="chart-card">
    <div class="chart-card__header">
      <div class="chart-card__header-dot chart-card__header-dot--red"></div>
      <h3 class="chart-card__title">Biểu đồ doanh thu</h3>
      <span v-if="groupByLabel" class="chart-card__badge">{{ groupByLabel }}</span>
    </div>

    <div v-if="noData" class="flex items-center justify-center h-[400px] text-gray-400">
      Không có dữ liệu trong khoảng thời gian này
    </div>
    <div v-else class="h-[400px] w-full mt-2">
      <canvas ref="chartRef"></canvas>
    </div>
  </div>
</template>

<script>
import axios from "axios";
import { Chart, registerables } from "chart.js";
import { onMounted, ref, watch } from "vue";

Chart.register(...registerables);

export default {
  name: "DoanhThuChart",
  props: {
    startDate: String,
    endDate: String
  },
  setup(props) {
    const chartRef = ref(null);
    const noData = ref(false);
    const groupByLabel = ref('');
    let chartInstance = null;

    const getGroupBy = () => {
      if (!props.startDate || !props.endDate) return 'MONTH';
      const s = new Date(props.startDate);
      const e = new Date(props.endDate);
      const days = (e - s) / (1000 * 60 * 60 * 24);
      if (days <= 2) return 'HOUR';
      if (days <= 90) return 'DAY';
      return 'MONTH';
    };

    const groupByLabels = { HOUR: 'Theo giờ', DAY: 'Theo ngày', MONTH: 'Theo tháng' };

    const fetchData = async () => {
      try {
        let data;
        if (props.startDate && props.endDate) {
          const groupBy = getGroupBy();
          groupByLabel.value = groupByLabels[groupBy];
          const res = await axios.get("http://localhost:8080/thong-ke/doanh-thu", {
            params: { startDate: props.startDate, endDate: props.endDate, groupBy }
          });
          data = res.data;
        } else {
          groupByLabel.value = 'Theo tháng';
          const res = await axios.get("http://localhost:8080/thong-ke/doanh-thu-thang");
          data = res.data.map(d => ({ label: `Tháng ${d.thang}`, doanhThu: d.tongDoanhThu, soDonHang: 0 }));
        }

        noData.value = !data || data.length === 0;
        if (!noData.value) renderChart(data);
      } catch (err) {
        console.error("Lỗi khi tải biểu đồ doanh thu:", err);
        noData.value = true;
      }
    };

    const formatLabel = (label) => {
      // For DAY groupBy, format date nicely
      if (label && label.includes('-') && label.length === 10) {
        const d = new Date(label);
        return d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' });
      }
      return label;
    };

    const renderChart = (data) => {
      if (!chartRef.value) return;
      if (chartInstance) chartInstance.destroy();

      const groupBy = getGroupBy();
      const isLine = groupBy === 'HOUR' || groupBy === 'DAY';

      chartInstance = new Chart(chartRef.value, {
        type: isLine ? 'line' : 'bar',
        data: {
          labels: data.map(d => formatLabel(d.label)),
          datasets: [
            {
              label: "Doanh thu (VNĐ)",
              data: data.map(d => d.doanhThu),
              borderColor: '#6366f1',
              backgroundColor: isLine ? 'rgba(99, 102, 241, 0.08)' : (ctx) => {
                const chart = ctx.chart;
                const { ctx: canvasCtx, chartArea } = chart;
                if (!chartArea) return '#6366f1';
                const gradient = canvasCtx.createLinearGradient(0, chartArea.bottom, 0, chartArea.top);
                gradient.addColorStop(0, '#818cf8');
                gradient.addColorStop(1, '#4f46e5');
                return gradient;
              },
              fill: isLine,
              tension: 0.4,
              borderWidth: isLine ? 3 : 0,
              pointRadius: isLine ? 4 : 0,
              pointHoverRadius: isLine ? 6 : 0,
              pointBackgroundColor: '#6366f1',
              borderRadius: isLine ? 0 : 8,
              borderSkipped: false,
              maxBarThickness: 48,
              yAxisID: 'y'
            },
            {
              label: "Số đơn hàng",
              data: data.map(d => d.soDonHang),
              borderColor: '#22c55e',
              backgroundColor: 'transparent',
              fill: false,
              tension: 0.4,
              borderWidth: 2,
              pointRadius: 3,
              pointHoverRadius: 5,
              pointBackgroundColor: '#22c55e',
              borderDash: [5, 5],
              type: 'line',
              yAxisID: 'y1'
            }
          ]
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          interaction: { mode: 'index', intersect: false },
          plugins: {
            legend: {
              display: true,
              position: 'top',
              labels: { font: { size: 12, weight: '500' }, padding: 16, usePointStyle: true, pointStyleWidth: 10 }
            },
            tooltip: {
              backgroundColor: "#1e1b4b",
              titleFont: { size: 13, weight: '600' },
              bodyFont: { size: 13, weight: '600' },
              titleColor: "#e0e7ff",
              bodyColor: "#fbbf24",
              cornerRadius: 10,
              padding: 14,
              displayColors: true,
              boxPadding: 6,
              callbacks: {
                label: function (ctx) {
                  if (ctx.dataset.label.includes("Doanh thu")) {
                    return ' ' + new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 }).format(ctx.raw);
                  }
                  return ' ' + ctx.raw + " đơn";
                }
              }
            }
          },
          scales: {
            x: {
              grid: { display: false },
              ticks: { font: { size: 11 }, color: '#6b7280', maxRotation: 45, autoSkip: true, maxTicksLimit: 20 },
              border: { display: false }
            },
            y: {
              position: 'left',
              beginAtZero: true,
              grid: { color: 'rgba(0,0,0,0.04)', drawBorder: false },
              border: { display: false },
              ticks: {
                font: { size: 11 },
                color: '#9ca3af',
                callback: (v) => new Intl.NumberFormat("vi-VN", { notation: 'compact', maximumFractionDigits: 1 }).format(v),
                maxTicksLimit: 6
              },
              title: { display: true, text: "Doanh thu (VNĐ)", font: { size: 12, weight: '600' }, color: '#6b7280' }
            },
            y1: {
              position: 'right',
              beginAtZero: true,
              grid: { display: false },
              border: { display: false },
              ticks: { font: { size: 11 }, color: '#22c55e' },
              title: { display: true, text: "Số đơn", font: { size: 12, weight: '600' }, color: '#22c55e' }
            }
          }
        }
      });
    };

    watch(() => [props.startDate, props.endDate], () => {
      fetchData();
    });

    onMounted(fetchData);

    return { chartRef, noData, groupByLabel };
  }
};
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
  margin-bottom: 0.5rem;
}

.chart-card__header-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
}

.chart-card__header-dot--red {
  background: linear-gradient(135deg, #818cf8, #4f46e5);
}

.chart-card__title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #1f2937;
  letter-spacing: -0.01em;
}

.chart-card__badge {
  font-size: 0.7rem;
  font-weight: 600;
  color: #6366f1;
  background: #eef2ff;
  padding: 0.2rem 0.5rem;
  border-radius: 0.375rem;
  margin-left: auto;
}
</style>
