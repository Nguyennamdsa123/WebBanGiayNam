<template>
  <div class="defective-card">
    <!-- Header -->
    <div class="defective-card__header">
      <div class="flex items-center gap-2.5">
        <div class="defective-card__dot"></div>
        <h3 class="defective-card__title">Thống kê sản phẩm lỗi</h3>
      </div>
    </div>

    <!-- KPI Summary -->
    <div class="grid grid-cols-1 md:grid-cols-3 gap-4 mb-6">
      <StatCard
        title="Loại SP lỗi"
        :value="formatNumber(thongKe.tongSanPhamLoi)"
        :icon="AlertTriangleIcon"
        color="red"
      />
      <StatCard
        title="Tổng SL lỗi"
        :value="formatNumber(thongKe.tongSoLuong)"
        :icon="PackageXIcon"
        color="orange"
      />
      <StatCard
        title="Tổng giá trị lỗi"
        :value="formatCurrency(thongKe.tongGiaTri)"
        :icon="DollarSignIcon"
        color="purple"
      />
    </div>

    <!-- Chart + Table Row -->
    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <!-- Doughnut Chart -->
      <div class="chart-section">
        <h4 class="section-title">Phân bổ theo sản phẩm</h4>
        <div class="chart-container">
          <canvas ref="chartRef"></canvas>
        </div>
      </div>

      <!-- Table -->
      <div class="table-section">
        <h4 class="section-title">Chi tiết sản phẩm lỗi</h4>
        <div class="overflow-x-auto">
          <table class="defective-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Sản phẩm</th>
                <th>Số lượng</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(item, index) in productList" :key="index">
                <td>
                  <span :class="['rank-badge', index < 3 ? 'rank-badge--top' : '']">{{ index + 1 }}</span>
                </td>
                <td class="font-semibold text-gray-800">{{ item.name }}</td>
                <td>
                  <span class="qty-badge">{{ item.qty }}</span>
                </td>
              </tr>
              <tr v-if="productList.length === 0">
                <td colspan="3" class="text-center text-gray-400 py-6">Chưa có dữ liệu</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import axios from "axios";
import { Chart, registerables } from "chart.js";
import { onMounted, ref } from "vue";
import { AlertTriangle as AlertTriangleIcon, PackageX as PackageXIcon, DollarSign as DollarSignIcon } from "lucide-vue-next";
import StatCard from "@/components/common/StatCard.vue";
import { formatCurrency, formatNumber } from "@/utils/formatters";

Chart.register(...registerables);

export default {
  name: "DefectiveProductsChart",
  components: { StatCard },
  setup() {
    const chartRef = ref(null);
    let chartInstance = null;

    const thongKe = ref({
      tongSanPhamLoi: 0,
      tongSoLuong: 0,
      tongGiaTri: 0,
    });

    const productList = ref([]);

    const fetchData = async () => {
      try {
        const res = await axios.get("http://localhost:8080/api/chi-tiet-tra-hang/san-pham-loi/thong-ke");
        if (res.data && res.data.success) {
          const data = res.data.data;
          thongKe.value.tongSanPhamLoi = data.tongSanPhamLoi || 0;
          thongKe.value.tongSoLuong = data.tongSoLuong || 0;
          thongKe.value.tongGiaTri = data.tongGiaTri || 0;

          // Build product list from theoSanPham map
          const theoSP = data.theoSanPham || {};
          productList.value = Object.entries(theoSP)
            .map(([name, qty]) => ({ name, qty }))
            .sort((a, b) => b.qty - a.qty);

          renderChart();
        }
      } catch (err) {
        console.error("Lỗi khi tải thống kê sản phẩm lỗi:", err);
      }
    };

    const renderChart = () => {
      if (!chartRef.value || productList.value.length === 0) return;
      if (chartInstance) chartInstance.destroy();

      const colors = [
        "#ef4444", "#f97316", "#f59e0b", "#eab308",
        "#22c55e", "#14b8a6", "#3b82f6", "#6366f1",
        "#8b5cf6", "#ec4899", "#f43f5e", "#0ea5e9",
      ];

      const labels = productList.value.map((p) => p.name);
      const data = productList.value.map((p) => p.qty);
      const backgroundColor = labels.map((_, i) => colors[i % colors.length]);

      chartInstance = new Chart(chartRef.value, {
        type: "doughnut",
        data: {
          labels,
          datasets: [
            {
              data,
              backgroundColor,
              borderColor: "#ffffff",
              borderWidth: 3,
              hoverOffset: 14,
              spacing: 2,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          cutout: "62%",
          plugins: {
            legend: {
              position: "bottom",
              labels: {
                font: { size: 12, weight: "500" },
                color: "#374151",
                padding: 14,
                usePointStyle: true,
                pointStyleWidth: 10,
              },
            },
            tooltip: {
              backgroundColor: "#1e1b4b",
              titleFont: { size: 13, weight: "600" },
              titleColor: "#e0e7ff",
              bodyFont: { size: 13, weight: "600" },
              bodyColor: "#fbbf24",
              cornerRadius: 10,
              padding: 14,
              displayColors: true,
              boxPadding: 6,
              callbacks: {
                label: (context) => {
                  const total = context.dataset.data.reduce((a, b) => a + b, 0);
                  const pct = ((context.raw / total) * 100).toFixed(1);
                  return ` ${context.label}: ${context.raw} SP (${pct}%)`;
                },
              },
            },
          },
          animation: {
            animateScale: true,
            animateRotate: true,
            duration: 800,
            easing: "easeOutQuart",
          },
        },
      });
    };

    onMounted(fetchData);

    return {
      chartRef,
      thongKe,
      productList,
      formatCurrency,
      formatNumber,
      AlertTriangleIcon,
      PackageXIcon,
      DollarSignIcon,
    };
  },
};
</script>

<style scoped>
.defective-card {
  background: #ffffff;
  border-radius: 1rem;
  border: 1px solid #f3f4f6;
  padding: 1.75rem;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04), 0 1px 2px rgba(0, 0, 0, 0.02);
  transition: box-shadow 0.3s ease;
}

.defective-card:hover {
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
}

.defective-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1.5rem;
}

.defective-card__dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ef4444, #dc2626);
  flex-shrink: 0;
}

.defective-card__title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #1f2937;
  letter-spacing: -0.01em;
}

.section-title {
  font-size: 0.875rem;
  font-weight: 600;
  color: #6b7280;
  margin-bottom: 1rem;
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.chart-container {
  position: relative;
  height: 300px;
}

/* Table styles */
.defective-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
}

.defective-table thead tr {
  background: linear-gradient(135deg, #fef2f2, #fee2e2);
}

.defective-table thead th {
  padding: 0.75rem 1rem;
  text-align: left;
  font-size: 0.75rem;
  font-weight: 700;
  color: #64748b;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  border-bottom: 2px solid #fecaca;
}

.defective-table thead th:first-child {
  border-radius: 0.5rem 0 0 0;
}

.defective-table thead th:last-child {
  border-radius: 0 0.5rem 0 0;
}

.defective-table tbody tr {
  transition: background 0.15s ease;
}

.defective-table tbody tr:hover {
  background: #fef2f2;
}

.defective-table tbody td {
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  color: #6b7280;
  border-bottom: 1px solid #f3f4f6;
}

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
  background: linear-gradient(135deg, #ef4444, #dc2626);
  color: #ffffff;
}

.qty-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 2rem;
  padding: 0.25rem 0.625rem;
  border-radius: 9999px;
  font-size: 0.8125rem;
  font-weight: 600;
  background: #fef2f2;
  color: #dc2626;
}
</style>
