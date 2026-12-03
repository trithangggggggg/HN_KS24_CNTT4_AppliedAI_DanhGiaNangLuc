package vn.rikkei.helpdesk.ticket;

import java.time.LocalDateTime;

public record SlaBreach(Long id, String subject, String priority, String status,
                        LocalDateTime createdAt, long hoursOpen, int slaHours) {
    long overdue() {
        return hoursOpen - slaHours;
    }
}
