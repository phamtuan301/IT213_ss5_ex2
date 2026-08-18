package com.rhotels.booking.service;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Service mô phỏng cung cấp các Tool cho AI Agent đặt phòng khách sạn.
 */
@Service
public class BookingService {

    /**
     * Tool kiểm tra phòng trống tại R-Hotels.
     * Spring AI sẽ tự động phân tích metadata (tên tham số, kiểu dữ liệu, JavaDoc/Annotation) 
     * để tạo JSON Schema gửi cho LLM.
     *
     * @param roomType     Loại phòng cần kiểm tra (ví dụ: Deluxe, Standard, Suite).
     * @param checkInDate  Ngày nhận phòng, BẮT BUỘC định dạng yyyy-MM-dd (ví dụ: 2026-08-19).
     * @param checkOutDate Ngày trả phòng, BẮT BUỘC định dạng yyyy-MM-dd (ví dụ: 2026-08-22).
     * @return Chuỗi kết quả phản hồi từ hệ thống backend.
     */
    @Tool(description = "Kiểm tra tình trạng phòng trống của khách sạn R-Hotels theo loại phòng và khoảng thời gian lưu trú.")
    public String getRoomAvailability(String roomType, String checkInDate, String checkOutDate) {
        
        // Kiểm tra tính hợp lệ của tham số đầu vào (Defensive Programming)
        if (roomType == null || roomType.trim().isEmpty()) {
            return "Lỗi: Loại phòng (roomType) không được để trống.";
        }
        if (checkInDate == null || checkOutDate == null) {
            return "Lỗi: Ngày nhận phòng (checkInDate) và ngày trả phòng (checkOutDate) không được để trống.";
        }

        try {
            // Backend thực hiện parse ngày để kiểm tra định dạng yyyy-MM-dd
            LocalDate checkIn = LocalDate.parse(checkInDate);
            LocalDate checkOut = LocalDate.parse(checkOutDate);

            // Kiểm tra logic thời gian
            if (checkOut.isBefore(checkIn)) {
                return "Lỗi: Ngày trả phòng (checkOutDate) không được trước ngày nhận phòng (checkInDate).";
            }
            if (checkIn.isBefore(LocalDate.now())) {
                return "Lỗi: Ngày nhận phòng không được ở quá khứ so với thời gian thực tế của hệ thống.";
            }

            // Giả lập kết quả trả về từ database
            return String.format(
                "Hệ thống R-Hotels xác nhận: Loại phòng '%s' đang [CÒN PHÒNG TRỐNG] trong khoảng thời gian từ %s đến %s.",
                roomType, checkIn, checkOut
            );

        } catch (DateTimeParseException e) {
            // Trả về thông báo lỗi chi tiết thay vì để crash hệ thống
            return String.format(
                "Lỗi: Định dạng ngày tháng không hợp lệ. Đầu vào nhận được: checkInDate='%s', checkOutDate='%s'. " +
                "Yêu cầu định dạng chính xác là yyyy-MM-dd (Ví dụ: 2026-08-19).",
                checkInDate, checkOutDate
            );
        }
    }
}
