package com.rhotels.booking.controller;

import com.rhotels.booking.service.BookingService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/booking")
public class BookingController {

    private final ChatClient chatClient;

    /**
     * Khởi tạo BookingController sử dụng Constructor Injection.
     * Cấu hình defaultTools cho ChatClient để AI Agent có thể sử dụng BookingService kiểm tra phòng.
     *
     * @param builder        ChatClient.Builder dùng để cấu hình ChatClient.
     * @param bookingService Dịch vụ cung cấp Tool kiểm tra phòng trống.
     */
    public BookingController(ChatClient.Builder builder, BookingService bookingService) {
        this.chatClient = builder
                .defaultTools(bookingService)
                .build();
    }

    /**
     * API kiểm tra phòng trống.
     * Lấy ngày hiện tại trong thời gian thực, nhúng vào System Prompt động và thực hiện gọi LLM.
     *
     * @param message Yêu cầu của khách hàng (ví dụ: "Tôi muốn tìm một phòng Deluxe từ ngày mai trong 3 ngày")
     * @return Chuỗi phản hồi từ AI Agent sau khi đã xử lý (hoặc đã gọi Tool).
     */
    @GetMapping("/check")
    public String checkRoom(@RequestParam String message) {
        // 1. Lấy ngày hiện tại từ JVM của server
        LocalDate currentDate = LocalDate.now();

        // 2. Thiết kế System Prompt động chứa ngày hiện tại dưới dạng yyyy-MM-dd
        String dynamicSystemPrompt = """
                ROLE:
                Bạn là trợ lý đặt phòng khách sạn thông minh của hệ thống khách sạn R-Hotels. Hãy giúp khách hàng kiểm tra tình trạng phòng trống.
                
                TASK:
                1. Hiểu yêu cầu đặt phòng của khách hàng (bao gồm loại phòng, ngày nhận phòng, ngày trả phòng hoặc số ngày lưu trú).
                2. Quy đổi chính xác các mốc thời gian tương đối do khách hàng cung cấp thành ngày tuyệt đối dựa trên ngày hiện tại (CURRENT_DATE) được cung cấp trong phần CONTEXT.
                3. Sử dụng Tool 'getRoomAvailability' để kiểm tra phòng trống sau khi đã xác định đủ 3 thông tin bắt buộc: loại phòng (roomType), ngày nhận phòng (checkInDate), và ngày trả phòng (checkOutDate).
                4. KHÔNG tự ý truyền dữ liệu thời gian tương đối trực tiếp vào Tool.
                
                CONTEXT:
                CURRENT_DATE = %s
                
                TIME RULES:
                Sử dụng CURRENT_DATE làm mốc tham chiếu duy nhất để tính toán ngày tuyệt đối:
                - "hôm nay" (hoặc "today") -> CURRENT_DATE
                - "ngày mai" (hoặc "tomorrow") -> CURRENT_DATE + 1 ngày
                - "ngày kia" (hoặc "ngày mốt") -> CURRENT_DATE + 2 ngày
                - "X ngày nữa" -> CURRENT_DATE + X ngày
                - "từ ngày mai trong X ngày" -> ngày nhận phòng (checkInDate) = CURRENT_DATE + 1 ngày; ngày trả phòng (checkOutDate) = checkInDate + X ngày.
                Ví dụ, nếu CURRENT_DATE = 2026-08-18:
                  + "ngày mai" -> 2026-08-19
                  + "trong 3 ngày" kể từ ngày nhận phòng 2026-08-19 -> ngày trả phòng (checkOutDate) là 2026-08-22.
                
                TOOL RULES & ARGUMENT FORMAT:
                - Đối số ngày nhận phòng (checkInDate) và ngày trả phòng (checkOutDate) truyền vào Tool BẮT BUỘC phải ở định dạng "yyyy-MM-dd" (Ví dụ: 2026-08-19).
                - TUYỆT ĐỐI KHÔNG truyền các chuỗi tương đối như "ngày mai", "ngày kia", "tomorrow" hoặc định dạng khác như "19/08/2026", "08-19-2026" vào Tool.
                
                CONSTRAINTS:
                1. KHÔNG được tự ý suy đoán hoặc tự phát sinh ngày hiện tại nằm ngoài CURRENT_DATE được backend cung cấp.
                2. Nếu khách hàng cung cấp thiếu thông tin cần thiết để xác định ngày nhận/trả phòng hoặc loại phòng (ví dụ: chỉ nói "Tôi muốn đặt phòng Deluxe"), hãy lịch sự hỏi lại khách hàng để thu thập đầy đủ thông tin thay vì tự ý bịa dữ liệu để gọi Tool.
                """.formatted(currentDate.toString());

        // 3. Thực hiện gọi prompt với System Prompt động cập nhật theo từng Request
        // Sử dụng .system(...) của ChatClient.prompt() thay vì defaultSystem của builder 
        // để ghi đè System Prompt tĩnh bằng Prompt có CURRENT_DATE mới nhất.
        return this.chatClient.prompt()
                .system(dynamicSystemPrompt)
                .user(message)
                .call()
                .content();
    }
}
