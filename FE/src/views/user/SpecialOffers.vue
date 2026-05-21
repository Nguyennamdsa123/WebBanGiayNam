<script setup>
import UserButton from "@/components/user/UserButton.vue";
import { shoesCards } from "@/constants/index";
import "swiper/css";
import "swiper/css/pagination";
import { Swiper, SwiperSlide } from "swiper/vue";

import "swiper/css/effect-cards";
import { EffectCards, Keyboard, Pagination } from "swiper/modules";
</script>
<template>
  <div
    class="max-container flex flex-col gap-32"
    v-motion
    :initial="{
      opacity: 0,
      y: 200,
    }"
    :visibleOnce="{
      opacity: 1,
      y: 0,
    }"
  >
    <div class="flex max-xl:flex-col-reverse lg:gap-10 items-center">
      <div class="flex-1 mt-10 lg:mt-0">
        <swiper
          :effect="'cards'"
          :grabCursor="true"
          :modules="[Keyboard, Pagination, EffectCards]"
          class="offer"
          :loop="true"
          :keyboard="{
            enabled: true,
          }"
          :pagination="{
            clickable: true,
          }"
        >
          <swiper-slide v-for="shoe in shoesCards" :key="shoe">
            <div
              class="w-full h-full bg-gradient-to-br from-red-50 to-red-500 flex rounded-2xl justify-center items-center shadow-xl"
            >
              <img :src="shoe.imgUrl" alt="Shoe image" class="px-3 drop-shadow-2xl" />
            </div>
          </swiper-slide>
        </swiper>
      </div>
      <div class="space-y-8 max-w-lg">
        <div>
          <span class="inline-flex items-center gap-2 bg-red-100 text-red-600 px-4 py-2 rounded-full text-sm font-semibold mb-4">
            🔥 Ưu Đãi Đặc Biệt
          </span>
          <h2 class="text-4xl font-bold text-gray-900">
            <span class="text-red-600">MAN SHOES</span> Sale Khủng
          </h2>
        </div>
        <p class="text-gray-600 text-lg leading-relaxed">
          Khám phá bộ sưu tập giày nam cao cấp với ưu đãi lên đến 50%. Từ giày công sở thanh lịch đến sneaker năng động - tất cả đều với giá hấp dẫn nhất.
        </p>
        <p class="text-gray-600 text-lg leading-relaxed">
          Đẳng cấp phái mạnh được thể hiện qua từng đường nét thiết kế tinh xảo. Trải nghiệm sự khác biệt cùng MAN SHOES ngay hôm nay.
        </p>
        <div class="flex flex-wrap gap-4">
          <UserButton>Xem Chi Tiết</UserButton>
          <button
            class="px-7 py-4 rounded-xl flex items-center justify-center gap-2 leading-none border-2 border-red-200 text-red-600 font-semibold hover:bg-red-50 hover:border-red-300 transition-all duration-300"
          >
            Tìm Hiểu Thêm
            <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 8l4 4m0 0l-4 4m4-4H3"></path>
            </svg>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.swiper {
  width: 300px;
  height: 400px;
}

.swiper-slide {
  max-width: 500px;
}
@media (width<=670px) {
  .swiper {
    width: 200px;
    height: 300px;
  }
}
</style>
