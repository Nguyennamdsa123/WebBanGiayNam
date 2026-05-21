<script setup>
import arrowRight from '@/assets/icons/arrow-right.svg';
import UserButton from '@/components/user/UserButton.vue';
import { statistics } from '@/constants/index';
import axios from 'axios';
import { onMounted, onUnmounted, ref } from 'vue';
import { useRouter } from 'vue-router';

const shoesCards = ref([]);
const currentIndex = ref(0);
const currentProduct = ref(null);
const loading = ref(true);

const router = useRouter();
let autoSlideInterval = null;

const FALLBACK_IMG =
    "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='400' height='300'%3E%3Crect width='400' height='300' fill='%230a0a1a'/%3E%3Ctext x='200' y='150' text-anchor='middle' dominant-baseline='middle' font-family='Arial' font-size='24' fill='%23ef4444'%3EMAN SHOES%3C/text%3E%3C/svg%3E";

// Pre-generate star positions deterministically
const stars = Array.from({ length: 90 }, (_, i) => ({
    id: i,
    x: +((i * 137.508) % 100).toFixed(2),
    y: +((i * 97.347) % 100).toFixed(2),
    size: (i % 3) + 1,
    delay: +((i * 0.07) % 4).toFixed(2),
    duration: +(2 + (i % 5) * 0.6).toFixed(1)
}));

// Shooting stars config
const shootingStars = Array.from({ length: 10 }, (_, i) => ({
    id: i,
    top: 4 + i * 9,
    delay: i * 1.8,
    duration: +(2.2 + (i % 3) * 0.7).toFixed(1)
}));

const goToProducts = () => router.push('/products');

const handleImgError = (e) => {
    e.target.onerror = null;
    e.target.src = FALLBACK_IMG;
};

const selectProduct = (index) => {
    currentIndex.value = index;
    currentProduct.value = shoesCards.value[index];
};

const startAutoSlide = () => {
    autoSlideInterval = setInterval(() => {
        if (shoesCards.value.length > 1) {
            selectProduct((currentIndex.value + 1) % shoesCards.value.length);
        }
    }, 4000);
};

const formatPrice = (price) => {
    if (!price) return '';
    return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(price);
};

onMounted(async () => {
    try {
        loading.value = true;
        const [productsRes, detailsRes, imagesRes] = await Promise.all([
            axios.get('http://localhost:8080/api/san-pham?trangThai=1'),
            axios.get('http://localhost:8080/api/san-pham-chi-tiet'),
            axios.get('http://localhost:8080/hinh-anh')
        ]);

        const imageMap = new Map();
        imagesRes.data.forEach((img) => {
            imageMap.set(img.id, img.fullUrl || `http://localhost:8080${img.duongDan}`);
        });

        const productMap = new Map();
        productsRes.data.forEach((p) => productMap.set(p.id, p));

        const cards = [];
        detailsRes.data
            .filter((d) => d.trangThai === 1 && d.sanPham?.trangThai === 1)
            .forEach((detail) => {
                const productId = detail.sanPham?.id;
                if (!productId || cards.find((c) => c.productId === productId)) return;
                const product = productMap.get(productId);
                if (!product) return;

                let imgUrl = null;
                if (detail.hinhAnh) {
                    if (typeof detail.hinhAnh === 'object' && detail.hinhAnh !== null) {
                        if (detail.hinhAnh.id) imgUrl = imageMap.get(detail.hinhAnh.id);
                        else if (detail.hinhAnh.fullUrl) imgUrl = detail.hinhAnh.fullUrl;
                        else if (detail.hinhAnh.duongDan) {
                            const d = detail.hinhAnh.duongDan;
                            imgUrl = d.startsWith('http') ? d : 'http://localhost:8080' + d;
                        }
                    } else if (typeof detail.hinhAnh === 'number') {
                        imgUrl = imageMap.get(detail.hinhAnh);
                    }
                }

                if (imgUrl) {
                    cards.push({
                        id: detail.id,
                        productId,
                        imgUrl,
                        name: product.tenSanPham || 'Man Shoes',
                        brand: product.thuongHieu?.tenThuongHieu || '',
                        price: detail.giaBan || 0
                    });
                }
            });

        shoesCards.value = cards.slice(0, 6);
        if (cards.length > 0) {
            currentProduct.value = cards[0];
            startAutoSlide();
        }
    } catch (err) {
        console.error('Hero error:', err);
    } finally {
        loading.value = false;
    }
});

onUnmounted(() => {
    if (autoSlideInterval) clearInterval(autoSlideInterval);
});
</script>

<template>
    <section class="hero-wrapper">
        <!-- ===== LEFT PANEL ===== -->
        <div class="hero-left">
            <div class="badge-pill">
                <span class="badge-dot"></span>
                <span>Bộ Sưu Tập Năm 2026</span>
            </div>

            <h1 class="hero-title">
                <span class="title-light">Giày Nam</span>
                <span class="title-brand">MAN SHOES</span>
                <span class="title-sub">Phong Cách &amp; Đẳng Cấp</span>
            </h1>

            <p class="hero-desc">
                Khám phá bộ sưu tập giày nam cao cấp, thiết kế hiện đại,<br />
                chất lượng vượt trội dành riêng cho phái mạnh.
            </p>

            <div class="hero-actions">
                <UserButton :iconUrl="arrowRight" @click="goToProducts">Mua ngay</UserButton>
                <button class="btn-outline" @click="goToProducts">Xem bộ sưu tập</button>
            </div>

            <div class="hero-stats">
                <div v-for="stat in statistics" :key="stat.label" class="stat-item">
                    <span class="stat-value">{{ stat.value }}</span>
                    <span class="stat-label">{{ stat.label }}</span>
                </div>
            </div>
        </div>

        <!-- ===== RIGHT PANEL ===== -->
        <div class="hero-right">
            <!-- Dot grid texture -->
            <div class="dot-grid" aria-hidden="true"></div>

            <!-- Aurora light bands -->
            <div class="aurora" aria-hidden="true">
                <div class="a-band a1"></div>
                <div class="a-band a2"></div>
                <div class="a-band a3"></div>
            </div>

            <!-- Starfield -->
            <div class="stars-field" aria-hidden="true">
                <span
                    v-for="star in stars"
                    :key="star.id"
                    class="star"
                    :style="`left:${star.x}%;top:${star.y}%;width:${star.size}px;height:${star.size}px;animation-delay:${star.delay}s;animation-duration:${star.duration}s`"
                ></span>
            </div>

            <!-- Shooting stars -->
            <div class="shooting-field" aria-hidden="true">
                <span
                    v-for="s in shootingStars"
                    :key="s.id"
                    class="shooting-star"
                    :style="`top:${s.top}%;animation-delay:${s.delay}s;animation-duration:${s.duration}s`"
                ></span>
            </div>

            <!-- Neon rings with orbiting comet heads -->
            <div class="nring nr-outer" aria-hidden="true"></div>
            <div class="nring nr-mid"   aria-hidden="true"></div>
            <div class="nring nr-inner" aria-hidden="true"></div>

            <!-- Orbiting particle tracks -->
            <div class="orbit-track ot-outer" aria-hidden="true">
                <span class="op" style="--a:0"></span>
                <span class="op" style="--a:1"></span>
                <span class="op" style="--a:2"></span>
            </div>
            <div class="orbit-track ot-inner" aria-hidden="true">
                <span class="op-inner" style="--a:0"></span>
                <span class="op-inner" style="--a:1"></span>
            </div>

            <!-- Shoe stage -->
            <div class="shoe-stage">
                <!-- Platform glow -->
                <div class="platform" aria-hidden="true"></div>

                <!-- Loading skeleton -->
                <div v-if="loading" class="shoe-skeleton"></div>

                <!-- Shoe + floating sparks -->
                <transition v-else name="shoe-swap" mode="out-in">
                    <div class="shoe-wrap" :key="currentIndex">
                        <img
                            class="shoe-img"
                            :src="currentProduct?.imgUrl || FALLBACK_IMG"
                            :alt="currentProduct?.name || 'Man Shoes'"
                            @error="handleImgError"
                        />
                        <span v-for="p in 8" :key="p" class="spark" :style="`--p:${p}`" aria-hidden="true"></span>
                    </div>
                </transition>

            </div>

            <!-- Product card -->
            <transition name="card-slide" mode="out-in">
                <div v-if="currentProduct && !loading" class="product-card" :key="currentIndex + '-c'">
                    <div class="pc-header">
                        <span class="pc-brand">{{ currentProduct.brand || 'MAN SHOES' }}</span>
                        <span class="pc-badge">2026</span>
                    </div>
                    <div class="pc-name">{{ currentProduct.name }}</div>
                    <div class="pc-footer">
                        <span class="pc-price">{{ formatPrice(currentProduct.price) }}</span>
                        <button class="pc-cta" @click="router.push(`/product/${currentProduct.productId}`)">Mua ngay →</button>
                    </div>
                </div>
            </transition>

            <!-- Floating feature badges -->
            <div class="ftag ftag-quality" aria-hidden="true">
                <div class="ftag-icon quality-icon">✦</div>
                <div class="ftag-text">
                    <div class="ft-title">Premium</div>
                    <div class="ft-sub">Chất lượng cao cấp</div>
                </div>
            </div>
            <div class="ftag ftag-design" aria-hidden="true">
                <div class="ftag-icon design-icon">◈</div>
                <div class="ftag-text">
                    <div class="ft-title">Design 2026</div>
                    <div class="ft-sub">Thiết kế hiện đại</div>
                </div>
            </div>
            <div class="ftag ftag-delivery" aria-hidden="true">
                <div class="ftag-icon delivery-icon">⟳</div>
                <div class="ftag-text">
                    <div class="ft-title">Free Ship</div>
                    <div class="ft-sub">Toàn quốc</div>
                </div>
            </div>

            <!-- Thumbnail strip with progress -->
            <div v-if="shoesCards.length > 1" class="thumb-strip">
                <button
                    v-for="(shoe, idx) in shoesCards"
                    :key="shoe.id"
                    class="thumb-btn"
                    :class="{ active: idx === currentIndex }"
                    @click="selectProduct(idx)"
                    :aria-label="shoe.name"
                >
                    <img :src="shoe.imgUrl" :alt="shoe.name" @error="handleImgError" />
                    <div v-if="idx === currentIndex" class="thumb-progress" :key="currentIndex + '-p'"></div>
                </button>
            </div>
        </div>
    </section>
</template>

<style lang="scss" scoped>
/* ===================== WRAPPER ===================== */
.hero-wrapper {
    display: flex;
    min-height: 100vh;
    width: 100%;

    @media (max-width: 1024px) { flex-direction: column; }
}

/* ===================== LEFT PANEL ===================== */
.hero-left {
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: 1.6rem;
    padding: 7rem 3rem 3rem 5rem;
    width: 42%;
    background: #fff;
    position: relative;
    z-index: 2;

    @media (max-width: 1280px) { padding: 7rem 2rem 3rem 3rem; }
    @media (max-width: 1024px) { width: 100%; padding: 6rem 2rem 3rem; }
    @media (max-width: 640px)  { padding: 5rem 1.5rem 2.5rem; }
}

.badge-pill {
    display: inline-flex;
    align-items: center;
    gap: 0.5rem;
    background: linear-gradient(135deg, rgba(239,68,68,.07), rgba(220,38,38,.12));
    border: 1px solid rgba(239,68,68,.22);
    padding: .4rem 1rem;
    border-radius: 100px;
    width: fit-content;

    span:last-child {
        font-size: .72rem;
        font-weight: 700;
        color: #dc2626;
        text-transform: uppercase;
        letter-spacing: .1em;
    }
}

.badge-dot {
    width: 8px; height: 8px;
    background: #ef4444;
    border-radius: 50%;
    animation: blink 2s ease-in-out infinite;
}

.hero-title {
    display: flex;
    flex-direction: column;
    line-height: 1.08;
    margin: 0;

    .title-light {
        font-size: clamp(2.4rem, 4.5vw, 4.2rem);
        font-weight: 900;
        color: #111827;
        letter-spacing: -.02em;
    }
    .title-brand {
        font-size: clamp(2.4rem, 4.5vw, 4.2rem);
        font-weight: 900;
        background: linear-gradient(135deg, #ef4444, #b91c1c);
        -webkit-background-clip: text;
        -webkit-text-fill-color: transparent;
        background-clip: text;
        letter-spacing: -.02em;
    }
    .title-sub {
        font-size: clamp(1.1rem, 2.2vw, 1.9rem);
        font-weight: 700;
        color: #374151;
        margin-top: .3rem;
    }
}

.hero-desc {
    color: #6b7280;
    font-size: 1rem;
    line-height: 1.8;
    max-width: 420px;
    margin: 0;
}

.hero-actions {
    display: flex;
    align-items: center;
    gap: 1rem;
    flex-wrap: wrap;
}

.btn-outline {
    padding: .72rem 1.5rem;
    border: 2px solid #e5e7eb;
    border-radius: 100px;
    background: transparent;
    color: #374151;
    font-weight: 600;
    font-size: .9rem;
    cursor: pointer;
    transition: all .2s ease;

    &:hover { border-color: #ef4444; color: #ef4444; }
}

.hero-stats {
    display: flex;
    gap: 2.5rem;
    flex-wrap: wrap;
    padding-top: 1.5rem;
    border-top: 1px solid #f3f4f6;

    .stat-item { display: flex; flex-direction: column; }
    .stat-value { font-size: 1.8rem; font-weight: 900; color: #111827; line-height: 1; }
    .stat-label { font-size: .85rem; color: #9ca3af; margin-top: .2rem; }
}

/* ===================== RIGHT PANEL ===================== */
.hero-right {
    flex: 1;
    position: relative;
    overflow: hidden;
    background: linear-gradient(160deg, #03030f 0%, #0a0218 30%, #140308 70%, #04000e 100%);
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 60vh;

    @media (max-width: 1024px) { min-height: 75vw; }
    @media (max-width: 640px)  { min-height: 90vw; }
}

.dot-grid {
    position: absolute;
    inset: 0;
    background-image: radial-gradient(circle, rgba(255,255,255,.025) 1px, transparent 1px);
    background-size: 36px 36px;
    pointer-events: none;
    z-index: 1;
}

/* ===================== AURORA ===================== */
.aurora {
    position: absolute;
    inset: 0;
    pointer-events: none;
    z-index: 2;
}

.a-band {
    position: absolute;
    border-radius: 50%;
    filter: blur(90px);
    will-change: transform, opacity;
}
.a1 {
    width: 140%; height: 60%;
    top: -20%; left: -20%;
    background: linear-gradient(130deg, rgba(180,20,20,.22) 0%, rgba(220,38,38,.1) 45%, transparent 70%);
    animation: aurora-wave 18s ease-in-out infinite;
}
.a2 {
    width: 110%; height: 55%;
    bottom: -18%; right: -12%;
    background: linear-gradient(310deg, rgba(80,0,200,.12) 0%, rgba(110,40,180,.07) 50%, transparent 70%);
    animation: aurora-wave 22s ease-in-out infinite reverse 4s;
}
.a3 {
    width: 85%; height: 45%;
    top: 22%; left: 8%;
    background: radial-gradient(ellipse, rgba(239,68,68,.09) 0%, transparent 70%);
    animation: aurora-pulse 14s ease-in-out infinite 7s;
}

@keyframes aurora-wave {
    0%, 100% { transform: translate(0,0) rotate(-4deg) scale(1);   opacity: .65; }
    33%       { transform: translate(5%,8%) rotate(3deg) scale(1.07); opacity: 1;   }
    66%       { transform: translate(-4%,-5%) rotate(-2deg) scale(.93); opacity: .8; }
}
@keyframes aurora-pulse {
    0%, 100% { opacity: .3; transform: scale(1); }
    50%       { opacity: .95; transform: scale(1.35); }
}

/* ===================== STARFIELD ===================== */
.stars-field {
    position: absolute;
    inset: 0;
    pointer-events: none;
    z-index: 3;
}

.star {
    position: absolute;
    border-radius: 50%;
    background: #fff;
    animation: twinkle ease-in-out infinite;
}

/* ===================== SHOOTING STARS ===================== */
.shooting-field {
    position: absolute;
    inset: 0;
    pointer-events: none;
    overflow: hidden;
    z-index: 3;
}

.shooting-star {
    position: absolute;
    left: -300px;
    width: 220px;
    height: 2px;
    border-radius: 100px;
    background: linear-gradient(90deg,
        transparent 0%,
        rgba(255,120,120,.55) 30%,
        rgba(255,210,210,.95) 80%,
        #fff 100%
    );
    animation: shoot linear infinite;

    &::after {
        content: '';
        position: absolute;
        right: 0; top: 50%;
        transform: translateY(-50%);
        width: 5px; height: 5px;
        background: #fff;
        border-radius: 50%;
        box-shadow:
            0 0 10px 4px rgba(255,180,180,.9),
            0 0 24px 8px rgba(239,68,68,.45);
    }
}
.shooting-star:nth-child(odd)  { width: 180px; }
.shooting-star:nth-child(3n)   { width: 260px; height: 2.5px; }

/* ===================== NEON RINGS ===================== */
.nring {
    position: absolute;
    border-radius: 50%;
    top: 50%; left: 50%;
    pointer-events: none;
    z-index: 4;
}

.nr-outer {
    width: 560px; height: 560px;
    margin: -280px 0 0 -280px;
    border: 1.5px solid rgba(239,68,68,.22);
    box-shadow:
        0 0 28px rgba(239,68,68,.14),
        0 0 60px rgba(239,68,68,.05),
        inset 0 0 28px rgba(239,68,68,.04);
    animation: ring-spin 22s linear infinite;

    &::before {
        content: '';
        position: absolute;
        width: 13px; height: 13px;
        border-radius: 50%;
        background: radial-gradient(circle, #fff 15%, #ef4444 55%, transparent 100%);
        box-shadow:
            0 0 22px 7px rgba(239,68,68,.95),
            0 0 50px 16px rgba(239,68,68,.35);
        top: -6.5px; left: calc(50% - 6.5px);
    }

    @media (max-width: 1280px) {
        width: 420px; height: 420px;
        margin: -210px 0 0 -210px;
    }
    @media (max-width: 768px) {
        width: 300px; height: 300px;
        margin: -150px 0 0 -150px;
    }
}

.nr-mid {
    width: 410px; height: 410px;
    margin: -205px 0 0 -205px;
    border: 1px solid rgba(255,100,50,.17);
    box-shadow: 0 0 16px rgba(255,100,50,.09), inset 0 0 14px rgba(255,100,50,.04);
    animation: ring-spin 14s linear infinite reverse;

    &::before {
        content: '';
        position: absolute;
        width: 9px; height: 9px;
        border-radius: 50%;
        background: radial-gradient(circle, #ffd0b0 20%, #ff6432 60%, transparent 100%);
        box-shadow: 0 0 16px 6px rgba(255,100,50,.88);
        bottom: -4.5px; left: calc(50% - 4.5px);
    }

    @media (max-width: 1280px) {
        width: 300px; height: 300px;
        margin: -150px 0 0 -150px;
    }
    @media (max-width: 768px) {
        width: 210px; height: 210px;
        margin: -105px 0 0 -105px;
    }
}

.nr-inner {
    width: 265px; height: 265px;
    margin: -132.5px 0 0 -132.5px;
    border: 1px dashed rgba(239,68,68,.14);
    animation: ring-spin 9s linear infinite;

    @media (max-width: 1280px) {
        width: 195px; height: 195px;
        margin: -97.5px 0 0 -97.5px;
    }
}

/* ===================== ORBIT TRACKS ===================== */
.orbit-track {
    position: absolute;
    top: 50%; left: 50%;
    width: 0; height: 0;
    pointer-events: none;
    z-index: 5;
}
.ot-outer { animation: ring-spin 11s linear infinite; }
.ot-inner { animation: ring-spin 7s linear infinite reverse; }

.op {
    position: absolute;
    width: 6px; height: 6px;
    top: -3px; left: -3px;
    border-radius: 50%;
    background: #ef4444;
    box-shadow: 0 0 14px 5px rgba(239,68,68,.75);
    transform: rotate(calc(var(--a) * 120deg)) translateX(220px);

    @media (max-width: 1280px) { transform: rotate(calc(var(--a) * 120deg)) translateX(160px); }
    @media (max-width: 768px)  { transform: rotate(calc(var(--a) * 120deg)) translateX(110px); }
}
.op-inner {
    position: absolute;
    width: 5px; height: 5px;
    top: -2.5px; left: -2.5px;
    border-radius: 50%;
    background: rgba(255,155,100,.96);
    box-shadow: 0 0 12px 4px rgba(255,120,60,.65);
    transform: rotate(calc(var(--a) * 180deg)) translateX(148px);

    @media (max-width: 1280px) { transform: rotate(calc(var(--a) * 180deg)) translateX(108px); }
    @media (max-width: 768px)  { transform: rotate(calc(var(--a) * 180deg)) translateX(75px); }
}

/* ===================== SHOE STAGE ===================== */
.shoe-stage {
    position: relative;
    z-index: 10;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    width: 520px; height: 520px;

    @media (max-width: 1280px) { width: 380px; height: 380px; }
    @media (max-width: 768px)  { width: 280px; height: 280px; }
}

.platform {
    position: absolute;
    bottom: 10%;
    left: 50%;
    transform: translateX(-50%);
    width: 280px; height: 80px;
    pointer-events: none;

    &::before {
        content: '';
        position: absolute;
        inset: 0;
        border-radius: 50%;
        background: radial-gradient(ellipse, rgba(239,68,68,.32) 0%, rgba(239,68,68,.08) 55%, transparent 75%);
        filter: blur(16px);
        animation: platform-pulse 4.5s ease-in-out infinite;
    }
    &::after {
        content: '';
        position: absolute;
        inset: 14px;
        border-radius: 50%;
        border: 1px solid rgba(239,68,68,.3);
        box-shadow: 0 0 14px rgba(239,68,68,.3), inset 0 0 8px rgba(239,68,68,.1);
    }

    @media (max-width: 1280px) { width: 200px; height: 58px; }
    @media (max-width: 768px)  { width: 150px; height: 44px; }
}

@keyframes platform-pulse {
    0%, 100% { opacity: .6; transform: scaleX(1); }
    50%       { opacity: 1;  transform: scaleX(1.18); }
}

.shoe-wrap {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
}

.shoe-img {
    width: 460px;
    max-width: 100%;
    height: auto;
    object-fit: contain;
    filter:
        drop-shadow(0 28px 65px rgba(239,68,68,.42))
        drop-shadow(0 0 35px rgba(239,68,68,.22))
        drop-shadow(0 0 90px rgba(220,38,38,.12))
        brightness(1.06);
    animation: shoe-float 5.5s ease-in-out infinite;

    @media (max-width: 1280px) { width: 330px; }
    @media (max-width: 768px)  { width: 240px; }
}

.shoe-wrap::after {
    content: '';
    position: absolute;
    top: -20%; left: 0;
    width: 100%; height: 30%;
    background: linear-gradient(0deg, transparent 0%, rgba(255,255,255,.05) 50%, transparent 100%);
    border-radius: 50%;
    animation: scan-light 6s ease-in-out infinite;
    pointer-events: none;
}

@keyframes scan-light {
    0%   { top: -20%; opacity: 0; }
    8%   { opacity: 1; }
    85%  { opacity: .4; }
    100% { top: 100%; opacity: 0; }
}

.spark {
    position: absolute;
    width: 3px; height: 3px;
    border-radius: 50%;
    background: #ef4444;
    box-shadow: 0 0 6px 2px rgba(239,68,68,.75);
    bottom: 22%;
    left: calc(var(--p) * 11% + 4%);
    animation: spark-rise calc(1.7s + calc(var(--p) * 0.28s)) ease-out infinite;
    animation-delay: calc(var(--p) * 0.38s);
    pointer-events: none;
}

@keyframes spark-rise {
    0%   { transform: translateY(0) translateX(0) scale(1); opacity: .9; }
    55%  { opacity: .6; }
    100% { transform: translateY(-110px) translateX(calc(var(--p) * 4px - 16px)) scale(0); opacity: 0; }
}

.shoe-skeleton {
    width: 360px; height: 280px;
    border-radius: 24px;
    background: linear-gradient(90deg,
        rgba(255,255,255,.03) 25%,
        rgba(255,255,255,.09) 50%,
        rgba(255,255,255,.03) 75%
    );
    background-size: 200% 100%;
    animation: shimmer 1.8s linear infinite;
}

/* ===================== PRODUCT CARD ===================== */
.product-card {
    position: absolute;
    bottom: 110px;
    left: 50%;
    transform: translateX(-50%);
    background: rgba(12,4,4,.72);
    backdrop-filter: blur(28px) saturate(200%);
    -webkit-backdrop-filter: blur(28px) saturate(200%);
    border: 1px solid rgba(239,68,68,.22);
    border-radius: 20px;
    padding: 1rem 1.5rem;
    min-width: 250px;
    z-index: 15;
    box-shadow:
        0 8px 36px rgba(0,0,0,.55),
        0 0 0 1px rgba(255,255,255,.04),
        inset 0 1px 0 rgba(255,255,255,.06);

    .pc-header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: .35rem;
    }
    .pc-brand {
        font-size: .68rem;
        font-weight: 700;
        color: rgba(255,255,255,.38);
        text-transform: uppercase;
        letter-spacing: .14em;
    }
    .pc-badge {
        font-size: .6rem;
        font-weight: 800;
        background: linear-gradient(135deg, rgba(239,68,68,.28), rgba(220,38,38,.14));
        border: 1px solid rgba(239,68,68,.32);
        color: #fca5a5;
        padding: 1px 8px;
        border-radius: 100px;
        letter-spacing: .1em;
    }
    .pc-name {
        font-size: .97rem;
        font-weight: 700;
        color: rgba(255,255,255,.9);
        margin-bottom: .65rem;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        max-width: 230px;
    }
    .pc-footer {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 1rem;
    }
    .pc-price {
        font-size: 1.08rem;
        font-weight: 900;
        background: linear-gradient(135deg, #fca5a5, #ef4444);
        -webkit-background-clip: text;
        -webkit-text-fill-color: transparent;
        background-clip: text;
        letter-spacing: -.02em;
    }
    .pc-cta {
        font-size: .72rem;
        font-weight: 700;
        color: rgba(255,255,255,.6);
        background: rgba(239,68,68,.12);
        border: 1px solid rgba(239,68,68,.26);
        border-radius: 100px;
        padding: .3rem .8rem;
        cursor: pointer;
        transition: all .2s ease;

        &:hover {
            background: rgba(239,68,68,.24);
            color: #fca5a5;
            border-color: rgba(239,68,68,.48);
        }
    }
}

/* ===================== FEATURE TAGS ===================== */
.ftag {
    position: absolute;
    display: flex;
    align-items: center;
    gap: .65rem;
    background: rgba(6,3,14,.68);
    backdrop-filter: blur(18px);
    -webkit-backdrop-filter: blur(18px);
    border: 1px solid rgba(255,255,255,.07);
    padding: .55rem 1rem;
    border-radius: 16px;
    pointer-events: none;
    z-index: 12;
    box-shadow: 0 4px 20px rgba(0,0,0,.4);

    &.ftag-quality  { top: 15%; right: 6%;  animation: tag-float 6s ease-in-out infinite 0s;   border-color: rgba(239,68,68,.15); }
    &.ftag-design   { top: 44%; left: 3%;  animation: tag-float 7.5s ease-in-out infinite 1.8s; border-color: rgba(120,50,200,.12); }
    &.ftag-delivery { bottom: 23%; right: 4%; animation: tag-float 8.5s ease-in-out infinite 3.5s; border-color: rgba(16,185,129,.12); }
}

.ftag-icon {
    width: 34px; height: 34px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 10px;
    font-size: 1.05rem;
}
.quality-icon  { color: #ef4444; background: rgba(239,68,68,.12);  }
.design-icon   { color: #818cf8; background: rgba(99,102,241,.12); }
.delivery-icon { color: #10b981; background: rgba(16,185,129,.12); }

.ft-title { font-size: .75rem; font-weight: 700; color: rgba(255,255,255,.82); letter-spacing: .02em; }
.ft-sub   { font-size: .64rem; color: rgba(255,255,255,.35); margin-top: 1px; }
.ftag-text { display: flex; flex-direction: column; }

@keyframes tag-float {
    0%, 100% { transform: translateY(0) rotate(0deg); }
    35%       { transform: translateY(-12px) rotate(.6deg); }
    70%       { transform: translateY(-6px) rotate(-.3deg); }
}

/* ===================== THUMBNAIL STRIP ===================== */
.thumb-strip {
    position: absolute;
    bottom: 1.2rem;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    gap: .6rem;
    z-index: 20;
    padding: .55rem .85rem;
    background: rgba(0,0,0,.55);
    backdrop-filter: blur(22px);
    -webkit-backdrop-filter: blur(22px);
    border: 1px solid rgba(255,255,255,.06);
    border-radius: 18px;
    box-shadow: 0 4px 28px rgba(0,0,0,.45);
}

.thumb-btn {
    position: relative;
    width: 54px; height: 54px;
    border-radius: 12px;
    overflow: hidden;
    border: 2px solid rgba(255,255,255,.07);
    background: rgba(255,255,255,.03);
    cursor: pointer;
    transition: all .25s ease;
    padding: 0;
    flex-shrink: 0;

    img {
        width: 100%; height: 100%;
        object-fit: cover;
        display: block;
        filter: brightness(.45) saturate(.7);
        transition: all .3s ease;
    }

    &.active {
        border-color: #ef4444;
        box-shadow: 0 0 0 1px #ef4444, 0 4px 22px rgba(239,68,68,.45);
        img { filter: brightness(1) saturate(1.1); }
    }
    &:hover:not(.active) {
        border-color: rgba(255,255,255,.24);
        img { filter: brightness(.72) saturate(.9); }
    }
}

.thumb-progress {
    position: absolute;
    bottom: 0; left: 0;
    height: 3px;
    background: linear-gradient(90deg, rgba(239,68,68,.55), #ef4444);
    border-radius: 0 0 12px 12px;
    animation: progress-fill 4s linear forwards;
    box-shadow: 0 0 8px rgba(239,68,68,.8);
}

@keyframes progress-fill {
    from { width: 0%; }
    to   { width: 100%; }
}

/* ===================== KEYFRAMES ===================== */
@keyframes blink {
    0%, 100% { opacity: 1;   transform: scale(1); }
    50%       { opacity: .4; transform: scale(.75); }
}

@keyframes twinkle {
    0%, 100% { opacity: .9;  transform: scale(1); }
    50%       { opacity: .06; transform: scale(.5); }
}

@keyframes shoot {
    0%   { transform: translateX(0) translateY(0) rotate(-22deg); opacity: 0; }
    6%   { opacity: 1; }
    82%  { opacity: .55; }
    100% { transform: translateX(125vw) translateY(15vh) rotate(-22deg); opacity: 0; }
}

@keyframes ring-spin {
    from { transform: rotate(0deg); }
    to   { transform: rotate(360deg); }
}

@keyframes shoe-float {
    0%, 100% { transform: translateY(0)    rotate(5deg); }
    50%       { transform: translateY(-20px) rotate(7deg); }
}

@keyframes shimmer {
    0%   { background-position: -200% 0; }
    100% { background-position:  200% 0; }
}

/* ===================== TRANSITIONS ===================== */
.shoe-swap-enter-active,
.shoe-swap-leave-active {
    transition: all .6s cubic-bezier(.4, 0, .2, 1);
}
.shoe-swap-enter-from {
    opacity: 0;
    transform: scale(.88) translateY(22px);
    filter: blur(5px);
}
.shoe-swap-leave-to {
    opacity: 0;
    transform: scale(1.09) translateY(-22px);
    filter: blur(5px);
}

.card-slide-enter-active,
.card-slide-leave-active { transition: all .4s ease; }
.card-slide-enter-from { opacity: 0; transform: translateX(-50%) translateY(14px); }
.card-slide-leave-to   { opacity: 0; transform: translateX(-50%) translateY(14px); }
</style>
