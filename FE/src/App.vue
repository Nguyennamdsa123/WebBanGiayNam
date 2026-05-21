<script setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import CustomerChat from '@/components/ChatBotAndReview/CustomerChat.vue';
import ChatBot from '@/components/ChatBotAndReview/ChatBot.vue';

const route = useRoute();

// Show chat widget only on public/customer pages, not on admin pages
const showChatWidget = computed(() => {
    const adminPaths = ['/dashboard', '/san-pham', '/hoa-don', '/khach-hang', '/nhan-vien',
        '/chat-lieu', '/thuong-hieu', '/mau-sac', '/kich-co', '/danh-muc', '/de-giay',
        '/hinh-anh', '/voucher', '/khuyen-mai', '/tai-khoan', '/ban-hang', '/tra-hang',
        '/admin-chat'];
    return !adminPaths.some(path => route.path.startsWith(path));
});
</script>

<template>
    <div>
        <router-view />
        <CustomerChat v-if="showChatWidget" />
        <ChatBot v-if="showChatWidget" />
    </div>
</template>

<style scoped></style>
