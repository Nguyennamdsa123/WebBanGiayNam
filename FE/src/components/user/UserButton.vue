<template>
    <button class="flex items-center justify-center gap-2 rounded-xl border-none bg-gradient-to-r from-red-500 to-red-600 px-8 py-4 font-montserrat text-lg font-semibold leading-none text-white shadow-lg hover:from-red-600 hover:to-red-700 hover:shadow-xl transition-all duration-300 transform hover:-translate-y-1">
        <!-- Ưu tiên: 1. Slot text, 2. Label prop, 3. Text mặc định -->
        <slot>{{ label || 'Button' }}</slot>
        <img v-if="iconUrl != ''" class="ml-2 h-5 w-5 rounded-full" :src="iconUrl" alt="" />
    </button>
</template>

<script setup>
import { defineProps } from 'vue';

const props = defineProps({
    iconUrl: {
        type: String,
        default: ''
    },
    label: {
        type: String,
        default: ''
    }
});
</script>

<style lang="scss" scoped></style>
