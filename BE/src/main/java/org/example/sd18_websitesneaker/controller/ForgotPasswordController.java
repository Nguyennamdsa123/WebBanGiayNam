package org.example.sd18_websitesneaker.controller;

import org.example.sd18_websitesneaker.Dto.ApiResponse;
import org.example.sd18_websitesneaker.Service.TaiKhoanService;
import org.example.sd18_websitesneaker.entity.TaiKhoan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/auth/forgot-password")
@CrossOrigin(origins = "http://localhost:5173")
public class ForgotPasswordController {

    @Autowired
    private TaiKhoanService taiKhoanService;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    // Lưu OTP trong memory (production nên dùng Redis)
    private final Map<String, String> otpStorage = new ConcurrentHashMap<>();
    private final Map<String, Long> otpExpiry = new ConcurrentHashMap<>();

    /**
     * Gửi OTP về email
     */
    @PostMapping("/send-code")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendCode(@RequestBody Map<String, String> request) {
        try {
            String email = request.get("email");

            System.out.println("=== FORGOT PASSWORD - SEND CODE ===");
            System.out.println("Email: " + email);

            if (email == null || email.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Email không được để trống", null));
            }

            // Tìm tài khoản trong database
            Optional<TaiKhoan> taiKhoanOpt = taiKhoanService.findByEmail(email);

            if (taiKhoanOpt.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Email không tồn tại trong hệ thống", null));
            }

            TaiKhoan taiKhoan = taiKhoanOpt.get();

            if (!taiKhoan.isActive()) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Tài khoản đã bị khóa", null));
            }

            // Tạo OTP 6 số
            String otp = String.format("%06d", new Random().nextInt(1000000));

            // Lưu OTP trong memory (15 phút)
            String emailKey = email.toLowerCase().trim();
            otpStorage.put(emailKey, otp);
            otpExpiry.put(emailKey, System.currentTimeMillis() + 15 * 60 * 1000);

            // Gửi email hoặc in console
            boolean emailSent = sendOtpEmail(email, otp, taiKhoan);

            Map<String, Object> response = new HashMap<>();
            response.put("email", maskEmail(email));
            response.put("maTaiKhoan", taiKhoan.getMaTaiKhoan());
            response.put("expiresInMinutes", 15);

            if (emailSent) {
                return ResponseEntity.ok(new ApiResponse<>(true, "Mã OTP đã được gửi đến email của bạn", response));
            } else {
                response.put("demo_otp", otp); // Để test khi không có email config
                return ResponseEntity.ok(new ApiResponse<>(true, "Mã OTP đã được tạo (kiểm tra console)", response));
            }

        } catch (Exception e) {
            System.err.println("Error sending OTP: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(new ApiResponse<>(false, "Lỗi gửi OTP", null));
        }
    }

    /**
     * Xác thực OTP và đổi mật khẩu
     */
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resetPassword(@RequestBody Map<String, String> request) {
        try {
            String email = request.get("email");
            String inputOtp = request.get("code");
            String newPassword = request.get("newPassword");

            System.out.println("=== RESET PASSWORD ===");
            System.out.println("Email: " + email);
            System.out.println("OTP: " + inputOtp);

            if (email == null || inputOtp == null || newPassword == null) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Thiếu thông tin bắt buộc", null));
            }

            if (newPassword.length() < 6) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Mật khẩu phải có ít nhất 6 ký tự", null));
            }

            String emailKey = email.toLowerCase().trim();

            // Kiểm tra OTP
            String storedOtp = otpStorage.get(emailKey);
            Long expiry = otpExpiry.get(emailKey);

            if (storedOtp == null) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Không tìm thấy OTP. Vui lòng yêu cầu mã mới", null));
            }

            if (!storedOtp.equals(inputOtp.trim())) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Mã OTP không đúng", null));
            }

            if (expiry == null || System.currentTimeMillis() > expiry) {
                otpStorage.remove(emailKey);
                otpExpiry.remove(emailKey);
                return ResponseEntity.badRequest()
                        .body(new ApiResponse<>(false, "Mã OTP đã hết hạn", null));
            }

            // Cập nhật mật khẩu
            boolean updated = taiKhoanService.updatePassword(emailKey, newPassword);

            if (updated) {
                // Xóa OTP sau khi thành công
                otpStorage.remove(emailKey);
                otpExpiry.remove(emailKey);

                // Gửi email thông báo thành công (nếu có config email)
                Optional<TaiKhoan> taiKhoanOpt = taiKhoanService.findByEmail(emailKey);
                if (taiKhoanOpt.isPresent()) {
                    sendSuccessNotification(emailKey, taiKhoanOpt.get());
                }

                Map<String, Object> response = new HashMap<>();
                response.put("email", maskEmail(email));
                response.put("success", true);

                return ResponseEntity.ok(new ApiResponse<>(true, "Đổi mật khẩu thành công!", response));
            } else {
                return ResponseEntity.status(500)
                        .body(new ApiResponse<>(false, "Lỗi cập nhật mật khẩu", null));
            }

        } catch (Exception e) {
            System.err.println("Error reset password: " + e.getMessage());
            return ResponseEntity.status(500)
                    .body(new ApiResponse<>(false, "Lỗi hệ thống", null));
        }
    }

    /**
     * Gửi OTP qua email hoặc in console
     */
    private boolean sendOtpEmail(String toEmail, String otp, TaiKhoan taiKhoan) {
        // Nếu có cấu hình email, gửi thật
        if (mailSender != null && !mailUsername.isEmpty()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(toEmail);
                message.setSubject("ShoesBees - Mã xác thực đặt lại mật khẩu");
                message.setText(buildOtpEmailContent(otp, taiKhoan));
                message.setFrom(mailUsername);

                mailSender.send(message);
                System.out.println("✅ Email sent successfully to: " + toEmail);
                return true;

            } catch (Exception e) {
                System.err.println("❌ Failed to send email: " + e.getMessage());
                // Fallback to console
                printOtpToConsole(toEmail, otp, taiKhoan);
                return false;
            }
        } else {
            // Không có config email, in ra console
            printOtpToConsole(toEmail, otp, taiKhoan);
            return false;
        }
    }

    /**
     * In OTP ra console (fallback khi không có email config)
     */
    private void printOtpToConsole(String email, String otp, TaiKhoan taiKhoan) {
        System.out.println("======= QUÊN MẬT KHẨU - OTP =======");
        System.out.println("Tài khoản: " + taiKhoan.getMaTaiKhoan());
        System.out.println("Email: " + email);
        System.out.println("Vai trò: " + taiKhoan.getRoleDisplayName());
        System.out.println("MÃ OTP: " + otp);
        System.out.println("Hết hạn sau: 15 phút");
        System.out.println("==================================");
    }

    /**
     * Gửi thông báo đổi mật khẩu thành công
     */
    private void sendSuccessNotification(String toEmail, TaiKhoan taiKhoan) {
        if (mailSender != null && !mailUsername.isEmpty()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(toEmail);
                message.setSubject("ShoesBees - Mật khẩu đã được đặt lại");
                message.setText(buildSuccessEmailContent(taiKhoan));
                message.setFrom(mailUsername);

                mailSender.send(message);
                System.out.println("✅ Success notification sent to: " + toEmail);

            } catch (Exception e) {
                System.err.println("❌ Failed to send success notification: " + e.getMessage());
            }
        }
    }

    /**
     * Nội dung email OTP
     */
    private String buildOtpEmailContent(String otp, TaiKhoan taiKhoan) {
        return "Xin chào,\n\n" +
                "Bạn đã yêu cầu đặt lại mật khẩu cho tài khoản ShoesBees (" + taiKhoan.getMaTaiKhoan() + ").\n\n" +
                "Mã xác thực OTP của bạn là: " + otp + "\n\n" +
                "Mã này có hiệu lực trong vòng 15 phút.\n\n" +
                "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.\n\n" +
                "Trân trọng,\n" +
                "Đội ngũ ShoesBees";
    }

    /**
     * Nội dung email thông báo thành công
     */
    private String buildSuccessEmailContent(TaiKhoan taiKhoan) {
        return "Xin chào,\n\n" +
                "Mật khẩu cho tài khoản ShoesBees (" + taiKhoan.getMaTaiKhoan() + ") đã được đặt lại thành công.\n\n" +
                "Thời gian: " + new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(new Date()) + "\n\n" +
                "Nếu bạn không thực hiện thao tác này, vui lòng liên hệ với chúng tôi ngay lập tức.\n\n" +
                "Trân trọng,\n" +
                "Đội ngũ ShoesBees";
    }

    /**
     * Ẩn email để bảo mật
     */
    private String maskEmail(String email) {
        if (email == null || email.length() < 5) return email;

        int atIndex = email.indexOf('@');
        if (atIndex <= 1) return email;

        String username = email.substring(0, atIndex);
        String domain = email.substring(atIndex);

        if (username.length() <= 2) return email;

        return username.charAt(0) + "***" + username.charAt(username.length() - 1) + domain;
    }
}