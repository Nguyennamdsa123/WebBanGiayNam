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
    localStream,
    remoteStream,
    isInCall,
    incomingCall,
    isMicOn,
    isCameraOn,
    messageHasOlder,
    messageHasNewer,
    messageLoadingMore,
    loadCurrentUser,
    connect,
    disconnect,
    loadConversations,
    createConversation,
    selectConversation,
    sendMessage,
    sendTyping,
    addReaction,
    uploadFile,
    requestNotificationPermission,
    getOnlineStaff,
    loadOnlineStatuses,
    loadOlderMessages,
    loadNewerMessages,
    startVideoCall,
    acceptCall,
    rejectCall,
    endCall,
    toggleMic,
    toggleCamera,
    resetChatState,
    busyMessage
} = useChat();

// UI State
const isOpen = ref(false);
const messageInput = ref('');
const chatMessagesEl = ref(null);
const fileInputEl = ref(null);
const staffList = ref([]);
const showStaffList = ref(false);
const showEmojiPicker = ref(false);
const selectedMessageId = ref(null);
const showVideoCall = ref(false);
const localVideoEl = ref(null);
const remoteVideoEl = ref(null);
const chatWindowEl = ref(null);
const lastUserId = ref(null);
const showLoginPrompt = ref(false);

const REACTIONS = ['👍', '❤️', '😂', '😮', '😢', '😡'];
const REACTION_MAP = {
    '👍': 'LIKE',
    '❤️': 'LOVE',
    '😂': 'HAHA',
    '😮': 'WOW',
    '😢': 'SAD',
    '😡': 'ANGRY'
};
const REACTION_REVERSE = {
    'LIKE': '👍',
    'LOVE': '❤️',
    'HAHA': '😂',
    'WOW': '😮',
    'SAD': '😢',
    'ANGRY': '😡'
};

const typingText = computed(() => {
    const names = Object.values(typingUsers.value);
    if (names.length === 0) return '';
    return `${names.join(', ')} đang nhập...`;
});

const hasUnread = computed(() => {
    return notifications.value.length > 0;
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
            await loadNewerMessages();
            await waitForRender();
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
        // Detach listener to prevent scroll events during DOM mutation
        el.removeEventListener('scroll', handleMessagesScroll);

        const prevScrollHeight = el.scrollHeight;
        const prevScrollTop = el.scrollTop;
        await loadOlderMessages();
        // Double rAF ensures browser has fully laid out new content
        await waitForRender();

        const newScrollHeight = el.scrollHeight;
        el.scrollTop = newScrollHeight - prevScrollHeight + prevScrollTop;

        // Re-attach listener after scroll position is stable
        await waitForRender();
        el.addEventListener('scroll', handleMessagesScroll);
        isLoadingOlder = false;
    }
};

// Reset on conversation switch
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

watch(localStream, (stream) => {
    if (localVideoEl.value && stream) {
        localVideoEl.value.srcObject = stream;
    }
});

watch(remoteStream, (stream) => {
    if (remoteVideoEl.value && stream) {
        remoteVideoEl.value.srcObject = stream;
    }
});

// Auto-close video modal when call ends (e.g. remote hung up)
watch(isInCall, (val) => {
    if (!val) showVideoCall.value = false;
});

// Watch online status changes — refresh staff list if currently visible
watch(onlineUsers, () => {
    if (showStaffList.value && isOpen.value) {
        refreshStaffList();
    }
}, { deep: true });

// Check if user is logged in
const isLoggedIn = () => {
    const userInfo = localStorage.getItem('user_info');
    const token = localStorage.getItem('auth_token');
    return !!(userInfo && token);
};

// Get current userId from localStorage
const getCurrentUserId = () => {
    try {
        const userInfo = localStorage.getItem('user_info');
        if (!userInfo) return null;
        return JSON.parse(userInfo).id;
    } catch { return null; }
};

const toggleChat = () => {
    if (!isOpen.value) {
        // Opening chat — check auth first
        if (!isLoggedIn()) {
            showLoginPrompt.value = true;
            setTimeout(() => { showLoginPrompt.value = false; }, 3000);
            return;
        }
        isOpen.value = true;
        openChat();
    } else {
        closeChat();
    }
};

// Always fresh-load data when opening chat
const openChat = async () => {
    const newUserId = getCurrentUserId();

    // Account switched or first time: full reset
    if (newUserId !== lastUserId.value) {
        disconnect();
        resetChatState();
        lastUserId.value = newUserId;
    }

    // Always reload fresh data
    loadCurrentUser();
    if (!currentUser.value) return;

    if (!isConnected.value) {
        connect();
    }
    requestNotificationPermission();

    // Always re-fetch conversations (no cache)
    currentConversation.value = null;
    showStaffList.value = false;
    await loadConversations();
    await loadOnlineStatuses();

    if (conversations.value.length === 0) {
        showStaffList.value = true;
        staffList.value = await getOnlineStaff();
    }
};

const closeChat = () => {
    isOpen.value = false;
    showLoginPrompt.value = false;
};

const refreshStaffList = async () => {
    staffList.value = await getOnlineStaff();
};

const handleSelectConv = async (conv) => {
    await selectConversation(conv);
    nextTick(() => setTimeout(() => scrollToBottom(), 100));
};

const startChatWithStaff = async (staff) => {
    const conv = await createConversation(staff.userId, staff.name);
    if (conv) {
        showStaffList.value = false;
        await selectConversation(conv);
        nextTick(() => setTimeout(() => scrollToBottom(), 100));
    }
};

const showNewChatStaffList = async () => {
    currentConversation.value = null;
    showStaffList.value = true;
    staffList.value = await getOnlineStaff();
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

    // Reset input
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

const handleStartVideoCall = () => {
    if (!currentConversation.value) return;
    const receiverId = currentUser.value.role === 'CUSTOMER'
        ? currentConversation.value.staffId
        : currentConversation.value.customerId;
    showVideoCall.value = true;
    startVideoCall(receiverId);
};

const handleAcceptCall = () => {
    showVideoCall.value = true;
    acceptCall();
};

const handleRejectCall = () => {
    rejectCall();
};

const handleEndCall = () => {
    showVideoCall.value = false;
    endCall();
};

const goBackToList = () => {
    currentConversation.value = null;
};

// Click outside handler
const handleClickOutside = (e) => {
    if (!isOpen.value) return;
    const widget = document.querySelector('.chat-widget');
    if (widget && !widget.contains(e.target)) {
        // Don't close if clicking on teleported modals (video call, incoming call)
        if (e.target.closest('.video-call-overlay') || e.target.closest('.call-notification')) return;
        closeChat();
    }
};

onMounted(() => {
    // Auto-connect WebSocket on mount if logged in (for incoming call popups)
    if (isLoggedIn()) {
        loadCurrentUser();
        if (currentUser.value && !isConnected.value) {
            connect();
            requestNotificationPermission();
        }
    }

    // Listen for open-customer-chat event from Nav dropdown
    const handleOpenChat = () => {
        if (!isOpen.value) {
            toggleChat();
        }
    };
    window.addEventListener('open-customer-chat', handleOpenChat);
    document.addEventListener('mousedown', handleClickOutside);
    window.__cleanupOpenChat = handleOpenChat;
});

onUnmounted(() => {
    if (window.__cleanupOpenChat) {
        window.removeEventListener('open-customer-chat', window.__cleanupOpenChat);
        delete window.__cleanupOpenChat;
    }
    document.removeEventListener('mousedown', handleClickOutside);
});
</script>

<template>
<div>
    <!-- Incoming Call Notification -->
    <Teleport to="body">
        <div v-if="incomingCall && !isInCall" class="call-notification">
            <div class="call-notification-content">
                <div class="call-avatar">📞</div>
                <div class="call-info">
                    <p class="call-title">Cuộc gọi video đến</p>
                    <p class="call-name">{{ incomingCall.callerName }}</p>
                </div>
                <div class="call-actions">
                    <button class="call-btn accept" @click="handleAcceptCall">
                        <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                            <path d="M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2a1 1 0 011.11-.27c1.12.45 2.33.69 3.48.69a1 1 0 011 1V20a1 1 0 01-1 1A17 17 0 013 4a1 1 0 011-1h3.5a1 1 0 011 1c0 1.15.24 2.36.69 3.48a1 1 0 01-.27 1.11l-2.2 2.2z"/>
                        </svg>
                    </button>
                    <button class="call-btn reject" @click="handleRejectCall">
                        <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                            <path d="M12 9.5L7.5 5 6 6.5l4.5 4.5L6 15.5 7.5 17l4.5-4.5 4.5 4.5 1.5-1.5-4.5-4.5L18 6.5 16.5 5z"/>
                        </svg>
                    </button>
                </div>
            </div>
        </div>
    </Teleport>

    <!-- Video Call Modal -->
    <Teleport to="body">
        <div v-if="showVideoCall" class="video-call-overlay">
            <div class="video-call-container">
                <div class="video-streams">
                    <video ref="remoteVideoEl" autoplay playsinline class="remote-video"></video>
                    <video ref="localVideoEl" autoplay playsinline muted class="local-video"></video>
                </div>
                <div class="video-call-controls">
                    <button class="vc-btn" :class="{ off: !isMicOn }" @click="toggleMic" :title="isMicOn ? 'Tắt mic' : 'Bật mic'">
                        <svg v-if="isMicOn" width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M12 14a3 3 0 003-3V5a3 3 0 10-6 0v6a3 3 0 003 3zm5-3a5 5 0 01-10 0H5a7 7 0 0014 0h-2zm-5 9a7 7 0 007-7h-2a5 5 0 01-10 0H5a7 7 0 007 7zm0 2v-2"/></svg>
                        <svg v-else width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M19 11h-1.7c0 .74-.16 1.43-.43 2.05l1.23 1.23A6.94 6.94 0 0019 11zM14.98 11.17L3.27 2.44 2 3.71l4.01 4.01V11a4 4 0 004 4c.38 0 .74-.06 1.08-.17l1.42 1.42A5.91 5.91 0 0110 17v3h4v-3c0-.68-.12-1.33-.34-1.93L19.73 21 21 19.73l-6.02-8.56z"/></svg>
                    </button>
                    <button class="vc-btn" :class="{ off: !isCameraOn }" @click="toggleCamera" :title="isCameraOn ? 'Tắt camera' : 'Bật camera'">
                        <svg v-if="isCameraOn" width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M17 10.5V7a1 1 0 00-1-1H4a1 1 0 00-1 1v10a1 1 0 001 1h12a1 1 0 001-1v-3.5l4 4v-11l-4 4z"/></svg>
                        <svg v-else width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M21 6.5l-4 4V7a1 1 0 00-1-1H9.82L21 17.18V6.5zM3.27 2L2 3.27 4.73 6H4a1 1 0 00-1 1v10a1 1 0 001 1h12c.21 0 .39-.08.54-.18L19.73 21 21 19.73 3.27 2z"/></svg>
                    </button>
                    <button class="vc-btn end-call" @click="handleEndCall" title="Kết thúc cuộc gọi">
                        <svg width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M12 9c-1.6 0-3.15.25-4.6.72v3.1c0 .39-.23.74-.56.9-.98.49-1.87 1.12-2.66 1.85-.18.18-.43.28-.7.28-.28 0-.53-.11-.71-.29L.29 13.08a.956.956 0 010-1.36C3.36 8.68 7.37 7 12 7s8.64 1.68 11.71 4.72c.18.18.29.43.29.71 0 .28-.11.53-.29.71l-2.48 2.48a.981.981 0 01-.71.29c-.27 0-.52-.11-.7-.28-.79-.74-1.69-1.36-2.67-1.85a1 1 0 01-.56-.9v-3.1C15.15 9.25 13.6 9 12 9z"/></svg>
                    </button>
                </div>
            </div>
        </div>
    </Teleport>

    <!-- Login Prompt Toast -->
    <Teleport to="body">
        <Transition name="toast-fade">
            <div v-if="showLoginPrompt" class="login-toast">
                <span>⚠️ Vui lòng đăng nhập để chat với nhân viên</span>
            </div>
        </Transition>
    </Teleport>

    <!-- Busy Message Toast -->
    <Teleport to="body">
        <Transition name="toast-fade">
            <div v-if="busyMessage" class="login-toast busy-toast">
                <span>📞 {{ busyMessage }}</span>
            </div>
        </Transition>
    </Teleport>

    <!-- Chat Widget -->
    <div class="chat-widget">
        <!-- Chat Toggle Button (support chat - RED, on top) -->
        <button class="chat-toggle-btn" @click="toggleChat" :class="{ 'is-open': isOpen }">
            <svg v-if="!isOpen" width="24" height="24" fill="currentColor" viewBox="0 0 24 24">
                <path d="M20 15.5c-1.25 0-2.45-.2-3.57-.57a1.02 1.02 0 00-1.02.24l-2.2 2.2a15.045 15.045 0 01-6.59-6.59l2.2-2.21a.96.96 0 00.25-1A11.36 11.36 0 018.5 4c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1 0 9.39 7.61 17 17 17 .55 0 1-.45 1-1v-3.5c0-.55-.45-1-1-1zM19 12h2c0-4.97-4.03-9-9-9v2c3.87 0 7 3.13 7 7zm-4 0h2c0-2.76-2.24-5-5-5v2c1.66 0 3 1.34 3 3z"/>
            </svg>
            <svg v-else width="24" height="24" fill="currentColor" viewBox="0 0 24 24">
                <path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/>
            </svg>
            <span v-if="hasUnread && !isOpen" class="unread-badge">!</span>
        </button>

        <!-- Chat Window -->
        <Transition name="chat-slide">
            <div v-if="isOpen" class="chat-window" ref="chatWindowEl">
                <!-- Header -->
                <div class="chat-header">
                    <div class="chat-header-left">
                        <button v-if="currentConversation" class="back-btn" @click="goBackToList">
                            <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"/>
                            </svg>
                        </button>
                        <div>
                            <h4 class="chat-title">
                                {{ currentConversation ? (currentUser?.role === 'CUSTOMER' ? currentConversation.staffName : currentConversation.customerName) : 'Chat với nhân viên' }}
                            </h4>
                            <span v-if="currentConversation" class="chat-status" :class="{ 'is-online': onlineUsers[currentConversation.staffId] === 'ONLINE' }">
                                {{ typingText || (onlineUsers[currentConversation.staffId] === 'ONLINE' ? '● Trực tuyến' : '○ Ngoại tuyến') }}
                            </span>
                        </div>
                    </div>
                    <div class="chat-header-actions">
                        <button v-if="currentConversation" class="header-btn" @click="handleStartVideoCall" title="Video call">
                            <svg width="18" height="18" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z"/>
                            </svg>
                        </button>
                        <button v-if="!currentConversation && !showStaffList" class="header-btn" @click="showNewChatStaffList" title="Chat mới">
                            <svg width="18" height="18" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"/>
                            </svg>
                        </button>
                    </div>
                </div>

                <!-- Content -->
                <div class="chat-body">
                    <!-- Staff List (when no conversation) -->
                    <div v-if="showStaffList && !currentConversation" class="staff-list">
                        <p class="staff-list-title">Chọn nhân viên để chat:</p>
                        <div v-if="staffList.length === 0" class="empty-state">
                            <p>Hiện không có nhân viên trực tuyến.</p>
                            <button class="retry-btn" @click="refreshStaffList">
                                Thử lại
                            </button>
                        </div>
                        <div v-for="staff in staffList" :key="staff.userId" class="staff-item" @click="startChatWithStaff(staff)">
                            <div class="staff-avatar" :class="{ 'online': staff.status === 'ONLINE' }">
                                {{ staff.name?.charAt(0)?.toUpperCase() || 'S' }}
                            </div>
                            <div class="staff-info">
                                <span class="staff-name">{{ staff.name }}</span>
                                <span class="staff-role">{{ staff.role === 'ADMIN' ? 'Quản trị viên' : 'Nhân viên' }}</span>
                            </div>
                            <span class="online-dot" :class="{ 'online': staff.status === 'ONLINE' }"></span>
                        </div>
                    </div>

                    <!-- Conversation List -->
                    <div v-else-if="!currentConversation" class="conversation-list">
                        <div v-for="conv in conversations" :key="conv.id" class="conv-item" @click="handleSelectConv(conv)">
                            <div class="conv-avatar-wrap">
                                <div class="conv-avatar">
                                    {{ (currentUser?.role === 'CUSTOMER' ? conv.staffName : conv.customerName)?.charAt(0)?.toUpperCase() || 'U' }}
                                </div>
                                <span class="conv-online-dot" :class="{ online: onlineUsers[conv.staffId] === 'ONLINE' }"></span>
                            </div>
                            <div class="conv-info">
                                <span class="conv-name">{{ currentUser?.role === 'CUSTOMER' ? conv.staffName : conv.customerName }}</span>
                                <span class="conv-last-msg">{{ conv.lastMessage || 'Bắt đầu cuộc trò chuyện...' }}</span>
                            </div>
                            <div class="conv-meta">
                                <span class="conv-time">{{ formatTime(conv.lastMessageTime) }}</span>
                                <span v-if="conv.unreadCustomer > 0 && currentUser?.role === 'CUSTOMER'" class="conv-unread">{{ conv.unreadCustomer }}</span>
                                <span v-if="conv.unreadStaff > 0 && currentUser?.role !== 'CUSTOMER'" class="conv-unread">{{ conv.unreadStaff }}</span>
                            </div>
                        </div>
                        <!-- New chat button -->
                        <button class="new-chat-btn" @click="showNewChatStaffList">
                            <svg width="16" height="16" fill="currentColor" viewBox="0 0 24 24"><path d="M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"/></svg>
                            Chat với nhân viên khác
                        </button>
                        <div v-if="conversations.length === 0 && !isLoading" class="empty-state">
                            <p>Chưa có cuộc trò chuyện nào</p>
                            <button class="start-chat-btn" @click="showNewChatStaffList">
                                Bắt đầu chat
                            </button>
                        </div>
                    </div>

                    <!-- Messages -->
                    <div v-else class="chat-messages" ref="chatMessagesEl">
                        <!-- Loading older messages indicator (top) -->
                        <div v-if="messageLoadingMore && !messageHasNewer" class="loading-more-messages">
                            <div class="spinner-small"></div>
                            <span>Đang tải tin nhắn cũ...</span>
                        </div>
                        <div v-if="messageLoading" class="loading-messages">
                            <div class="spinner"></div>
                        </div>
                        <div v-for="msg in messages" :key="msg.id || msg.clientMessageId" :data-msg-id="msg.id || msg.clientMessageId" class="message-wrapper" :class="{ 'own': isMyMessage(msg), 'call-row': msg.type === 'CALL' }">
                            <!-- Call event (centered system message) -->
                            <div v-if="msg.type === 'CALL'" class="call-event-bubble">
                                <span class="call-icon">📞</span>
                                <span class="call-info">{{ formatCallMessage(msg) }}</span>
                                <span class="call-time">{{ formatTime(msg.createdAt) }}</span>
                            </div>

                            <template v-else>
                            <div class="message-bubble" :class="{ 'own': isMyMessage(msg) }">
                                <!-- Image attachment -->
                                <div v-if="msg.type === 'IMAGE' && msg.attachments?.length" class="message-image">
                                    <img v-for="url in msg.attachments" :key="url" :src="url" alt="Image" class="chat-img" />
                                </div>

                                <!-- Video attachment -->
                                <div v-if="msg.type === 'VIDEO' && msg.attachments?.length" class="message-video">
                                    <video v-for="url in msg.attachments" :key="url" :src="url" controls class="chat-video"></video>
                                </div>

                                <!-- Text -->
                                <p class="message-text">{{ msg.content }}</p>

                                <!-- Reactions -->
                                <div v-if="msg.reactions?.length" class="message-reactions">
                                    <span v-for="r in msg.reactions" :key="r.userId" class="reaction-emoji">
                                        {{ REACTION_REVERSE[r.reaction] }}
                                    </span>
                                </div>

                                <!-- Message meta -->
                                <div class="message-meta">
                                    <span class="message-time">{{ formatTime(msg.createdAt) }}</span>
                                    <span v-if="isMyMessage(msg)" class="message-status">
                                        {{ msg.status === 'SEEN' ? '✓✓' : msg.status === 'DELIVERED' ? '✓' : '○' }}
                                    </span>
                                </div>
                            </div>

                            <!-- Reaction button -->
                            <button class="reaction-btn" @click="toggleReactionPicker(msg.id)">😊</button>

                            <!-- Reaction picker -->
                            <div v-if="selectedMessageId === msg.id" class="reaction-picker">
                                <button v-for="emoji in REACTIONS" :key="emoji" class="emoji-btn" @click="handleReaction(msg.id, emoji)">
                                    {{ emoji }}
                                </button>
                            </div>
                            </template>
                        </div>

                        <!-- Typing indicator -->
                        <div v-if="typingText" class="typing-indicator">
                            <div class="typing-dots">
                                <span></span><span></span><span></span>
                            </div>
                            <span class="typing-text">{{ typingText }}</span>
                        </div>
                    </div>
                </div>

                <!-- Input -->
                <div v-if="currentConversation" class="chat-input-area">
                    <input type="file" ref="fileInputEl" class="hidden-file-input" accept="image/*,video/*" @change="handleFileUpload" />
                    <button class="input-btn" @click="triggerFileUpload" title="Gửi file">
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
                        class="chat-textarea"
                    ></textarea>
                    <button class="send-btn" @click="handleSendMessage" :disabled="!messageInput.trim()">
                        <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                            <path d="M2.01 21L23 12 2.01 3 2 10l15 2-15 2z"/>
                        </svg>
                    </button>
                </div>
            </div>
        </Transition>
    </div>
</div>
</template>

<style scoped>
.chat-widget {
    position: fixed;
    bottom: 160px;
    right: 24px;
    z-index: 9999;
    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
}

/* Toggle Button */
.chat-toggle-btn {
    width: 56px;
    height: 56px;
    border-radius: 50%;
    background: linear-gradient(135deg, #e53935 0%, #b71c1c 100%);
    border: none;
    color: white;
    cursor: pointer;
    box-shadow: 0 4px 15px rgba(229, 57, 53, 0.4);
    display: flex;
    align-items: center;
    justify-content: center;
    transition: all 0.3s;
    position: relative;
}

.chat-toggle-btn:hover {
    transform: scale(1.1);
    box-shadow: 0 6px 20px rgba(229, 57, 53, 0.6);
    background: linear-gradient(135deg, #f44336 0%, #c62828 100%);
}

.chat-toggle-btn.is-open {
    background: linear-gradient(135deg, #424242 0%, #212121 100%);
    box-shadow: 0 4px 15px rgba(0, 0, 0, 0.3);
}

.chat-toggle-btn.is-open:hover {
    background: linear-gradient(135deg, #616161 0%, #424242 100%);
}

.unread-badge {
    position: absolute;
    top: -4px;
    right: -4px;
    width: 20px;
    height: 20px;
    background: #ffc107;
    color: #212121;
    font-weight: 700;
    border-radius: 50%;
    font-size: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
    border: 2px solid white;
}

/* Chat Window */
.chat-window {
    position: absolute;
    bottom: 70px;
    right: 0;
    width: 380px;
    height: 520px;
    background: white;
    border-radius: 16px;
    box-shadow: 0 10px 40px rgba(0, 0, 0, 0.15);
    display: flex;
    flex-direction: column;
    overflow: hidden;
}

/* Animations */
.chat-slide-enter-active,
.chat-slide-leave-active {
    transition: all 0.3s ease;
}

.chat-slide-enter-from,
.chat-slide-leave-to {
    opacity: 0;
    transform: translateY(20px) scale(0.95);
}

/* Header */
.chat-header {
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    color: white;
    padding: 16px;
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.chat-header-left {
    display: flex;
    align-items: center;
    gap: 8px;
}

.back-btn {
    background: rgba(255, 255, 255, 0.2);
    border: none;
    color: white;
    border-radius: 50%;
    width: 32px;
    height: 32px;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
}

.chat-title {
    margin: 0;
    font-size: 15px;
    font-weight: 600;
}

.chat-status {
    font-size: 12px;
    opacity: 0.8;
}

.header-btn {
    background: rgba(255, 255, 255, 0.2);
    border: none;
    color: white;
    border-radius: 50%;
    width: 36px;
    height: 36px;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: background 0.2s;
}

.header-btn:hover {
    background: rgba(255, 255, 255, 0.3);
}

/* Body */
.chat-body {
    flex: 1;
    overflow-y: auto;
    background: #f8f9fa;
}

/* Staff List */
.staff-list {
    padding: 16px;
}

.staff-list-title {
    font-size: 14px;
    color: #6b7280;
    margin-bottom: 12px;
}

.staff-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    background: white;
    border-radius: 12px;
    margin-bottom: 8px;
    cursor: pointer;
    transition: all 0.2s;
}

.staff-item:hover {
    background: #f0f0ff;
    transform: translateX(4px);
}

.staff-avatar {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    background: #667eea;
    color: white;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 600;
    font-size: 16px;
}

.staff-avatar.online {
    box-shadow: 0 0 0 3px #22c55e;
}

.staff-info {
    flex: 1;
    display: flex;
    flex-direction: column;
}

.staff-name {
    font-weight: 600;
    font-size: 14px;
    color: #1f2937;
}

.staff-role {
    font-size: 12px;
    color: #9ca3af;
}

.online-dot {
    width: 10px;
    height: 10px;
    border-radius: 50%;
    background: #d1d5db;
}

.online-dot.online {
    background: #22c55e;
}

/* Conversation List */
.conversation-list {
    padding: 8px;
}

.conv-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    border-radius: 12px;
    cursor: pointer;
    transition: background 0.2s;
}

.conv-item:hover {
    background: white;
}

.conv-avatar {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    background: #667eea;
    color: white;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 600;
    flex-shrink: 0;
}

.conv-info {
    flex: 1;
    min-width: 0;
}

.conv-name {
    display: block;
    font-weight: 600;
    font-size: 14px;
    color: #1f2937;
}

.conv-last-msg {
    display: block;
    font-size: 13px;
    color: #9ca3af;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.conv-meta {
    display: flex;
    flex-direction: column;
    align-items: flex-end;
    gap: 4px;
}

.conv-time {
    font-size: 11px;
    color: #9ca3af;
}

.conv-unread {
    background: #667eea;
    color: white;
    font-size: 11px;
    border-radius: 10px;
    padding: 2px 8px;
    font-weight: 600;
}

/* Messages */
.chat-messages {
    padding: 16px;
    flex: 1;
    overflow-y: auto;
    overflow-anchor: none;
    display: flex;
    flex-direction: column;
    gap: 8px;
    height: 100%;
}

.message-wrapper {
    display: flex;
    align-items: flex-end;
    gap: 4px;
    position: relative;
}

.message-wrapper.own {
    flex-direction: row-reverse;
}

/* Call event - centered system message */
.call-row {
    justify-content: center !important;
}

.call-event-bubble {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 6px 14px;
    background: #f0f0f0;
    border-radius: 16px;
    font-size: 12px;
    color: #555;
}

.call-icon {
    font-size: 14px;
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

.message-bubble {
    max-width: 75%;
    padding: 10px 14px;
    border-radius: 18px;
    background: white;
    box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08);
    position: relative;
}

.message-bubble.own {
    background: linear-gradient(135deg, #667eea, #764ba2);
    color: white;
}

.message-text {
    margin: 0;
    font-size: 14px;
    line-height: 1.4;
    word-break: break-word;
}

.message-image .chat-img {
    max-width: 200px;
    border-radius: 12px;
    margin-bottom: 4px;
}

.message-video .chat-video {
    max-width: 200px;
    border-radius: 12px;
    margin-bottom: 4px;
}

.message-meta {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-top: 4px;
}

.message-time {
    font-size: 11px;
    opacity: 0.6;
}

.message-status {
    font-size: 11px;
    opacity: 0.7;
}

.message-reactions {
    display: flex;
    gap: 2px;
    margin-top: 4px;
}

.reaction-emoji {
    font-size: 14px;
}

.reaction-btn {
    background: none;
    border: none;
    font-size: 14px;
    cursor: pointer;
    opacity: 0;
    transition: opacity 0.2s;
    padding: 2px;
}

.message-wrapper:hover .reaction-btn {
    opacity: 0.5;
}

.reaction-btn:hover {
    opacity: 1 !important;
}

.reaction-picker {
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

.emoji-btn {
    background: none;
    border: none;
    font-size: 18px;
    cursor: pointer;
    padding: 4px;
    border-radius: 50%;
    transition: all 0.2s;
}

.emoji-btn:hover {
    transform: scale(1.3);
    background: #f3f4f6;
}

/* Typing Indicator */
.typing-indicator {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 0;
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
    animation: typingBounce 1.4s infinite both;
}

.typing-dots span:nth-child(2) { animation-delay: 0.2s; }
.typing-dots span:nth-child(3) { animation-delay: 0.4s; }

@keyframes typingBounce {
    0%, 80%, 100% { transform: scale(0); }
    40% { transform: scale(1); }
}

.typing-text {
    font-size: 12px;
    color: #9ca3af;
}

/* Input Area */
.chat-input-area {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 12px 16px;
    border-top: 1px solid #e5e7eb;
    background: white;
}

.hidden-file-input {
    display: none;
}

.input-btn {
    background: none;
    border: none;
    color: #9ca3af;
    cursor: pointer;
    padding: 4px;
    border-radius: 50%;
    transition: all 0.2s;
    display: flex;
    align-items: center;
}

.input-btn:hover {
    color: #667eea;
    background: #f0f0ff;
}

.chat-textarea {
    flex: 1;
    border: 1px solid #e5e7eb;
    border-radius: 20px;
    padding: 8px 16px;
    font-size: 14px;
    resize: none;
    outline: none;
    font-family: inherit;
    max-height: 80px;
    line-height: 1.4;
}

.chat-textarea:focus {
    border-color: #667eea;
}

.send-btn {
    background: linear-gradient(135deg, #667eea, #764ba2);
    border: none;
    color: white;
    width: 36px;
    height: 36px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: all 0.2s;
}

.send-btn:hover:not(:disabled) {
    transform: scale(1.1);
}

.send-btn:disabled {
    opacity: 0.5;
    cursor: not-allowed;
}

/* Empty state */
.empty-state {
    text-align: center;
    padding: 40px 20px;
    color: #9ca3af;
}

.start-chat-btn,
.retry-btn {
    margin-top: 12px;
    padding: 8px 24px;
    background: linear-gradient(135deg, #667eea, #764ba2);
    color: white;
    border: none;
    border-radius: 20px;
    cursor: pointer;
    font-size: 14px;
}

/* Loading */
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
    border-top-color: #667eea;
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
}

.spinner {
    width: 24px;
    height: 24px;
    border: 3px solid #e5e7eb;
    border-top-color: #667eea;
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
}

@keyframes spin {
    to { transform: rotate(360deg); }
}

/* Video Call */
.call-notification {
    position: fixed;
    top: 20px;
    right: 20px;
    z-index: 10000;
    background: white;
    border-radius: 16px;
    box-shadow: 0 10px 40px rgba(0, 0, 0, 0.2);
    padding: 16px;
    animation: slideDown 0.3s ease;
}

@keyframes slideDown {
    from { transform: translateY(-20px); opacity: 0; }
    to { transform: translateY(0); opacity: 1; }
}

.call-notification-content {
    display: flex;
    align-items: center;
    gap: 12px;
}

.call-avatar {
    font-size: 32px;
}

.call-title {
    font-weight: 600;
    font-size: 14px;
    margin: 0;
}

.call-name {
    font-size: 13px;
    color: #6b7280;
    margin: 0;
}

.call-actions {
    display: flex;
    gap: 8px;
}

.call-btn {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    border: none;
    color: white;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
}

.call-btn.accept {
    background: #22c55e;
}

.call-btn.reject {
    background: #ef4444;
}

.video-call-overlay {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.9);
    z-index: 10001;
    display: flex;
    align-items: center;
    justify-content: center;
}

.video-call-container {
    width: 90%;
    max-width: 800px;
    height: 80vh;
    position: relative;
}

.video-streams {
    width: 100%;
    height: 100%;
    position: relative;
}

.remote-video {
    width: 100%;
    height: 100%;
    object-fit: cover;
    border-radius: 16px;
    background: #1f2937;
}

.local-video {
    position: absolute;
    bottom: 16px;
    right: 16px;
    width: 150px;
    height: 112px;
    object-fit: cover;
    border-radius: 12px;
    border: 2px solid white;
}

.video-call-controls {
    position: absolute;
    bottom: 40px;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    gap: 20px;
    align-items: center;
    padding: 12px 24px;
    background: rgba(0, 0, 0, 0.45);
    border-radius: 40px;
    backdrop-filter: blur(8px);
}

.vc-btn {
    width: 48px;
    height: 48px;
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
    width: 56px;
    height: 56px;
    background: #e74c3c;
}

.vc-btn.end-call:hover {
    background: #c0392b;
}

/* Responsive */
@media (max-width: 480px) {
    .chat-window {
        width: calc(100vw - 32px);
        height: calc(100vh - 120px);
        bottom: 70px;
        right: -8px;
    }
}

/* Login Toast */
.login-toast {
    position: fixed;
    bottom: 100px;
    right: 24px;
    background: #1f2937;
    color: white;
    padding: 12px 20px;
    border-radius: 12px;
    font-size: 14px;
    z-index: 10002;
    box-shadow: 0 8px 24px rgba(0,0,0,0.25);
}

.busy-toast {
    background: #dc2626;
    bottom: 160px;
}

.toast-fade-enter-active,
.toast-fade-leave-active {
    transition: all 0.3s ease;
}
.toast-fade-enter-from,
.toast-fade-leave-to {
    opacity: 0;
    transform: translateY(10px);
}

/* Conversation avatar with online dot */
.conv-avatar-wrap {
    position: relative;
    flex-shrink: 0;
}

.conv-online-dot {
    position: absolute;
    bottom: 0;
    right: 0;
    width: 12px;
    height: 12px;
    border-radius: 50%;
    background: #d1d5db;
    border: 2px solid white;
}

.conv-online-dot.online {
    background: #22c55e;
}

/* New chat button */
.new-chat-btn {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    width: calc(100% - 16px);
    margin: 8px;
    padding: 10px 16px;
    background: #f0f0ff;
    border: 1px dashed #667eea;
    border-radius: 12px;
    color: #667eea;
    font-size: 13px;
    font-weight: 500;
    cursor: pointer;
    transition: all 0.2s;
}

.new-chat-btn:hover {
    background: #e8e8ff;
}

/* Online status color */
.chat-status.is-online {
    color: #bbf7d0;
}
</style>
