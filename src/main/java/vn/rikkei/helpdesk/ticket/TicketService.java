package vn.rikkei.helpdesk.ticket;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.helpdesk.common.BadRequestException;
import vn.rikkei.helpdesk.common.BusinessException;
import vn.rikkei.helpdesk.common.PageResponse;
import vn.rikkei.helpdesk.common.ResourceNotFoundException;

@Service
@Transactional
public class TicketService {
    private static final Map<String, Integer> SLA = Map.of(
            "URGENT", 4, "HIGH", 24, "MEDIUM", 72, "LOW", 168);

    /** Các bước chuyển trạng thái được phép. */
    static final Map<String, List<String>> CHUYEN = Map.of(
            "OPEN", List.of("IN_PROGRESS"),
            "IN_PROGRESS", List.of("RESOLVED"),
            "RESOLVED", List.of("CLOSED", "IN_PROGRESS"),
            "CLOSED", List.of());

    private final TicketRepository ticketRepository;

    public TicketService(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> search(String status, String priority, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new BadRequestException("page phải >= 0, size từ 1 đến 50");
        }
        if (status != null && status.isBlank()) status = null;
        if (priority != null && priority.isBlank()) priority = null;
        if ((status != null && !CHUYEN.containsKey(status)) || (priority != null && !SLA.containsKey(priority))) {
            throw new BadRequestException("Trạng thái hoặc mức ưu tiên không hợp lệ");
        }
        PageRequest p = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResponse.from(ticketRepository.search(status, priority, p).map(TicketResponse::from));
    }

    @Transactional(readOnly = true)
    public TicketResponse getById(Long id) {
        return TicketResponse.from(tim(id));
    }

    public TicketResponse create(CreateTicketRequest req) {
        Ticket t = new Ticket();
        t.setCustomerEmail(req.customerEmail().trim().toLowerCase());
        t.setSubject(req.subject().trim());
        t.setBody(req.body().trim());
        t.setPriority(req.priority() == null ? "MEDIUM" : req.priority());
        t.setStatus("OPEN");
        t.setCreatedAt(LocalDateTime.now().withNano(0));
        return TicketResponse.from(ticketRepository.save(t));
    }

    public TicketResponse changeStatus(Long id, String moi) {
        Ticket t = tim(id);
        if (!CHUYEN.get(t.getStatus()).contains(moi)) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Không chuyển được từ " + t.getStatus() + " sang " + moi);
        }
        t.setStatus(moi);
        if (moi.equals("RESOLVED")) {
            t.setResolvedAt(LocalDateTime.now().withNano(0));
        }
        if (moi.equals("IN_PROGRESS")) {
            t.setResolvedAt(null);
        }
        return TicketResponse.from(t);
    }

    public TicketResponse assign(Long id, String assignee) {
        Ticket ticket = tim(id);
        if (!"OPEN".equals(ticket.getStatus()) && !"IN_PROGRESS".equals(ticket.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Không thể phân công yêu cầu đã giải quyết hoặc đã đóng");
        }
        ticket.setAssignee(assignee.toLowerCase(Locale.ROOT));
        ticket.setStatus("IN_PROGRESS");
        return TicketResponse.from(ticket);
    }

    @Transactional(readOnly = true)
    public List<SlaBreach> breaches() {
        LocalDateTime now = LocalDateTime.now();
        return ticketRepository.findByStatusIn(List.of("OPEN", "IN_PROGRESS")).stream()
                .map(t -> new SlaBreach(t.getId(), t.getSubject(), t.getPriority(), t.getStatus(),
                        t.getCreatedAt(), Duration.between(t.getCreatedAt(), now).toHours(), SLA.get(t.getPriority())))
                .filter(b -> b.overdue() > 0)
                .sorted(Comparator.comparingLong(SlaBreach::overdue).reversed().thenComparing(SlaBreach::id))
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketStats stats() {
        Map<String, Long> statuses = new HashMap<>();
        Map<String, Long> priorities = new HashMap<>();
        CHUYEN.keySet().forEach(key -> statuses.put(key, 0L));
        SLA.keySet().forEach(key -> priorities.put(key, 0L));
        List<Ticket> tickets = ticketRepository.findAll();
        for (Ticket t : tickets) {
            statuses.merge(t.getStatus(), 1L, Long::sum);
            priorities.merge(t.getPriority(), 1L, Long::sum);
        }
        return new TicketStats(tickets.size(), statuses, priorities);
    }

    Ticket tim(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu hỗ trợ id=" + id));
    }
}
