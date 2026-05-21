<script setup></script>
<template>
  <div
    class="max-container"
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
    <div class="bg-gradient-to-r from-red-600 to-red-700 rounded-3xl p-8 md:p-12 shadow-2xl">
      <div class="flex flex-col lg:flex-row justify-between items-center gap-8">
        <div class="text-center lg:text-left">
          <span class="inline-flex items-center gap-2 bg-white/20 text-white px-4 py-2 rounded-full text-sm font-semibold mb-4">
            📬 Bản tin MAN SHOES
          </span>
          <h3 class="text-2xl md:text-3xl font-bold text-white mb-2">
            Đăng ký nhận <span class="text-yellow-300">Ưu Đãi Độc Quyền</span>
          </h3>
          <p class="text-white/80 text-sm md:text-base">
            Nhận thông tin khuyến mãi, sản phẩm mới & voucher giảm giá từ MAN SHOES
          </p>
        </div>
        
        <div class="w-full lg:w-auto">
          <div class="flex flex-col sm:flex-row gap-3">
            <input
              type="email"
              class="px-6 py-4 rounded-xl outline-none text-gray-800 placeholder-gray-400 w-full sm:min-w-[300px] focus:ring-2 focus:ring-yellow-300 transition-all duration-300"
              placeholder="Email của bạn..."
            />
            <button
              class="px-8 py-4 rounded-xl bg-white text-red-600 font-bold hover:bg-yellow-300 hover:text-red-700 transition-all duration-300 shadow-lg hover:shadow-xl flex items-center justify-center gap-2 whitespace-nowrap"
            >
              <span>Đăng Ký</span>
              <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 8l4 4m0 0l-4 4m4-4H3"></path>
              </svg>
            </button>
          </div>
          <p class="text-white/60 text-xs mt-3 text-center sm:text-left">
            🔒 Chúng tôi cam kết bảo mật thông tin của bạn
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped></style>
