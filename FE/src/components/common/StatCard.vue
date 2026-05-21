<template>
    <div class="stat-card" :class="`stat-card--${color}`">
        <div class="flex items-center justify-between">
            <div class="flex-1">
                <p class="stat-card__label">{{ title }}</p>
                <p class="stat-card__value">{{ value }}</p>
                <div v-if="change" :class="trendClass" class="flex items-center mt-2.5 text-sm font-medium">
                    <TrendingUpIcon v-if="trend === 'up'" class="w-4 h-4 mr-1" />
                    <TrendingDownIcon v-else class="w-4 h-4 mr-1" />
                    <span>{{ change }}</span>
                </div>
            </div>
            <div class="stat-card__icon">
                <component :is="icon" class="w-6 h-6" />
            </div>
        </div>
        <div class="stat-card__accent"></div>
    </div>
</template>

<script setup>
import { TrendingDown as TrendingDownIcon, TrendingUp as TrendingUpIcon } from 'lucide-vue-next';
import { computed } from 'vue';

const props = defineProps({
    title: String,
    value: String,
    change: String,
    icon: Object,
    trend: String,
    color: {
        type: String,
        default: 'blue'
    }
});

const trendClass = computed(() => {
    return props.trend === 'up' ? 'text-green-600' : 'text-red-600';
});

const iconBackgroundClass = computed(() => {
    return `bg-${props.color}-50`;
});

const iconClass = computed(() => {
    return `text-${props.color}-600`;
});
</script>

<style scoped>
.stat-card {
  position: relative;
  overflow: hidden;
  background: #ffffff;
  border-radius: 1rem;
  padding: 1.5rem;
  border: 1px solid #f3f4f6;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04), 0 1px 2px rgba(0,0,0,0.02);
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
}

.stat-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 24px rgba(0,0,0,0.06), 0 4px 8px rgba(0,0,0,0.04);
  border-color: transparent;
}

.stat-card__accent {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  height: 3px;
  border-radius: 0 0 1rem 1rem;
  transition: height 0.3s ease;
}

.stat-card:hover .stat-card__accent {
  height: 4px;
}

.stat-card--green .stat-card__accent { background: linear-gradient(90deg, #22c55e, #16a34a); }
.stat-card--blue .stat-card__accent { background: linear-gradient(90deg, #3b82f6, #2563eb); }
.stat-card--purple .stat-card__accent { background: linear-gradient(90deg, #8b5cf6, #7c3aed); }
.stat-card--orange .stat-card__accent { background: linear-gradient(90deg, #f97316, #ea580c); }
.stat-card--red .stat-card__accent { background: linear-gradient(90deg, #ef4444, #dc2626); }

.stat-card__label {
  font-size: 0.8125rem;
  font-weight: 600;
  color: #9ca3af;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  margin-bottom: 0.5rem;
}

.stat-card__value {
  font-size: 1.75rem;
  font-weight: 800;
  color: #111827;
  letter-spacing: -0.025em;
  line-height: 1.2;
}

.stat-card__icon {
  width: 3rem;
  height: 3rem;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 0.75rem;
  color: #fff;
  flex-shrink: 0;
}

.stat-card--green .stat-card__icon { background: linear-gradient(135deg, #22c55e, #16a34a); }
.stat-card--blue .stat-card__icon { background: linear-gradient(135deg, #3b82f6, #2563eb); }
.stat-card--purple .stat-card__icon { background: linear-gradient(135deg, #8b5cf6, #7c3aed); }
.stat-card--orange .stat-card__icon { background: linear-gradient(135deg, #f97316, #ea580c); }
.stat-card--red .stat-card__icon { background: linear-gradient(135deg, #ef4444, #dc2626); }
</style>
