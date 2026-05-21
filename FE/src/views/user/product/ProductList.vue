<script>
import Nav from '@/components/user/Nav.vue';
import ScrollToggler from '@/components/user/ScrollToggler.vue';
import Footer from '@/views/user/Footer.vue';
import axios from 'axios';
import Hero from '../Hero.vue';
import Toast from 'primevue/toast';

export default {
    name: 'ProductList',

    components: {
        Nav,
        Footer,
        Hero,
        ScrollToggler,
        Toast
    },

    data() {
        return {
            products: [],
            brands: [],
            selectedBrand: null,
            cartItems: 0,
            loading: true,
            loadingBrands: true,
            loadingSizes: true,
            isMobileMenuOpen: false,
            // Price tier checkboxes
            priceRanges: [
                { label: 'Giá dưới 500.000₫', min: 0, max: 500000, checked: false },
                { label: '500.000₫ - 1 triệu', min: 500000, max: 1000000, checked: false },
                { label: '1 - 2 triệu', min: 1000000, max: 2000000, checked: false },
                { label: '2 - 3 triệu', min: 2000000, max: 3000000, checked: false },
                { label: 'Giá trên 3 triệu', min: 3000000, max: 50000000, checked: false }
            ],
            // Size filters - loaded from API
            availableSizes: [],
            sizeMap: {},  // Map ID -> tenKichCo
            selectedSizes: []
        };
    },

    computed: {
        filteredProducts() {
            let filtered = this.products;
            
            // Lọc theo thương hiệu
            if (this.selectedBrand) {
                filtered = filtered.filter((product) => product.brandId === this.selectedBrand);
            }
            
            // Lọc theo mức giá checkbox
            const checkedPriceRanges = this.priceRanges.filter(pr => pr.checked);
            if (checkedPriceRanges.length > 0) {
                filtered = filtered.filter((product) => {
                    const price = product.price || 0;
                    return checkedPriceRanges.some(pr => price >= pr.min && price <= pr.max);
                });
            }
            
            // Lọc theo size
            if (this.selectedSizes.length > 0) {
                filtered = filtered.filter((product) => {
                    if (!product.availableSizes) return false;
                    return this.selectedSizes.some(size => product.availableSizes.includes(size));
                });
            }
            
            return filtered;
        },

        selectedBrandName() {
            if (!this.selectedBrand) {
                return 'Tất cả thương hiệu';
            }
            const brand = this.brands.find((b) => b.id === this.selectedBrand);
            return brand ? brand.tenThuongHieu : 'Tất cả thương hiệu';
        },

        totalProducts() {
            return this.filteredProducts.length;
        }
    },

    methods: {
        selectBrand(brandId) {
            this.selectedBrand = brandId;
            this.isMobileMenuOpen = false;
            window.scrollTo({ top: 0, behavior: 'smooth' });
        },
        
        updatePriceRange(newRange) {
            this.priceRange = newRange;
        },

        async fetchSizes() {
            try {
                this.loadingSizes = true;
                const response = await axios.get('http://localhost:8080/kich-co');
                // Build availableSizes array
                this.availableSizes = response.data
                    .filter((size) => size.trangThai === 1)
                    .map(s => parseFloat(s.tenKichCo))
                    .sort((a, b) => a - b);
                
                // Build sizeMap for ID -> tenKichCo lookup
                this.sizeMap = {};
                response.data.forEach(size => {
                    this.sizeMap[size.id] = parseFloat(size.tenKichCo);
                });
                
                console.log('Sizes loaded:', this.availableSizes);
                console.log('Size map:', this.sizeMap);
            } catch (error) {
                console.error('Lỗi khi gọi API kích cỡ:', error);
                this.availableSizes = [];
                this.sizeMap = {};
            } finally {
                this.loadingSizes = false;
            }
        },

        togglePriceRange(index) {
            this.priceRanges[index].checked = !this.priceRanges[index].checked;
        },

        toggleSize(size) {
            const index = this.selectedSizes.indexOf(size);
            if (index > -1) {
                this.selectedSizes.splice(index, 1);
            } else {
                this.selectedSizes.push(size);
            }
        },

        isSizeSelected(size) {
            return this.selectedSizes.includes(size);
        },

        scrollToProducts() {
            if (this.$refs.productsSection) {
                this.$refs.productsSection.scrollIntoView({ behavior: 'smooth' });
            }
        },

        goToProductDetail(product) {
            this.$router.push({
                name: 'product',
                params: { id: product.firstDetailId || product.id }
            });
        },

        goToProductDetail(product) {
            console.log('Navigating to product detail:', product);
            
            // Chuyển đến trang chi tiết sản phẩm
            if (product.firstDetailId) {
                this.$router.push(`/product/${product.firstDetailId}`);
            } else {
                console.warn('No firstDetailId found for product:', product);
                this.$toast?.error('Không thể xem chi tiết sản phẩm này') || alert('Không thể xem chi tiết sản phẩm này');
            }
        },

        // Method để lấy URL hình ảnh với fallback chain - ĐÃ SỬA
        getImageUrl(product) {
            // Kiểm tra nếu có imgUrl trực tiếp và hợp lệ
            if (product.imgUrl && product.imgUrl.trim() !== '' && product.imgUrl !== 'null' && product.imgUrl !== 'undefined' && !product.imgUrl.includes('null')) {
                return product.imgUrl;
            }

            // Fallback sang SVG placeholder ngay
            return 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjQwIiBoZWlnaHQ9IjE2MCIgdmlld0Jvg9IjAiMCIyNDAgMTYwIiB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciPjxyZWN0IHdpZHRoPSIyNDAiIGhlaWdodD0iMTYwIiBmaWxsPSIjZjNmNGY2Ii8+PHRleHQgeD0iMTIwIiB5PSI4MCIgdGV4dC1hbmNob3I9Im1pZGRsZSIgZmlsbD0iIzZiNzI4MCIgZm9udC1zaXplPSIxNCI+U2hvZSBJbWFnZTwvdGV4dD48L3N2Zz4=';
        },

        // Xử lý khi load hình ảnh thành công - SIMPLIFIED
        handleImageLoad(event) {
            console.log('Image loaded successfully:', event.target.src);
        },

        // Xử lý khi load hình ảnh thất bại - KHÔNG TỰ ĐỘNG RETRY
        handleImageError(event) {
            console.log('Image load failed for:', event.target.src);

            // Chỉ set placeholder SVG nếu chưa phải SVG
            if (!event.target.src.startsWith('data:image/svg+xml')) {
                console.log('Setting SVG placeholder');
                event.target.src =
                    'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjQwIiBoZWlnaHQ9IjE2MCIgdmlld0Jvg9IjAiMCIyNDAgMTYwIiB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciPjxyZWN0IHdpZHRoPSIyNDAiIGhlaWdodD0iMTYwIiBmaWxsPSIjZjNmNGY2Ii8+PHRleHQgeD0iMTIwIiB5PSI4MCIgdGV4dC1hbmNob3I9Im1pZGRsZSIgZmlsbD0iIzZiNzI4MCIgZm9udC1zaXplPSIxNCI+U2hvZSBJbWFnZTwvdGV4dD48L3N2Zz4=';
            }
        },

        // Test API connectivity - THÊM MỚI
        async testAPIConnectivity() {
            try {
                console.log('Testing API connectivity...');

                // Test hinh-anh endpoint
                const imageResponse = await axios.get('http://localhost:8080/hinh-anh');
                console.log('Images API success:', imageResponse.data.length, 'images found');

                // Test nếu có image nào
                if (imageResponse.data.length > 0) {
                    const firstImage = imageResponse.data[0];
                    console.log('First image:', firstImage);

                    // Test truy cập trực tiếp
                    if (firstImage.fullUrl) {
                        console.log('Testing direct image access:', firstImage.fullUrl);
                        const testImg = new Image();
                        testImg.onload = () => console.log('✅ Image loads successfully');
                        testImg.onerror = () => console.log('❌ Image access failed');
                        testImg.src = firstImage.fullUrl;
                    }
                }
            } catch (error) {
                console.error('API connectivity test failed:', error);
                if (error.response) {
                    console.error('Response status:', error.response.status);
                    console.error('Response data:', error.response.data);
                }
            }
        },

        formatPrice(price) {
            if (!price) return '0';
            return price.toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
        },

        calculateDiscount(product) {
            if (!product.originalPrice || !product.price || product.originalPrice <= product.price) {
                return 0;
            }
            return Math.round(((product.originalPrice - product.price) / product.originalPrice) * 100);
        },

        async fetchBrands() {
            try {
                this.loadingBrands = true;
                const response = await axios.get('http://localhost:8080/thuong-hieu');
                this.brands = response.data.filter((brand) => brand.trangThai === 1);
                console.log('Brands loaded:', this.brands.length);
            } catch (error) {
                console.error('Lỗi khi gọi API thương hiệu:', error);
                this.brands = [];
            } finally {
                this.loadingBrands = false;
            }
        },

        // PHẦN FETCHPRODUCTS ĐÃ SỬA HOÀN TOÀN
        async fetchProducts() {
            try {
                this.loading = true;

                // Lấy danh sách hình ảnh từ API - THÊM MỚI
                const [productsResponse, detailsResponse, imagesResponse] = await Promise.all([axios.get('http://localhost:8080/api/san-pham?trangThai=1'), axios.get('http://localhost:8080/api/san-pham-chi-tiet'), axios.get('http://localhost:8080/hinh-anh')]);

                console.log('Products API Response:', productsResponse.data.length, 'products');
                console.log('Details API Response:', detailsResponse.data.length, 'details');
                console.log('Images API Response:', imagesResponse.data.length, 'images');

                if (!productsResponse.data || productsResponse.data.length === 0) {
                    console.warn('No products data received from API');
                    this.products = [];
                    return;
                }

                // Tạo map hình ảnh theo ID - THÊM MỚI
                const imageMap = new Map();
                imagesResponse.data.forEach((image) => {
                    imageMap.set(image.id, image.fullUrl || `http://localhost:8080${image.duongDan}`);
                });

                const firstDetailMap = new Map();
                const priceMap = new Map();
                const productImageMap = new Map();
                const productSizesMap = new Map();

                // Xử lý từng detail để debug và extract thông tin
                detailsResponse.data.filter(detail => detail.trangThai === 1 && detail.sanPham?.trangThai === 1).forEach((detail, index) => {
                    if (detail.sanPham?.id) {
                        const productId = detail.sanPham.id;

                        // Map first detail ID
                        if (!firstDetailMap.has(productId)) {
                            firstDetailMap.set(productId, detail.id);
                        }

                        // Map sizes - dùng sizeMap để resolve ID -> tenKichCo
                        if (detail.kichCo?.id && this.sizeMap[detail.kichCo.id]) {
                            if (!productSizesMap.has(productId)) {
                                productSizesMap.set(productId, []);
                            }
                            const size = this.sizeMap[detail.kichCo.id];
                            if (!productSizesMap.get(productId).includes(size)) {
                                productSizesMap.get(productId).push(size);
                            }
                        }

                        // Map price info
                        if (detail.giaBan && (!priceMap.has(productId) || detail.giaBan < priceMap.get(productId).giaBan)) {
                            priceMap.set(productId, {
                                giaBan: detail.giaBan,
                                giaGoc: detail.giaGoc
                            });
                        }

                        // XỬ LÝ HÌNH ẢNH THEO ENTITY MỚI - SỬA ĐỔI HOÀN TOÀN
                        if (!productImageMap.has(productId) && detail.hinhAnh) {
                            console.log(`Processing image for detail ${detail.id}:`, detail.hinhAnh);

                            let finalImageUrl = null;

                            if (typeof detail.hinhAnh === 'object' && detail.hinhAnh !== null) {
                                // Trường hợp API trả về object với id
                                if (detail.hinhAnh.id) {
                                    finalImageUrl = imageMap.get(detail.hinhAnh.id);
                                    console.log(`Found image by ID ${detail.hinhAnh.id}:`, finalImageUrl);
                                }
                                // Trường hợp API trả về object đầy đủ
                                else if (detail.hinhAnh.fullUrl) {
                                    finalImageUrl = detail.hinhAnh.fullUrl;
                                    console.log(`Using fullUrl:`, finalImageUrl);
                                } else if (detail.hinhAnh.duongDan) {
                                    const duongDan = detail.hinhAnh.duongDan;
                                    if (duongDan.startsWith('http')) {
                                        finalImageUrl = duongDan;
                                    } else if (duongDan.startsWith('/hinh-anh/')) {
                                        finalImageUrl = 'http://localhost:8080' + duongDan;
                                    } else {
                                        finalImageUrl = 'http://localhost:8080/hinh-anh/images/' + duongDan;
                                    }
                                    console.log(`Built URL from duongDan:`, finalImageUrl);
                                }
                            } else if (typeof detail.hinhAnh === 'number') {
                                // Trường hợp API trả về ID number trực tiếp
                                finalImageUrl = imageMap.get(detail.hinhAnh);
                                console.log(`Found image by number ID ${detail.hinhAnh}:`, finalImageUrl);
                            }

                            if (finalImageUrl) {
                                productImageMap.set(productId, finalImageUrl);
                                console.log(`Final image URL for product ${productId}:`, finalImageUrl);
                            } else {
                                console.log(`No valid image URL found for detail ${detail.id}`);
                            }
                        }
                    }
                });

                // Map sản phẩm với thông tin từ chi tiết
                this.products = productsResponse.data.map((p) => {
                    const priceInfo = priceMap.get(p.id) || { giaBan: 0, giaGoc: 0 };
                    const imageUrl = productImageMap.get(p.id);
                    const firstDetailId = firstDetailMap.get(p.id);
                    const availableSizes = productSizesMap.get(p.id) || [];

                    const product = {
                        id: p.id,
                        firstDetailId: firstDetailId,
                        imgUrl: imageUrl,
                        label: p.tenSanPham || 'Sản phẩm không tên',
                        price: priceInfo.giaBan,
                        originalPrice: priceInfo.giaGoc,
                        rating: 4.5 + Math.random() * 0.5,
                        brandId: p.thuongHieu?.id,
                        brandName: p.thuongHieu?.tenThuongHieu || '',
                        categoryId: p.danhMuc?.id,
                        categoryName: p.danhMuc?.tenDanhMuc || '',
                        materialId: p.chatLieu?.id,
                        materialName: p.chatLieu?.tenChatLieu || '',
                        soleId: p.deGiay?.id,
                        soleName: p.deGiay?.tenDeGiay || '',
                        maSanPham: p.maSanPham,
                        soLuong: p.soLuong || 0,
                        trangThai: p.trangThai,
                        availableSizes: availableSizes
                    };

                    return product;
                });

                console.log('Total processed products:', this.products.length);
                console.log('Products with prices:', this.products.filter((p) => p.price > 0).length);
                console.log('Products with images:', this.products.filter((p) => p.imgUrl).length);

                // Log products có hình ảnh để debug
                const productsWithImages = this.products.filter((p) => p.imgUrl);
                console.log(
                    'Products with images:',
                    productsWithImages.map((p) => ({
                        id: p.id,
                        name: p.label,
                        imgUrl: p.imgUrl
                    }))
                );
            } catch (error) {
                console.error('Error fetching products:', error);
                console.error('Error details:', {
                    message: error.message,
                    response: error.response,
                    request: error.request
                });
                this.products = [];
            } finally {
                this.loading = false;
            }
        },

        getRandomProducts(excludeProductId = null, count = 4) {
            let availableProducts = this.products;

            if (excludeProductId) {
                availableProducts = this.products.filter((p) => p.id !== excludeProductId);
            }

            const shuffled = availableProducts.sort(() => 0.5 - Math.random());
            return shuffled.slice(0, count);
        }
    },

    mounted() {
        console.log('ProductList component mounted');

        // Hiển thị thông báo sản phẩm ngừng kinh doanh từ giỏ hàng (nếu có)
        const inactiveMsg = sessionStorage.getItem('inactive_cart_message');
        if (inactiveMsg) {
            sessionStorage.removeItem('inactive_cart_message');
            this.$nextTick(() => {
                this.$toast.add({
                    severity: 'info',
                    summary: 'Sản phẩm ngừng kinh doanh',
                    detail: inactiveMsg,
                    life: 6000
                });
            });
        }

        // Test API connectivity - THÊM MỚI
        this.testAPIConnectivity();

        this.fetchBrands();
        this.fetchSizes();
        this.fetchProducts();
    },

    beforeUnmount() {
        console.log('ProductList component unmounting');
    },

    expose() {
        return {
            getRandomProducts: this.getRandomProducts,
            products: this.products
        };
    }
};
</script>
<template>
    <div class="nike-complete-layout">
        <Toast />
        <!-- Navigation Component -->
        <Nav />
        <section id="home" class="xl:padding-l wide:padding-r padding-b overflow-hidden">
            <Hero />
        </section>
        <!-- Main Content -->
        <main class="nike-layout">
            <div class="main-container">
                <!-- Sidebar Categories -->
                <aside class="categories-sidebar" :class="{ 'mobile-open': isMobileMenuOpen }">
                    <div class="sidebar-header">
                        <h3 class="sidebar-title">
                            <svg class="category-icon" viewBox="0 0 24 24" fill="currentColor">
                                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm3.5-9c.83 0 1.5-.67 1.5-1.5S16.33 8 15.5 8 14 8.67 14 9.5s.67 1.5 1.5 1.5zm-7 0c.83 0 1.5-.67 1.5-1.5S9.33 8 8.5 8 7 8.67 7 9.5 7.67 11 8.5 11zm3.5 6.5c2.33 0 4.31-1.46 5.11-3.5H6.89c.8 2.04 2.78 3.5 5.11 3.5z" />
                            </svg>
                            Thương Hiệu
                        </h3>
                    </div>

                    <!-- Brands List -->
                    <div class="categories-list">
                        <div v-if="loadingBrands" class="category-skeleton" v-for="n in 5" :key="n">
                            <div class="skeleton-text"></div>
                        </div>

                        <div v-else>
                            <div class="category-item" :class="{ active: selectedBrand === null }" @click="selectBrand(null)">
                                <span class="category-name">Tất cả thương hiệu</span>
                                <span class="category-count">{{ products.length }}</span>
                            </div>

                            <div v-for="brand in brands" :key="brand.id" v-show="products.filter(p => p.brandId === brand.id).length > 0" class="category-item" :class="{ active: selectedBrand === brand.id }" @click="selectBrand(brand.id)">
                                <span class="category-name">{{ brand.tenThuongHieu }}</span>
                                <span class="category-count">{{ products.filter(p => p.brandId === brand.id).length }}</span>
                            </div>
                        </div>
                    </div>

                    <!-- Price Tier Checkboxes -->
                    <div class="filter-section-box">
                        <h4 class="filter-title">CHỌN MỨC GIÁ</h4>
                        <div class="checkbox-list">
                            <div v-for="(priceRange, index) in priceRanges" :key="index" class="checkbox-item">
                                <input 
                                    :id="`price-${index}`"
                                    type="checkbox" 
                                    :checked="priceRange.checked"
                                    @change="togglePriceRange(index)"
                                    class="checkbox-input"
                                />
                                <label :for="`price-${index}`" class="checkbox-label">{{ priceRange.label }}</label>
                            </div>
                        </div>
                    </div>

                    <!-- Size Filter -->
                    <div class="filter-section-box">
                        <h4 class="filter-title">LỌC THEO SIZE</h4>
                        <div v-if="loadingSizes" class="loading-text">Đang tải...</div>
                        <div v-else class="size-grid">
                            <label v-for="size in availableSizes" :key="size" class="size-checkbox">
                                <input 
                                    type="checkbox" 
                                    :checked="isSizeSelected(size)"
                                    @change="toggleSize(size)"
                                    class="size-input"
                                />
                                <span class="size-label">{{ size }}</span>
                            </label>
                        </div>
                    </div>

                </aside>

                <!-- Products Section -->
                <div class="products-container">
                    <div class="section-header">
                        <div class="section-badge">🔥 Hot Trending - Man Shoes</div>
                        <h2 class="section-title">
                            <span class="highlight-gradient">Giày Nam</span>
                            {{ selectedBrandName }}
                        </h2>
                        <p class="section-description">
                            {{ selectedBrand ? `Khám phá bộ sưu tập ${selectedBrandName.toLowerCase()} dành cho phái mạnh` : 'Bộ sưu tập giày nam cao cấp - Phong cách đẳng cấp, chất lượng vượt trội' }}
                        </p>
                    </div>

                    <!-- Loading State -->
                    <div v-if="loading" class="products-grid">
                        <div v-for="n in 8" :key="n" class="product-card-skeleton">
                            <div class="skeleton-image"></div>
                            <div class="skeleton-content">
                                <div class="skeleton-line skeleton-rating"></div>
                                <div class="skeleton-line skeleton-title"></div>
                                <div class="skeleton-line skeleton-price"></div>
                                <div class="skeleton-button"></div>
                            </div>
                        </div>
                    </div>

                    <!-- Products Grid -->
                    <div v-else class="products-grid">
                        <div v-for="(product, index) in filteredProducts" :key="product.id" @click="goToProductDetail(product)" class="product-card" :style="{ animationDelay: `${index * 0.1}s` }">
                            <!-- Product Image Container - SIMPLIFIED -->
                            <div class="product-image-container">
                                <!-- LUÔN hiển thị hình ảnh với fallback -->
                                <div class="product-image-wrapper">
                                    <img :src="getImageUrl(product)" :alt="product.label" class="product-image" @error="handleImageError" @load="handleImageLoad" loading="lazy" />
                                </div>

                                <!-- Discount Badge / Product Badge -->
                                <div v-if="calculateDiscount(product) > 0" class="product-badge discount-badge">
                                    <span>-{{ calculateDiscount(product) }}%</span>
                                </div>
                                <div v-else class="product-badge">
                                    <span>Mới</span>
                                </div>

                                <!-- Hover Overlay -->
                                <div class="product-overlay">
                                    <div class="quick-view-btn">
                                        <svg viewBox="0 0 24 24" fill="currentColor">
                                            <path
                                                d="M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z"
                                            />
                                        </svg>
                                    </div>
                                </div>
                            </div>

                            <!-- Product Info -->
                            <div class="product-info">
                                <!-- Rating -->
                                <div class="product-rating">
                                    <div class="stars">
                                        <span v-for="i in 5" :key="i" class="star" :class="{ filled: i <= Math.floor(product.rating) }"> ★ </span>
                                    </div>
                                    <span class="rating-value">({{ product.rating }})</span>
                                </div>

                                <!-- Product Name -->
                                <h3 class="product-name">{{ product.label }}</h3>

                                <!-- Product Price -->
                                <div class="price-container">
                                    <div class="price-with-original">
                                        <p v-if="product.originalPrice && calculateDiscount(product) > 0" class="original-price">₫{{ formatPrice(product.originalPrice) }}</p>
                                        <p v-else class="original-price-empty"></p>
                                        <p class="product-price">₫{{ formatPrice(product.price) }}</p>
                                    </div>
                                    <p class="price-label">{{ calculateDiscount(product) > 0 ? 'Giảm ' + calculateDiscount(product) + '%' : 'Giá tốt nhất' }}</p>
                                </div>

                                <!-- View Details Button -->
                                <button class="view-details-btn" @click.stop="goToProductDetail(product)">
                                    <span class="btn-content">
                                        <svg class="view-icon" viewBox="0 0 24 24" fill="currentColor">
                                            <path d="M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z"/>
                                        </svg>
                                        <span class="btn-text">Xem chi tiết</span>
                                    </span>
                                    <div class="btn-background"></div>
                                </button>
                            </div>
                        </div>
                    </div>

                    <!-- Empty State -->
                    <div v-if="!loading && filteredProducts.length === 0" class="empty-state">
                        <svg viewBox="0 0 24 24" class="empty-icon">
                            <path fill="currentColor" d="M19,2H5A3,3 0 0,0 2,5V19A3,3 0 0,0 5,22H19A3,3 0 0,0 22,19V5A3,3 0 0,0 19,2M19,19H5V5H19V19M13.96,12.29L11.21,15.83L9.25,13.47L6.5,17H17.5L13.96,12.29Z" />
                        </svg>
                        <p class="empty-text">Không có sản phẩm nào trong danh mục này</p>
                    </div>
                </div>
            </div>
        </main>

        <!-- Footer Component -->
        <section id="#" class="padding-x padding-t bg-black pb-8">
            <Footer />
        </section>
        <ScrollToggler />
    </div>
</template>
<style lang="scss" scoped>
.nike-complete-layout {
    font-family: 'Helvetica Neue', Arial, sans-serif;
    background-color: #f5f5f5;
    min-height: 100vh;
}

.main-container {
    display: flex;
    max-width: 1600px;
    margin: 0 auto;
    gap: 2rem;
    padding: 2rem;
    position: relative;
}

/* Categories Sidebar */
.categories-sidebar {
    width: 280px;
    background: white;
    border-radius: 20px;
    padding: 2rem;
    box-shadow: 0 4px 20px rgba(0, 0, 0, 0.08);
    height: fit-content;
    position: sticky;
    top: 2rem;
    transition: all 0.3s ease;
}

.sidebar-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 2rem;
}

.sidebar-title {
    font-size: 1.5rem;
    font-weight: 800;
    color: #1a202c;
    display: flex;
    align-items: center;
    gap: 0.75rem;
}

.category-icon {
    width: 24px;
    height: 24px;
    color: #ff6452;
}

.mobile-close-btn {
    display: none;
    background: none;
    border: none;
    padding: 0.5rem;
    cursor: pointer;
    color: #64748b;

    svg {
        width: 24px;
        height: 24px;
    }
}

.categories-list {
    margin-bottom: 2rem;
}

.category-skeleton {
    margin-bottom: 1rem;

    .skeleton-text {
        height: 48px;
        background: linear-gradient(90deg, #f0f0f0 25%, #e0e0e0 50%, #f0f0f0 75%);
        background-size: 200% 100%;
        animation: shimmer 2s infinite;
        border-radius: 12px;
    }
}

.category-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 1rem 1.25rem;
    margin-bottom: 0.5rem;
    border-radius: 12px;
    cursor: pointer;
    transition: all 0.3s ease;
    position: relative;
    overflow: hidden;

    &::before {
        content: '';
        position: absolute;
        left: 0;
        top: 0;
        width: 4px;
        height: 100%;
        background: linear-gradient(135deg, #ff6452, #ff8a80);
        transform: scaleY(0);
        transition: transform 0.3s ease;
    }

    &:hover {
        background-color: #f8fafc;
        transform: translateX(8px);

        .category-arrow {
            transform: translateX(4px);
        }
    }

    &.active {
        background: linear-gradient(135deg, #ff6452 0%, #ff8a80 100%);
        color: white;
        box-shadow: 0 8px 20px rgba(255, 100, 82, 0.3);

        &::before {
            transform: scaleY(1);
            background: white;
        }

        .category-count {
            background: rgba(255, 255, 255, 0.2);
            color: white;
        }
    }
}

.category-name {
    font-weight: 600;
    font-size: 1rem;
}

.category-count {
    background: #f1f5f9;
    padding: 0.25rem 0.75rem;
    border-radius: 20px;
    font-size: 0.875rem;
    font-weight: 600;
    color: #64748b;
}

.category-arrow {
    display: flex;
    align-items: center;
    transition: transform 0.3s ease;

    svg {
        width: 20px;
        height: 20px;
    }
}

.sidebar-footer {
    border-top: 1px solid #e2e8f0;
    padding-top: 1.5rem;
}

.price-filter-section {
    margin-bottom: 2rem;
    padding: 1.5rem;
    background: linear-gradient(135deg, #fff5f3 0%, #fffbf9 100%);
    border-radius: 16px;
    border: 2px solid #ffe4dd;
}

.price-range-container {
    display: flex;
    flex-direction: column;
    gap: 1.25rem;
}

.price-inputs {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0.75rem;
}

.price-input-group {
    display: flex;
    flex-direction: column;
    gap: 0.5rem;

    label {
        font-size: 0.75rem;
        font-weight: 700;
        color: #475569;
        text-transform: uppercase;
        letter-spacing: 0.5px;
    }

    .price-input {
        padding: 0.75rem 1rem;
        border: 2px solid #e2e8f0;
        border-radius: 10px;
        font-size: 0.875rem;
        font-weight: 600;
        background: white;
        color: #1a202c;
        transition: all 0.3s ease;

        &::placeholder {
            color: #cbd5e1;
        }

        &:hover {
            border-color: #ff6452;
            background-color: #fff9f7;
        }

        &:focus {
            outline: none;
            border-color: #ff6452;
            box-shadow: 0 0 0 3px rgba(255, 100, 82, 0.1);
            background-color: #fffbf9;
        }
    }
}

.price-display {
    background: linear-gradient(135deg, #ff6452 0%, #ff8a80 100%);
    padding: 1rem 1.25rem;
    border-radius: 12px;
    text-align: center;
    box-shadow: 0 4px 12px rgba(255, 100, 82, 0.2);

    .price-text {
        color: white;
        font-weight: 700;
        font-size: 0.9rem;
        margin: 0;
        letter-spacing: 0.5px;
    }
}

.filter-section {
    text-align: center;
}

.filter-section-box {
    margin-bottom: 2rem;
    padding-bottom: 2rem;
    border-bottom: 1px solid #e2e8f0;

    &:last-child {
        border-bottom: none;
        margin-bottom: 0;
        padding-bottom: 0;
    }
}

.checkbox-list {
    display: flex;
    flex-direction: column;
    gap: 0.75rem;
}

.checkbox-item {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    cursor: pointer;
}

.checkbox-input {
    width: 18px;
    height: 18px;
    cursor: pointer;
    accent-color: #ff6452;
}

.checkbox-label {
    font-size: 0.9rem;
    color: #475569;
    cursor: pointer;
    font-weight: 500;
    user-select: none;

    &:hover {
        color: #ff6452;
    }
}

.size-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 0.75rem;
}

.size-checkbox {
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 0.75rem;
    border: 2px solid #e2e8f0;
    border-radius: 10px;
    cursor: pointer;
    transition: all 0.3s ease;
    background: white;

    .size-input {
        display: none;
    }

    .size-label {
        font-weight: 600;
        color: #475569;
        user-select: none;
    }

    &:hover {
        border-color: #ff6452;
        background-color: #fff5f3;
    }

    input:checked + .size-label,
    input:checked ~ .size-label {
        color: #ff6452;
    }

    input:checked ~ * {
        color: #ff6452;
    }
}

.size-checkbox input:checked {
    accent-color: #ff6452;
}

.size-checkbox {
    &.checked {
        background: linear-gradient(135deg, #ff6452 0%, #ff8a80 100%);
        border-color: #ff6452;
        
        .size-label {
            color: white;
        }
    }
}

.filter-title {
    font-size: 0.875rem;
    color: #64748b;
    margin-bottom: 1rem;
    font-weight: 600;
}

.filter-btn {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 0.75rem;
    padding: 0.875rem;
    background: #f8fafc;
    border: 2px solid #e2e8f0;
    border-radius: 12px;
    font-weight: 600;
    color: #475569;
    cursor: pointer;
    transition: all 0.3s ease;

    svg {
        width: 20px;
        height: 20px;
    }

    &:hover {
        background: #ff6452;
        border-color: #ff6452;
        color: white;
        transform: translateY(-2px);
        box-shadow: 0 8px 20px rgba(255, 100, 82, 0.2);
    }
}

/* Mobile Menu Toggle */
.mobile-menu-toggle {
    display: none;
    position: fixed;
    bottom: 2rem;
    left: 2rem;
    z-index: 100;
    background: linear-gradient(135deg, #ff6452, #ff8a80);
    color: white;
    padding: 1rem 1.5rem;
    border-radius: 50px;
    border: none;
    box-shadow: 0 8px 25px rgba(255, 100, 82, 0.4);
    cursor: pointer;
    font-weight: 600;
    display: flex;
    align-items: center;
    gap: 0.5rem;
    transition: all 0.3s ease;

    svg {
        width: 24px;
        height: 24px;
    }

    &:hover {
        transform: translateY(-2px);
        box-shadow: 0 12px 30px rgba(255, 100, 82, 0.5);
    }
}

/* Products Container - Adjusted */
.products-container {
    flex: 1;
    position: relative;
    z-index: 1;
}

.section-header {
    text-align: center;
    margin-bottom: 4rem;

    .section-badge {
        display: inline-block;
        background: linear-gradient(135deg, #ff6452, #ff8a80);
        color: white;
        padding: 0.5rem 1.5rem;
        border-radius: 25px;
        font-size: 0.9rem;
        font-weight: 600;
        margin-bottom: 1.5rem;
        box-shadow: 0 4px 15px rgba(255, 100, 82, 0.3);
    }
}
/* Animations */
@keyframes slideUp {
    to {
        opacity: 1;
        transform: translateY(0);
    }
}

.highlight-gradient {
    background: linear-gradient(135deg, #ff6452, #ff8a80, #ffd700);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
    background-clip: text;
}
.mobile-close-btn {
    display: block;
}

.mobile-menu-toggle {
    display: flex;
}

.products-grid {
    grid-template-columns: repeat(2, 1fr);
    gap: 1.5rem;
}

.section-title {
    font-size: 2.5rem;
}

/* ===== RESPONSIVE CHATBOT ===== */
:deep(.chatbot-container) {
    bottom: 1rem;
    right: 1rem;
}

:deep(.chat-window) {
    width: calc(100vw - 2rem);
    height: 70vh;
}

/* Điều chỉnh mobile-menu-toggle khi có chatbot */
.mobile-menu-toggle {
    bottom: 80px; /* Tránh chatbot */
}
.section-description {
    color: #64748b;
    font-size: 1.2rem;
    max-width: 700px;
    margin: 0 auto;
    line-height: 1.6;
    font-weight: 400;
}

/* Empty State */
.empty-state {
    text-align: center;
    padding: 4rem 2rem;

    .empty-icon {
        width: 120px;
        height: 120px;
        margin: 0 auto 2rem;
        color: #e2e8f0;
    }

    .empty-text {
        font-size: 1.25rem;
        color: #64748b;
        font-weight: 500;
    }
}

/* Loading Skeleton */
.product-card-skeleton {
    background: white;
    border-radius: 24px;
    overflow: hidden;
    box-shadow: 0 4px 20px rgba(0, 0, 0, 0.08);

    .skeleton-image {
        height: 280px;
        background: linear-gradient(90deg, #f0f0f0 25%, #e0e0e0 50%, #f0f0f0 75%);
        background-size: 200% 100%;
        animation: shimmer 2s infinite;
    }

    .skeleton-content {
        padding: 2rem;

        .skeleton-line {
            height: 16px;
            background: linear-gradient(90deg, #f0f0f0 25%, #e0e0e0 50%, #f0f0f0 75%);
            background-size: 200% 100%;
            animation: shimmer 2s infinite;
            border-radius: 8px;
            margin-bottom: 1rem;

            &.skeleton-rating {
                width: 60%;
            }
            &.skeleton-title {
                width: 80%;
                height: 20px;
            }
            &.skeleton-price {
                width: 40%;
                height: 24px;
            }
        }

        .skeleton-button {
            height: 48px;
            background: linear-gradient(90deg, #f0f0f0 25%, #e0e0e0 50%, #f0f0f0 75%);
            background-size: 200% 100%;
            animation: shimmer 2s infinite;
            border-radius: 12px;
            margin-top: 1rem;
        }
    }
}

/* Products Grid - Adjusted for smaller width */
.products-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 2rem;
    margin-top: 3rem;
}

.product-card {
    background: white;
    border-radius: 24px;
    overflow: hidden;
    cursor: pointer;
    transition: all 0.4s cubic-bezier(0.4, 0, 0.2, 1);
    box-shadow: 0 4px 20px rgba(0, 0, 0, 0.08);
    position: relative;
    animation: slideUp 0.6s ease-out forwards;
    opacity: 0;
    transform: translateY(30px);

    &:hover {
        transform: translateY(-12px) scale(1.02);
        box-shadow: 0 25px 50px rgba(0, 0, 0, 0.15);

        .product-image {
            transform: scale(1.05);
        }

        .product-overlay {
            opacity: 1;
        }

        .view-details-btn {
            .btn-background {
                transform: scaleX(1);
            }
        }
    }
}

.product-image-container {
    position: relative;
    background: transparent;
    padding: 1.5rem;
    display: flex;
    justify-content: center;
    align-items: center;
    height: 320px;
    overflow: hidden;
}

.product-image-wrapper {
    width: 100%;
    height: 100%;
    display: flex;
    justify-content: center;
    align-items: center;
    position: relative;
}

.product-image {
    width: 100%;
    height: 100%;
    object-fit: contain;
    filter: drop-shadow(0 15px 30px rgba(0, 0, 0, 0.1));
    transition: all 0.4s cubic-bezier(0.4, 0, 0.2, 1);
}

.product-placeholder {
    display: flex;
    justify-content: center;
    align-items: center;

    .placeholder-icon {
        width: 120px;
        height: 80px;
        opacity: 0.6;
    }
}

.product-badge {
    position: absolute;
    top: 1.5rem;
    right: 1.5rem;
    background: linear-gradient(135deg, #ff6452, #ff8a80);
    color: white;
    padding: 0.4rem 1rem;
    border-radius: 20px;
    font-size: 0.8rem;
    font-weight: 700;
    box-shadow: 0 4px 15px rgba(255, 100, 82, 0.4);
    z-index: 2;
}

.product-overlay {
    position: absolute;
    inset: 0;
    background: linear-gradient(135deg, rgba(255, 100, 82, 0.9), rgba(255, 138, 128, 0.9));
    display: flex;
    justify-content: center;
    align-items: center;
    opacity: 0;
    transition: all 0.3s ease;

    .quick-view-btn {
        background: white;
        color: #ff6452;
        width: 60px;
        height: 60px;
        border-radius: 50%;
        display: flex;
        justify-content: center;
        align-items: center;
        box-shadow: 0 8px 25px rgba(0, 0, 0, 0.2);
        transform: scale(0.8);
        transition: all 0.3s ease;
        cursor: pointer;

        svg {
            width: 24px;
            height: 24px;
        }

        &:hover {
            transform: scale(1);
        }
    }
}

.product-info {
    padding: 2rem;
}

.mobile-menu-toggle {
    bottom: 80px; /* Tránh chatbot */
    left: 1rem;
    padding: 0.875rem 1.25rem;
    font-size: 0.9rem;
}

.product-name {
    font-size: 1.3rem;
    font-weight: 700;
    margin-bottom: 1rem;
    color: #1a202c;
    line-height: 1.4;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
}

.price-container {
    margin-bottom: 1.5rem;
    min-height: 4.5rem;
    display: flex;
    flex-direction: column;
    justify-content: flex-start;

    .product-price {
        font-size: 1.8rem;
        font-weight: 900;
        background: linear-gradient(135deg, #ff6452, #ff8a80);
        -webkit-background-clip: text;
        -webkit-text-fill-color: transparent;
        background-clip: text;
        margin-bottom: 0.25rem;
        line-height: 1.2;
    }

    .original-price {
        font-size: 0.95rem;
        color: #94a3b8;
        text-decoration: line-through;
        margin-bottom: 0.25rem;
        font-weight: 500;
        line-height: 1.2;
        height: 1.2rem;
    }

    .original-price-empty {
        height: 1.2rem;
        margin-bottom: 0.25rem;
    }

    .price-with-original {
        display: flex;
        flex-direction: column;
        min-height: 2.4rem;
    }

    .price-label {
        font-size: 0.8rem;
        color: #10b981;
        font-weight: 600;
        text-transform: uppercase;
        letter-spacing: 0.5px;
        margin-top: auto;
    }
}

.product-badge.discount-badge {
    background: linear-gradient(135deg, #ef4444, #f87171);
    box-shadow: 0 4px 15px rgba(239, 68, 68, 0.4);

    span {
        font-weight: 800;
        font-size: 0.85rem;
    }
}

.view-details-btn {
    position: relative;
    width: 100%;
    background: transparent;
    border: 2px solid #3B82F6;
    color: #3B82F6;
    padding: 1rem;
    border-radius: 16px;
    font-weight: 700;
    cursor: pointer;
    overflow: hidden;
    transition: all 0.3s ease;

    .btn-content {
        position: relative;
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 0.75rem;
        z-index: 2;
        transition: all 0.3s ease;

        .view-icon {
            width: 18px;
            height: 18px;
            transition: all 0.3s ease;
        }

        .btn-text {
            font-size: 1rem;
        }
    }

    .btn-background {
        position: absolute;
        inset: 0;
        background: linear-gradient(135deg, #3B82F6, #60A5FA);
        transform: scaleX(0);
        transform-origin: left;
        transition: transform 0.3s ease;
        z-index: 1;
    }

    &:hover {
        color: white;
        border-color: #3B82F6;
        transform: translateY(-2px);
        box-shadow: 0 8px 25px rgba(59, 130, 246, 0.3);

        .view-icon {
            transform: scale(1.1);
        }
    }
}

/* Animations */
@keyframes slideUp {
    to {
        opacity: 1;
        transform: translateY(0);
    }
}

@keyframes shimmer {
    0% {
        background-position: -200% 0;
    }
    100% {
        background-position: 200% 0;
    }
}

/* Responsive Design */
@media (max-width: 1400px) {
    .products-grid {
        grid-template-columns: repeat(2, 1fr);
    }
}

@media (max-width: 1024px) {
    .main-container {
        padding: 1rem;
    }

    .categories-sidebar {
        position: fixed;
        left: -100%;
        top: 0;
        height: 100vh;
        z-index: 1000;
        border-radius: 0;
        width: 300px;
        max-width: 80vw;
        padding: 2rem;
        overflow-y: auto;

        &.mobile-open {
            left: 0;
            box-shadow: 2px 0 20px rgba(0, 0, 0, 0.2);
        }
    }

    .mobile-close-btn {
        display: block;
    }

    .mobile-menu-toggle {
        display: flex;
    }

    .products-grid {
        grid-template-columns: repeat(2, 1fr);
        gap: 1.5rem;
    }

    .section-title {
        font-size: 2.5rem;
    }
}

@media (max-width: 768px) {
    .nike-layout {
        padding-top: 60px;
    }

    .products-grid {
        grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
        gap: 1.5rem;
    }

    .section-title {
        font-size: 2.5rem;
    }

    .section-description {
        font-size: 1rem;
    }

    .product-info {
        padding: 1.5rem;
    }

    .product-name {
        font-size: 1.1rem;
    }

    .product-price {
        font-size: 1.5rem;
    }
}

@media (max-width: 480px) {
    .main-container {
        padding: 0.5rem;
    }

    .section-title {
        font-size: 2rem;
    }

    .products-grid {
        grid-template-columns: 1fr;
        gap: 1.5rem;
    }

    .product-info {
        padding: 1.5rem;
    }

    .mobile-menu-toggle {
        bottom: 1rem;
        left: 1rem;
        padding: 0.875rem 1.25rem;
        font-size: 0.9rem;
    }
}
</style>