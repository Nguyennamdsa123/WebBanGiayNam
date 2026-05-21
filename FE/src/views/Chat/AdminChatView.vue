<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue';
import { useChat } from '@/composables/useChat';

const {
    currentUser,
    isConnected,
    conversations,
    currentConversation,
    messages,
    typingUsers,
    onlineUsers,
    isLoading,
    messageLoading,
    notifications,
    isInCall,
    showStaffVideoModal,
    messageHasOlder,
    messageHasNewer,
    messageLoadingMore,
    loadCurrentUser,
    connect,
    disconnect,
    loadConversations,
    selectConversation,
    sendMessage,
    sendTyping,
    addReaction,
    uploadFile,
    requestNotificationPermission,
    loadOnlineStatuses,
    loadOlderMessages,
    loadNewerMessages,
    startVideoCall,
    endCall
} = useChat();

// UI State
const messageInput = ref('');
const chatMessagesEl = ref(null);
const fileInputEl = ref(null);
const searchQuery = ref('');
const selectedMessageId = ref(null);

const REACTIONS = ['👍', '❤️', '😂', '😮', '😢', '😡'];
const REACTION_MAP = {
    '👍': 'LIKE', '❤️': 'LOVE', '😂': 'HAHA',
    '😮': 'WOW', '😢': 'SAD', '😡': 'ANGRY'
};
const REACTION_REVERSE = {
    'LIKE': '👍', 'LOVE': '❤️', 'HAHA': '😂',
    'WOW': '😮', 'SAD': '😢', 'ANGRY': '😡'
};

const filteredConversations = computed(() => {
    if (!searchQuery.value) return conversations.value;
    const query = searchQuery.value.toLowerCase();
    return conversations.value.filter(c =>
        c.customerName?.toLowerCase().includes(query) ||
        c.staffName?.toLowerCase().includes(query) ||
        c.lastMessage?.toLowerCase().includes(query)
    );
});

const typingText = computed(() => {
    const names = Object.values(typingUsers.value);
    if (names.length === 0) return '';
    return `${names.join(', ')} đang nhập...`;
});

// Auto scroll to bottom only for NEW messages (not when loading older)
let isLoadingOlder = false;
let hasUserScrolled = false;

// Wait until browser has fully painted new DOM
const waitForRender = () => new Promise(resolve => {
    requestAnimationFrame(() => requestAnimationFrame(resolve));
});

watch(messages, () => {
    if (isLoadingOlder) return;
    nextTick(() => {
        scrollToBottom();
        setTimeout(() => scrollToBottom(), 100);
        setTimeout(() => scrollToBottom(), 300);
    });
}, { deep: true });

const scrollToBottom = () => {
    const el = chatMessagesEl.value;
    if (el) {
        el.scrollTop = el.scrollHeight;
    }
};

// Sliding window scroll: load older (top) / newer (bottom)
const handleMessagesScroll = async () => {
    const el = chatMessagesEl.value;
    if (!el || isLoadingOlder) return;

    const atBottom = el.scrollTop + el.clientHeight >= el.scrollHeight - 50;

    if (atBottom) {
        hasUserScrolled = false;
        if (messageHasNewer.value && !messageLoadingMore.value) {
            isLoadingOlder = true;
            el.removeEventListener('scroll', handleMessagesScroll);
            await loadNewerMessages();
            await waitForRender();
            el.addEventListener('scroll', handleMessagesScroll);
            isLoadingOlder = false;
        }
        return;
    }

    if (!hasUserScrolled) {
        if (el.scrollHeight <= el.clientHeight + 10) return;
        hasUserScrolled = true;
    }

    if (!messageHasOlder.value || messageLoadingMore.value) return;
    if (el.scrollTop <= 100) {
        isLoadingOlder = true;
        el.removeEventListener('scroll', handleMessagesScroll);

        // Save the first currently-visible message's identifier
        const anchorId = messages.value[0]?.id || messages.value[0]?.clientMessageId;

        await loadOlderMessages();
        await waitForRender();

        // Scroll to the saved anchor element
        if (anchorId) {
            const anchorEl = el.querySelector(`[data-msg-id="${anchorId}"]`);
            if (anchorEl) {
                anchorEl.scrollIntoView({ block: 'start', behavior: 'instant' });
            }
        }

        await waitForRender();
        el.addEventListener('scroll', handleMessagesScroll);
        isLoadingOlder = false;
    }
};

watch(currentConversation, () => {
    hasUserScrolled = false;
    isLoadingOlder = false;
    nextTick(() => {
        if (chatMessagesEl.value) {
            chatMessagesEl.value.removeEventListener('scroll', handleMessagesScroll);
            chatMessagesEl.value.addEventListener('scroll', handleMessagesScroll);
        }
    });
});

onMounted(() => {
    nextTick(() => {
        if (chatMessagesEl.value) {
            chatMessagesEl.value.addEventListener('scroll', handleMessagesScroll);
        }
    });
});

onUnmounted(() => {
    if (chatMessagesEl.value) {
        chatMessagesEl.value.removeEventListener('scroll', handleMessagesScroll);
    }
});

const handleSelectConversation = async (conv) => {
    await selectConversation(conv);
    nextTick(() => setTimeout(() => scrollToBottom(), 100));
};

const handleSendMessage = () => {
    const text = messageInput.value.trim();
    if (!text) return;
    sendMessage(text, 'TEXT');
    messageInput.value = '';
    sendTyping(false);
};

const handleInputChange = () => {
    sendTyping(true);
};

const handleKeyPress = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault();
        handleSendMessage();
    }
};

const triggerFileUpload = () => {
    fileInputEl.value?.click();
};

const handleFileUpload = async (event) => {
    const file = event.target.files[0];
    if (!file) return;
    const result = await uploadFile(file);
    if (result) {
        sendMessage(result.filename || file.name, result.type, [result.url]);
    }
    event.target.value = '';
};

const handleReaction = (messageId, emoji) => {
    addReaction(messageId, REACTION_MAP[emoji]);
    selectedMessageId.value = null;
};

const toggleReactionPicker = (msgId) => {
    selectedMessageId.value = selectedMessageId.value === msgId ? null : msgId;
};

const formatTime = (dateStr) => {
    if (!dateStr) return '';
    const date = new Date(dateStr);
    return date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
};

const formatDate = (dateStr) => {
    if (!dateStr) return '';
    const date = new Date(dateStr);
    return date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
};

const isMyMessage = (msg) => {
    return msg.senderId === currentUser.value?.id;
};

const formatCallMessage = (msg) => {
    try {
        const data = JSON.parse(msg.content);
        if (data.callStatus === 'COMPLETED') {
            const mins = Math.floor((data.durationSeconds || 0) / 60);
            const secs = (data.durationSeconds || 0) % 60;
            return `Cuộc gọi video - ${mins}:${secs.toString().padStart(2, '0')}`;
        } else if (data.callStatus === 'REJECTED') {
            return 'Cuộc gọi bị từ chối';
        } else if (data.callStatus === 'MISSED') {
            return 'Cuộc gọi nhỡ';
        }
    } catch {}
    return 'Cuộc gọi video';
};

const getConversationDisplayName = (conv) => {
    if (currentUser.value?.role === 'ADMIN') {
        return `${conv.customerName || 'Khách'} ↔ ${conv.staffName || 'NV'}`;
    }
    return conv.customerName || 'Khách hàng';
};

const getChatPartnerName = (conv) => {
    if (!conv) return '';
    return conv.customerName || 'Khách hàng';
};

const handleStartVideoCall = () => {
    if (!currentConversation.value) return;
    const receiverId = currentConversation.value.customerId;
    showStaffVideoModal.value = true;
    startVideoCall(receiverId);
};

const handleEndCall = () => {
    showStaffVideoModal.value = false;
    endCall();
};

onMounted(async () => {
    loadCurrentUser();
    if (currentUser.value) {
        if (['STAFF', 'ADMIN'].includes(currentUser.value.role)) {
            connect();
            requestNotificationPermission();
            await loadConversations();
            // Fetch initial online statuses for all users
            await loadOnlineStatuses();
        }
    }
});
</script>

<template>
    <div class="admin-chat-page">
        <div class="chat-layout">
            <!-- Sidebar: Conversation List -->
            <div class="chat-sidebar">
                <div class="sidebar-header">
                    <h3>💬 Tin nhắn</h3>
                    <span class="connection-status" :class="{ online: isConnected }">
                        {{ isConnected ? '● Online' : '○ Offline' }}
                    </span>
                </div>

                <!-- Search -->
                <div class="search-box">
                    <svg width="16" height="16" fill="none" stroke="#9ca3af" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/>
                    </svg>
                    <input v-model="searchQuery" type="text" placeholder="Tìm kiếm cuộc trò chuyện..." class="search-input" />
                </div>

                <!-- Conversation List -->
                <div class="conv-list">
                    <div v-if="isLoading" class="loading-state">
                        <div class="spinner"></div>
                        <span>Đang tải...</span>
                    </div>

                    <div v-else-if="filteredConversations.length === 0" class="empty-list">
                        <p>Chưa có cuộc trò chuyện nào</p>
                    </div>

                    <div
                        v-for="conv in filteredConversations"
                        :key="conv.id"
                        class="conv-item"
                        :class="{ active: currentConversation?.id === conv.id }"
                        @click="handleSelectConversation(conv)"
                    >
                        <div class="conv-avatar-wrap">
                            <div class="conv-avatar" :class="{ 'has-unread': (conv.unreadStaff || 0) > 0 }">
                                {{ (conv.customerName || 'K')?.charAt(0)?.toUpperCase() }}
                            </div>
                            <span class="online-dot" :class="onlineUsers[conv.customerId] === 'ONLINE' ? 'online' : 'offline'"></span>
                        </div>
                        <div class="conv-details">
                            <div class="conv-header">
                                <span class="conv-name">{{ getConversationDisplayName(conv) }}</span>
                                <span class="conv-time">{{ formatTime(conv.lastMessageTime) }}</span>
                            </div>
                            <div class="conv-preview">
                                <span class="conv-last-msg">{{ conv.lastMessage || 'Chưa có tin nhắn' }}</span>
                                <span v-if="(conv.unreadStaff || 0) > 0" class="unread-badge">{{ conv.unreadStaff }}</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Main Chat Area -->
            <div class="chat-main">
                <!-- No conversation selected -->
                <div v-if="!currentConversation" class="no-chat-selected">
                    <div class="no-chat-icon">💬</div>
                    <h3>Chọn cuộc trò chuyện</h3>
                    <p>Chọn một cuộc trò chuyện từ danh sách bên trái để bắt đầu</p>
                </div>

                <!-- Chat active -->
                <template v-else>
                    <!-- Chat Header -->
                    <div class="main-chat-header">
                        <div class="chat-partner-info">
                            <div class="partner-avatar">
                                {{ getChatPartnerName(currentConversation)?.charAt(0)?.toUpperCase() || 'K' }}
                            </div>
                            <div>
                                <h4 class="partner-name">{{ getChatPartnerName(currentConversation) }}</h4>
                                <span class="partner-status">
                                    {{ typingText || (onlineUsers[currentConversation.customerId] === 'ONLINE' ? '● Đang hoạt động' : '○ Ngoại tuyến') }}
                                </span>
                            </div>
                        </div>
                        <div class="chat-actions">
                            <button class="action-btn" @click="handleStartVideoCall" title="Video call">
                                <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                                    <path d="M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z"/>
                                </svg>
                            </button>
                        </div>
                    </div>

                    <!-- Messages -->
                    <div class="messages-area" ref="chatMessagesEl">
                        <!-- Loading older messages -->
                        <div v-if="messageLoadingMore && !messageHasNewer" class="loading-more-messages">
                            <div class="spinner-small"></div>
                            <span>Đang tải tin nhắn cũ...</span>
                        </div>
                        <div v-if="messageLoading" class="loading-messages">
                            <div class="spinner"></div>
                        </div>

                        <div v-for="msg in messages" :key="msg.id || msg.clientMessageId" :data-msg-id="msg.id || msg.clientMessageId" class="msg-row" :class="{ own: isMyMessage(msg), 'call-row': msg.type === 'CALL' }">
                            <!-- Call event (centered system message) -->
                            <div v-if="msg.type === 'CALL'" class="call-event-bubble">
                                <span class="call-icon">📞</span>
                                <span class="call-info">{{ formatCallMessage(msg) }}</span>
                                <span class="call-time">{{ formatTime(msg.createdAt) }}</span>
                            </div>

                            <template v-else>
                            <div class="msg-bubble" :class="{ own: isMyMessage(msg) }">
                                <div v-if="!isMyMessage(msg)" class="msg-sender">{{ msg.senderRole === 'CUSTOMER' ? currentConversation.customerName : currentConversation.staffName }}</div>

                                <!-- Attachments -->
                                <div v-if="msg.type === 'IMAGE' && msg.attachments?.length" class="msg-attachments">
                                    <img v-for="url in msg.attachments" :key="url" :src="url" alt="Image" class="msg-img" />
                                </div>
                                <div v-if="msg.type === 'VIDEO' && msg.attachments?.length" class="msg-attachments">
                                    <video v-for="url in msg.attachments" :key="url" :src="url" controls class="msg-vid"></video>
                                </div>

                                <p class="msg-text">{{ msg.content }}</p>

                                <!-- Reactions -->
                                <div v-if="msg.reactions?.length" class="msg-reactions">
                                    <span v-for="r in msg.reactions" :key="r.userId" class="react-emoji">
                                        {{ REACTION_REVERSE[r.reaction] }}
                                    </span>
                                </div>

                                <div class="msg-meta">
                                    <span class="msg-time">{{ formatTime(msg.createdAt) }}</span>
                                    <span v-if="isMyMessage(msg)" class="msg-status">
                                        {{ msg.status === 'SEEN' ? '✓✓' : msg.status === 'DELIVERED' ? '✓' : '○' }}
                                    </span>
                                </div>
                            </div>

                            <!-- Reaction button -->
                            <button class="react-trigger" @click="toggleReactionPicker(msg.id)">😊</button>
                            <div v-if="selectedMessageId === msg.id" class="react-picker">
                                <button v-for="emoji in REACTIONS" :key="emoji" class="pick-emoji" @click="handleReaction(msg.id, emoji)">{{ emoji }}</button>
                            </div>
                            </template>
                        </div>

                        <!-- Typing -->
                        <div v-if="typingText" class="typing-indicator">
                            <div class="typing-dots"><span></span><span></span><span></span></div>
                            <span>{{ typingText }}</span>
                        </div>
                    </div>

                    <!-- Input Area -->
                    <div class="input-area">
                        <input type="file" ref="fileInputEl" class="hidden" accept="image/*,video/*" @change="handleFileUpload" />
                        <button class="input-action-btn" @click="triggerFileUpload">
                            <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M16.5 6v11.5c0 2.21-1.79 4-4 4s-4-1.79-4-4V5a2.5 2.5 0 015 0v10.5c0 .83-.67 1.5-1.5 1.5s-1.5-.67-1.5-1.5V6H9v9.5a3 3 0 006 0V5c0-2.21-1.79-4-4-4S7 2.79 7 5v12.5c0 3.04 2.46 5.5 5.5 5.5s5.5-2.46 5.5-5.5V6h-1.5z"/>
                            </svg>
                        </button>
                        <textarea
                            v-model="messageInput"
                            @input="handleInputChange"
                            @keypress="handleKeyPress"
                            placeholder="Nhập tin nhắn..."
                            rows="1"
                            class="message-textarea"
                        ></textarea>
                        <button class="send-btn" @click="handleSendMessage" :disabled="!messageInput.trim()">
                            <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M2.01 21L23 12 2.01 3 2 10l15 2-15 2z"/>
                            </svg>
                        </button>
                    </div>
                </template>
            </div>
        </div>
    </div>
</template>

<style scoped>
.admin-chat-page {
    height: calc(100vh - 70px);
    display: flex;
    flex-direction: column;
    background: #f3f4f6;
}

/* Layout */
.chat-layout {
    flex: 1;
    display: flex;
    overflow: hidden;
    border-radius: 12px;
    margin: 16px;
    background: white;
    box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);
}

/* Sidebar */
.chat-sidebar {
    width: 360px;
    border-right: 1px solid #e5e7eb;
    display: flex;
    flex-direction: column;
    background: white;
}

.sidebar-header {
    padding: 20px;
    border-bottom: 1px solid #e5e7eb;
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.sidebar-header h3 {
    margin: 0;
    font-size: 18px;
    font-weight: 700;
    color: #1f2937;
}

.connection-status {
    font-size: 12px;
    color: #ef4444;
    font-weight: 500;
}

.connection-status.online {
    color: #22c55e;
}

.search-box {
    padding: 12px 16px;
    display: flex;
    align-items: center;
    gap: 8px;
    background: #f9fafb;
    margin: 12px 16px;
    border-radius: 10px;
}

.search-input {
    flex: 1;
    border: none;
    outline: none;
    background: transparent;
    font-size: 14px;
}

.conv-list {
    flex: 1;
    overflow-y: auto;
    padding: 4px 8px;
}

.conv-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    border-radius: 12px;
    cursor: pointer;
    transition: all 0.2s;
    margin-bottom: 2px;
}

.conv-item:hover {
    background: #f9fafb;
}

.conv-item.active {
    background: #eff6ff;
    border-left: 3px solid #3b82f6;
}

.conv-avatar {
    width: 48px;
    height: 48px;
    border-radius: 50%;
    background: #e0e7ff;
    color: #4f46e5;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 18px;
    flex-shrink: 0;
}

.conv-avatar.has-unread {
    background: #4f46e5;
    color: white;
}

.conv-avatar-wrap {
    position: relative;
    flex-shrink: 0;
}

.online-dot {
    position: absolute;
    bottom: 2px;
    right: 2px;
    width: 12px;
    height: 12px;
    border-radius: 50%;
    border: 2px solid white;
    transition: background 0.3s;
}

.online-dot.online {
    background: #22c55e;
}

.online-dot.offline {
    background: #9ca3af;
}

.conv-details {
    flex: 1;
    min-width: 0;
}

.conv-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 2px;
}

.conv-name {
    font-weight: 600;
    font-size: 14px;
    color: #1f2937;
}

.conv-time {
    font-size: 11px;
    color: #9ca3af;
}

.conv-preview {
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.conv-last-msg {
    font-size: 13px;
    color: #6b7280;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 200px;
}

.unread-badge {
    background: #4f46e5;
    color: white;
    font-size: 11px;
    border-radius: 10px;
    padding: 2px 8px;
    font-weight: 600;
    min-width: 20px;
    text-align: center;
}

/* Main Chat */
.chat-main {
    flex: 1;
    display: flex;
    flex-direction: column;
    min-width: 0;
}

.no-chat-selected {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    color: #9ca3af;
}

.no-chat-icon {
    font-size: 64px;
    margin-bottom: 16px;
}

.no-chat-selected h3 {
    margin: 0 0 8px;
    color: #6b7280;
}

.no-chat-selected p {
    margin: 0;
    font-size: 14px;
}

/* Chat Header */
.main-chat-header {
    padding: 16px 20px;
    border-bottom: 1px solid #e5e7eb;
    display: flex;
    justify-content: space-between;
    align-items: center;
    background: white;
}

.chat-partner-info {
    display: flex;
    align-items: center;
    gap: 12px;
}

.partner-avatar {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    background: #e0e7ff;
    color: #4f46e5;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
}

.partner-name {
    margin: 0;
    font-size: 15px;
    font-weight: 600;
    color: #1f2937;
}

.partner-status {
    font-size: 12px;
    color: #22c55e;
}

.action-btn {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    border: 1px solid #e5e7eb;
    background: white;
    color: #6b7280;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
    transition: all 0.2s;
}

.action-btn:hover {
    background: #f3f4f6;
    color: #4f46e5;
}

/* Messages */
.messages-area {
    flex: 1;
    overflow-y: auto;
    overflow-anchor: none;
    padding: 20px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    background: #fafbfc;
}

.msg-row {
    display: flex;
    align-items: flex-end;
    gap: 4px;
    position: relative;
}

.msg-row.own {
    flex-direction: row-reverse;
}

/* Call event - centered system message */
.call-row {
    justify-content: center !important;
    flex-direction: row !important;
}

.call-event-bubble {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 16px;
    background: #f0f0f0;
    border-radius: 16px;
    font-size: 13px;
    color: #555;
}

.call-icon {
    font-size: 16px;
}

.call-info {
    font-weight: 500;
    color: #333;
}

.call-time {
    color: #999;
    font-size: 11px;
    margin-left: 4px;
}

.msg-bubble {
    max-width: 65%;
    padding: 10px 16px;
    border-radius: 18px;
    background: white;
    box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}

.msg-bubble.own {
    background: #4f46e5;
    color: white;
}

.msg-sender {
    font-size: 11px;
    font-weight: 600;
    margin-bottom: 2px;
    color: #6b7280;
}

.msg-text {
    margin: 0;
    font-size: 14px;
    line-height: 1.5;
    word-break: break-word;
}

.msg-attachments .msg-img {
    max-width: 250px;
    border-radius: 12px;
    margin-bottom: 4px;
}

.msg-attachments .msg-vid {
    max-width: 250px;
    border-radius: 12px;
    margin-bottom: 4px;
}

.msg-meta {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-top: 4px;
}

.msg-time {
    font-size: 11px;
    opacity: 0.6;
}

.msg-status {
    font-size: 11px;
    opacity: 0.7;
}

.msg-reactions {
    display: flex;
    gap: 2px;
    margin-top: 4px;
}

.react-emoji {
    font-size: 14px;
}

.react-trigger {
    background: none;
    border: none;
    font-size: 14px;
    cursor: pointer;
    opacity: 0;
    transition: opacity 0.2s;
}

.msg-row:hover .react-trigger {
    opacity: 0.5;
}

.react-trigger:hover {
    opacity: 1 !important;
}

.react-picker {
    position: absolute;
    bottom: 100%;
    background: white;
    border-radius: 24px;
    padding: 4px 8px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
    display: flex;
    gap: 4px;
    z-index: 10;
}

.pick-emoji {
    background: none;
    border: none;
    font-size: 18px;
    cursor: pointer;
    padding: 4px;
    border-radius: 50%;
    transition: all 0.2s;
}

.pick-emoji:hover {
    transform: scale(1.3);
    background: #f3f4f6;
}

/* Typing */
.typing-indicator {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 0;
    font-size: 13px;
    color: #9ca3af;
}

.typing-dots {
    display: flex;
    gap: 3px;
}

.typing-dots span {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: #9ca3af;
    animation: bounce 1.4s infinite both;
}

.typing-dots span:nth-child(2) { animation-delay: 0.2s; }
.typing-dots span:nth-child(3) { animation-delay: 0.4s; }

@keyframes bounce {
    0%, 80%, 100% { transform: scale(0); }
    40% { transform: scale(1); }
}

/* Input */
.input-area {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 16px 20px;
    border-top: 1px solid #e5e7eb;
    background: white;
}

.hidden {
    display: none;
}

.input-action-btn {
    background: none;
    border: none;
    color: #9ca3af;
    cursor: pointer;
    padding: 8px;
    border-radius: 50%;
    transition: all 0.2s;
    display: flex;
    align-items: center;
}

.input-action-btn:hover {
    color: #4f46e5;
    background: #eff6ff;
}

.message-textarea {
    flex: 1;
    border: 1px solid #e5e7eb;
    border-radius: 24px;
    padding: 10px 18px;
    font-size: 14px;
    resize: none;
    outline: none;
    font-family: inherit;
    max-height: 80px;
    line-height: 1.4;
}

.message-textarea:focus {
    border-color: #4f46e5;
    box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.1);
}

.send-btn {
    background: #4f46e5;
    border: none;
    color: white;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: all 0.2s;
}

.send-btn:hover:not(:disabled) {
    background: #4338ca;
    transform: scale(1.05);
}

.send-btn:disabled {
    opacity: 0.4;
    cursor: not-allowed;
}

/* Loading */
.loading-state {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 40px;
    color: #9ca3af;
    gap: 8px;
}

.loading-messages {
    display: flex;
    justify-content: center;
    padding: 20px;
}

.loading-more-messages {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 8px;
    font-size: 12px;
    color: #9ca3af;
}

.spinner-small {
    width: 16px;
    height: 16px;
    border: 2px solid #e5e7eb;
    border-top-color: #4f46e5;
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
}

.spinner {
    width: 24px;
    height: 24px;
    border: 3px solid #e5e7eb;
    border-top-color: #4f46e5;
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
}

@keyframes spin {
    to { transform: rotate(360deg); }
}

.empty-list {
    text-align: center;
    padding: 40px 20px;
    color: #9ca3af;
}

/* Video Call */
.incoming-call-banner {
    background: #fef3c7;
    padding: 12px 20px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-bottom: 1px solid #fbbf24;
}

.call-btns {
    display: flex;
    gap: 8px;
}

.accept-btn {
    background: #22c55e;
    color: white;
    border: none;
    padding: 6px 16px;
    border-radius: 8px;
    cursor: pointer;
    font-weight: 500;
}

.reject-btn {
    background: #ef4444;
    color: white;
    border: none;
    padding: 6px 16px;
    border-radius: 8px;
    cursor: pointer;
    font-weight: 500;
}

.video-modal-overlay {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.9);
    z-index: 10000;
    display: flex;
    align-items: center;
    justify-content: center;
}

.video-modal {
    width: 90%;
    max-width: 900px;
    position: relative;
}

.video-area {
    position: relative;
    width: 100%;
    height: 70vh;
}

.remote-vid {
    width: 100%;
    height: 100%;
    object-fit: cover;
    border-radius: 16px;
    background: #1f2937;
}

.local-vid {
    position: absolute;
    bottom: 16px;
    right: 16px;
    width: 180px;
    height: 135px;
    object-fit: cover;
    border-radius: 12px;
    border: 2px solid white;
}

.video-controls {
    position: absolute;
    bottom: 40px;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    align-items: center;
    gap: 20px;
    padding: 12px 24px;
    background: rgba(0, 0, 0, 0.45);
    border-radius: 40px;
    backdrop-filter: blur(8px);
}

.vc-btn {
    width: 52px;
    height: 52px;
    border-radius: 50%;
    border: none;
    background: rgba(255, 255, 255, 0.2);
    color: white;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
    transition: background 0.2s;
}

.vc-btn:hover {
    background: rgba(255, 255, 255, 0.35);
}

.vc-btn.off {
    background: rgba(255, 255, 255, 0.15);
    color: #ff6b6b;
}

.vc-btn.end-call {
    width: 60px;
    height: 60px;
    background: #e74c3c;
}

.vc-btn.end-call:hover {
    background: #c0392b;
}
</style>
