package org.example.sd18_websitesneaker.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@RestController
@RequestMapping("/api/ghn")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}, allowCredentials = "true")
public class GHNShippingController {

    @Value("${ghn.token}")
    private String ghnToken;

    @Value("${ghn.shop-id}")
    private int ghnShopId;

    // Quận Nam Từ Liêm, Hà Nội
    @Value("${ghn.from-district-id:3440}")
    private int fromDistrictId;

    // Phường Tây Mỗ, Nam Từ Liêm
    @Value("${ghn.from-ward-code:13008}")
    private String fromWardCode;

    private static final String GHN_BASE_URL = "https://online-gateway.ghn.vn/shiip/public-api";

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Lấy danh sách tỉnh/thành phố từ GHN
     */
    @GetMapping("/provinces")
    public ResponseEntity<?> getProvinces() {
        try {
            HttpHeaders headers = createGHNHeaders();
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    GHN_BASE_URL + "/master-data/province",
                    HttpMethod.GET, entity, Map.class);

            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            return errorResponse("Lỗi lấy danh sách tỉnh/thành phố: " + e.getMessage());
        }
    }

    /**
     * Lấy danh sách quận/huyện theo tỉnh từ GHN
     */
    @GetMapping("/districts")
    public ResponseEntity<?> getDistricts(@RequestParam("province_id") int provinceId) {
        try {
            HttpHeaders headers = createGHNHeaders();
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(
                    Map.of("province_id", provinceId), headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    GHN_BASE_URL + "/master-data/district",
                    HttpMethod.POST, entity, Map.class);

            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            return errorResponse("Lỗi lấy danh sách quận/huyện: " + e.getMessage());
        }
    }

    /**
     * Lấy danh sách phường/xã theo quận từ GHN
     */
    @GetMapping("/wards")
    public ResponseEntity<?> getWards(@RequestParam("district_id") int districtId) {
        try {
            HttpHeaders headers = createGHNHeaders();
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(
                    Map.of("district_id", districtId), headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    GHN_BASE_URL + "/master-data/ward",
                    HttpMethod.POST, entity, Map.class);

            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            return errorResponse("Lỗi lấy danh sách phường/xã: " + e.getMessage());
        }
    }

    /**
     * Lấy danh sách gói dịch vụ khả dụng
     */
    @PostMapping("/available-services")
    public ResponseEntity<?> getAvailableServices(@RequestBody Map<String, Object> request) {
        try {
            int toDistrictId = ((Number) request.get("to_district_id")).intValue();

            HttpHeaders headers = createGHNHeaders();
            Map<String, Object> body = new HashMap<>();
            body.put("shop_id", ghnShopId);
            body.put("from_district", fromDistrictId);
            body.put("to_district", toDistrictId);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    GHN_BASE_URL + "/v2/shipping-order/available-services",
                    HttpMethod.POST, entity, Map.class);

            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            return errorResponse("Lỗi lấy gói dịch vụ: " + e.getMessage());
        }
    }

    /**
     * Tính phí vận chuyển GHN
     */
    @PostMapping("/calculate-fee")
    public ResponseEntity<?> calculateShippingFee(@RequestBody Map<String, Object> request) {
        try {
            int toDistrictId = ((Number) request.get("to_district_id")).intValue();
            String toWardCode = String.valueOf(request.get("to_ward_code"));
            int weight = request.get("weight") != null ? ((Number) request.get("weight")).intValue() : 500;
            int insuranceValue = request.get("insurance_value") != null ? ((Number) request.get("insurance_value")).intValue() : 0;

            // Mặc định kích thước 1 đôi giày: 30x20x15 cm
            int length = request.get("length") != null ? ((Number) request.get("length")).intValue() : 30;
            int width = request.get("width") != null ? ((Number) request.get("width")).intValue() : 20;
            int height = request.get("height") != null ? ((Number) request.get("height")).intValue() : 15;

            // Lấy service_type_id, mặc định = 2 (Standard)
            int serviceTypeId = request.get("service_type_id") != null
                    ? ((Number) request.get("service_type_id")).intValue() : 2;

            HttpHeaders headers = createGHNHeaders();
            headers.set("ShopId", String.valueOf(ghnShopId));

            Map<String, Object> body = new HashMap<>();
            body.put("service_type_id", serviceTypeId);
            body.put("insurance_value", insuranceValue);
            body.put("coupon", null);
            body.put("from_district_id", fromDistrictId);
            body.put("from_ward_code", fromWardCode);
            body.put("to_district_id", toDistrictId);
            body.put("to_ward_code", toWardCode);
            body.put("weight", weight);
            body.put("length", length);
            body.put("width", width);
            body.put("height", height);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    GHN_BASE_URL + "/v2/shipping-order/fee",
                    HttpMethod.POST, entity, Map.class);

            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            return errorResponse("Lỗi tính phí vận chuyển: " + e.getMessage());
        }
    }

    private HttpHeaders createGHNHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Token", ghnToken);
        return headers;
    }

    private ResponseEntity<Map<String, Object>> errorResponse(String message) {
        return ResponseEntity.badRequest().body(Map.of(
                "code", 400,
                "message", message,
                "data", Collections.emptyMap()
        ));
    }
}
