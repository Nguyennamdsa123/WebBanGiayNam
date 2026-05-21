<template>
  <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
    <StatCard
      title="Tổng Chi Phí Vận Chuyển"
      :value="formatCurrency(stats.totalCost)"
      :icon="TruckIcon"
      color="red"
    />
    <StatCard
      title="Chi Phí Trung Bình"
      :value="formatCurrency(stats.avgCost)"
      :icon="BarChart3Icon"
      color="yellow"
    />
    <StatCard
      title="Đơn Free Ship"
      :value="stats.freeShipCount"
      :icon="GiftIcon"
      color="purple"
    />
    <StatCard
      title="Tỷ Lệ Free Ship"
      :value="stats.freeShipPercentage"
      :icon="PercentIcon"
      color="orange"
    />
  </div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { 
  Truck as TruckIcon, 
  BarChart3 as BarChart3Icon, 
  Gift as GiftIcon, 
  Percent as PercentIcon 
} from 'lucide-vue-next'
import StatCard from '@/components/common/StatCard.vue'
import shippingCostAPI from '@/services/shippingCostAPI'
import { formatCurrency } from '@/utils/formatters'

const props = defineProps({
  startDate: String,
  endDate: String
})

const stats = ref({
  totalCost: 0,
  avgCost: 0,
  freeShipCount: 0,
  freeShipPercentage: '0%'
})

const fetchStats = async () => {
  try {
    if (!props.startDate || !props.endDate) return

    // Fetch shipping cost statistics
    const costStatsRes = await shippingCostAPI.getShippingCostStatistics(props.startDate, props.endDate)
    const avgCostRes = await shippingCostAPI.getAverageShippingCost(props.startDate, props.endDate)
    const freeShipRes = await shippingCostAPI.getFreeShipStatistics(props.startDate, props.endDate)

    stats.value = {
      totalCost: costStatsRes?.totalCostForShippingUnit || 0,
      avgCost: avgCostRes?.avgCost || 0,
      freeShipCount: freeShipRes?.freeShipCount || 0,
      freeShipPercentage: freeShipRes?.freeShipPercentage || '0%'
    }
  } catch (error) {
    console.error('Error fetching shipping cost stats:', error)
    stats.value = {
      totalCost: 0,
      avgCost: 0,
      freeShipCount: 0,
      freeShipPercentage: '0%'
    }
  }
}

watch(() => [props.startDate, props.endDate], () => {
  fetchStats()
}, { deep: true })

onMounted(() => {
  fetchStats()
})
</script>

<style scoped>
.grid {
  gap: 1.5rem;
}

@media (max-width: 768px) {
  .grid {
    gap: 1rem;
  }
}
</style>
