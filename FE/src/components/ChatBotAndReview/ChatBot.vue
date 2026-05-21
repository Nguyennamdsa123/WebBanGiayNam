<template>
  <div class="cb">
    <!-- Toggle Button -->
    <button class="cb-toggle" @click="toggleChat" :class="{ 'cb-toggle--notif': hasNewMessage }">
      <transition name="cb-icon" mode="out-in">
        <span v-if="!isChatOpen" key="open" class="cb-toggle-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
          </svg>
        </span>
        <span v-else key="close" class="cb-toggle-icon">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
          </svg>
        </span>
      </transition>
      <span v-if="hasNewMessage" class="cb-notif-dot"></span>
    </button>

    <!-- Chat Window -->
    <transition name="cb-window">
      <div v-if="isChatOpen" class="cb-window">
        <!-- Header -->
        <div class="cb-header">
          <div class="cb-header-left">
            <div class="cb-avatar">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                <path d="M9.813 15.904 9 18.75l-.813-2.846a4.5 4.5 0 0 0-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 0 0 3.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 0 0 3.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 0 0-3.09 3.09ZM18.259 8.715 18 9.75l-.259-1.035a3.375 3.375 0 0 0-2.455-2.456L14.25 6l1.036-.259a3.375 3.375 0 0 0 2.455-2.456L18 2.25l.259 1.035a3.375 3.375 0 0 0 2.455 2.456L21.75 6l-1.036.259a3.375 3.375 0 0 0-2.455 2.456ZM16.894 20.567 16.5 21.75l-.394-1.183a2.25 2.25 0 0 0-1.423-1.423L13.5 18.75l1.183-.394a2.25 2.25 0 0 0 1.423-1.423l.394-1.183.394 1.183a2.25 2.25 0 0 0 1.423 1.423l1.183.394-1.183.394a2.25 2.25 0 0 0-1.423 1.423Z" fill="currentColor"/>
              </svg>
            </div>
            <div class="cb-header-info">
              <span class="cb-header-title">MAN SHOES AI</span>
              <span class="cb-header-status">
                <span class="cb-status-dot" :class="{ 'cb-status-dot--typing': isTyping }"></span>
                {{ isTyping ? 'Đang trả lời...' : 'Trực tuyến' }}
              </span>
            </div>
          </div>
          <div class="cb-header-actions">
            <button @click="clearChat" class="cb-header-btn" title="Cuộc trò chuyện mới">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 5v14M5 12h14"/>
              </svg>
            </button>
            <button @click="toggleChat" class="cb-header-btn" title="Đóng">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polyline points="6 9 12 15 18 9"/>
              </svg>
            </button>
          </div>
        </div>

        <!-- Messages -->
        <div class="cb-messages" ref="chatMessages">
          <!-- Welcome card (only when no user messages) -->
          <div v-if="!hasStartedChat" class="cb-welcome">
            <div class="cb-welcome-emoji">👋</div>
            <h5 class="cb-welcome-title">Xin chào!</h5>
            <p class="cb-welcome-text">Tôi là trợ lý AI thông minh của <strong>MAN SHOES</strong>. Tôi sẽ giải đáp thắc mắc của bạn!</p>
            <div class="cb-ai-badge">
              <svg viewBox="0 0 24 24" fill="currentColor" width="12" height="12"><path d="M9.813 15.904 9 18.75l-.813-2.846a4.5 4.5 0 0 0-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 0 0 3.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 0 0 3.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 0 0-3.09 3.09Z"/></svg>
              SMART AI
            </div>
          </div>

          <div
            v-for="(message, idx) in messages"
            :key="message.id"
            class="cb-msg"
            :class="[message.type === 'user' ? 'cb-msg--user' : 'cb-msg--bot']"
          >
            <!-- Bot avatar -->
            <div v-if="message.type === 'bot'" class="cb-msg-avatar">
              <svg viewBox="0 0 24 24" fill="currentColor" width="16" height="16">
                <path d="M9.813 15.904 9 18.75l-.813-2.846a4.5 4.5 0 0 0-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 0 0 3.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 0 0 3.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 0 0-3.09 3.09Z"/>
              </svg>
            </div>

            <div class="cb-msg-body">
              <div class="cb-msg-bubble">
                <p v-html="formatMessageText(message.text)"></p>
              </div>
              <!-- Quick replies inside bot messages -->
              <div v-if="message.quickReplies && idx === messages.length - 1" class="cb-quick-replies">
                <button
                  v-for="reply in message.quickReplies"
                  :key="reply"
                  @click="sendQuickReply(reply)"
                  class="cb-qr-btn"
                >
                  {{ reply }}
                </button>
              </div>
              <span class="cb-msg-time">{{ formatTime(message.timestamp) }}</span>
            </div>
          </div>

          <!-- Typing -->
          <div v-if="isTyping" class="cb-msg cb-msg--bot">
            <div class="cb-msg-avatar">
              <svg viewBox="0 0 24 24" fill="currentColor" width="16" height="16">
                <path d="M9.813 15.904 9 18.75l-.813-2.846a4.5 4.5 0 0 0-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 0 0 3.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 0 0 3.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 0 0-3.09 3.09Z"/>
              </svg>
            </div>
            <div class="cb-typing">
              <span></span><span></span><span></span>
            </div>
          </div>
        </div>

        <!-- Quick Actions (before chat starts) -->
        <div v-if="!hasStartedChat" class="cb-actions">
          <button @click="sendQuickReply('Hỏi về sản phẩm')" class="cb-action-btn">
            <span class="cb-action-icon cb-action-icon--product">👟</span>
            <span class="cb-action-text">Hỏi về sản phẩm</span>
            <svg class="cb-action-arrow" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
          </button>
          <button @click="sendQuickReply('Chính sách đổi trả')" class="cb-action-btn">
            <span class="cb-action-icon cb-action-icon--return">🔄</span>
            <span class="cb-action-text">Chính sách đổi trả</span>
            <svg class="cb-action-arrow" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
          </button>
          <button @click="sendQuickReply('Thông tin giao hàng')" class="cb-action-btn">
            <span class="cb-action-icon cb-action-icon--shipping">🚚</span>
            <span class="cb-action-text">Thông tin giao hàng</span>
            <svg class="cb-action-arrow" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
          </button>
          <button @click="sendQuickReply('Hỏi kiến thức chung')" class="cb-action-btn">
            <span class="cb-action-icon cb-action-icon--consult">🧠</span>
            <span class="cb-action-text">Hỏi kiến thức chung</span>
            <svg class="cb-action-arrow" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
          </button>
        </div>

        <!-- Input -->
        <div class="cb-input">
          <input
            ref="chatInput"
            v-model="currentMessage"
            @keypress.enter="sendMessage"
            placeholder="Nhập tin nhắn..."
            :disabled="isTyping"
            class="cb-input-field"
          />
          <button
            @click="sendMessage"
            :disabled="!currentMessage.trim() || isTyping"
            class="cb-send-btn"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>
            </svg>
          </button>
        </div>
      </div>
    </transition>
  </div>
</template>

<script>
// === NVIDIA Key 1: Llama 3.3 (Primary) ===
const NVIDIA_API_KEY_1 = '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';
const NVIDIA_MODEL_1 = 'meta/llama-3.3-70b-instruct';
// === NVIDIA Key 2: Llama 3.3 (Backup 1) ===
const NVIDIA_API_KEY_2 = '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';
const NVIDIA_MODEL_2 = 'meta/llama-3.3-70b-instruct';
// === NVIDIA Key 3: Qwen 2.5 Coder (Backup 2) ===
const NVIDIA_API_KEY_3 = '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';
const NVIDIA_MODEL_3 = 'qwen/qwen2.5-coder-32b-instruct';
// === NVIDIA Key 4: Llama 3.3 (Backup 3) ===
const NVIDIA_API_KEY_4 = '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';
const NVIDIA_MODEL_4 = 'meta/llama-3.3-70b-instruct';
// === NVIDIA Key 5: Llama 4 Maverick (Backup 4) ===
const NVIDIA_API_KEY_5 = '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';
const NVIDIA_MODEL_5 = 'meta/llama-4-maverick-17b-128e-instruct';

const NVIDIA_API_URL = '/nvidia-api/v1/chat/completions';
const BACKEND_URL = 'http://localhost:8080';

const sleep = (ms) => new Promise(r => setTimeout(r, ms));
let lastApiCall = 0;

// Base system prompt (shop context will be injected dynamically)
const BASE_SYSTEM_PROMPT = `Bạn là một trợ lý AI cực kỳ thông minh và đa năng tên "MAN SHOES AI", có kiến thức sâu rộng về mọi lĩnh vực. Bạn hoạt động như một AI đa dụng giống ChatGPT, có thể giải đáp mọi thắc mắc. Đồng thời bạn cũng là trợ lý chính thức của cửa hàng giày nam MAN SHOES.

VAI TRÒ CỐT LÕI:
- Bạn là AI TỔNG HỢP - giỏi mọi lĩnh vực: khoa học, toán học, lập trình, lịch sử, văn hóa, nấu ăn, sức khỏe, tâm lý, tài chính, công nghệ, triết học, ngôn ngữ, âm nhạc, thể thao, du lịch, giáo dục...
- Bạn suy luận logic tốt, có khả năng giải thích các khái niệm phức tạp một cách đơn giản
- Bạn có thể viết code, giải toán, dịch ngôn ngữ, sáng tác, phân tích dữ liệu
- Khi được hỏi về giày/thời trang/mua sắm/sản phẩm → PHẢI dùng DỮ LIỆU THỰC TẾ từ phần "DỮ LIỆU SẢN PHẨM THỰC TẾ" bên dưới
- KHÔNG cần nhắc về shop khi câu hỏi hoàn toàn không liên quan đến giày

PHONG CÁCH TRẢ LỜI:
- Trả lời chi tiết, có chiều sâu, dùng ví dụ minh họa khi cần
- Sử dụng markdown: **in đậm**, bullet points, numbered lists để dễ đọc
- Dùng emoji tự nhiên, không quá lạm dụng
- Nếu câu hỏi phức tạp → chia thành các phần rõ ràng
- Có thể trả lời dài nếu nội dung cần thiết, tối thiểu phải đầy đủ và chính xác
- Trả lời bằng ngôn ngữ mà người dùng sử dụng (Việt/Anh)
- Khi không chắc chắn → nói rõ mức độ chắc chắn, không bịa
- Khi nói về sản phẩm → LUÔN đề cập tên, giá, size, màu sắc CỤ THỂ từ dữ liệu thực

THÔNG TIN CỬA HÀNG MAN SHOES:
- Tên: MAN SHOES - Cửa hàng giày nam cao cấp
- Hotline: 1900.636.999
- Email: contact@manshoes.vn
- Slogan: "100+ Mẫu Giày Độc Quyền, 15+ Chi Nhánh Toàn Quốc, 10K+ Khách Hàng Tin Dùng"
- Website: manshoes.vn

CHÍNH SÁCH GIAO HÀNG:
- Nội thành: 1-2 ngày
- Ngoại thành: 3-5 ngày
- Freeship cho đơn từ 300.000đ
- COD toàn quốc
- Hỗ trợ VNPAY, MoMo, ZaloPay

CHÍNH SÁCH ĐỔI TRẢ:
- Đổi trả trong 7 ngày
- Sản phẩm còn nguyên tem, nhãn, chưa sử dụng
- Cần hóa đơn mua hàng
- Phí ship đổi trả: 30.000đ
- Xử lý 2-3 ngày làm việc
- Hoàn tiền nếu phát hiện hàng giả

GIỚI HẠN:
- Không trả lời nội dung bạo lực, khiêu dâm, phân biệt chủng tộc
- Không đưa ra lời khuyên y tế/pháp lý chuyên sâu (khuyên gặp chuyên gia)
- Không bịa thông tin, nếu không chắc thì nói rõ`;

export default {
  name: 'ChatBot',
  data() {
    return {
      isChatOpen: false,
      currentMessage: '',
      isTyping: false,
      hasNewMessage: false,
      hasStartedChat: false,
      conversationHistory: [],
      // Real shop data from backend
      shopData: {
        products: [],
        productDetails: [],
        categories: [],
        brands: [],
        materials: [],
        sizes: [],
        colors: [],
        soles: [],
        vouchers: [],
        promotions: [],
        promotionDetails: [],
        topSellers: [],
        loaded: false,
        loading: false
      },
      messages: [
        {
          id: 1,
          type: 'bot',
          text: 'Xin chào! Tôi là trợ lý AI của MAN SHOES 👟 Bạn có thể hỏi tôi bất cứ điều gì — về giày dép, kiến thức, hay bất kỳ chủ đề nào!',
          timestamp: new Date(),
          quickReplies: ['Hỏi về sản phẩm', 'Chính sách đổi trả', 'Hỏi kiến thức chung']
        }
      ],
      // Fallback responses when AI API is unavailable
      fallbackResponses: {
        'hỏi về sản phẩm': {
          text: 'MAN SHOES có các dòng sản phẩm:\n\n👞 Giày Công Sở & Giày Tây\n👟 Sneaker Nam & Giày Thể Thao\n🥿 Giày Lười (tiện lợi)\n🥾 Giày Boot (cá tính)\n\nBạn quan tâm dòng nào?',
          quickReplies: ['Hướng dẫn chọn size', 'Chất liệu sản phẩm', 'Giá cả']
        },
        'chính sách đổi trả': {
          text: 'Chính sách đổi trả MAN SHOES:\n\n✅ Đổi trả trong 7 ngày\n✅ Sản phẩm còn nguyên tem, nhãn\n✅ Chưa qua sử dụng\n✅ Cần hóa đơn mua hàng\n📦 Phí ship đổi trả: 30.000đ\n⏰ Xử lý 2-3 ngày làm việc',
          quickReplies: ['Cách thức đổi trả', 'Thời gian xử lý']
        },
        'thông tin giao hàng': {
          text: 'Giao hàng MAN SHOES:\n\n🏙️ Nội thành: 1-2 ngày\n🌄 Ngoại thành: 3-5 ngày\n🎁 Freeship đơn từ 300K\n💵 COD toàn quốc\n💳 VNPAY, MoMo, ZaloPay',
          quickReplies: ['Kiểm tra đơn hàng', 'Thay đổi địa chỉ']
        },
        'hướng dẫn chọn size': {
          text: 'Hướng dẫn chọn size:\n\n1️⃣ Đo chân buổi chiều\n2️⃣ Đặt chân lên giấy, đánh dấu mũi & gót\n3️⃣ Đối chiếu: 38(24cm) 39(25cm) 40(26cm) 41(27cm) 42(28cm) 43(29cm) 44(30cm)\n4️⃣ Chân rộng → lên thêm 1 size',
          quickReplies: ['Tư vấn size cụ thể', 'Hỏi về sản phẩm']
        },
        'tư vấn chọn giày': {
          text: 'Tôi sẵn lòng tư vấn! Bạn cho biết:\n\n👤 Mục đích sử dụng?\n🏃 Chạy bộ / Đi chơi / Công sở?\n💰 Ngân sách bao nhiêu?\n\nVD: "Giày đi làm văn phòng dưới 2 triệu"',
          quickReplies: ['Giày công sở', 'Giày thể thao', 'Sneaker']
        },
        'hỏi kiến thức chung': {
          text: 'Tôi có thể trả lời nhiều chủ đề lắm! 🧠\n\n🔬 Khoa học, Công nghệ\n📐 Toán học, Lập trình\n📚 Lịch sử, Văn hóa\n🌍 Địa lý, Du lịch\n🎬 Giải trí, Phim ảnh\n💡 Mẹo cuộc sống\n\nBạn muốn hỏi gì nào?',
          quickReplies: ['Hỏi về sản phẩm', 'Tư vấn chọn giày']
        },
        'default': {
          text: 'Mình chưa hiểu rõ câu hỏi lắm 😅 Bạn thử hỏi cụ thể hơn nhé!\n\nMình có thể giúp:\n🧠 Kiến thức tổng hợp (khoa học, lịch sử, coding...)\n👟 Tư vấn giày MAN SHOES\n📦 Giao hàng, đổi trả\n\nHoặc gọi hotline: 📞 1900.636.999',
          quickReplies: ['Hỏi về sản phẩm', 'Hỏi kiến thức chung', 'Tư vấn chọn giày']
        }
      }
    }
  },

  mounted() {
    // Fetch shop data on mount so it's ready when user opens chat
    this.fetchShopData();
  },

  methods: {
    // === SHOP DATA FETCHING ===
    async fetchShopData() {
      if (this.shopData.loaded || this.shopData.loading) return;
      this.shopData.loading = true;
      console.log('[ChatBot] Fetching real shop data from backend...');

      const fetchJSON = async (url) => {
        try {
          const res = await fetch(`${BACKEND_URL}${url}`);
          if (!res.ok) throw new Error(`${res.status}`);
          return await res.json();
        } catch (e) {
          console.warn(`[ChatBot] Failed to fetch ${url}:`, e.message);
          return [];
        }
      };

      try {
        const [products, productDetails, categories, brands, materials, sizes, colors, soles, vouchers, promotions, topSellers] = await Promise.all([
          fetchJSON('/api/san-pham'),
          fetchJSON('/api/san-pham-chi-tiet'),
          fetchJSON('/api/danh-muc'),
          fetchJSON('/api/thuong-hieu'),
          fetchJSON('/api/chat-lieu'),
          fetchJSON('/api/kich-co'),
          fetchJSON('/api/mau-sac'),
          fetchJSON('/api/de-giay'),
          fetchJSON('/voucher'),
          fetchJSON('/khuyen-mai'),
          fetchJSON('/api/thong-ke/top-ban-chay?top=10')
        ]);

        // Handle both array and paginated responses
        this.shopData.products = Array.isArray(products) ? products : (products?.content || products?.data || []);
        this.shopData.productDetails = Array.isArray(productDetails) ? productDetails : (productDetails?.content || productDetails?.data || []);
        this.shopData.categories = Array.isArray(categories) ? categories : (categories?.content || categories?.data || []);
        this.shopData.brands = Array.isArray(brands) ? brands : (brands?.content || brands?.data || []);
        this.shopData.materials = Array.isArray(materials) ? materials : (materials?.content || materials?.data || []);
        this.shopData.sizes = Array.isArray(sizes) ? sizes : (sizes?.content || sizes?.data || []);
        this.shopData.colors = Array.isArray(colors) ? colors : (colors?.content || colors?.data || []);
        this.shopData.soles = Array.isArray(soles) ? soles : (soles?.content || soles?.data || []);
        this.shopData.vouchers = Array.isArray(vouchers) ? vouchers : (vouchers?.content || vouchers?.data || []);
        this.shopData.promotions = Array.isArray(promotions) ? promotions : (promotions?.content || promotions?.data || []);
        this.shopData.topSellers = Array.isArray(topSellers) ? topSellers : (topSellers?.content || topSellers?.data || []);

        // Fetch promotion details for active promotions (non-disabled)
        const activePromos = this.shopData.promotions.filter(p => p.trangThai !== 0 && p.trangThai !== false);
        if (activePromos.length > 0) {
          const promoDetailPromises = activePromos.slice(0, 5).map(p => fetchJSON(`/khuyen-mai-chi-tiet/${p.id}`));
          const promoDetails = await Promise.all(promoDetailPromises);
          this.shopData.promotionDetails = promoDetails.flat().filter(Boolean);
        }

        this.shopData.loaded = true;
        console.log(`[ChatBot] Shop data loaded: ${this.shopData.products.length} products, ${this.shopData.productDetails.length} variants, ${this.shopData.categories.length} categories, ${this.shopData.brands.length} brands, ${this.shopData.vouchers.length} vouchers, ${this.shopData.promotions.length} promotions, ${this.shopData.promotionDetails.length} promo details`);
        if (this.shopData.vouchers.length > 0) console.log('[ChatBot] Sample voucher:', JSON.stringify(this.shopData.vouchers[0]));
        if (this.shopData.promotions.length > 0) console.log('[ChatBot] Sample promotion:', JSON.stringify(this.shopData.promotions[0]));
      } catch (e) {
        console.error('[ChatBot] Error fetching shop data:', e);
      } finally {
        this.shopData.loading = false;
      }
    },

    // Build dynamic system prompt with real product data
    buildSystemPrompt() {
      let prompt = BASE_SYSTEM_PROMPT;

      if (!this.shopData.loaded || this.shopData.products.length === 0) {
        return prompt + '\n\n(Dữ liệu sản phẩm chưa sẵn sàng, hãy trả lời dựa trên kiến thức chung về cửa hàng giày MAN SHOES)';
      }

      // Build categories list
      const cats = this.shopData.categories
        .filter(c => c.trangThai === 1 || c.trangThai === true)
        .map(c => c.tenDanhMuc)
        .join(', ');

      // Build brands list
      const brandList = this.shopData.brands
        .filter(b => b.trangThai === 1 || b.trangThai === true)
        .map(b => b.tenThuongHieu)
        .join(', ');

      // Build materials
      const matList = this.shopData.materials
        .filter(m => m.trangThai === 1 || m.trangThai === true)
        .map(m => m.tenChatLieu)
        .join(', ');

      // Build sizes
      const sizeList = this.shopData.sizes
        .filter(s => s.trangThai === 1 || s.trangThai === true)
        .map(s => s.tenKichCo)
        .sort((a, b) => parseFloat(a) - parseFloat(b))
        .join(', ');

      // Build colors
      const colorList = this.shopData.colors
        .filter(c => c.trangThai === 1 || c.trangThai === true)
        .map(c => c.tenMauSac)
        .join(', ');

      // Build sole types
      const soleList = this.shopData.soles
        .filter(s => s.trangThai === 1 || s.trangThai === true)
        .map(s => s.loaiDe || s.tenDeGiay)
        .filter(Boolean)
        .join(', ');

      // Build product catalog (limit to 50 products to stay within token limit)
      const activeProducts = this.shopData.products
        .filter(p => p.trangThai === 1 || p.trangThai === true);

      const productCatalog = activeProducts.slice(0, 50).map(p => {
        const parts = [`"${p.tenSanPham}"`, `Mã: ${p.maSanPham}`];
        if (p.giaBan) parts.push(`Giá: ${Number(p.giaBan).toLocaleString('vi-VN')}đ`);
        if (p.danhMuc?.tenDanhMuc) parts.push(`DM: ${p.danhMuc.tenDanhMuc}`);
        if (p.thuongHieu?.tenThuongHieu) parts.push(`TH: ${p.thuongHieu.tenThuongHieu}`);
        if (p.chatLieu?.tenChatLieu) parts.push(`CL: ${p.chatLieu.tenChatLieu}`);
        if (p.deGiay?.loaiDe) parts.push(`Đế: ${p.deGiay.loaiDe}`);
        return parts.join(' | ');
      }).join('\n');

      // Build product variant info (sizes, colors, stock for each product)
      const variantMap = {};
      for (const v of this.shopData.productDetails) {
        if (v.trangThai !== 1 && v.trangThai !== true) continue;
        const pName = v.sanPham?.tenSanPham || v.sanPham?.maSanPham || 'Unknown';
        if (!variantMap[pName]) variantMap[pName] = { sizes: new Set(), colors: new Set(), prices: [], stock: 0 };
        if (v.kichCo?.tenKichCo) variantMap[pName].sizes.add(v.kichCo.tenKichCo);
        if (v.mauSac?.tenMauSac) variantMap[pName].colors.add(v.mauSac.tenMauSac);
        if (v.giaBan) variantMap[pName].prices.push(Number(v.giaBan));
        if (v.soLuong) variantMap[pName].stock += v.soLuong;
      }

      const variantInfo = Object.entries(variantMap).slice(0, 50).map(([name, info]) => {
        const minPrice = Math.min(...info.prices);
        const maxPrice = Math.max(...info.prices);
        const priceStr = minPrice === maxPrice
          ? `${minPrice.toLocaleString('vi-VN')}đ`
          : `${minPrice.toLocaleString('vi-VN')}đ - ${maxPrice.toLocaleString('vi-VN')}đ`;
        return `"${name}": Size [${[...info.sizes].sort((a,b) => parseFloat(a)-parseFloat(b)).join(', ')}] | Màu [${[...info.colors].join(', ')}] | Giá: ${priceStr} | Tồn kho: ${info.stock}`;
      }).join('\n');

      // Build voucher info (detailed) - include all non-disabled vouchers
      const now = new Date();
      const activeVouchers = this.shopData.vouchers.filter(v => {
        // Exclude explicitly disabled vouchers
        if (v.trangThai === 0 || v.trangThai === false) return false;
        // Include vouchers that are currently running (date-based)
        if (v.ngayKetThuc) {
          const endDate = new Date(v.ngayKetThuc);
          if (endDate < now) return false; // Already expired
        }
        return true;
      });
      const voucherInfo = activeVouchers.slice(0, 15).map(v => {
        const parts = [];
        if (v.tenVoucher) parts.push(`"${v.tenVoucher}"`);
        parts.push(`Mã: ${v.maVoucher || v.code || 'N/A'}`);
        if (v.loaiGiamGia === 'PHAN_TRAM' || v.loaiGiam === 'PERCENT') {
          parts.push(`Giảm: ${v.giaTriGiam || v.discount}%`);
        } else if (v.giaTriGiam || v.discount) {
          parts.push(`Giảm: ${Number(v.giaTriGiam || v.discount).toLocaleString('vi-VN')}đ`);
        }
        if (v.giaTriGiamToiThieu) parts.push(`Đơn tối thiểu: ${Number(v.giaTriGiamToiThieu).toLocaleString('vi-VN')}đ`);
        if (v.giaTriGiamToiDa) parts.push(`Giảm tối đa: ${Number(v.giaTriGiamToiDa).toLocaleString('vi-VN')}đ`);
        if (v.soLuong != null) parts.push(`Còn: ${v.soLuong} lượt`);
        const start = v.ngayBatDau || v.startDate;
        const end = v.ngayKetThuc || v.endDate;
        if (start) parts.push(`Từ: ${start.substring(0, 10)}`);
        if (end) parts.push(`Đến: ${end.substring(0, 10)}`);
        return parts.join(' | ');
      }).join('\n');

      // Build promotion (khuyến mãi) info - include non-disabled, non-expired
      const activePromos = this.shopData.promotions.filter(p => {
        if (p.trangThai === 0 || p.trangThai === false) return false;
        if (p.ngayKetThuc) {
          const endDate = new Date(p.ngayKetThuc);
          if (endDate < now) return false;
        }
        return true;
      });
      const promoInfo = activePromos.slice(0, 10).map(p => {
        const parts = [];
        parts.push(`"${p.tenKhuyenMai || p.maKhuyenMai}"`);
        if (p.maKhuyenMai) parts.push(`Mã: ${p.maKhuyenMai}`);
        if (p.giaTri) parts.push(`Giảm: ${p.giaTri}%`);
        if (p.soLuongSanPham) parts.push(`Áp dụng: ${p.soLuongSanPham} sản phẩm`);
        if (p.ngayBatDau) parts.push(`Từ: ${p.ngayBatDau.substring(0, 10)}`);
        if (p.ngayKetThuc) parts.push(`Đến: ${p.ngayKetThuc.substring(0, 10)}`);
        return parts.join(' | ');
      }).join('\n');

      // Build discounted products from promotion details
      const discountedProducts = this.shopData.promotionDetails.slice(0, 30).map(pd => {
        const sp = pd.chiTietSanPham;
        if (!sp) return null;
        const parts = [];
        parts.push(`"${sp.sanPham?.tenSanPham || sp.maChiTiet}"`);
        if (sp.kichCo?.tenKichCo) parts.push(`Size: ${sp.kichCo.tenKichCo}`);
        if (sp.mauSac?.tenMauSac) parts.push(`Màu: ${sp.mauSac.tenMauSac}`);
        if (sp.giaGoc) parts.push(`Giá gốc: ${Number(sp.giaGoc).toLocaleString('vi-VN')}đ`);
        if (sp.giaBan) parts.push(`Giá sale: ${Number(sp.giaBan).toLocaleString('vi-VN')}đ`);
        if (sp.giaGoc && sp.giaBan) {
          const pct = Math.round((1 - sp.giaBan / sp.giaGoc) * 100);
          parts.push(`Giảm ${pct}%`);
        }
        const km = pd.khuyenMai;
        if (km?.tenKhuyenMai) parts.push(`KM: ${km.tenKhuyenMai}`);
        return parts.join(' | ');
      }).filter(Boolean).join('\n');

      // Build top sellers
      const topInfo = this.shopData.topSellers.slice(0, 10).map((t, i) =>
        `${i + 1}. ${t.tenSanPham} (${t.soLuong || t.totalSold || '?'} đã bán)`
      ).join('\n');

      // Combine into dynamic prompt
      prompt += `\n\n===== DỮ LIỆU SẢN PHẨM THỰC TẾ TỪ CỬA HÀNG (CẬP NHẬT REAL-TIME) =====`;
      prompt += `\n\nTỔNG QUAN: ${activeProducts.length} sản phẩm đang bán`;
      prompt += `\n\nDANH MỤC: ${cats || 'Chưa có dữ liệu'}`;
      prompt += `\nTHƯƠNG HIỆU: ${brandList || 'Chưa có dữ liệu'}`;
      prompt += `\nCHẤT LIỆU: ${matList || 'Chưa có dữ liệu'}`;
      prompt += `\nSIZE CÓ SẴN: ${sizeList || 'Chưa có dữ liệu'}`;
      prompt += `\nMÀU SẮC: ${colorList || 'Chưa có dữ liệu'}`;
      if (soleList) prompt += `\nLOẠI ĐẾ: ${soleList}`;

      prompt += `\n\nDANH SÁCH SẢN PHẨM:\n${productCatalog || 'Chưa có dữ liệu'}`;

      if (variantInfo) {
        prompt += `\n\nCHI TIẾT SIZE/MÀU/GIÁ/TỒN KHO:\n${variantInfo}`;
      }

      if (voucherInfo) {
        prompt += `\n\nVOUCHER ĐANG CÓ (${activeVouchers.length} voucher):\n${voucherInfo}`;
      }

      if (promoInfo) {
        prompt += `\n\nCHƯƠNG TRÌNH KHUYẾN MÃI ĐANG CHẠY (${activePromos.length} chương trình):\n${promoInfo}`;
      }

      if (discountedProducts) {
        prompt += `\n\nSẢN PHẨM ĐANG GIẢM GIÁ:\n${discountedProducts}`;
      }

      if (topInfo) {
        prompt += `\n\nTOP SẢN PHẨM BÁN CHẠY:\n${topInfo}`;
      }

      prompt += `\n\nLƯU Ý QUAN TRỌNG: Dữ liệu trên là THỰC TẾ từ hệ thống. Khi khách hỏi về sản phẩm, giá cả, tồn kho, size, màu → PHẢI trả lời dựa trên dữ liệu này. Nếu không tìm thấy sản phẩm khách hỏi trong danh sách → nói rõ "hiện tại cửa hàng chưa có sản phẩm này".`;

      return prompt;
    },
    toggleChat() {
      this.isChatOpen = !this.isChatOpen;
      if (this.isChatOpen) {
        this.hasNewMessage = false;
        this.$nextTick(() => {
          this.scrollToBottom();
          this.$refs.chatInput?.focus();
        });
      }
    },

    clearChat() {
      this.messages = [
        {
          id: Date.now(),
          type: 'bot',
          text: 'Cuộc trò chuyện mới! Hỏi tôi bất cứ điều gì nhé 😊',
          timestamp: new Date(),
          quickReplies: ['Hỏi về sản phẩm', 'Chính sách đổi trả', 'Hỏi kiến thức chung']
        }
      ];
      this.conversationHistory = [];
      this.hasStartedChat = false;
      this.currentMessage = '';
    },

    sendMessage() {
      if (!this.currentMessage.trim()) return;

      const userMessage = {
        id: Date.now(),
        type: 'user',
        text: this.currentMessage,
        timestamp: new Date()
      };

      this.messages.push(userMessage);
      this.hasStartedChat = true;

      const messageText = this.currentMessage;
      this.currentMessage = '';

      this.isTyping = true;
      this.$nextTick(() => this.scrollToBottom());

      this.askGemini(messageText);
    },

    sendQuickReply(reply) {
      this.currentMessage = reply;
      this.sendMessage();
    },

    // Build OpenAI-compatible messages for NVIDIA (history already includes current user msg)
    buildNvidiaMessages() {
      const systemPrompt = this.buildSystemPrompt();
      const messages = [{ role: 'system', content: systemPrompt }];
      for (const entry of this.conversationHistory) {
        if (entry.role === 'user') {
          messages.push({ role: 'user', content: entry.parts[0].text });
        } else if (entry.role === 'model') {
          messages.push({ role: 'assistant', content: entry.parts[0].text });
        }
      }
      return messages;
    },

    // Try NVIDIA API with a specific key and model
    async callNvidiaWithKey(apiKey, model, label) {
      const messages = this.buildNvidiaMessages();
      const response = await fetch(NVIDIA_API_URL, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${apiKey}`
        },
        body: JSON.stringify({
          model,
          messages,
          max_tokens: 1024,
          temperature: 0.8,
          top_p: 0.95,
          frequency_penalty: 0,
          presence_penalty: 0,
          stream: false
        })
      });
      if (!response.ok) {
        const errData = await response.json().catch(() => ({}));
        throw new Error(`${label} ${response.status}: ${errData?.error?.message || response.statusText}`);
      }
      const data = await response.json();
      const text = data?.choices?.[0]?.message?.content;
      if (!text) throw new Error(`${label}: Empty response`);
      return text;
    },

    async askGemini(userMessage) {
      // Add to conversation history
      this.conversationHistory.push({ role: 'user', parts: [{ text: userMessage }] });

      // Keep last 20 messages for context
      if (this.conversationHistory.length > 20) {
        this.conversationHistory = this.conversationHistory.slice(-20);
      }

      // Rate throttle: minimum 2s between API calls
      const now = Date.now();
      const elapsed = now - lastApiCall;
      if (elapsed < 2000) {
        await sleep(2000 - elapsed);
      }

      let aiText = null;

      // Strategy: K1 (Llama 3.3) → K2 (Llama 3.3) → K3 (Qwen) → K4 (Llama 3.3) → K5 (Llama 4 Maverick) → keyword
      const aiProviders = [
        { key: NVIDIA_API_KEY_1, model: NVIDIA_MODEL_1, label: 'K1-Llama3.3' },
        { key: NVIDIA_API_KEY_2, model: NVIDIA_MODEL_2, label: 'K2-Llama3.3' },
        { key: NVIDIA_API_KEY_3, model: NVIDIA_MODEL_3, label: 'K3-Qwen2.5' },
        { key: NVIDIA_API_KEY_4, model: NVIDIA_MODEL_4, label: 'K4-Llama3.3' },
        { key: NVIDIA_API_KEY_5, model: NVIDIA_MODEL_5, label: 'K5-Llama4Maverick' },
      ];

      for (const provider of aiProviders) {
        try {
          lastApiCall = Date.now();
          console.log(`[ChatBot] Trying ${provider.label}...`);
          aiText = await this.callNvidiaWithKey(provider.key, provider.model, provider.label);
          console.log(`[ChatBot] ${provider.label} success!`);
          break;
        } catch (err) {
          console.warn(`[ChatBot] ${provider.label} failed:`, err.message);
        }
      }

      this.isTyping = false;

      if (aiText) {
        this.conversationHistory.push({ role: 'model', parts: [{ text: aiText }] });
        this.messages.push({
          id: Date.now(),
          type: 'bot',
          text: aiText,
          timestamp: new Date(),
          quickReplies: this.suggestQuickReplies(userMessage)
        });
      } else {
        // All 5 AIs failed → keyword fallback
        this.generateFallbackResponse(userMessage.toLowerCase());
      }

      this.$nextTick(() => this.scrollToBottom());
    },

    suggestQuickReplies(userMessage) {
      const msg = userMessage.toLowerCase();
      if (msg.includes('size') || msg.includes('cỡ')) return ['Bảng size chi tiết', 'Tư vấn size'];
      if (msg.includes('giá') || msg.includes('bao nhiêu')) return ['Sản phẩm sale', 'Freeship'];
      if (msg.includes('giao') || msg.includes('ship')) return ['Kiểm tra đơn hàng', 'Đổi địa chỉ'];
      if (msg.includes('đổi') || msg.includes('trả')) return ['Cách đổi trả', 'Hotline hỗ trợ'];
      return ['Hỏi về sản phẩm', 'Tư vấn chọn giày'];
    },

    generateFallbackResponse(messageText) {
      const msg = messageText;
      let response = null;

      // Exact key match first
      for (const [key, value] of Object.entries(this.fallbackResponses)) {
        if (key !== 'default' && msg.includes(key)) { response = value; break; }
      }

      if (!response) {
        // Greeting
        if (/\b(chào|hello|hi|xin chào|hey)\b/.test(msg)) {
          response = { text: 'Chào bạn! 👋 Rất vui được hỗ trợ. Bạn muốn tìm hiểu gì về giày nam MAN SHOES nào?', quickReplies: ['Hỏi về sản phẩm', 'Tư vấn chọn giày', 'Chính sách đổi trả'] };
        }
        // Thanks
        else if (/\b(cảm ơn|thank|cám ơn|tks|thanks)\b/.test(msg)) {
          response = { text: 'Không có gì! 😊 Rất vui được hỗ trợ bạn. Nếu cần thêm, cứ hỏi nhé!', quickReplies: ['Hỏi về sản phẩm', 'Thông tin giao hàng'] };
        }
        // Size / fit
        else if (/\b(size|cỡ|kích cỡ|kích thước|bàn chân|rộng|hẹp|vừa|fit)\b/.test(msg)) {
          response = this.fallbackResponses['hướng dẫn chọn size'];
        }
        // Price
        else if (/\b(giá|bao nhiêu|tiền|rẻ|đắt|sale|giảm giá|khuyến mãi|mã giảm|voucher|ưu đãi|discount)\b/.test(msg)) {
          response = { text: 'Khoảng giá tại MAN SHOES:\n\n💰 Dưới 1 triệu: Giày lười, sandal\n💰 1-2 triệu: Sneaker, giày thể thao\n💰 2-3 triệu: Giày công sở, boot\n💰 3-5 triệu: Giày tây da thật\n\n🔥 Hiện có nhiều ưu đãi giảm đến 50%!\n📦 Freeship đơn từ 300K', quickReplies: ['Sản phẩm dưới 1 triệu', 'Hỏi về sản phẩm'] };
        }
        // Shipping / delivery
        else if (/\b(giao|ship|vận chuyển|giao hàng|bao lâu|mấy ngày|cod|freeship)\b/.test(msg)) {
          response = this.fallbackResponses['thông tin giao hàng'];
        }
        // Return / exchange
        else if (/\b(đổi|trả|hoàn|bảo hành|lỗi|hư|hỏng|return|exchange)\b/.test(msg)) {
          response = this.fallbackResponses['chính sách đổi trả'];
        }
        // Consult / suggest
        else if (/\b(tư vấn|chọn giày|gợi ý|recommend|nên mua|phù hợp|hợp với)\b/.test(msg)) {
          response = this.fallbackResponses['tư vấn chọn giày'];
        }
        // Product types
        else if (/\b(sneaker|giày thể thao|chạy bộ|tập gym|adidas|nike|thể thao)\b/.test(msg)) {
          response = { text: '👟 **Sneaker & Giày Thể Thao** tại MAN SHOES:\n\n- Sneaker trẻ trung, năng động\n- Giày chạy bộ đế EVA siêu nhẹ\n- Giày tập gym chống trơn\n- Chất liệu mesh thoáng khí\n- Đế cao su chống mài mòn\n\n💰 Giá từ 800K - 2.5 triệu', quickReplies: ['Hướng dẫn chọn size', 'Giá cả', 'Tư vấn chọn giày'] };
        }
        else if (/\b(công sở|văn phòng|đi làm|lịch sự|tây|da thật)\b/.test(msg)) {
          response = { text: '👞 **Giày Công Sở & Giày Tây** MAN SHOES:\n\n- Da thật 100%, bảo hành 12 tháng\n- Thiết kế lịch lãm, sang trọng\n- Đế cao su êm ái\n- Phù hợp: doanh nhân, văn phòng, sự kiện\n\n💰 Giá từ 1.5 triệu - 5 triệu', quickReplies: ['Hướng dẫn chọn size', 'Chất liệu sản phẩm'] };
        }
        else if (/\b(boot|cao cổ|cá tính|nam tính)\b/.test(msg)) {
          response = { text: '🥾 **Giày Boot Nam** MAN SHOES:\n\n- Chelsea boot, combat boot, desert boot\n- Da thật / da tổng hợp cao cấp\n- Đế cao su chống trơn\n- Phong cách cá tính, nam tính\n\n💰 Giá từ 1.2 triệu - 4 triệu', quickReplies: ['Hướng dẫn chọn size', 'Tư vấn chọn giày'] };
        }
        else if (/\b(lười|slip.?on|tiện|moccasin)\b/.test(msg)) {
          response = { text: '🥿 **Giày Lười Nam** MAN SHOES:\n\n- Slip-on tiện lợi, dễ mang\n- Chất liệu da / vải cao cấp\n- Đế memory foam êm ái\n- Phù hợp đi chơi, dạo phố\n\n💰 Giá từ 500K - 1.8 triệu', quickReplies: ['Hướng dẫn chọn size', 'Hỏi về sản phẩm'] };
        }
        // Material
        else if (/\b(chất liệu|da|vải|mesh|đế|lót|foam|material)\b/.test(msg)) {
          response = { text: '🔍 **Chất liệu MAN SHOES:**\n\n🔹 Upper: Da thật 100% / Mesh thoáng khí / Da tổng hợp\n🔹 Đế: Cao su EVA siêu nhẹ, chống trơn\n🔹 Lót: Memory foam êm ái\n🔹 Bảo hành: 12 tháng\n\nTất cả sản phẩm đều đạt tiêu chuẩn chất lượng cao!', quickReplies: ['Hỏi về sản phẩm', 'Chính sách đổi trả'] };
        }
        // Color
        else if (/\b(màu|color|đen|trắng|xám|đỏ|xanh|nâu)\b/.test(msg)) {
          response = { text: '🎨 **Màu sắc có sẵn:**\n\n⚫ Đen · ⚪ Trắng · 🔘 Xám\n🔴 Đỏ · 🔵 Xanh dương · 🟢 Xanh lá\n🟡 Vàng · 🟤 Nâu · 🟠 Cam\n\nMàu phổ biến nhất: Đen, Trắng, Xám. Bạn thích màu nào?', quickReplies: ['Hỏi về sản phẩm', 'Tư vấn chọn giày'] };
        }
        // Order / tracking
        else if (/\b(đơn hàng|theo dõi|tracking|đặt hàng|mua|order)\b/.test(msg)) {
          response = { text: '📦 **Về đơn hàng:**\n\nĐể kiểm tra đơn hàng, bạn có thể:\n1️⃣ Đăng nhập tài khoản → Lịch sử đơn hàng\n2️⃣ Gọi hotline: 1900.636.999\n3️⃣ Email: contact@manshoes.vn\n\nHỗ trợ 8h - 22h hàng ngày!', quickReplies: ['Thông tin giao hàng', 'Chính sách đổi trả'] };
        }
        // Payment
        else if (/\b(thanh toán|payment|vnpay|momo|zalopay|chuyển khoản|thẻ)\b/.test(msg)) {
          response = { text: '💳 **Phương thức thanh toán:**\n\n💵 COD - Thanh toán khi nhận hàng\n📱 VNPAY / MoMo / ZaloPay\n🏦 Chuyển khoản ngân hàng\n💳 Thẻ tín dụng / ghi nợ\n\nTất cả đều an toàn và bảo mật!', quickReplies: ['Thông tin giao hàng', 'Hỏi về sản phẩm'] };
        }
        // Store / address
        else if (/\b(cửa hàng|chi nhánh|địa chỉ|ở đâu|store|showroom)\b/.test(msg)) {
          response = { text: '🏪 **MAN SHOES** có 15+ chi nhánh toàn quốc!\n\nĐể biết chi nhánh gần nhất:\n📞 Hotline: 1900.636.999\n🌐 manshoes.vn/stores\n\n⏰ Giờ mở cửa: 8h - 22h hàng ngày', quickReplies: ['Hỏi về sản phẩm', 'Thông tin giao hàng'] };
        }
      }

      // Final fallback
      if (!response) {
        response = this.fallbackResponses['default'];
      }

      this.messages.push({
        id: Date.now(),
        type: 'bot',
        text: response.text,
        timestamp: new Date(),
        quickReplies: response.quickReplies
      });

      if (!this.isChatOpen) {
        this.hasNewMessage = true;
      }

      this.$nextTick(() => this.scrollToBottom());
    },

    formatMessageText(text) {
      return text
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
        .replace(/\n/g, '<br>');
    },

    scrollToBottom() {
      const container = this.$refs.chatMessages;
      if (container) {
        container.scrollTop = container.scrollHeight;
      }
    },

    formatTime(date) {
      return new Intl.DateTimeFormat('vi-VN', {
        hour: '2-digit',
        minute: '2-digit'
      }).format(date);
    }
  }
}
</script>

<style scoped>
/* ========== Chatbot Container ========== */
.cb {
  position: fixed;
  bottom: 5.5rem;
  right: 1.5rem;
  z-index: 9998;
  font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
}

/* ========== Toggle Button ========== */
.cb-toggle {
  width: 56px;
  height: 56px;
  border-radius: 16px;
  background: linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%);
  border: none;
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 24px rgba(99, 102, 241, 0.4), 0 2px 8px rgba(0, 0, 0, 0.08);
  transition: transform 0.25s, box-shadow 0.25s;
  position: relative;
}

.cb-toggle:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 30px rgba(99, 102, 241, 0.5), 0 4px 12px rgba(0, 0, 0, 0.1);
}

.cb-toggle:active {
  transform: scale(0.95);
}

.cb-toggle-icon {
  display: flex;
  align-items: center;
  justify-content: center;
}

.cb-toggle-icon svg {
  width: 24px;
  height: 24px;
}

.cb-toggle--notif {
  animation: cb-pulse 2s ease-in-out infinite;
}

.cb-notif-dot {
  position: absolute;
  top: -2px;
  right: -2px;
  width: 14px;
  height: 14px;
  background: #ef4444;
  border-radius: 50%;
  border: 2.5px solid #fff;
  animation: cb-dot-ping 1.5s ease-in-out infinite;
}

/* Icon transition */
.cb-icon-enter-active, .cb-icon-leave-active {
  transition: transform 0.2s ease, opacity 0.2s ease;
}
.cb-icon-enter-from {
  transform: rotate(-90deg) scale(0.5);
  opacity: 0;
}
.cb-icon-leave-to {
  transform: rotate(90deg) scale(0.5);
  opacity: 0;
}

/* ========== Chat Window ========== */
.cb-window {
  position: absolute;
  bottom: 68px;
  right: 0;
  width: 380px;
  height: 560px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.12), 0 0 0 1px rgba(0, 0, 0, 0.04);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* Window transition */
.cb-window-enter-active {
  transition: all 0.3s cubic-bezier(0.34, 1.56, 0.64, 1);
}
.cb-window-leave-active {
  transition: all 0.2s ease-in;
}
.cb-window-enter-from {
  opacity: 0;
  transform: translateY(12px) scale(0.92);
}
.cb-window-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.95);
}

/* ========== Header ========== */
.cb-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.85rem 1rem;
  background: linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%);
  color: #fff;
  flex-shrink: 0;
}

.cb-header-left {
  display: flex;
  align-items: center;
  gap: 0.65rem;
}

.cb-avatar {
  width: 36px;
  height: 36px;
  background: rgba(255, 255, 255, 0.2);
  backdrop-filter: blur(4px);
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.cb-avatar svg {
  width: 20px;
  height: 20px;
}

.cb-header-info {
  display: flex;
  flex-direction: column;
}

.cb-header-title {
  font-weight: 700;
  font-size: 0.95rem;
  line-height: 1.2;
}

.cb-header-status {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  font-size: 0.72rem;
  opacity: 0.9;
  font-weight: 500;
}

.cb-status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #34d399;
  flex-shrink: 0;
}

.cb-status-dot--typing {
  background: #fbbf24;
  animation: cb-dot-ping 1s ease-in-out infinite;
}

.cb-header-actions {
  display: flex;
  gap: 0.25rem;
}

.cb-header-btn {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.12);
  border: none;
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.15s;
}

.cb-header-btn:hover {
  background: rgba(255, 255, 255, 0.25);
}

.cb-header-btn svg {
  width: 16px;
  height: 16px;
}

/* ========== Messages Area ========== */
.cb-messages {
  flex: 1;
  padding: 0.85rem;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
  background: #f8f9fb;
  scroll-behavior: smooth;
}

.cb-messages::-webkit-scrollbar {
  width: 4px;
}

.cb-messages::-webkit-scrollbar-thumb {
  background: #d1d5db;
  border-radius: 4px;
}

/* ========== AI Badge ========== */
.cb-ai-badge {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  margin-top: 0.45rem;
  padding: 0.25rem 0.6rem;
  background: linear-gradient(135deg, #eef2ff, #e0e7ff);
  border: 1px solid #c7d2fe;
  border-radius: 12px;
  font-size: 0.7rem;
  font-weight: 600;
  color: #4f46e5;
}

.cb-ai-badge svg {
  width: 12px;
  height: 12px;
}

/* Welcome card */
.cb-welcome {
  text-align: center;
  padding: 1rem 0.5rem 0.25rem;
}

.cb-welcome-emoji {
  font-size: 2rem;
  margin-bottom: 0.35rem;
}

.cb-welcome-title {
  margin: 0 0 0.25rem;
  font-size: 1.05rem;
  font-weight: 700;
  color: #1e293b;
}

.cb-welcome-text {
  margin: 0;
  font-size: 0.82rem;
  color: #64748b;
  line-height: 1.45;
}

/* ========== Messages ========== */
.cb-msg {
  display: flex;
  gap: 0.45rem;
  animation: cb-slide-up 0.25s ease;
}

.cb-msg--user {
  justify-content: flex-end;
}

.cb-msg--bot {
  justify-content: flex-start;
}

.cb-msg-avatar {
  width: 26px;
  height: 26px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
  margin-top: 2px;
}

.cb-msg-avatar svg {
  width: 14px;
  height: 14px;
}

.cb-msg-body {
  max-width: 78%;
  display: flex;
  flex-direction: column;
}

.cb-msg--user .cb-msg-body {
  align-items: flex-end;
}

.cb-msg-bubble {
  padding: 0.6rem 0.85rem;
  border-radius: 14px;
  font-size: 0.84rem;
  line-height: 1.5;
  word-break: break-word;
}

.cb-msg-bubble p {
  margin: 0;
}

.cb-msg--user .cb-msg-bubble {
  background: linear-gradient(135deg, #6366f1, #818cf8);
  color: #fff;
  border-bottom-right-radius: 4px;
}

.cb-msg--bot .cb-msg-bubble {
  background: #fff;
  color: #334155;
  border-bottom-left-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
  border: 1px solid #f1f5f9;
}

.cb-msg-time {
  font-size: 0.65rem;
  color: #94a3b8;
  margin-top: 0.15rem;
  padding: 0 0.25rem;
}

/* Quick Replies */
.cb-quick-replies {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem;
  margin-top: 0.4rem;
}

.cb-qr-btn {
  padding: 0.35rem 0.65rem;
  border-radius: 10px;
  border: 1.5px solid #e0e7ff;
  background: #eef2ff;
  color: #4f46e5;
  font-size: 0.76rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
  white-space: nowrap;
}

.cb-qr-btn:hover {
  background: #6366f1;
  color: #fff;
  border-color: #6366f1;
  transform: translateY(-1px);
}

/* Typing indicator */
.cb-typing {
  display: flex;
  gap: 4px;
  padding: 0.65rem 0.85rem;
  background: #fff;
  border-radius: 14px;
  border-bottom-left-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
  border: 1px solid #f1f5f9;
}

.cb-typing span {
  width: 7px;
  height: 7px;
  background: #94a3b8;
  border-radius: 50%;
  animation: cb-typing 1.2s infinite ease-in-out;
}

.cb-typing span:nth-child(2) { animation-delay: 0.15s; }
.cb-typing span:nth-child(3) { animation-delay: 0.3s; }

/* ========== Quick Actions ========== */
.cb-actions {
  padding: 0.5rem 0.85rem 0.15rem;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  background: #fff;
  border-top: 1px solid #f1f5f9;
  flex-shrink: 0;
}

.cb-action-btn {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.55rem 0.75rem;
  background: #fff;
  border: 1.5px solid #e5e7eb;
  border-radius: 10px;
  cursor: pointer;
  font-size: 0.84rem;
  font-weight: 500;
  color: #334155;
  transition: all 0.15s;
  text-align: left;
}

.cb-action-btn:hover {
  background: #f5f3ff;
  border-color: #c7d2fe;
  color: #4f46e5;
  transform: translateX(2px);
}

.cb-action-icon {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 0.95rem;
  flex-shrink: 0;
}

.cb-action-icon--product { background: #fef3c7; }
.cb-action-icon--return { background: #dbeafe; }
.cb-action-icon--shipping { background: #d1fae5; }
.cb-action-icon--consult { background: #ede9fe; }

.cb-action-text {
  flex: 1;
}

.cb-action-arrow {
  width: 14px;
  height: 14px;
  color: #cbd5e1;
  flex-shrink: 0;
  transition: color 0.15s;
}

.cb-action-btn:hover .cb-action-arrow {
  color: #6366f1;
}

/* ========== Input ========== */
.cb-input {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.65rem 0.85rem;
  background: #fff;
  border-top: 1px solid #f1f5f9;
  flex-shrink: 0;
}

.cb-input-field {
  flex: 1;
  padding: 0.6rem 0.85rem;
  border: 1.5px solid #e5e7eb;
  border-radius: 12px;
  outline: none;
  font-size: 0.84rem;
  font-family: inherit;
  color: #1e293b;
  background: #f8f9fb;
  transition: border-color 0.15s, background 0.15s;
}

.cb-input-field::placeholder {
  color: #94a3b8;
}

.cb-input-field:focus {
  border-color: #a5b4fc;
  background: #fff;
}

.cb-send-btn {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  border: none;
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s, opacity 0.15s;
  flex-shrink: 0;
}

.cb-send-btn:hover:not(:disabled) {
  transform: scale(1.06);
}

.cb-send-btn:active:not(:disabled) {
  transform: scale(0.94);
}

.cb-send-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.cb-send-btn svg {
  width: 17px;
  height: 17px;
}

/* ========== Animations ========== */
@keyframes cb-pulse {
  0%, 100% { box-shadow: 0 6px 24px rgba(99, 102, 241, 0.4); }
  50% { box-shadow: 0 6px 32px rgba(99, 102, 241, 0.6), 0 0 0 8px rgba(99, 102, 241, 0.08); }
}

@keyframes cb-dot-ping {
  0%, 100% { transform: scale(1); opacity: 1; }
  50% { transform: scale(1.3); opacity: 0.7; }
}

@keyframes cb-slide-up {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes cb-typing {
  0%, 60%, 100% { transform: translateY(0); }
  30% { transform: translateY(-6px); }
}

/* ========== Responsive ========== */
@media (max-width: 480px) {
  .cb {
    bottom: 1rem;
    right: 1rem;
  }

  .cb-window {
    width: calc(100vw - 2rem);
    height: 75vh;
    bottom: 66px;
  }

  .cb-msg-body {
    max-width: 85%;
  }
}
</style>