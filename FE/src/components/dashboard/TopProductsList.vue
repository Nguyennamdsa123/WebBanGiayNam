<template>
  <div class="top-products-card">
    <!-- Header -->
    <div class="top-products-card__header">
      <div class="flex items-center gap-2.5">
        <div class="top-products-card__dot"></div>
        <h3 class="top-products-card__title">Top sản phẩm bán chạy</h3>
      </div>
    </div>

    <!-- Bảng -->
    <div class="overflow-x-auto mb-8">
      <table class="top-products-table">
        <thead>
          <tr>
            <th>#</th>
            <th>Tên sản phẩm</th>
            <th>Số lượng bán</th>
            <th>Doanh thu</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="(sp, index) in topProducts"
            :key="index"
          >
            <td>
              <span :class="['rank-badge', index < 3 ? 'rank-badge--top' : '']">{{ index + 1 }}</span>
            </td>
            <td class="font-semibold text-gray-800">{{ sp.tenSanPham }}</td>
            <td>
              <span class="qty-badge">{{ sp.tongSoLuongBan }}</span>
            </td>
            <td class="font-medium text-gray-700">
              {{ formatCurrency(sp.tongDoanhThu) }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- Biểu đồ -->
    <div class="chart-area">
      <BarChart v-if="chartData" :data="chartData" :options="chartOptions" />
    </div>
  </div>
</template>

<script>
import axios from "axios";
import {
  BarElement,
  CategoryScale,
  Chart as ChartJS,
  Legend,
  LinearScale,
  Title,
  Tooltip,
} from "chart.js";
import { onMounted, ref, watch } from "vue";
import { Bar as BarChart } from "vue-chartjs";

ChartJS.register(Title, Tooltip, Legend, BarElement, CategoryScale, LinearScale);

// ✅ Plugin hiển thị số trên đầu cột
const dataLabelPlugin = {
  id: "dataLabelPlugin",
  afterDatasetsDraw(chart) {
    const { ctx } = chart;
    chart.data.datasets.forEach((dataset, i) => {
      const meta = chart.getDatasetMeta(i);
      meta.data.forEach((bar, index) => {
        const value = dataset.data[index];
        let text = value;

        if (dataset.label.includes("Doanh thu")) {
          text = new Intl.NumberFormat("vi-VN", {
            style: "currency",
            currency: "VND",
            maximumFractionDigits: 0,
          }).format(value);
        }

        ctx.save();
        ctx.fillStyle = "#111827";
        ctx.font = "12px sans-serif";
        ctx.textAlign = "center";
        ctx.fillText(text, bar.x, bar.y - 6);
        ctx.restore();
      });
    });
  },
};

export default {
  name: "TopProductsList",
  components: { BarChart },
  props: {
    startDate: String,
    endDate: String
  },
  setup(props) {
    const top = ref(5);
    const topProducts = ref([]);
    const chartData = ref(null);
    const chartOptions = ref({});

    const formatCurrency = (value) =>
      new Intl.NumberFormat("vi-VN", {
        style: "currency",
        currency: "VND",
      }).format(value);

    const fetchTopProducts = async () => {
      try {
        const params = { top: top.value };
        if (props.startDate && props.endDate) {
          params.startDate = props.startDate;
          params.endDate = props.endDate;
        }
        const res = await axios.get(
          `http://localhost:8080/thong-ke/top-ban-chay`,
          { params }
        );
        topProducts.value = res.data;

        chartData.value = {
          labels: res.data.map((p) => p.tenSanPham),
          datasets: [
            {
              label: "Số lượng bán",
              data: res.data.map((p) => p.tongSoLuongBan),
              backgroundColor: "#6366f1",
              yAxisID: "y",
              borderRadius: 8,
              hoverBackgroundColor: "#4f46e5",
              maxBarThickness: 40,
            },
            {
              label: "Doanh thu (VNĐ)",
              data: res.data.map((p) => p.tongDoanhThu),
              backgroundColor: "#22c55e",
              yAxisID: "y1",
              borderRadius: 8,
              hoverBackgroundColor: "#16a34a",
              maxBarThickness: 40,
            },
          ],
        };

        chartOptions.value = {
          responsive: true,
          maintainAspectRatio: false,
          layout: {
            padding: { top: 24, bottom: 4 }
          },
          plugins: {
            legend: { 
              position: "top",
              labels: {
                font: { size: 13, weight: '500' },
                color: '#374151',
                usePointStyle: true,
                pointStyleWidth: 10,
                padding: 20
              }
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
                label: function (context) {
                  if (context.dataset.label.includes("Doanh thu")) {
                    return ' ' + new Intl.NumberFormat("vi-VN", {
                      style: "currency",
                      currency: "VND",
                    }).format(context.raw);
                  }
                  return ' ' + context.raw + " sản phẩm";
                },
              },
            },
          },
          scales: {
            x: {
              grid: { display: false },
              ticks: { 
                font: { size: 11, weight: '500' },
                color: '#6b7280',
                maxRotation: 45
              },
              border: { display: false }
            },
            y: {
              type: "linear",
              display: true,
              position: "left",
              title: { display: true, text: "Số lượng", font: { size: 13, weight: '600' }, color: '#6b7280' },
              grid: { color: 'rgba(0,0,0,0.04)', drawBorder: false },
              border: { display: false },
              ticks: { color: '#9ca3af', font: { size: 11 } }
            },
            y1: {
              type: "linear",
              display: true,
              position: "right",
              grid: { drawOnChartArea: false },
              title: { display: true, text: "Doanh thu (VNĐ)", font: { size: 13, weight: '600' }, color: '#6b7280' },
              border: { display: false },
              ticks: { color: '#9ca3af', font: { size: 11 } }
            },
          },
          plugins: [dataLabelPlugin],
        };
      } catch (err) {
        console.error("Lỗi khi tải dữ liệu top sản phẩm:", err);
      }
    };

    onMounted(fetchTopProducts);

    watch(() => [props.startDate, props.endDate], () => {
      fetchTopProducts();
    });

    return {
      top,
      topProducts,
      chartData,
      chartOptions,
      fetchTopProducts,
      formatCurrency,
    };
  },
};
</script>

<style scoped>
.top-products-card {
  background: #ffffff;
  border-radius: 1rem;
  border: 1px solid #f3f4f6;
  padding: 1.75rem;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04), 0 1px 2px rgba(0,0,0,0.02);
  transition: box-shadow 0.3s ease;
}

.top-products-card:hover {
  box-shadow: 0 8px 24px rgba(0,0,0,0.06);
}

.top-products-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1.5rem;
}

.top-products-card__dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: linear-gradient(135deg, #22c55e, #16a34a);
  flex-shrink: 0;
}

.top-products-card__title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #1f2937;
  letter-spacing: -0.01em;
}

.top-products-card__select {
  padding: 0.4rem 0.75rem;
  border: 1px solid #e5e7eb;
  border-radius: 0.5rem;
  font-size: 0.8125rem;
  font-weight: 500;
  color: #374151;
  background: #fafafa;
  cursor: pointer;
  transition: all 0.2s;
  outline: none;
}

.top-products-card__select:hover {
  border-color: #6366f1;
}

.top-products-card__select:focus {
  border-color: #6366f1;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.1);
}

/* Table styles */
.top-products-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
}

.top-products-table thead tr {
  background: linear-gradient(135deg, #f8fafc, #f1f5f9);
}

.top-products-table thead th {
  padding: 0.75rem 1rem;
  text-align: left;
  font-size: 0.75rem;
  font-weight: 700;
  color: #64748b;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  border-bottom: 2px solid #e2e8f0;
}

.top-products-table thead th:first-child {
  border-radius: 0.5rem 0 0 0;
}

.top-products-table thead th:last-child {
  border-radius: 0 0.5rem 0 0;
}

.top-products-table tbody tr {
  transition: background 0.15s ease;
}

.top-products-table tbody tr:hover {
  background: #f8fafc;
}

.top-products-table tbody td {
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  color: #6b7280;
  border-bottom: 1px solid #f3f4f6;
}

/* Rank badges */
.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.75rem;
  height: 1.75rem;
  border-radius: 0.5rem;
  font-size: 0.75rem;
  font-weight: 700;
  background: #f3f4f6;
  color: #6b7280;
}

.rank-badge--top {
  background: linear-gradient(135deg, #fbbf24, #f59e0b);
  color: #ffffff;
  box-shadow: 0 2px 6px rgba(245, 158, 11, 0.3);
}

/* Quantity badge */
.qty-badge {
  display: inline-block;
  padding: 0.2rem 0.625rem;
  background: #eef2ff;
  color: #4f46e5;
  font-size: 0.8125rem;
  font-weight: 600;
  border-radius: 9999px;
}

/* Chart area */
.chart-area {
  width: 100%;
  height: 480px;
  background: #fafbfc;
  border: 1px solid #f3f4f6;
  border-radius: 0.75rem;
  padding: 1.25rem;
}
</style>
