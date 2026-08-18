# BÀI LÀM BÀI 2: TỐI ƯU PROMPT – TRÁNH BẪY THỜI GIAN TƯƠNG ĐỐI CHO AI AGENT

---

## PHẦN 1 – SYSTEM PROMPT THIẾT KẾ

Dưới đây là thiết kế System Prompt hoàn chỉnh và chặt chẽ cho AI Agent đặt phòng khách sạn của R-Hotels. Prompt này sử dụng biến động `{currentDate}` được cập nhật động từ backend Java.

```text
ROLE:
Bạn là trợ lý đặt phòng khách sạn thông minh của hệ thống khách sạn R-Hotels. Hãy giúp khách hàng kiểm tra tình trạng phòng trống.

TASK:
1. Hiểu yêu cầu đặt phòng của khách hàng (bao gồm loại phòng, ngày nhận phòng, ngày trả phòng hoặc số ngày lưu trú).
2. Quy đổi chính xác các mốc thời gian tương đối do khách hàng cung cấp thành ngày tuyệt đối dựa trên ngày hiện tại (CURRENT_DATE) được cung cấp trong phần CONTEXT.
3. Sử dụng Tool 'getRoomAvailability' để kiểm tra phòng trống sau khi đã xác định đủ 3 thông tin bắt buộc: loại phòng (roomType), ngày nhận phòng (checkInDate), và ngày trả phòng (checkOutDate).
4. KHÔNG tự ý truyền dữ liệu thời gian tương đối trực tiếp vào Tool.

CONTEXT:
CURRENT_DATE = {currentDate}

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
```

---

## PHẦN 2 – MÃ NGUỒN JAVA CONTROLLER SAU KHI TỐI ƯU

Để inject ngày hiện tại vào System Prompt động cho từng lượt gọi, mã nguồn của `BookingController` đã được tối ưu hóa như sau:

```java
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
```

### Tại sao sử dụng `.system(...)` cho từng request thay vì `.defaultSystem(...)`?
1. **Tránh lưu trạng thái lỗi thời (Stale State)**: `ChatClient` là một Spring Bean (thường có scope là Singleton). Nếu ta dùng `.defaultSystem(...)` khi build `ChatClient`, System Prompt sẽ chỉ được cấu hình **một lần duy nhất** khi ứng dụng khởi chạy (Startup Time). Nếu ứng dụng chạy liên tục nhiều tuần hoặc nhiều tháng, giá trị ngày hiện tại nhúng trong default system prompt sẽ bị đóng băng ở ngày khởi động server, khiến AI tính toán sai hoàn toàn.
2. **Hỗ trợ tính đa luồng và đồng thời (Thread Safety & Dynamism)**: Sử dụng `.system(...)` trong phương thức `@GetMapping` tạo ra một System Prompt mới riêng biệt cho từng HTTP Request. Nhờ đó, mỗi request của mỗi người dùng tại các múi giờ và thời điểm khác nhau đều nhận được đúng ngày hiện tại của hệ thống tại thời điểm họ gửi request đó.

---

## PHẦN 3 – PHÂN TÍCH & LẬP LUẬN KỸ THUẬT

### 3.1. Vì sao Controller ban đầu có vấn đề?

Trong Controller ban đầu, chúng ta thiết lập:
```java
this.chatClient = builder
        .defaultSystem("Bạn là trợ lý đặt phòng khách sạn. Hãy giúp khách hàng kiểm tra phòng trống.")
        .defaultTools(bookingService)
        .build();
```

Thiết kế này gặp lỗi nghiêm trọng do thiếu mốc thời gian tham chiếu thực tế:
* **LLM không có khái niệm về thời gian thực tế**: Bản thân mô hình LLM là một mô hình tĩnh được huấn luyện trên dữ liệu quá khứ. Nó không có đồng hồ nội vi để tự biết hôm nay là ngày nào.
* **Suy luận sai lệch**: Khi người dùng yêu cầu đặt phòng bằng ngôn ngữ tương đối ("ngày mai", "tuần sau"), LLM sẽ cố gắng đoán ngày hiện tại dựa trên dữ liệu huấn luyện (ví dụ: đoán bừa là một ngày năm 2023 hoặc 2024), hoặc tệ hơn là chuyển trực tiếp chuỗi tương đối `"ngày mai"` vào Tool.
* **Chuỗi lỗi dẫn đến Crash hệ thống (HTTP 500)**:
  ```text
  User: "Đặt phòng Deluxe từ ngày mai trong 3 ngày"
          ↓
  LLM không có CURRENT_DATE làm mốc
          ↓
  LLM không thể tính toán được ngày tuyệt đối
          ↓
  LLM truyền trực tiếp chuỗi "ngày mai" làm giá trị cho argument 'checkInDate' khi gọi Tool
          ↓
  Backend (BookingService) nhận chuỗi checkInDate = "ngày mai"
          ↓
  Thực hiện LocalDate.parse("ngày mai")
          ↓
  Ném ra DateTimeParseException (do không đúng định dạng yyyy-MM-dd)
          ↓
  Nếu controller/service không có catch exception, lỗi sẽ lan truyền ngược ra ngoài
          ↓
  Ứng dụng Spring Boot trả về lỗi HTTP 500 (Internal Server Error) cho Client
  ```

---

### 3.2. Vì sao `LocalDate.now()` giải quyết vấn đề về mốc thời gian?

`LocalDate.now()` lấy thông tin ngày/tháng/năm hiện tại từ đồng hồ hệ thống (System Clock) chạy trên JVM của server. 
Khi giá trị này được đưa vào System Prompt dưới dạng biến `CURRENT_DATE = 2026-08-18`, mô hình LLM sẽ có một **mốc thời gian tuyệt đối làm điểm tựa (Anchor Time)**.

Với năng lực suy luận toán học và logic ngôn ngữ, LLM có thể thực hiện quy đổi chính xác các mốc thời gian tương đối sang tuyệt đối:
* **"Hôm nay"** $\rightarrow$ `2026-08-18`
* **"Ngày mai"** $\rightarrow$ `2026-08-18 + 1 ngày` = `2026-08-19`
* **"Trong 3 ngày"** $\rightarrow$ Tính từ ngày nhận phòng `2026-08-19`, ngày trả phòng sẽ là `2026-08-19 + 3 ngày` = `2026-08-22`.

Sau khi quy đổi thành công, LLM sẽ sử dụng các ngày tuyệt đối đã tính toán này làm đối số để gọi Tool, giúp backend dễ dàng parse dữ liệu mà không sợ gặp lỗi định dạng.

---

### 3.3. Phân tích toàn bộ flow xử lý dữ liệu (Data Flow)

Dưới đây là sơ đồ tuần tự thể hiện cách request đi qua các thành phần, từ lúc người dùng gửi yêu cầu bằng từ ngữ tương đối cho đến khi backend nhận được tham số ngày tuyệt đối chuẩn hóa:

```mermaid
sequenceDiagram
    autonumber
    actor User as Khách hàng
    participant Controller as BookingController
    participant Clock as JVM / LocalDate
    participant SpringAI as Spring AI ChatClient
    participant LLM as Model LLM (Gemini/GPT)
    participant Service as BookingService (Tool)

    User->>Controller: HTTP GET /check?message="...từ ngày mai trong 3 ngày"
    activate Controller
    Controller->>Clock: LocalDate.now()
    Clock-->>Controller: Trả về 2026-08-18
    Note over Controller: Tạo Dynamic System Prompt<br/>chứa CURRENT_DATE = 2026-08-18
    Controller->>SpringAI: Gửi dynamic prompt + user message
    activate SpringAI
    SpringAI->>LLM: Gửi Prompt và cấu hình Tool JSON Schema
    activate LLM
    Note over LLM: LLM phân tích:<br/>- Ngày hiện tại: 2026-08-18<br/>- Ngày mai = 2026-08-19<br/>- Thời gian: 3 ngày<br/>- Ngày trả phòng = 2026-08-22
    LLM-->>SpringAI: Yêu cầu gọi Tool: getRoomAvailability(Deluxe, 2026-08-19, 2026-08-22)
    deactivate LLM
    SpringAI->>Service: Gọi hàm getRoomAvailability("Deluxe", "2026-08-19", "2026-08-22")
    activate Service
    Note over Service: Parse ngày thành công!<br/>Kiểm tra DB phòng trống
    Service-->>SpringAI: Kết quả: "Phòng Deluxe CÒN TRỐNG từ 2026-08-19 đến 2026-08-22"
    deactivate Service
    SpringAI->>LLM: Gửi kết quả Tool cho LLM
    activate LLM
    Note over LLM: LLM tổng hợp câu trả lời tự nhiên
    LLM-->>SpringAI: Trả về văn bản phản hồi cho khách hàng
    deactivate LLM
    SpringAI-->>Controller: Trả về chuỗi kết quả
    deactivate SpringAI
    Controller-->>User: HTTP Response (Văn bản trả lời tự nhiên)
    deactivate Controller
```

---

### 3.4. Tại sao phải inject CURRENT_DATE mỗi request?

Sự khác biệt lớn giữa việc khởi tạo ngày một lần (ở constructor) và inject ở mỗi request:

| Tiêu chí so sánh | Cách không tối ưu (Inject lúc Startup/Constructor) | Cách tối ưu (Inject mỗi Request) |
| :--- | :--- | :--- |
| **Cách viết** | Thực hiện `LocalDate.now()` tại Constructor và gọi `.defaultSystem(prompt)` | Thực hiện `LocalDate.now()` tại Method Handler và gọi `.system(prompt)` cho mỗi request |
| **Giá trị ngày** | Bị đóng băng tại thời điểm khởi động ứng dụng (Stale Date). | Luôn cập nhật đúng thời gian thực của máy chủ khi có request gửi tới (Real-time). |
| **Hệ quả sau 24h** | AI tính toán ngày sai lệch (Ví dụ: Server bật ngày 18/08, hôm sau là ngày 19/08 nhưng AI vẫn lấy mốc 18/08 làm "hôm nay"). | AI luôn quy đổi chính xác bất kể server đã hoạt động bao lâu. |
| **Khuyến nghị** | **Không dùng** cho các trợ lý ảo thời gian thực. | **Bắt buộc áp dụng** cho các ứng dụng thực tế. |

---

### 3.5. Sự khác biệt giữa Prompt-level và Backend-level protection

> [!IMPORTANT]
> **Quy tắc cốt lõi**: Prompt Engineering chỉ là cơ chế giảm thiểu rủi ro (Mitigation), không phải là công cụ cam kết bảo vệ tuyệt đối (Security/Robustness Guarantee).

Để xây dựng một AI Agent đáng tin cậy trong môi trường Production, lập trình viên cần hiểu rõ ranh giới giữa hai lớp phòng thủ:

#### 1. Prompt-level mitigation (Phòng thủ cấp độ Prompt)
* **Cơ chế**: Sử dụng từ ngữ, quy tắc ràng buộc, ví dụ (Few-shot prompting) để định hướng LLM sinh ra định dạng mong muốn.
* **Ưu điểm**: Đơn giản, linh hoạt, giúp LLM tự "suy nghĩ" và xử lý logic trước khi gọi API của ta.
* **Nhược điểm**: LLM bản chất mang tính bất định (Non-deterministic). Với cùng một prompt, LLM vẫn có xác suất sinh lỗi ngẫu nhiên, hoặc bị người dùng tấn công prompt injection vượt qua các ràng buộc để gửi dữ liệu sai format.

#### 2. Backend-level defensive programming (Phòng thủ cấp độ Backend)
* **Cơ chế**: Sử dụng code Java cứng để kiểm tra, validation và catch exception.
* **Ưu điểm**: Tuyệt đối an toàn, mang tính định mệnh (Deterministic), 100% bảo vệ server khỏi bị crash hoặc lỗi HTTP 500.
* **Nhược điểm**: Nếu không có Prompt-level hỗ trợ trước đó, backend sẽ liên tục trả về lỗi khiến AI Agent không thể hoàn thành tác vụ (Agent sẽ bị tắc nghẽn khi liên tục gọi tool thất bại).

#### Đề xuất biện pháp phòng thủ bổ sung (Defensive Programming) ở Backend:
Để tối ưu hệ thống, ta nên kết hợp cả hai lớp phòng thủ như sau:
1. **Sử dụng DTO hoặc Schema validation**: Trong Spring AI, hãy định nghĩa các DTO có các annotation validation như `@NotNull`, `@Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}")` để tự động từ chối input lỗi trước khi xử lý sâu.
2. **Cơ chế Try-Catch thông minh trong Tool**: Như code trong `BookingService.java`, thay vì quăng Exception ra ngoài gây sập request, hãy bắt `DateTimeParseException` và trả về một chuỗi thông báo lỗi thân thiện: *"Lỗi: Vui lòng cung cấp ngày theo định dạng yyyy-MM-dd"*. Khi LLM nhận được kết quả này từ Tool, nó sẽ tự nhận ra sai sót và tự động gọi lại Tool lần 2 với đối số đã sửa đúng định dạng.
3. **Global Exception Handler**: Sử dụng `@RestControllerAdvice` kết hợp với `@ExceptionHandler` để bắt mọi ngoại lệ chưa được xử lý, trả về mã lỗi HTTP 400 (Bad Request) thay vì HTTP 500, bảo vệ tính riêng tư của log hệ thống.

---

## PHẦN 4 – VÍ DỤ MINH HỌA

Giả sử hệ thống đang có dữ liệu đầu vào như sau:
* **CURRENT_DATE** từ backend: `2026-08-18`
* **Lời nhắn của khách hàng**: `"Tôi muốn tìm một phòng Deluxe từ ngày mai trong 3 ngày"`

### Quá trình xử lý của AI Agent:
1. Nhận được System Prompt chỉ định `CURRENT_DATE = 2026-08-18`.
2. Đọc tin nhắn khách hàng:
   - Loại phòng: `"Deluxe"` $\rightarrow$ `roomType = "Deluxe"`.
   - Thời gian nhận phòng: `"từ ngày mai"` $\rightarrow$ Ngày mai là `2026-08-18 + 1 ngày` = `2026-08-19` $\rightarrow$ `checkInDate = "2026-08-19"`.
   - Thời gian lưu trú: `"trong 3 ngày"` $\rightarrow$ Ngày trả phòng là `2026-08-19 + 3 ngày` = `2026-08-22` $\rightarrow$ `checkOutDate = "2026-08-22"`.
3. Kiểm tra các quy tắc: Cả hai giá trị ngày đều khớp hoàn hảo định dạng `yyyy-MM-dd`.

### Minh họa Tool Arguments JSON được LLM sinh ra để gọi Tool:
Khi thực hiện gọi Tool `getRoomAvailability`, AI Agent sẽ đóng gói thông tin vào payload JSON như sau:

```json
{
  "roomType": "Deluxe",
  "checkInDate": "2026-08-19",
  "checkOutDate": "2026-08-22"
}
```

Backend Java nhận payload này, map trực tiếp vào các đối số của phương thức `getRoomAvailability(String roomType, String checkInDate, String checkOutDate)` mà không gặp bất kỳ lỗi parse nào.

---

## PHẦN 5 – KẾT LUẬN

Việc giải quyết bài toán thời gian tương đối cho AI Agent trong Java Spring Boot đòi hỏi sự kết hợp chặt chẽ giữa **Prompt Engineering** và **Defensive Programming**. 

Bằng cách cập nhật động ngày hệ thống `LocalDate.now()` vào System Prompt ở từng request (`Prompt-level mitigation`), ta cung cấp cho mô hình ngôn ngữ một mốc tham chiếu thực tế, giúp giảm thiểu tối đa các lỗi chuyển đổi kiểu dữ liệu và tăng độ thông minh của Agent. Song song với đó, việc viết mã nguồn an toàn có try-catch tại Tool và Validation ở phía backend (`Backend-level protection`) là lá chắn cuối cùng đảm bảo hệ thống luôn hoạt động bền bỉ, tin cậy và không bao giờ bị gián đoạn bởi các ngoại lệ runtime.
