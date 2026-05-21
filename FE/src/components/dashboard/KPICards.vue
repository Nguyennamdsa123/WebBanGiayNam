<template>
  <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
    <StatCard
      title="Tổng Doanh Thu"
      :value="formatCurrency(stats.totalRevenue)"
      :icon="DollarSignIcon"
      :change="getChange('totalRevenue')"
      :trend="getTrend('totalRevenue')"
      color="green"
    />
    <StatCard
      title="Đơn Hàng"
      :value="formatNumber(stats.totalOrders)"
      :icon="ShoppingCartIcon"
      :change="getChange('totalOrders')"
      :trend="getTrend('totalOrders')"
      color="blue"
    />
    <StatCard
      title="Khách Hàng Mới"
      :value="formatNumber(stats.newCustomers)"
      :icon="UsersIcon"
      :change="getChange('newCustomers')"
      :trend="getTrend('newCustomers')"
      color="purple"
    />
    <StatCard
      title="Giá Trị TB / Đơn"
      :value="formatCurrency(stats.avgOrderValue)"
      :icon="TrendingUpIcon"
      :change="getChange('avgOrderValue')"
      :trend="getTrend('avgOrderValue')"
      color="orange"
    />
  </div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import axios from 'axios'

import { 
  DollarSign as DollarSignIcon, 
  ShoppingCart as ShoppingCartIcon, 
  Users as UsersIcon, 
  TrendingUp as TrendingUpIcon 
} from 'lucide-vue-next'

import StatCard from '@/components/common/StatCard.vue'
import { formatCurrency, formatNumber } from '@/utils/formatters'

const props = defineProps({
  startDate: String,
  endDate: String
})

const stats = ref({
  totalRevenue: 0,
  totalOrders: 0,
  newCustomers: 0,
  avgOrderValue: 0
})

const prevStats = ref({
  totalRevenue: 0,
  totalOrders: 0,
  newCustomers: 0,
  avgOrderValue: 0
})

const getChange = (key) => {
  const curr = stats.value[key] || 0
  const prev = prevStats.value[key] || 0
  if (prev === 0) return curr > 0 ? '+100%' : '0%'
  const pct = ((curr - prev) / Math.abs(prev) * 100).toFixed(1)
  return (pct > 0 ? '+' : '') + pct + '%'
}

const getTrend = (key) => {
  const curr = stats.value[key] || 0
  const prev = prevStats.value[key] || 0
  return curr >= prev ? 'up' : 'down'
}

const getPreviousPeriod = (start, end) => {
  const s = new Date(start)
  const e = new Date(end)
  const duration = e.getTime() - s.getTime()
  const prevEnd = new Date(s.getTime())
  const prevStart = new Date(s.getTime() - duration)
  return {
    startDate: prevStart.toISOString().split('T')[0],
    endDate: prevEnd.toISOString().split('T')[0]
  }
}

const fetchStats = async () => {
  try {
    const params = {}
    if (props.startDate && props.endDate) {
      params.startDate = props.startDate
      params.endDate = props.endDate
    }
    const res = await axios.get('http://localhost:8080/thong-ke', { params })
    stats.value = {
      totalRevenue: res.data.totalRevenue || 0,
      totalOrders: res.data.totalOrders || 0,
      newCustomers: res.data.newCustomers || res.data.totalCustomers || 0,
      avgOrderValue: res.data.avgOrderValue || 0
    }

    // Fetch previous period for comparison
    if (props.startDate && props.endDate) {
      try {
        const prev = getPreviousPeriod(props.startDate, props.endDate)
        const prevRes = await axios.get('http://localhost:8080/thong-ke', { params: prev })
        prevStats.value = {
          totalRevenue: prevRes.data.totalRevenue || 0,
          totalOrders: prevRes.data.totalOrders || 0,
          newCustomers: prevRes.data.newCustomers || prevRes.data.totalCustomers || 0,
          avgOrderValue: prevRes.data.avgOrderValue || 0
        }
      } catch {
        // Previous period comparison is optional
      }
    }
  } catch (error) {
    console.error("Lỗi khi lấy dữ liệu thống kê:", error)
  }
}

watch(() => [props.startDate, props.endDate], () => {
  if (props.startDate && props.endDate) fetchStats()
})

onMounted(() => {
  fetchStats()
})
</script>
