package org.example.sd18_websitesneaker.chat.repository;

import org.example.sd18_websitesneaker.chat.model.ShippingCostRecord;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface ShippingCostRepository extends MongoRepository<ShippingCostRecord, String> {

    Optional<ShippingCostRecord> findByMaHoaDon(String maHoaDon);

    List<ShippingCostRecord> findByCreatedAtBetween(Instant from, Instant to);

    List<ShippingCostRecord> findByFreeShipTrue();

    // ====== Shipping Cost Statistics ======

    // Tổng chi phí vận chuyển thực tế phải trả cho đơn vị vận chuyển
    @Aggregation(pipeline = {
            "{ $group: { _id: null, totalCost: { $sum: '$phiVanChuyenThuc' } } }",
            "{ $project: { _id: 0, totalCost: 1 } }"
    })
    List<Map<String, Object>> getTotalShippingCost();

    // Tổng chi phí vận chuyển trong khoảng thời gian
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $group: { _id: null, totalCost: { $sum: '$phiVanChuyenThuc' } } }",
            "{ $project: { _id: 0, totalCost: 1 } }"
    })
    List<Map<String, Object>> getTotalShippingCostByDateRange(Instant from, Instant to);

    // Số lượng đơn hàng bị free ship
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $group: { _id: '$freeShip', count: { $sum: 1 }, totalLoss: { $sum: '$phiVanChuyenThuc' } } }",
            "{ $project: { _id: 0, freeShip: '$_id', count: 1, totalLoss: 1 } }"
    })
    List<Map<String, Object>> getFreeshipsStatisticsInRange(Instant from, Instant to);

    // Chi phí vận chuyển trung bình
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $group: { _id: null, avgCost: { $avg: '$phiVanChuyenThuc' }, count: { $sum: 1 }, totalCost: { $sum: '$phiVanChuyenThuc' } } }",
            "{ $project: { _id: 0, avgCost: 1, count: 1, totalCost: 1 } }"
    })
    List<Map<String, Object>> getAverageShippingCostByDateRange(Instant from, Instant to);

    // Chi phí vận chuyển theo ngày
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $group: { _id: { $dateToString: { format: '%Y-%m-%d', date: '$createdAt' } }, totalCost: { $sum: '$phiVanChuyenThuc' }, count: { $sum: 1 } } }",
            "{ $sort: { _id: 1 } }"
    })
    List<Map<String, Object>> getShippingCostByDay(Instant from, Instant to);

    // Tỷ lệ free ship
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $facet: { totalOrders: [ { $count: 'count' } ], freeShipOrders: [ { $match: { freeShip: true } }, { $count: 'count' } ] } }"
    })
    List<Map<String, Object>> getFreeShipRateByDateRange(Instant from, Instant to);

    // Thống kê chi phí vận chuyển theo khoảng
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 } } }",
            "{ $bucket: { groupBy: '$phiVanChuyenThuc', boundaries: [ 0, 10000, 20000, 30000, 40000, 50000, 100000 ], default: 'other', output: { count: { $sum: 1 }, totalCost: { $sum: '$phiVanChuyenThuc' } } } }"
    })
    List<Map<String, Object>> getShippingCostDistribution(Instant from, Instant to);

    // Chi phí vận chuyển không miễn phí mà khách hàng phải trả
    @Aggregation(pipeline = {
            "{ $match: { createdAt: { $gte: ?0, $lt: ?1 }, freeShip: false } }",
            "{ $group: { _id: null, totalCustomerPaid: { $sum: '$phiVanChuyenKhachTra' }, count: { $sum: 1 }, avgCustomerPaid: { $avg: '$phiVanChuyenKhachTra' } } }"
    })
    List<Map<String, Object>> getCustomerShippingCostByDateRange(Instant from, Instant to);

    // Filter by specific valid order codes + date range
    List<ShippingCostRecord> findByMaHoaDonInAndCreatedAtBetween(List<String> maHoaDonList, Instant from, Instant to);
}
