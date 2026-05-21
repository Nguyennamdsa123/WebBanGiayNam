<script setup>
import { defineProps } from "vue";
const { offer } = defineProps(["offer"]);
</script>
<template>
  <div
    class="group bg-white shadow-xl hover:shadow-2xl rounded-2xl py-12 px-8 space-y-6 w-full flex-1 sm:w-[350px] sm:min-w-[350px] border border-red-100 transition-all duration-300 hover:-translate-y-2 hover:border-red-200"
  >
    <div class="w-16 h-16 bg-gradient-to-br from-red-500 to-red-600 rounded-xl flex items-center justify-center shadow-lg group-hover:scale-110 transition-transform duration-300">
      <img
        :src="offer.iconUrl"
        alt="offer icon"
        class="w-8 h-8 filter brightness-0 invert"
      />
    </div>
    <h3 class="text-2xl leading-normal font-bold font-palanquin text-gray-900 group-hover:text-red-600 transition-colors duration-300">{{ offer.label }}</h3>
    <p class="text-lg font-palanquin text-gray-500 leading-relaxed">{{ offer.desc }}</p>
    <div class="pt-4">
      <span class="inline-flex items-center gap-2 text-red-600 font-semibold group-hover:gap-3 transition-all duration-300">
        Tìm hiểu thêm
        <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 8l4 4m0 0l-4 4m4-4H3"></path>
        </svg>
      </span>
    </div>
  </div>
</template>

<style lang="scss" scoped></style>
