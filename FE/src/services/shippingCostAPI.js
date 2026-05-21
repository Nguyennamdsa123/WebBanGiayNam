import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080';

const shippingCostAPI = {
    /**
     * Lấy tổng chi phí vận chuyển thực tế phải trả cho đơn vị vận chuyển
     */
    async getTotalShippingCost() {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/tong-chi-phi`);
            return response.data;
        } catch (error) {
            console.error('Error fetching total shipping cost:', error);
            throw error;
        }
    },

    /**
     * Lấy thống kê chi phí vận chuyển theo ngày
     * @param {string} startDate - Format: YYYY-MM-DD
     * @param {string} endDate - Format: YYYY-MM-DD
     */
    async getShippingCostStatistics(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/thong-ke`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching shipping cost statistics:', error);
            throw error;
        }
    },

    /**
     * Lấy thống kê free ship
     */
    async getFreeShipStatistics(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/free-ship`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching free ship statistics:', error);
            throw error;
        }
    },

    /**
     * Lấy chi phí vận chuyển trung bình
     */
    async getAverageShippingCost(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/chi-phi-trung-binh`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching average shipping cost:', error);
            throw error;
        }
    },

    /**
     * Lấy chi phí vận chuyển theo ngày
     */
    async getShippingCostByDay(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/theo-ngay`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching shipping cost by day:', error);
            throw error;
        }
    },

    /**
     * Lấy phân bố chi phí vận chuyển theo khoảng
     */
    async getShippingCostDistribution(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/phan-bo`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching shipping cost distribution:', error);
            throw error;
        }
    },

    /**
     * Lấy chi phí vận chuyển khách hàng phải trả (không bao gồm free ship)
     */
    async getCustomerShippingCost(startDate, endDate) {
        try {
            const response = await axios.get(`${API_BASE_URL}/thong-ke/van-chuyen/khach-hang-tra`, {
                params: { startDate, endDate }
            });
            return response.data;
        } catch (error) {
            console.error('Error fetching customer shipping cost:', error);
            throw error;
        }
    }
};

export default shippingCostAPI;
