import { facebook, instagram, shieldTick as shieldTickIcon, support as supportIcon, truckFast as truckFastIcon, twitter } from '../assets/icons';
import { customer1, customer2 } from '../assets/images';

// Navigation Links - Phù hợp với router
export const navLinks = [
    { href: '/', label: 'Trang Chủ', route: 'user-home' },
    { href: '/gioithieu', label: 'Giới Thiệu', route: 'gioi-thieu' },
    { href: '/products', label: 'Sản Phẩm', route: 'products' },
    { href: '/track-order', label: 'Tra cứu đơn hàng', route: 'track-order' },
    { href: '/lienhe', label: 'Liên Hệ', route: 'lien-he' }
];

// Statistics cho Hero Section
export const statistics = [
    { value: '100+', label: 'Mẫu Giày Độc Quyền' },
    { value: '15+', label: 'Chi Nhánh Toàn Quốc' },
    { value: '10K+', label: 'Khách Hàng Tin Dùng' }
];

// Services/Offers
export const offers = [
    {
        iconUrl: truckFastIcon,
        label: 'Giao hàng siêu tốc',
        desc: 'Miễn phí giao hàng toàn quốc cho đơn hàng từ 300K. Giao hàng nhanh trong 2-3 ngày.'
    },
    {
        iconUrl: shieldTickIcon,
        label: 'Cam kết chính hãng',
        desc: 'Sản phẩm 100% da thật, bảo hành 12 tháng. Hoàn tiền nếu phát hiện hàng giả.'
    },
    {
        iconUrl: supportIcon,
        label: 'Hỗ trợ 24/7',
        desc: 'Đội ngũ tư vấn chuyên nghiệp, sẵn sàng hỗ trợ quý khách mọi lúc mọi nơi.'
    }
];

// Customer Reviews
export const customers = [
    {
        profileImg: customer1,
        name: 'Anh Minh - CEO',
        rating: '4.9',
        comment: 'Chất lượng giày MAN SHOES thực sự xuất sắc! Da mềm, đế êm, mang cả ngày không mỏi chân. Rất phù hợp cho doanh nhân như tôi.'
    },
    {
        profileImg: customer2,
        name: 'Anh Hùng - Designer',
        rating: '4.8',
        comment: 'Thiết kế của MAN SHOES rất tinh tế và nam tính. Tôi đã mua 3 đôi và đều rất hài lòng. Sẽ tiếp tục ủng hộ!'
    }
];

// Social Media Links
export const socialMedia = [
    {
        src: facebook,
        alt: 'facebook logo',
        name: 'Facebook',
        url: 'https://facebook.com/yourstore'
    },
    {
        src: twitter,
        alt: 'twitter logo',
        name: 'Twitter',
        url: 'https://twitter.com/yourstore'
    },
    {
        src: instagram,
        alt: 'instagram logo',
        name: 'Instagram',
        url: 'https://instagram.com/yourstore'
    }
];

// Footer Links
export const footerLinks = [
    {
        title: 'Danh Mục',
        links: [
            { name: 'Giày Công Sở', link: '/products?category=cong-so' },
            { name: 'Giày Tây', link: '/products?category=giay-tay' },
            { name: 'Sneaker Nam', link: '/products?category=sneaker' },
            { name: 'Giày Lười', link: '/products?category=giay-luoi' },
            { name: 'Giày Boot', link: '/products?category=boot' },
            { name: 'Giày Thể Thao', link: '/products?category=the-thao' }
        ]
    },
    {
        title: 'Hỗ Trợ',
        links: [
            { name: 'Về MAN SHOES', link: '/gioithieu', route: 'gioi-thieu' },
            { name: 'Câu hỏi thường gặp', link: '/gioithieu#faq' },
            { name: 'Hướng dẫn mua hàng', link: '/gioithieu#huong-dan' },
            { name: 'Chính sách đổi trả', link: '/gioithieu#doi-tra' },
            { name: 'Chính sách bảo hành', link: '/gioithieu#bao-hanh' }
        ]
    },
    {
        title: 'Liên Hệ',
        links: [
            { name: 'contact@manshoes.vn', link: 'mailto:contact@manshoes.vn', external: true },
            { name: '1900.636.999', link: 'tel:1900636999', external: true },
            { name: 'Hệ thống cửa hàng', link: '/lienhe#stores', route: 'lien-he' },
            { name: 'Chat với chúng tôi', link: '/lienhe#support', route: 'lien-he' }
        ]
    }
];

// Product Categories - Dựa trên API endpoint
export const productCategories = [
    { id: 1, name: 'Giày Công Sở', slug: 'giay-cong-so', icon: 'briefcase' },
    { id: 2, name: 'Giày Tây', slug: 'giay-tay', icon: 'formal' },
    { id: 3, name: 'Sneaker Nam', slug: 'sneaker-nam', icon: 'sneaker' },
    { id: 4, name: 'Giày Lười', slug: 'giay-luoi', icon: 'loafer' },
    { id: 5, name: 'Giày Boot', slug: 'giay-boot', icon: 'boot' },
    { id: 6, name: 'Giày Thể Thao', slug: 'giay-the-thao', icon: 'sport' }
];

// Brands - Thương hiệu (MAN SHOES collections)
export const brands = [
    { id: 1, name: 'MAN SHOES Classic', slug: 'classic', logo: '/brands/classic.png' },
    { id: 2, name: 'MAN SHOES Premium', slug: 'premium', logo: '/brands/premium.png' },
    { id: 3, name: 'MAN SHOES Sport', slug: 'sport', logo: '/brands/sport.png' },
    { id: 4, name: 'MAN SHOES Business', slug: 'business', logo: '/brands/business.png' },
    { id: 5, name: 'MAN SHOES Casual', slug: 'casual', logo: '/brands/casual.png' }
];

// Size Chart - Bảng kích cỡ
export const sizeChart = {
    men: [
        { vn: 38, us: 6, eu: 39, cm: 24 },
        { vn: 39, us: 7, eu: 40, cm: 25 },
        { vn: 40, us: 8, eu: 41, cm: 26 },
        { vn: 41, us: 9, eu: 42, cm: 27 },
        { vn: 42, us: 10, eu: 43, cm: 28 },
        { vn: 43, us: 11, eu: 44, cm: 29 },
        { vn: 44, us: 12, eu: 45, cm: 30 }
    ],
    women: [
        { vn: 35, us: 5, eu: 36, cm: 22 },
        { vn: 36, us: 6, eu: 37, cm: 23 },
        { vn: 37, us: 7, eu: 38, cm: 24 },
        { vn: 38, us: 8, eu: 39, cm: 25 },
        { vn: 39, us: 9, eu: 40, cm: 26 },
        { vn: 40, us: 10, eu: 41, cm: 27 }
    ]
};

// Colors - Màu sắc phổ biến
export const colors = [
    { id: 1, name: 'Đen', hex: '#000000', slug: 'den' },
    { id: 2, name: 'Trắng', hex: '#FFFFFF', slug: 'trang' },
    { id: 3, name: 'Xám', hex: '#808080', slug: 'xam' },
    { id: 4, name: 'Đỏ', hex: '#FF0000', slug: 'do' },
    { id: 5, name: 'Xanh dương', hex: '#0000FF', slug: 'xanh-duong' },
    { id: 6, name: 'Xanh lá', hex: '#00FF00', slug: 'xanh-la' },
    { id: 7, name: 'Vàng', hex: '#FFFF00', slug: 'vang' },
    { id: 8, name: 'Cam', hex: '#FFA500', slug: 'cam' },
    { id: 9, name: 'Tím', hex: '#800080', slug: 'tim' },
    { id: 10, name: 'Hồng', hex: '#FFC0CB', slug: 'hong' }
];

// Price Ranges - Khoảng giá
export const priceRanges = [
    { id: 1, label: 'Dưới 1 triệu', min: 0, max: 1000000 },
    { id: 2, label: '1 - 2 triệu', min: 1000000, max: 2000000 },
    { id: 3, label: '2 - 3 triệu', min: 2000000, max: 3000000 },
    { id: 4, label: '3 - 5 triệu', min: 3000000, max: 5000000 },
    { id: 5, label: 'Trên 5 triệu', min: 5000000, max: null }
];

// Sort Options - Tùy chọn sắp xếp
export const sortOptions = [
    { value: 'newest', label: 'Mới nhất' },
    { value: 'price-asc', label: 'Giá: Thấp đến Cao' },
    { value: 'price-desc', label: 'Giá: Cao đến Thấp' },
    { value: 'name-asc', label: 'Tên: A-Z' },
    { value: 'name-desc', label: 'Tên: Z-A' },
    { value: 'popular', label: 'Phổ biến nhất' },
    { value: 'rating', label: 'Đánh giá cao nhất' }
];

// Order Status - Trạng thái đơn hàng
export const orderStatus = {
    PENDING: { value: 'PENDING', label: 'Chờ xác nhận', color: 'warning' },
    CONFIRMED: { value: 'CONFIRMED', label: 'Đã xác nhận', color: 'info' },
    PROCESSING: { value: 'PROCESSING', label: 'Đang xử lý', color: 'info' },
    SHIPPING: { value: 'SHIPPING', label: 'Đang giao hàng', color: 'primary' },
    DELIVERED: { value: 'DELIVERED', label: 'Đã giao hàng', color: 'success' },
    CANCELLED: { value: 'CANCELLED', label: 'Đã hủy', color: 'danger' },
    RETURNED: { value: 'RETURNED', label: 'Đã trả hàng', color: 'secondary' }
};

// Payment Methods - Phương thức thanh toán
export const paymentMethods = [
    { id: 'cod', name: 'Thanh toán khi nhận hàng (COD)', icon: 'cash' },
    { id: 'bank', name: 'Chuyển khoản ngân hàng', icon: 'bank' },
    { id: 'vnpay', name: 'VNPAY', icon: 'vnpay' },
    { id: 'momo', name: 'Ví MoMo', icon: 'momo' },
    { id: 'zalopay', name: 'ZaloPay', icon: 'zalopay' }
];

// API Endpoints
export const API_ENDPOINTS = {
    BASE_URL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',

    // Auth
    LOGIN: '/auth/login',
    REGISTER: '/auth/register',
    LOGOUT: '/auth/logout',
    REFRESH_TOKEN: '/auth/refresh',

    // Products
    PRODUCTS: '/san-pham',
    PRODUCT_DETAILS: '/san-pham-chi-tiet',

    // Categories & Attributes
    CATEGORIES: '/danh-muc',
    BRANDS: '/thuong-hieu',
    COLORS: '/mau-sac',
    SIZES: '/kich-co',
    MATERIALS: '/chat-lieu',
    SOLES: '/de-giay',

    // Orders
    ORDERS: '/hoa-don',
    ORDER_DETAILS: '/hoa-don-chi-tiet',

    // Cart
    CART: '/gio-hang',
    CART_DETAILS: '/gio-hang-chi-tiet',

    // Users
    CUSTOMERS: '/khach-hang',
    STAFF: '/nhan-vien',

    // Promotions
    VOUCHERS: '/voucher',
    PROMOTIONS: '/khuyen-mai',

    // Others
    IMAGES: '/hinh-anh',
    NOTIFICATIONS: '/thong-bao'
};

// Validation Rules
export const VALIDATION_RULES = {
    email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
    phone: /^(0[3|5|7|8|9])+([0-9]{8})$/,
    password: {
        minLength: 6,
        pattern: /^(?=.*[A-Za-z])(?=.*\d)[A-Za-z\d@$!%*#?&]{6,}$/,
        message: 'Mật khẩu phải có ít nhất 6 ký tự, bao gồm chữ và số'
    },
    username: {
        minLength: 3,
        maxLength: 20,
        pattern: /^[a-zA-Z0-9_]+$/,
        message: 'Tên đăng nhập chỉ được chứa chữ cái, số và dấu gạch dưới'
    }
};

// Format utilities
export const formatCurrency = (amount) => {
    return new Intl.NumberFormat('vi-VN', {
        style: 'currency',
        currency: 'VND'
    }).format(amount);
};

export const formatDate = (date) => {
    return new Date(date).toLocaleDateString('vi-VN');
};

export const formatDateTime = (date) => {
    return new Date(date).toLocaleString('vi-VN');
};
