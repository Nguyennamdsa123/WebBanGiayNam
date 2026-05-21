<script setup>
import { ref, watch, onMounted, nextTick } from 'vue';
import { useChat } from '@/composables/useChat';

const {
    currentUser,
    isConnected,
    localStream,
    remoteStream,
    isInCall,
    incomingCall,
    isMicOn,
    isCameraOn,
    showStaffVideoModal,
    loadCurrentUser,
    connect,
    acceptCall,
    rejectCall,
    endCall,
    toggleMic,
    toggleCamera
} = useChat();

const localVideoEl = ref(null);
const remoteVideoEl = ref(null);

// Auto-connect WebSocket on mount if staff/admin is logged in
onMounted(() => {
    loadCurrentUser();
    if (currentUser.value && ['STAFF', 'ADMIN'].includes(currentUser.value.role)) {
        connect();
    }
});

// Wire up video elements when streams change
watch(localStream, (stream) => {
    nextTick(() => {
        if (localVideoEl.value && stream) localVideoEl.value.srcObject = stream;
    });
});

watch(remoteStream, (stream) => {
    nextTick(() => {
        if (remoteVideoEl.value && stream) remoteVideoEl.value.srcObject = stream;
    });
});

// Auto-close video modal when call ends
watch(isInCall, (val) => {
    if (!val) showStaffVideoModal.value = false;
});

const handleAcceptCall = () => {
    showStaffVideoModal.value = true;
    acceptCall();
};

const handleRejectCall = () => {
    rejectCall();
};

const handleEndCall = () => {
    showStaffVideoModal.value = false;
    endCall();
};
</script>

<template>
<div>
    <!-- Incoming Call Notification (Teleported to body, shows on ANY admin page) -->
    <Teleport to="body">
        <div v-if="incomingCall && !isInCall" class="staff-call-notification">
            <div class="staff-call-content">
                <div class="staff-call-avatar">📞</div>
                <div class="staff-call-info">
                    <p class="staff-call-title">Cuộc gọi video đến</p>
                    <p class="staff-call-name">{{ incomingCall.callerName }}</p>
                </div>
                <div class="staff-call-actions">
                    <button class="staff-call-btn accept" @click="handleAcceptCall">
                        <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                            <path d="M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2a1 1 0 011.11-.27c1.12.45 2.33.69 3.48.69a1 1 0 011 1V20a1 1 0 01-1 1A17 17 0 013 4a1 1 0 011-1h3.5a1 1 0 011 1c0 1.15.24 2.36.69 3.48a1 1 0 01-.27 1.11l-2.2 2.2z"/>
                        </svg>
                    </button>
                    <button class="staff-call-btn reject" @click="handleRejectCall">
                        <svg width="20" height="20" fill="currentColor" viewBox="0 0 24 24">
                            <path d="M12 9.5L7.5 5 6 6.5l4.5 4.5L6 15.5 7.5 17l4.5-4.5 4.5 4.5 1.5-1.5-4.5-4.5L18 6.5 16.5 5z"/>
                        </svg>
                    </button>
                </div>
            </div>
        </div>
    </Teleport>

    <!-- Video Call Modal (Teleported to body) -->
    <Teleport to="body">
        <div v-if="showStaffVideoModal" class="staff-video-overlay">
            <div class="staff-video-container">
                <div class="staff-video-streams">
                    <video ref="remoteVideoEl" autoplay playsinline class="staff-remote-video"></video>
                    <video ref="localVideoEl" autoplay playsinline muted class="staff-local-video"></video>
                </div>
                <div class="staff-video-controls">
                    <button class="staff-vc-btn" :class="{ off: !isMicOn }" @click="toggleMic" :title="isMicOn ? 'Tắt mic' : 'Bật mic'">
                        <svg v-if="isMicOn" width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M12 14a3 3 0 003-3V5a3 3 0 10-6 0v6a3 3 0 003 3zm5-3a5 5 0 01-10 0H5a7 7 0 0014 0h-2zm-5 9a7 7 0 007-7h-2a5 5 0 01-10 0H5a7 7 0 007 7zm0 2v-2"/></svg>
                        <svg v-else width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M19 11h-1.7c0 .74-.16 1.43-.43 2.05l1.23 1.23A6.94 6.94 0 0019 11zM14.98 11.17L3.27 2.44 2 3.71l4.01 4.01V11a4 4 0 004 4c.38 0 .74-.06 1.08-.17l1.42 1.42A5.91 5.91 0 0110 17v3h4v-3c0-.68-.12-1.33-.34-1.93L19.73 21 21 19.73l-6.02-8.56z"/></svg>
                    </button>
                    <button class="staff-vc-btn" :class="{ off: !isCameraOn }" @click="toggleCamera" :title="isCameraOn ? 'Tắt camera' : 'Bật camera'">
                        <svg v-if="isCameraOn" width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M17 10.5V7a1 1 0 00-1-1H4a1 1 0 00-1 1v10a1 1 0 001 1h12a1 1 0 001-1v-3.5l4 4v-11l-4 4z"/></svg>
                        <svg v-else width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M21 6.5l-4 4V7a1 1 0 00-1-1H9.82L21 17.18V6.5zM3.27 2L2 3.27 4.73 6H4a1 1 0 00-1 1v10a1 1 0 001 1h12c.21 0 .39-.08.54-.18L19.73 21 21 19.73 3.27 2z"/></svg>
                    </button>
                    <button class="staff-vc-btn end-call" @click="handleEndCall" title="Kết thúc cuộc gọi">
                        <svg width="24" height="24" fill="currentColor" viewBox="0 0 24 24"><path d="M12 9c-1.6 0-3.15.25-4.6.72v3.1c0 .39-.23.74-.56.9-.98.49-1.87 1.12-2.66 1.85-.18.18-.43.28-.7.28-.28 0-.53-.11-.71-.29L.29 13.08a.956.956 0 010-1.36C3.36 8.68 7.37 7 12 7s8.64 1.68 11.71 4.72c.18.18.29.43.29.71 0 .28-.11.53-.29.71l-2.48 2.48a.981.981 0 01-.71.29c-.27 0-.52-.11-.7-.28-.79-.74-1.69-1.36-2.67-1.85a1 1 0 01-.56-.9v-3.1C15.15 9.25 13.6 9 12 9z"/></svg>
                    </button>
                </div>
            </div>
        </div>
    </Teleport>
</div>
</template>

<style scoped>
/* Incoming Call Notification - fixed top-right */
.staff-call-notification {
    position: fixed;
    top: 24px;
    right: 24px;
    z-index: 100000;
    animation: slideInRight 0.3s ease-out;
}

@keyframes slideInRight {
    from { transform: translateX(100%); opacity: 0; }
    to { transform: translateX(0); opacity: 1; }
}

.staff-call-content {
    display: flex;
    align-items: center;
    gap: 14px;
    background: linear-gradient(135deg, #1e293b, #334155);
    color: white;
    padding: 16px 20px;
    border-radius: 16px;
    box-shadow: 0 8px 30px rgba(0, 0, 0, 0.3);
    min-width: 320px;
}

.staff-call-avatar {
    width: 48px;
    height: 48px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.15);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24px;
    animation: pulse 1.5s ease-in-out infinite;
}

@keyframes pulse {
    0%, 100% { transform: scale(1); }
    50% { transform: scale(1.1); }
}

.staff-call-info {
    flex: 1;
}

.staff-call-title {
    margin: 0;
    font-size: 12px;
    color: #94a3b8;
    text-transform: uppercase;
    letter-spacing: 0.5px;
}

.staff-call-name {
    margin: 2px 0 0;
    font-size: 16px;
    font-weight: 600;
}

.staff-call-actions {
    display: flex;
    gap: 10px;
}

.staff-call-btn {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    border: none;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: transform 0.15s;
}

.staff-call-btn:hover { transform: scale(1.1); }

.staff-call-btn.accept {
    background: #22c55e;
    color: white;
}

.staff-call-btn.reject {
    background: #ef4444;
    color: white;
}

/* Video Call Overlay */
.staff-video-overlay {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.92);
    z-index: 100001;
    display: flex;
    align-items: center;
    justify-content: center;
}

.staff-video-container {
    width: 90%;
    max-width: 900px;
    position: relative;
}

.staff-video-streams {
    position: relative;
    width: 100%;
    aspect-ratio: 16/9;
    background: #111;
    border-radius: 16px;
    overflow: hidden;
}

.staff-remote-video {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.staff-local-video {
    position: absolute;
    bottom: 12px;
    right: 12px;
    width: 180px;
    height: 135px;
    border-radius: 10px;
    border: 2px solid #fff;
    object-fit: cover;
    z-index: 2;
}

.staff-video-controls {
    display: flex;
    justify-content: center;
    gap: 16px;
    margin-top: 20px;
}

.staff-vc-btn {
    width: 52px;
    height: 52px;
    border-radius: 50%;
    border: none;
    background: rgba(255, 255, 255, 0.15);
    color: white;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: all 0.2s;
}

.staff-vc-btn:hover { background: rgba(255, 255, 255, 0.25); }
.staff-vc-btn.off { background: #ef4444; }
.staff-vc-btn.end-call { background: #ef4444; width: 60px; height: 60px; }
.staff-vc-btn.end-call:hover { background: #dc2626; }
</style>
