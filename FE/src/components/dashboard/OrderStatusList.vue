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
let chartInstance = null;

// Hàm lấy dữ liệu từ API
const fetchData = async () => {
  try {
    const params = {};
    if (props.startDate && props.endDate) {
      params.startDate = props.startDate;
      params.endDate = props.endDate;
    }
    const res = await axios.get("http://localhost:8080/thong-ke/trang-thai-don-hang", { params });
    const apiData = res.data;
    
    // Bước 1: Chuẩn hóa và gộp dữ liệu
    const mergedData = {};
    
    apiData.forEach(item => {
      // Chuẩn hóa trạng thái về tiếng Việt
      let normalizedStatus;
      const status = item.status.toLowerCase().trim();
      
      switch (status) {
        case "completed":
        case "hoàn thành":
        case "hoan thanh":
        case "complete":
          normalizedStatus = "Hoàn thành";
          break;
          
        case "shipping":
        case "đang giao":
        case "dang giao":
        case "đang giao hàng":
        case "shipping":
          normalizedStatus = "Đang giao";
          break;
          
        case "confirmed":
        case "đã xác nhận":
        case "da xac nhan":
        case "xác nhận":
        case "confirm":
          normalizedStatus = "Đã xác nhận";
          break;
          
        case "cancelled":
        case "canceled":
        case "đã hủy":
        case "da huy":
        case "hủy":
        case "cancel":
          normalizedStatus = "Đã hủy";
          break;
          
        case "pending":
        case "chờ xử lý":
        case "cho xu ly":
        case "đang chờ":
          normalizedStatus = "Chờ xử lý";
          break;
          
        case "processing":
        case "đang xử lý":
        case "dang xu ly":
          normalizedStatus = "Đang xử lý";
          break;
          
        default:
          // Nếu không match case nào, giữ nguyên nhưng viết hoa chữ cái đầu
          normalizedStatus = item.status.charAt(0).toUpperCase() + item.status.slice(1);
      }
      
      // Gộp số lượng của cùng trạng thái
      if (mergedData[normalizedStatus]) {
        mergedData[normalizedStatus] += item.count;
      } else {
        mergedData[normalizedStatus] = item.count;
      }
    });
    
    // Bước 2: Chuyển về format cho Chart.js
    const labels = Object.keys(mergedData);
    const data = Object.values(mergedData);
    
    console.log("Merged data:", mergedData); // Debug log
    
    renderChart(labels, data);
  } catch (e) {
    console.error("Lỗi load thống kê:", e);
  }
};

// Hàm vẽ biểu đồ
const renderChart = (labels, data) => {
  if (chartInstance) {
    chartInstance.destroy();
  }
  
  // Map màu sắc theo trạng thái chuẩn - modern palette
  const colorMap = {
    "Hoàn thành": "#22c55e",
    "Đang giao": "#3b82f6",
    "Đã xác nhận": "#f59e0b",
    "Đã hủy": "#ef4444",
    "Chờ xử lý": "#94a3b8",
    "Đang xử lý": "#f97316",
    "Hoàn trả": "#8b5cf6"
  };
  
  const backgroundColor = labels.map(label => 
    colorMap[label] || `hsl(${Math.random() * 360}, 70%, 60%)`
  );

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
          hoverBorderWidth: 0,
          spacing: 2,
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      cutout: '62%',
      plugins: {
        legend: {
          position: "bottom",
          labels: {
            font: { size: 13, weight: '500', family: 'Inter, sans-serif' },
            color: "#374151",
            padding: 16,
            usePointStyle: true,
            pointStyleWidth: 10
          }
        },
        tooltip: {
          backgroundColor: "#1e1b4b",
          titleFont: { size: 13, weight: '600' },
          titleColor: "#e0e7ff",
          bodyFont: { size: 13, weight: '600' },
          bodyColor: "#fbbf24",
          borderColor: "rgba(255,255,255,0.1)",
          borderWidth: 1,
          cornerRadius: 10,
          padding: 14,
          displayColors: true,
          boxPadding: 6,
          callbacks: {
            label: (context) => {
              const total = context.dataset.data.reduce((a, b) => a + b, 0);
              const percentage = ((context.raw / total) * 100).toFixed(1);
              return ` ${context.label}: ${context.raw} đơn (${percentage}%)`;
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

onMounted(fetchData);

watch(() => [props.startDate, props.endDate], () => {
  fetchData();
});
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

.chart-card__header-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  flex-shrink: 0;
}

.chart-card__title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #1f2937;
  letter-spacing: -0.01em;
}
</style>

<template>
  <div class="chart-card">
    <div class="chart-card__header">
      <div class="chart-card__header-dot"></div>
      <h3 class="chart-card__title">Trạng Thái Đơn Hàng</h3>
    </div>
    <div class="flex justify-center">
      <!-- Khung chứa biểu đồ -->
      <div style="width: 360px; height: 340px;">
        <canvas ref="chartRef"></canvas>
      </div>
    </div>
  </div>
</template>