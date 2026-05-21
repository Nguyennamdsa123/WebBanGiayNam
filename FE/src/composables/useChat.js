// composables/useChat.js
import { ref, computed, onUnmounted } from 'vue';
import axios from 'axios';

const API_BASE = 'http://localhost:8080';
const WS_URL = `${API_BASE}/ws/chat`;

// Shared state across components
const stompClient = ref(null);
const isConnected = ref(false);
const conversations = ref([]);
const currentConversation = ref(null);
const messages = ref([]);
const typingUsers = ref({});
const onlineUsers = ref({});
const unreadCounts = ref({});
const notifications = ref([]);
const incomingCall = ref(null);

// Video call state
const localStream = ref(null);
const remoteStream = ref(null);
const peerConnection = ref(null);
const isInCall = ref(false);
const isMicOn = ref(true);
const isCameraOn = ref(true);
const callStartTime = ref(null);
const callRemoteUserId = ref(null);
const showStaffVideoModal = ref(false);
const busyMessage = ref(null);

// Audio context for notification sounds
let notifAudioCtx = null;
let ringtoneInterval = null;
let ringtoneCtx = null;
let isRinging = false;

export function useChat() {
    const currentUser = ref(null);
    const isLoading = ref(false);
    const messageLoading = ref(false);

    // Get current user from localStorage
    const loadCurrentUser = () => {
        const userInfo = localStorage.getItem('user_info');
        if (userInfo) {
            try {
                const parsed = JSON.parse(userInfo);
                currentUser.value = {
                    id: parsed.id,
                    email: parsed.email,
                    name: parsed.ten || parsed.hoTen || parsed.email?.split('@')[0] || 'User',
                    role: mapRole(parsed.vaiTro)
                };
            } catch (e) {
                console.error('Failed to parse user info:', e);
            }
        }
        return currentUser.value;
    };

    const mapRole = (vaiTro) => {
        switch (vaiTro) {
            case 'ADMIN': return 'ADMIN';
            case 'NHANVIEN': return 'STAFF';
            case 'USER': return 'CUSTOMER';
            default: return 'CUSTOMER';
        }
    };

    // ==================== AUDIO NOTIFICATIONS ====================

    const playNotifSound = () => {
        try {
            const ctx = new (window.AudioContext || window.webkitAudioContext)();
            const osc = ctx.createOscillator();
            const gain = ctx.createGain();
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.frequency.value = 880;
            osc.type = 'sine';
            gain.gain.value = 0.15;
            osc.start();
            gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.3);
            osc.stop(ctx.currentTime + 0.3);
        } catch (e) { /* ignore if audio not available */ }
    };

    const startRingtone = () => {
        stopRingtone();
        isRinging = true;
        const playRing = () => {
            // Guard: do NOT play if ringing was stopped
            if (!isRinging) return;
            try {
                // Close previous context if still open
                if (ringtoneCtx && ringtoneCtx.state !== 'closed') {
                    try { ringtoneCtx.close(); } catch (_) {}
                }
                ringtoneCtx = new (window.AudioContext || window.webkitAudioContext)();
                const osc1 = ringtoneCtx.createOscillator();
                const osc2 = ringtoneCtx.createOscillator();
                const gain = ringtoneCtx.createGain();
                osc1.connect(gain);
                osc2.connect(gain);
                gain.connect(ringtoneCtx.destination);
                osc1.frequency.value = 440;
                osc2.frequency.value = 480;
                osc1.type = 'sine';
                osc2.type = 'sine';
                gain.gain.value = 0.2;
                osc1.start();
                osc2.start();
                gain.gain.exponentialRampToValueAtTime(0.001, ringtoneCtx.currentTime + 0.8);
                osc1.stop(ringtoneCtx.currentTime + 0.8);
                osc2.stop(ringtoneCtx.currentTime + 0.8);
            } catch (e) { /* ignore */ }
        };
        playRing();
        ringtoneInterval = setInterval(playRing, 2000);
    };

    const stopRingtone = () => {
        // Set flag FIRST to prevent any in-flight interval callback from playing
        isRinging = false;
        if (ringtoneInterval) {
            clearInterval(ringtoneInterval);
            ringtoneInterval = null;
        }
        // Immediately close any playing audio context
        if (ringtoneCtx) {
            try {
                if (ringtoneCtx.state !== 'closed') {
                    ringtoneCtx.close();
                }
            } catch (_) {}
            ringtoneCtx = null;
        }
    };

    // ==================== WEBSOCKET CONNECTION ====================

    const subscriptions = {};
    let ws = null;
    let heartbeatInterval = null;
    let messageCounter = 0;

    // Reconnect state
    let reconnectAttempt = 0;
    let reconnectTimer = null;
    const MAX_RECONNECT_ATTEMPTS = 15;
    const RECONNECT_BASE_DELAY = 1000;   // 1s
    const RECONNECT_MAX_DELAY = 30000;   // 30s cap
    const isReconnecting = ref(false);
    const reconnectCountdown = ref(0);
    let countdownInterval = null;

    const getReconnectDelay = () => {
        // Exponential backoff: 1s, 2s, 4s, 8s, 16s, 30s (capped) + random jitter 0-1s
        const delay = Math.min(RECONNECT_BASE_DELAY * Math.pow(2, reconnectAttempt), RECONNECT_MAX_DELAY);
        const jitter = Math.random() * 1000;
        return delay + jitter;
    };

    const clearReconnectState = () => {
        reconnectAttempt = 0;
        isReconnecting.value = false;
        reconnectCountdown.value = 0;
        if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null; }
        if (countdownInterval) { clearInterval(countdownInterval); countdownInterval = null; }
    };

    const stompSend = (destination, headers = {}, body = '') => {
        if (!ws || ws.readyState !== WebSocket.OPEN) return;
        let frame = 'SEND\ndestination:' + destination + '\ncontent-type:application/json\n';
        for (const [k, v] of Object.entries(headers)) {
            frame += k + ':' + v + '\n';
        }
        frame += '\n' + body + '\0';
        ws.send(frame);
    };

    const stompSubscribe = (destination, callback) => {
        const id = 'sub-' + (messageCounter++);
        if (ws && ws.readyState === WebSocket.OPEN) {
            ws.send('SUBSCRIBE\nid:' + id + '\ndestination:' + destination + '\n\n\0');
        }
        subscriptions[id] = { destination, callback };
        return {
            id,
            unsubscribe: () => {
                if (ws && ws.readyState === WebSocket.OPEN) {
                    ws.send('UNSUBSCRIBE\nid:' + id + '\n\n\0');
                }
                delete subscriptions[id];
            }
        };
    };

    const parseStompFrame = (data) => {
        const nullIdx = data.indexOf('\0');
        const raw = nullIdx >= 0 ? data.substring(0, nullIdx) : data;
        const firstLF = raw.indexOf('\n');
        if (firstLF < 0) return { command: raw.trim(), headers: {}, body: '' };
        const command = raw.substring(0, firstLF).trim();
        const rest = raw.substring(firstLF + 1);
        const blankLine = rest.indexOf('\n\n');
        let headerPart = '';
        let body = '';
        if (blankLine >= 0) {
            headerPart = rest.substring(0, blankLine);
            body = rest.substring(blankLine + 2);
        } else {
            headerPart = rest;
        }
        const headers = {};
        headerPart.split('\n').forEach(line => {
            const idx = line.indexOf(':');
            if (idx > 0) headers[line.substring(0, idx).trim()] = line.substring(idx + 1).trim();
        });
        return { command, headers, body };
    };

    const connect = () => {
        if (isConnected.value || !currentUser.value) return;

        // Use SockJS-compatible URL for plain WebSocket
        const sockjsUrl = WS_URL + '/websocket';
        ws = new WebSocket(sockjsUrl);

        ws.onopen = () => {
            // Send STOMP CONNECT frame
            ws.send('CONNECT\naccept-version:1.1,1.2\nheart-beat:10000,10000\n\n\0');
        };

        ws.onmessage = (event) => {
            const data = typeof event.data === 'string' ? event.data : '';
            if (!data || data === '\n') return; // heartbeat

            const frame = parseStompFrame(data);

            switch (frame.command) {
                case 'CONNECTED':
                    stompClient.value = { send: stompSend, subscribe: stompSubscribe, disconnect: () => ws?.close() };
                    isConnected.value = true;
                    clearReconnectState();
                    console.log('✅ WebSocket STOMP connected');

                    // Start heartbeat
                    heartbeatInterval = setInterval(() => {
                        if (ws && ws.readyState === WebSocket.OPEN) ws.send('\n');
                    }, 10000);

                    // Notify server about connection
                    stompSend('/app/chat.connect', {}, JSON.stringify({
                        userId: currentUser.value.id,
                        role: currentUser.value.role,
                        name: currentUser.value.name,
                        email: currentUser.value.email
                    }));

                    // Subscribe to notifications
                    stompSubscribe(`/queue/notifications/${currentUser.value.id}`, (message) => {
                        handleNotification(JSON.parse(message.body));
                    });

                    // Subscribe to online status updates
                    stompSubscribe('/topic/online-status', (message) => {
                        const data = JSON.parse(message.body);
                        onlineUsers.value[data.userId] = data.status;
                    });

                    // Subscribe to video call events
                    stompSubscribe(`/queue/video-call/${currentUser.value.id}`, (message) => {
                        handleVideoCallEvent(JSON.parse(message.body));
                    });

                    // Register chat user via REST
                    registerChatUser();

                    // Re-subscribe to active conversation after reconnect
                    resubscribeActiveConversation();

                    // Flush offline message queue
                    flushOfflineQueue();
                    break;

                case 'MESSAGE': {
                    const subId = frame.headers['subscription'];
                    const sub = subscriptions[subId];
                    if (sub && sub.callback) {
                        sub.callback({ body: frame.body });
                    }
                    break;
                }

                case 'ERROR':
                    console.error('❌ STOMP error:', frame.body);
                    break;
            }
        };

        ws.onclose = () => {
            isConnected.value = false;
            stompClient.value = null;
            clearInterval(heartbeatInterval);
            console.log('🔌 WebSocket closed');

            // Auto-reconnect with exponential backoff + jitter
            if (currentUser.value && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                isReconnecting.value = true;
                const delay = getReconnectDelay();
                const delaySec = Math.ceil(delay / 1000);
                reconnectCountdown.value = delaySec;
                console.log(`🔄 Reconnecting in ${delaySec}s (attempt ${reconnectAttempt + 1}/${MAX_RECONNECT_ATTEMPTS})`);

                // Countdown timer for UI feedback
                if (countdownInterval) clearInterval(countdownInterval);
                countdownInterval = setInterval(() => {
                    reconnectCountdown.value = Math.max(0, reconnectCountdown.value - 1);
                }, 1000);

                reconnectTimer = setTimeout(() => {
                    if (countdownInterval) { clearInterval(countdownInterval); countdownInterval = null; }
                    reconnectAttempt++;
                    if (!isConnected.value && currentUser.value) connect();
                }, delay);
            } else if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) {
                console.error('❌ Max reconnect attempts reached. Please refresh the page.');
                isReconnecting.value = false;
            }
        };

        ws.onerror = (err) => {
            console.error('❌ WebSocket error:', err);
        };
    };

    const disconnect = () => {
        clearReconnectState();
        if (ws) {
            if (ws.readyState === WebSocket.OPEN && currentUser.value) {
                stompSend('/app/chat.disconnect', {}, JSON.stringify({
                    userId: currentUser.value.id
                }));
                ws.send('DISCONNECT\n\n\0');
            }
            ws.close();
            ws = null;
            stompClient.value = null;
            isConnected.value = false;
            clearInterval(heartbeatInterval);
            console.log('🔌 WebSocket disconnected');
        }
    };

    // Re-subscribe to active conversation after reconnect
    const resubscribeActiveConversation = async () => {
        const conv = currentConversation.value;
        if (!conv || !stompClient.value || !isConnected.value) return;

        console.log('🔄 Re-subscribing to active conversation:', conv.id);

        // Clean up stale subscription refs (they died with the old WS)
        conv._subscription = null;
        conv._typingSub = null;
        conv._seenSub = null;
        conv._reactionSub = null;

        // Re-subscribe by re-selecting the same conversation
        await selectConversation(conv);
    };

    // Manual reconnect (for UI "retry" button)
    const manualReconnect = () => {
        clearReconnectState();
        connect();
    };

    const registerChatUser = async () => {
        try {
            await axios.post(`${API_BASE}/api/chat/user/register`, null, {
                params: {
                    userId: currentUser.value.id,
                    role: currentUser.value.role,
                    name: currentUser.value.name,
                    email: currentUser.value.email
                }
            });
        } catch (e) {
            console.error('Failed to register chat user:', e);
        }
    };

    // ==================== CONVERSATIONS ====================

    const conversationPage = ref(0);
    const conversationHasMore = ref(true);
    const CONV_PAGE_SIZE = 20;

    const parseConversationLastMessage = (c) => {
        if (c.lastMessage) {
            try {
                const parsed = JSON.parse(c.lastMessage);
                if (parsed.callStatus) {
                    c.lastMessage = parsed.callStatus === 'COMPLETED' ? '📞 Cuộc gọi video'
                        : parsed.callStatus === 'MISSED' ? '📞 Cuộc gọi nhỡ'
                        : '📞 Cuộc gọi bị từ chối';
                }
            } catch {}
        }
        return c;
    };

    const loadConversations = async () => {
        if (!currentUser.value) return;
        isLoading.value = true;
        conversationPage.value = 0;
        conversationHasMore.value = true;
        try {
            const res = await axios.get(`${API_BASE}/api/chat/conversations/paged`, {
                params: {
                    userId: currentUser.value.id,
                    role: currentUser.value.role,
                    page: 0,
                    size: CONV_PAGE_SIZE
                }
            });
            const pageData = res.data;
            conversations.value = (pageData.content || []).map(parseConversationLastMessage);
            conversationHasMore.value = !pageData.last;
        } catch (e) {
            // Fallback to non-paged endpoint
            try {
                const res = await axios.get(`${API_BASE}/api/chat/conversations`, {
                    params: {
                        userId: currentUser.value.id,
                        role: currentUser.value.role
                    }
                });
                conversations.value = res.data.map(parseConversationLastMessage);
                conversationHasMore.value = false;
            } catch (e2) {
                console.error('Failed to load conversations:', e2);
            }
        } finally {
            isLoading.value = false;
        }
    };

    const loadMoreConversations = async () => {
        if (!currentUser.value || !conversationHasMore.value || isLoading.value) return;
        const nextPage = conversationPage.value + 1;
        try {
            const res = await axios.get(`${API_BASE}/api/chat/conversations/paged`, {
                params: {
                    userId: currentUser.value.id,
                    role: currentUser.value.role,
                    page: nextPage,
                    size: CONV_PAGE_SIZE
                }
            });
            const pageData = res.data;
            const newConvs = (pageData.content || []).map(parseConversationLastMessage);
            // Avoid duplicates
            const existingIds = new Set(conversations.value.map(c => c.id));
            for (const c of newConvs) {
                if (!existingIds.has(c.id)) {
                    conversations.value.push(c);
                }
            }
            conversationPage.value = nextPage;
            conversationHasMore.value = !pageData.last;
        } catch (e) {
            console.error('Failed to load more conversations:', e);
        }
    };

    const createConversation = async (staffId, staffName) => {
        if (!currentUser.value) return null;
        try {
            const res = await axios.post(`${API_BASE}/api/chat/conversation/create`, {
                customerId: currentUser.value.id,
                staffId: staffId,
                customerName: currentUser.value.name,
                staffName: staffName
            });
            const conv = res.data;

            // Add to list if not exists
            if (!conversations.value.find(c => c.id === conv.id)) {
                conversations.value.unshift(conv);
            }

            return conv;
        } catch (e) {
            console.error('Failed to create conversation:', e);
            return null;
        }
    };

    const selectConversation = async (conversation) => {
        // Save old conversation ref BEFORE overwriting, so we unsubscribe correctly
        const oldConv = currentConversation.value;
        currentConversation.value = conversation;
        messages.value = [];
        typingUsers.value = {};

        // Subscribe to conversation topic
        if (stompClient.value && isConnected.value) {
            // Unsubscribe from previous conversation
            if (oldConv?._subscription) {
                oldConv._subscription.unsubscribe();
            }
            if (oldConv?._typingSub) {
                oldConv._typingSub.unsubscribe();
            }
            if (oldConv?._seenSub) {
                oldConv._seenSub.unsubscribe();
            }
            if (oldConv?._reactionSub) {
                oldConv._reactionSub.unsubscribe();
            }

            // Subscribe to new conversation
            conversation._subscription = stompClient.value.subscribe(
                `/topic/conversation/${conversation.id}`,
                (message) => {
                    const msg = JSON.parse(message.body);
                    // Deduplicate: skip if server id or clientMessageId already exists
                    if (msg.id && messages.value.some(m => m.id === msg.id)) return;

                    // Check if this is the server response for an optimistic message
                    if (msg.clientMessageId) {
                        const optimisticIdx = messages.value.findIndex(
                            m => m.clientMessageId === msg.clientMessageId && !m.id
                        );
                        if (optimisticIdx !== -1) {
                            // Replace optimistic message with server-confirmed one
                            messages.value.splice(optimisticIdx, 1, msg);
                            pendingMessageIds.delete(msg.clientMessageId);
                            // Clear the 15s timeout since server confirmed
                            const pending = pendingTimeouts.get(msg.clientMessageId);
                            if (pending) {
                                clearTimeout(pending.timeoutId);
                                pendingTimeouts.delete(msg.clientMessageId);
                            }
                            // Signal FIFO queue to send next message
                            onSendConfirmed(msg.clientMessageId);
                            return;
                        }
                        // Also check if clientMessageId already has a confirmed message
                        if (messages.value.some(m => m.clientMessageId === msg.clientMessageId && m.id)) return;
                    }

                    // If window has shifted away from newest (bottomPage > 0),
                    // don't push real-time messages — they'll load when scrolling back
                    if (bottomPage > 0) return;

                    messages.value.push(msg);

                    // Auto mark as seen if incoming message (not mine)
                    if (msg.senderId !== currentUser.value?.id) {
                        markAsSeen(conversation.id);
                    }

                    // Update conversation last message
                    const conv = conversations.value.find(c => c.id === conversation.id);
                    if (conv) {
                        let preview = msg.content;
                        if (msg.type === 'CALL') {
                            try {
                                const parsed = JSON.parse(msg.content);
                                preview = parsed.callStatus === 'COMPLETED' ? '📞 Cuộc gọi video'
                                    : parsed.callStatus === 'MISSED' ? '📞 Cuộc gọi nhỡ'
                                    : '📞 Cuộc gọi bị từ chối';
                            } catch {}
                        }
                        conv.lastMessage = preview;
                        conv.lastMessageTime = msg.createdAt;
                    }
                }
            );

            conversation._typingSub = stompClient.value.subscribe(
                `/topic/conversation/${conversation.id}/typing`,
                (message) => {
                    const event = JSON.parse(message.body);
                    if (event.userId !== currentUser.value.id) {
                        if (event.typing) {
                            typingUsers.value[event.userId] = event.userName;
                        } else {
                            delete typingUsers.value[event.userId];
                        }
                    }
                }
            );

            conversation._seenSub = stompClient.value.subscribe(
                `/topic/conversation/${conversation.id}/seen`,
                (message) => {
                    const data = JSON.parse(message.body);
                    // The person who marked as seen is data.userId
                    // Update MY sent messages (where I am the sender) to SEEN
                    if (data.userId !== currentUser.value?.id) {
                        messages.value.forEach(msg => {
                            if (msg.senderId === currentUser.value?.id && msg.status !== 'SEEN') {
                                msg.status = 'SEEN';
                            }
                        });
                    }
                }
            );

            conversation._reactionSub = stompClient.value.subscribe(
                `/topic/conversation/${conversation.id}/reaction`,
                (message) => {
                    const data = JSON.parse(message.body);
                    const msg = messages.value.find(m => m.id === data.messageId);
                    if (msg) {
                        const oldReactions = msg.reactions ? [...msg.reactions] : [];
                        msg.reactions = data.reactions;
                        
                        // Show notification for new reactions on my messages
                        if (msg.senderId === currentUser.value?.id && data.reactions.length > oldReactions.length) {
                            const newReaction = data.reactions.find(r => !oldReactions.some(o => o.userId === r.userId && o.reaction === r.reaction));
                            if (newReaction) {
                                const emoji = REACTION_EMOJI_MAP[newReaction.reaction] || '😊';
                                playNotifSound();
                                showBrowserNotification({ content: `${emoji} Có người bày tỏ cảm xúc về tin nhắn của bạn` });
                            }
                        }
                    }
                }
            );
        }

        // Load messages
        await loadMessages(conversation.id);

        // Mark as seen and reset unread count locally
        markAsSeen(conversation.id);
        if (currentUser.value?.role === 'CUSTOMER') {
            conversation.unreadCustomer = 0;
        } else {
            conversation.unreadStaff = 0;
        }
    };

    // ==================== MESSAGES ====================

    // ==================== SLIDING WINDOW MESSAGE PAGINATION ====================
    // Only keep ~WINDOW_SIZE messages in memory. When scrolling up, load older
    // and trim newer from bottom. When scrolling down past trimmed area,
    // reload newer and trim older from top.

    const WINDOW_SIZE = 100;       // Max messages kept in memory
    const PAGE_SIZE = 50;

    const messageLoadingMore = ref(false);
    const messageHasOlder = ref(true);   // Can load older (scroll up)
    const messageHasNewer = ref(false);  // Can load newer (scroll down) — true when we trimmed bottom

    let topPage = 0;    // Oldest page currently in memory (higher page = older data)
    let bottomPage = 0; // Newest page currently in memory (page 0 = newest)

    const loadMessages = async (conversationId, page = 0) => {
        messageLoading.value = true;
        topPage = 0;
        bottomPage = 0;
        messageHasOlder.value = true;
        messageHasNewer.value = false;
        try {
            const res = await axios.get(`${API_BASE}/api/chat/messages`, {
                params: { conversationId, page: 0, size: PAGE_SIZE }
            });
            const pageData = res.data;
            const data = pageData.content || [];
            messages.value = data.reverse();
            messageHasOlder.value = !pageData.last;
        } catch (e) {
            console.error('Failed to load messages:', e);
        } finally {
            messageLoading.value = false;
        }
    };

    // Scroll UP → load older messages, trim newer if over window
    const loadOlderMessages = async () => {
        if (!currentConversation.value || !messageHasOlder.value || messageLoadingMore.value) return;
        messageLoadingMore.value = true;
        const nextPage = topPage + 1;
        try {
            const res = await axios.get(`${API_BASE}/api/chat/messages`, {
                params: {
                    conversationId: currentConversation.value.id,
                    page: nextPage,
                    size: PAGE_SIZE
                }
            });
            const pageData = res.data;
            const olderMessages = (pageData.content || []).reverse();
            const existingIds = new Set(messages.value.map(m => m.id).filter(Boolean));
            const deduped = olderMessages.filter(m => !existingIds.has(m.id));

            messages.value.unshift(...deduped);
            topPage = nextPage;
            messageHasOlder.value = !pageData.last;

            // Trim from bottom (newest) if over window size
            if (messages.value.length > WINDOW_SIZE) {
                const excess = messages.value.length - WINDOW_SIZE;
                messages.value.splice(messages.value.length - excess, excess);
                bottomPage++;
                messageHasNewer.value = true;
            }
        } catch (e) {
            console.error('Failed to load older messages:', e);
        } finally {
            messageLoadingMore.value = false;
        }
    };

    // Scroll DOWN → load newer messages, trim older if over window
    const loadNewerMessages = async () => {
        if (!currentConversation.value || !messageHasNewer.value || messageLoadingMore.value) return;
        if (bottomPage <= 0) {
            messageHasNewer.value = false;
            return;
        }
        messageLoadingMore.value = true;
        const prevPage = bottomPage - 1;
        try {
            const res = await axios.get(`${API_BASE}/api/chat/messages`, {
                params: {
                    conversationId: currentConversation.value.id,
                    page: prevPage,
                    size: PAGE_SIZE
                }
            });
            const pageData = res.data;
            const newerMessages = (pageData.content || []).reverse();
            const existingIds = new Set(messages.value.map(m => m.id).filter(Boolean));
            const deduped = newerMessages.filter(m => !existingIds.has(m.id));

            messages.value.push(...deduped);
            bottomPage = prevPage;
            if (bottomPage <= 0) {
                messageHasNewer.value = false;
            }

            // Trim from top (oldest) if over window size
            if (messages.value.length > WINDOW_SIZE) {
                const excess = messages.value.length - WINDOW_SIZE;
                messages.value.splice(0, excess);
                topPage--;
                messageHasOlder.value = true;
            }
        } catch (e) {
            console.error('Failed to load newer messages:', e);
        } finally {
            messageLoadingMore.value = false;
        }
    };

    // Track pending clientMessageIds to prevent double-send
    const pendingMessageIds = new Set();
    // Track timeout IDs so we can cancel them for rate-limited messages
    const pendingTimeouts = new Map(); // clientMessageId -> timeoutId

    // ==================== SERIALIZED SEND QUEUE (FIFO) ====================
    // Sends messages one at a time via WS to guarantee server processes them in order.
    // Next message is only sent after the previous one is confirmed by server echo-back.
    const FE_SEND_LIMIT = 8;       // Stay below server's 10/10s
    const FE_SEND_WINDOW = 10000;  // 10 seconds
    const recentSendTimestamps = [];
    const sendQueue = [];           // { payload, clientMessageId } — FIFO order
    let sendInFlight = null;        // clientMessageId of message currently awaiting ACK
    let sendSafetyTimer = null;     // Safety timeout if ACK never arrives
    let throttlePauseTimer = null;  // Timer for resuming after rate limit pause

    const canSendNow = () => {
        const now = Date.now();
        while (recentSendTimestamps.length && recentSendTimestamps[0] < now - FE_SEND_WINDOW) {
            recentSendTimestamps.shift();
        }
        return recentSendTimestamps.length < FE_SEND_LIMIT;
    };

    // Internal: actually fire one WS send
    const doSendViaWS = (payload, clientMessageId) => {
        pendingMessageIds.add(clientMessageId);
        recentSendTimestamps.push(Date.now());
        stompClient.value.send('/app/chat.sendMessage', {}, JSON.stringify(payload));

        const timeoutId = setTimeout(() => {
            pendingMessageIds.delete(clientMessageId);
            pendingTimeouts.delete(clientMessageId);
            const msg = messages.value.find(m => m.clientMessageId === clientMessageId && !m.id);
            if (msg && msg.status !== 'RATE_LIMITED') {
                msg.status = 'FAILED';
                addToOfflineQueue(payload);
            }
        }, 15000);
        pendingTimeouts.set(clientMessageId, { timeoutId, payload });
    };

    // Process next item in FIFO queue
    const processNextInQueue = () => {
        if (sendSafetyTimer) { clearTimeout(sendSafetyTimer); sendSafetyTimer = null; }
        sendInFlight = null;

        if (!sendQueue.length) return;
        if (!stompClient.value || !isConnected.value) return;

        // Rate limit check: if over limit, pause and retry later
        if (!canSendNow()) {
            if (!throttlePauseTimer) {
                throttlePauseTimer = setTimeout(() => {
                    throttlePauseTimer = null;
                    processNextInQueue();
                }, 1500);
            }
            return;
        }

        const item = sendQueue.shift();
        const msg = messages.value.find(m => m.clientMessageId === item.clientMessageId && !m.id);
        if (msg) msg.status = 'SENDING';

        sendInFlight = item.clientMessageId;
        doSendViaWS(item.payload, item.clientMessageId);

        // Safety: if no ACK within 3s, move on to next anyway
        sendSafetyTimer = setTimeout(() => {
            if (sendInFlight === item.clientMessageId) {
                processNextInQueue();
            }
        }, 3000);
    };

    // Called when server echoes back a confirmed message
    const onSendConfirmed = (clientMessageId) => {
        if (sendInFlight === clientMessageId) {
            processNextInQueue();
        }
    };

    // Enqueue a message to send (replaces direct doSendViaWS calls)
    const enqueueSend = (payload, clientMessageId) => {
        sendQueue.push({ payload, clientMessageId });
        // Start processing if nothing is in flight
        if (!sendInFlight) {
            processNextInQueue();
        }
    };

    // ==================== RATE LIMIT RETRY QUEUE ====================
    // Monotonic timestamp: guarantees strictly increasing values even in rapid-fire
    let lastClientTimestamp = 0;
    const getMonotonicTimestamp = () => {
        const now = Date.now();
        lastClientTimestamp = Math.max(now, lastClientTimestamp + 1);
        return lastClientTimestamp;
    };

    const rateLimitRetryQueue = [];
    let rateLimitRetryTimer = null;

    const processRateLimitRetryQueue = () => {
        rateLimitRetryTimer = null;
        if (!rateLimitRetryQueue.length) return;
        if (!stompClient.value || !isConnected.value) return;

        const item = rateLimitRetryQueue.shift();
        const msg = messages.value.find(m => m.clientMessageId === item.clientMessageId && !m.id);

        // Skip if already confirmed by server
        if (!msg || msg.id) {
            if (rateLimitRetryQueue.length) {
                rateLimitRetryTimer = setTimeout(processRateLimitRetryQueue, 1500);
            }
            return;
        }

        msg.status = 'SENDING';
        enqueueSend(item.payload, item.clientMessageId);

        if (rateLimitRetryQueue.length) {
            rateLimitRetryTimer = setTimeout(processRateLimitRetryQueue, 2000);
        }
    };

    // Generate UUID v4
    const generateId = () => {
        return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => {
            const r = Math.random() * 16 | 0;
            return (c === 'x' ? r : (r & 0x3 | 0x8)).toString(16);
        });
    };

    // ==================== OFFLINE MESSAGE QUEUE ====================

    const OFFLINE_QUEUE_KEY = 'chat_offline_queue';

    const loadOfflineQueue = () => {
        try {
            const raw = localStorage.getItem(OFFLINE_QUEUE_KEY);
            return raw ? JSON.parse(raw) : [];
        } catch { return []; }
    };

    const saveOfflineQueue = (queue) => {
        try {
            localStorage.setItem(OFFLINE_QUEUE_KEY, JSON.stringify(queue));
        } catch (e) {
            console.error('Failed to save offline queue:', e);
        }
    };

    const addToOfflineQueue = (payload) => {
        const queue = loadOfflineQueue();
        queue.push(payload);
        saveOfflineQueue(queue);
    };

    const removeFromOfflineQueue = (clientMessageId) => {
        const queue = loadOfflineQueue().filter(m => m.clientMessageId !== clientMessageId);
        saveOfflineQueue(queue);
    };

    const flushOfflineQueue = () => {
        const queue = loadOfflineQueue();
        if (!queue.length || !stompClient.value || !isConnected.value) return;

        console.log(`📤 Flushing ${queue.length} offline message(s)`);
        const toSend = [...queue];
        saveOfflineQueue([]); // Clear queue before sending to prevent double-flush

        for (const payload of toSend) {
            // Skip if already confirmed (dedup by clientMessageId)
            if (messages.value.some(m => m.clientMessageId === payload.clientMessageId && m.id)) continue;

            // Update optimistic message status from QUEUED to SENDING
            const optimistic = messages.value.find(
                m => m.clientMessageId === payload.clientMessageId && !m.id
            );
            if (optimistic) optimistic.status = 'SENDING';

            // Enqueue for serialized sending
            enqueueSend(payload, payload.clientMessageId);
        }
    };

    // Retry a single failed message
    const retryMessage = (clientMessageId) => {
        if (!stompClient.value || !isConnected.value) return;

        const msg = messages.value.find(m => m.clientMessageId === clientMessageId && (m.status === 'FAILED' || m.status === 'RATE_LIMITED'));
        if (!msg) return;

        removeFromOfflineQueue(clientMessageId);

        const payload = {
            conversationId: msg.conversationId,
            senderId: msg.senderId,
            receiverId: msg.receiverId,
            senderRole: msg.senderRole,
            type: msg.type,
            content: msg.content,
            attachments: msg.attachments || [],
            clientMessageId: clientMessageId,
            clientTimestamp: getMonotonicTimestamp()
        };

        msg.status = 'QUEUED';
        enqueueSend(payload, clientMessageId);
    };

    // Remove a failed message permanently
    const removeFailedMessage = (clientMessageId) => {
        removeFromOfflineQueue(clientMessageId);
        const idx = messages.value.findIndex(m => m.clientMessageId === clientMessageId && !m.id);
        if (idx !== -1) messages.value.splice(idx, 1);
    };

    const sendMessage = (content, type = 'TEXT', attachments = []) => {
        if (!currentConversation.value) return;

        const conv = currentConversation.value;
        const receiverId = currentUser.value.role === 'CUSTOMER'
            ? conv.staffId
            : conv.customerId;

        // Generate idempotency key
        const clientMessageId = generateId();

        // Prevent duplicate send of same clientMessageId
        if (pendingMessageIds.has(clientMessageId)) return;

        const payload = {
            conversationId: conv.id,
            senderId: currentUser.value.id,
            receiverId: receiverId,
            senderRole: currentUser.value.role,
            type: type,
            content: content,
            attachments: attachments,
            clientMessageId: clientMessageId,
            clientTimestamp: getMonotonicTimestamp()
        };

        const isOffline = !stompClient.value || !isConnected.value;

        // Optimistic UI: show message immediately
        // If user was viewing older pages, reset window to newest
        if (bottomPage > 0) {
            bottomPage = 0;
            topPage = 0;
            messageHasNewer.value = false;
            messageHasOlder.value = true;
            messages.value = [];
            loadMessages(conv.id);
        }
        const optimistic = {
            id: null,
            clientMessageId,
            conversationId: conv.id,
            senderId: currentUser.value.id,
            receiverId,
            senderRole: currentUser.value.role,
            type,
            content,
            attachments,
            status: isOffline ? 'QUEUED' : (canSendNow() ? 'SENDING' : 'QUEUED'),
            reactions: [],
            createdAt: new Date().toISOString()
        };
        messages.value.push(optimistic);

        if (isOffline) {
            // Queue for later when connection is restored
            addToOfflineQueue(payload);
            console.log('📦 Message queued offline:', clientMessageId);
            return;
        }

        // Enqueue for serialized sending (FIFO order guaranteed)
        enqueueSend(payload, clientMessageId);
    };

    const markAsSeen = (conversationId) => {
        if (!stompClient.value || !isConnected.value) return;

        stompClient.value.send('/app/chat.seen', {}, JSON.stringify({
            conversationId: conversationId,
            userId: currentUser.value.id
        }));

        // Also call REST API
        axios.post(`${API_BASE}/api/chat/messages/seen`, null, {
            params: { conversationId, userId: currentUser.value.id }
        }).catch(() => {});
    };

    // ==================== TYPING ====================

    let typingTimeout = null;
    const sendTyping = (typing) => {
        if (!stompClient.value || !isConnected.value || !currentConversation.value) return;

        stompClient.value.send('/app/chat.typing', {}, JSON.stringify({
            conversationId: currentConversation.value.id,
            userId: currentUser.value.id,
            userName: currentUser.value.name,
            typing: typing
        }));

        // Auto-stop typing after 3s
        if (typing) {
            clearTimeout(typingTimeout);
            typingTimeout = setTimeout(() => sendTyping(false), 3000);
        }
    };

    // ==================== REACTIONS ====================

    const addReaction = (messageId, reaction) => {
        if (!stompClient.value || !isConnected.value) return;

        stompClient.value.send('/app/chat.reaction', {}, JSON.stringify({
            messageId: messageId,
            userId: currentUser.value.id,
            reaction: reaction
        }));
    };

    // ==================== FILE UPLOAD ====================

    const uploadFile = async (file) => {
        if (!currentConversation.value) return null;

        const formData = new FormData();
        formData.append('file', file);
        formData.append('conversationId', currentConversation.value.id);

        try {
            const res = await axios.post(`${API_BASE}/api/chat/upload`, formData, {
                headers: { 'Content-Type': 'multipart/form-data' }
            });
            return res.data;
        } catch (e) {
            console.error('Upload failed:', e);
            return null;
        }
    };

    // ==================== NOTIFICATIONS ====================

    const REACTION_EMOJI_MAP = {
        'LIKE': '👍', 'LOVE': '❤️', 'HAHA': '😂',
        'WOW': '😮', 'SAD': '😢', 'ANGRY': '😡'
    };

    const rateLimitWarning = ref(null);

    const handleNotification = async (notification) => {
        // Handle RATE_LIMITED notification: mark message & auto-retry
        if (notification.type === 'RATE_LIMITED') {
            rateLimitWarning.value = notification.content || 'Bạn gửi quá nhanh, vui lòng chờ.';
            setTimeout(() => { rateLimitWarning.value = null; }, 4000);

            const cid = notification.clientMessageId;
            if (cid) {
                // Unblock FIFO queue since server rejected this message
                onSendConfirmed(cid);

                // Cancel the 15s timeout for this specific message
                const pending = pendingTimeouts.get(cid);
                if (pending) {
                    clearTimeout(pending.timeoutId);
                    pendingTimeouts.delete(cid);
                    pendingMessageIds.delete(cid);

                    // Mark optimistic message as RATE_LIMITED
                    const msg = messages.value.find(m => m.clientMessageId === cid && !m.id);
                    if (msg) {
                        msg.status = 'RATE_LIMITED';
                    }

                    // Add to auto-retry queue
                    rateLimitRetryQueue.push({ payload: pending.payload, clientMessageId: cid });
                    if (!rateLimitRetryTimer) {
                        rateLimitRetryTimer = setTimeout(processRateLimitRetryQueue, 3000);
                    }
                }
            } else {
                // Fallback: no clientMessageId from server, handle all SENDING messages
                const sendingMsgs = messages.value.filter(m => !m.id && m.status === 'SENDING');
                for (const msg of sendingMsgs) {
                    const pending = pendingTimeouts.get(msg.clientMessageId);
                    if (pending) {
                        clearTimeout(pending.timeoutId);
                        pendingTimeouts.delete(msg.clientMessageId);
                        pendingMessageIds.delete(msg.clientMessageId);
                        msg.status = 'RATE_LIMITED';

                        rateLimitRetryQueue.push({ payload: pending.payload, clientMessageId: msg.clientMessageId });
                    }
                }
                if (rateLimitRetryQueue.length && !rateLimitRetryTimer) {
                    rateLimitRetryTimer = setTimeout(processRateLimitRetryQueue, 3000);
                }
            }
            return;
        }

        notifications.value.unshift(notification);

        // Play notification sound
        playNotifSound();

        // Handle REACTION notification
        if (notification.type === 'REACTION') {
            const emoji = REACTION_EMOJI_MAP[notification.reaction] || '😊';
            showBrowserNotification({ content: `${emoji} Ai đó ${notification.content}` });
            return;
        }

        // Handle NEW_CONVERSATION: fetch and add to conversation list
        if (notification.type === 'NEW_CONVERSATION') {
            if (notification.conversationId) {
                const existing = conversations.value.find(c => c.id === notification.conversationId);
                if (!existing) {
                    try {
                        const res = await axios.get(`${API_BASE}/api/chat/conversation/${notification.conversationId}`);
                        if (res.data) {
                            conversations.value.unshift(res.data);
                        }
                    } catch (e) {
                        console.error('Failed to fetch new conversation:', e);
                    }
                }
            }
            showBrowserNotification({ content: `Cuộc trò chuyện mới từ ${notification.customerName || 'khách hàng'}` });
            return;
        }

        if (notification.conversationId) {
            // Update unread count on the conversation object in the list
            let conv = conversations.value.find(c => c.id === notification.conversationId);

            // If conversation not in local list, fetch it (first message from new customer)
            if (!conv) {
                try {
                    const res = await axios.get(`${API_BASE}/api/chat/conversation/${notification.conversationId}`);
                    if (res.data) {
                        conversations.value.unshift(res.data);
                        conv = res.data;
                    }
                } catch (e) {
                    console.error('Failed to fetch conversation:', e);
                }
            }

            if (conv) {
                // Increment the correct unread counter based on current user role
                if (currentUser.value?.role === 'CUSTOMER') {
                    conv.unreadCustomer = (conv.unreadCustomer || 0) + 1;
                } else {
                    conv.unreadStaff = (conv.unreadStaff || 0) + 1;
                }
                // Update last message preview
                if (notification.content) {
                    // For CALL messages, show readable text instead of JSON
                    let preview = notification.content;
                    try {
                        const parsed = JSON.parse(notification.content);
                        if (parsed.callStatus) {
                            preview = parsed.callStatus === 'COMPLETED' ? '📞 Cuộc gọi video'
                                : parsed.callStatus === 'MISSED' ? '📞 Cuộc gọi nhỡ'
                                : '📞 Cuộc gọi bị từ chối';
                        }
                    } catch {}
                    conv.lastMessage = preview;
                    conv.lastMessageTime = new Date().toISOString();
                }
                // Re-sort: move this conversation to top
                const idx = conversations.value.indexOf(conv);
                if (idx > 0) {
                    conversations.value.splice(idx, 1);
                    conversations.value.unshift(conv);
                }
            }

            // If currently viewing this conversation, auto mark as seen
            if (currentConversation.value?.id === notification.conversationId) {
                markAsSeen(notification.conversationId);
                return; // Don't show browser notification
            }
        }

        // Show browser notification for messages in other conversations
        showBrowserNotification(notification);
    };

    const showBrowserNotification = (notification) => {
        if ('Notification' in window && Notification.permission === 'granted') {
            new Notification('Tin nhắn mới', {
                body: notification.content || 'Bạn có tin nhắn mới',
                icon: '/favicon.ico'
            });
        }
    };

    const requestNotificationPermission = () => {
        if ('Notification' in window && Notification.permission === 'default') {
            Notification.requestPermission();
        }
    };

    // ==================== VIDEO CALL (WebRTC) ====================

    const ICE_SERVERS = {
        iceServers: [
            { urls: 'stun:stun.l.google.com:19302' },
            { urls: 'stun:stun1.l.google.com:19302' }
        ]
    };

    const startVideoCall = async (receiverId) => {
        if (!stompClient.value || !isConnected.value) return;

        try {
            localStream.value = await navigator.mediaDevices.getUserMedia({
                video: true, audio: true
            });

            isInCall.value = true;
            callRemoteUserId.value = receiverId;

            // Create peer connection and offer
            await createPeerConnection(receiverId);
            const offer = await peerConnection.value.createOffer();
            await peerConnection.value.setLocalDescription(offer);

            stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
                conversationId: currentConversation.value?.id,
                callerId: currentUser.value.id,
                receiverId: receiverId,
                callerName: currentUser.value.name,
                type: 'CALL',
                signal: offer
            }));

            // Play ringback tone while waiting for answer
            startRingtone();
        } catch (e) {
            console.error('Failed to start video call:', e);
        }
    };

    const acceptCall = async () => {
        if (!incomingCall.value) return;
        stopRingtone();

        try {
            localStream.value = await navigator.mediaDevices.getUserMedia({
                video: true, audio: true
            });

            isInCall.value = true;
            callStartTime.value = Date.now();
            const callEvent = incomingCall.value;
            callRemoteUserId.value = callEvent.callerId;
            incomingCall.value = null;

            // Create peer connection and set remote offer from caller
            await createPeerConnection(callEvent.callerId);
            if (callEvent.signal) {
                await peerConnection.value.setRemoteDescription(
                    new RTCSessionDescription(callEvent.signal)
                );
            }

            // Create answer and send back to caller
            const answer = await peerConnection.value.createAnswer();
            await peerConnection.value.setLocalDescription(answer);

            stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
                conversationId: callEvent.conversationId,
                callerId: currentUser.value.id,
                receiverId: callEvent.callerId,
                callerName: currentUser.value.name,
                type: 'ACCEPT',
                signal: answer
            }));
        } catch (e) {
            console.error('Failed to accept call:', e);
        }
    };

    const rejectCall = () => {
        if (!incomingCall.value) return;
        stopRingtone();

        const callEvent = incomingCall.value;

        stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
            conversationId: callEvent.conversationId,
            callerId: currentUser.value.id,
            receiverId: callEvent.callerId,
            type: 'REJECT'
        }));

        // Save rejected call message to chat stream
        sendCallMessage(callEvent.conversationId, callEvent.callerId, 'REJECTED');

        incomingCall.value = null;
    };

    const endCall = (skipSignal = false) => {
        stopRingtone();

        // Capture state before clearing
        const convId = currentConversation.value?.id;
        const remoteId = callRemoteUserId.value;
        const startTime = callStartTime.value;

        // Send END signal to remote user
        if (!skipSignal && stompClient.value && isConnected.value && remoteId) {
            stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
                conversationId: convId,
                callerId: currentUser.value?.id,
                receiverId: remoteId,
                callerName: currentUser.value?.name,
                type: 'END'
            }));
        }

        // Save call message to chat stream (only the user who initiated end)
        if (!skipSignal && convId) {
            if (startTime) {
                const duration = Math.round((Date.now() - startTime) / 1000);
                sendCallMessage(convId, remoteId, 'COMPLETED', duration);
            } else {
                sendCallMessage(convId, remoteId, 'MISSED');
            }
        }

        if (peerConnection.value) {
            peerConnection.value.close();
            peerConnection.value = null;
        }

        if (localStream.value) {
            localStream.value.getTracks().forEach(track => track.stop());
            localStream.value = null;
        }

        remoteStream.value = null;
        isInCall.value = false;
        isMicOn.value = true;
        isCameraOn.value = true;
        callStartTime.value = null;
        callRemoteUserId.value = null;
    };

    const toggleMic = () => {
        if (localStream.value) {
            const audioTrack = localStream.value.getAudioTracks()[0];
            if (audioTrack) {
                audioTrack.enabled = !audioTrack.enabled;
                isMicOn.value = audioTrack.enabled;
            }
        }
    };

    const toggleCamera = () => {
        if (localStream.value) {
            const videoTrack = localStream.value.getVideoTracks()[0];
            if (videoTrack) {
                videoTrack.enabled = !videoTrack.enabled;
                isCameraOn.value = videoTrack.enabled;
            }
        }
    };

    const createPeerConnection = async (remoteUserId) => {
        peerConnection.value = new RTCPeerConnection(ICE_SERVERS);

        // Add local tracks
        if (localStream.value) {
            localStream.value.getTracks().forEach(track => {
                peerConnection.value.addTrack(track, localStream.value);
            });
        }

        // Handle incoming remote tracks
        peerConnection.value.ontrack = (event) => {
            remoteStream.value = event.streams[0];
        };

        // Handle ICE candidates
        peerConnection.value.onicecandidate = (event) => {
            if (event.candidate) {
                stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
                    callerId: currentUser.value.id,
                    receiverId: remoteUserId,
                    type: 'ICE_CANDIDATE',
                    signal: event.candidate
                }));
            }
        };
    };

    const handleVideoCallEvent = async (event) => {
        switch (event.type) {
            case 'CALL':
                // Safety: ignore if it's our own call event
                if (event.callerId === currentUser.value?.id) return;

                // Auto-reject with BUSY if already in a call
                if (isInCall.value) {
                    if (stompClient.value && isConnected.value) {
                        stompClient.value.send('/app/chat.videoCall', {}, JSON.stringify({
                            conversationId: event.conversationId,
                            callerId: currentUser.value.id,
                            receiverId: event.callerId,
                            type: 'BUSY'
                        }));
                    }
                    return;
                }

                incomingCall.value = event;
                startRingtone();
                break;

            case 'ACCEPT':
                // Caller receives answer from receiver - set remote description
                stopRingtone();
                callStartTime.value = Date.now();
                if (peerConnection.value && event.signal) {
                    await peerConnection.value.setRemoteDescription(
                        new RTCSessionDescription(event.signal)
                    );
                }
                break;

            case 'ANSWER':
                stopRingtone();
                callStartTime.value = Date.now();
                if (peerConnection.value && event.signal) {
                    await peerConnection.value.setRemoteDescription(
                        new RTCSessionDescription(event.signal)
                    );
                }
                break;

            case 'ICE_CANDIDATE':
                if (peerConnection.value && event.signal) {
                    await peerConnection.value.addIceCandidate(
                        new RTCIceCandidate(event.signal)
                    );
                }
                break;

            case 'REJECT':
                // The other party rejected our call
                stopRingtone();
                endCall(true); // skip sending END signal back
                break;

            case 'END':
                // The other party ended the call
                stopRingtone();
                endCall(true); // skip sending END signal back
                break;

            case 'BUSY':
                // The other party is already in a call
                stopRingtone();
                incomingCall.value = null;
                busyMessage.value = 'Nhân viên đang bận, vui lòng thử lại sau.';
                setTimeout(() => { busyMessage.value = null; }, 5000);
                endCall(true);
                break;
        }
    };

    // ==================== CALL HISTORY ====================

    // Send a CALL-type message that appears inline in the chat
    const sendCallMessage = (conversationId, remoteUserId, callStatus, durationSeconds = null) => {
        if (!stompClient.value || !isConnected.value || !conversationId) return;

        const conv = conversations.value.find(c => c.id === conversationId);
        let receiverId = remoteUserId;
        if (conv) {
            receiverId = currentUser.value.id === conv.customerId ? conv.staffId : conv.customerId;
        }
        if (!receiverId) return;

        stompClient.value.send('/app/chat.sendMessage', {}, JSON.stringify({
            conversationId,
            senderId: currentUser.value.id,
            receiverId,
            senderRole: currentUser.value.role || 'CUSTOMER',
            type: 'CALL',
            content: JSON.stringify({ callStatus, durationSeconds }),
            attachments: [],
            clientMessageId: generateId()
        }));
    };

    const loadCallHistory = async (conversationId) => {
        try {
            const res = await axios.get(`${API_BASE}/api/chat/call-history`, {
                params: { conversationId }
            });
            return res.data;
        } catch (e) {
            console.error('Failed to load call history:', e);
            return [];
        }
    };

    // ==================== ONLINE STAFF ====================

    const getOnlineStaff = async () => {
        try {
            const res = await axios.get(`${API_BASE}/api/chat/staff/online`);
            return res.data;
        } catch (e) {
            console.error('Failed to get online staff:', e);
            return [];
        }
    };

    const loadOnlineStatuses = async () => {
        try {
            const res = await axios.get(`${API_BASE}/api/chat/users/online`);
            const data = res.data; // { userId: 'ONLINE', ... }
            Object.entries(data).forEach(([userId, status]) => {
                onlineUsers.value[parseInt(userId)] = status;
            });
        } catch (e) {
            console.error('Failed to load online statuses:', e);
        }
    };

    // Reset all shared state (used on account switch)
    const resetChatState = () => {
        conversations.value = [];
        currentConversation.value = null;
        messages.value = [];
        typingUsers.value = {};
        onlineUsers.value = {};
        unreadCounts.value = {};
        notifications.value = [];
        incomingCall.value = null;
        isConnected.value = false;
        stompClient.value = null;
    };

    // Cleanup on unmount
    onUnmounted(() => {
        // Don't disconnect here - keep connection alive across components
    });

    return {
        // State
        currentUser,
        isConnected,
        isLoading,
        messageLoading,
        conversations,
        currentConversation,
        messages,
        typingUsers,
        onlineUsers,
        unreadCounts,
        notifications,

        // Video call state
        localStream,
        remoteStream,
        isInCall,
        incomingCall,
        isMicOn,
        isCameraOn,
        showStaffVideoModal,
        busyMessage,

        // Reconnect state
        isReconnecting,
        reconnectCountdown,
        rateLimitWarning,

        // Pagination
        conversationHasMore,
        messageHasOlder,
        messageHasNewer,
        messageLoadingMore,

        // Methods
        loadCurrentUser,
        connect,
        disconnect,
        manualReconnect,
        loadConversations,
        loadMoreConversations,
        createConversation,
        selectConversation,
        loadMessages,
        loadOlderMessages,
        loadNewerMessages,
        sendMessage,
        markAsSeen,
        sendTyping,
        addReaction,
        uploadFile,
        requestNotificationPermission,
        getOnlineStaff,
        loadOnlineStatuses,
        loadCallHistory,
        resetChatState,
        retryMessage,
        removeFailedMessage,

        // Video call
        startVideoCall,
        acceptCall,
        rejectCall,
        endCall,
        toggleMic,
        toggleCamera
    };
}
