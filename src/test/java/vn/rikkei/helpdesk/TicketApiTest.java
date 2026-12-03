package vn.rikkei.helpdesk;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.MockMvc;
import vn.rikkei.helpdesk.ticket.Ticket;
import vn.rikkei.helpdesk.ticket.TicketRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TicketApiTest {
    @Autowired MockMvc mvc;
    @Autowired TicketRepository repository;

    private long ticket(String status, String priority, LocalDateTime created) {
        Ticket t = new Ticket();
        t.setCustomerEmail("customer@example.com");
        t.setSubject("Cần hỗ trợ");
        t.setBody("Nội dung");
        t.setStatus(status);
        t.setPriority(priority);
        t.setCreatedAt(created);
        return repository.save(t).getId();
    }

    @Test
    void emptyFiltersAndInvalidParameters() throws Exception {
        mvc.perform(get("/api/tickets?status=&priority=&page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(repository.count()));
        mvc.perform(get("/api/tickets?priority=INVALID"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void newestFirst() throws Exception {
        repository.deleteAll();
        LocalDateTime now = LocalDateTime.now();
        long first = ticket("OPEN", "HIGH", now);
        long second = ticket("OPEN", "HIGH", now);
        ticket("OPEN", "HIGH", now.minusDays(1));
        ticket("OPEN", "LOW", now.plusHours(1));
        mvc.perform(get("/api/tickets?priority=HIGH&status=OPEN&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[1].id").value(first));
    }

    private ResultActions change(long id, String state) throws Exception {
        return mvc.perform(patch("/api/tickets/{id}/status", id).contentType("application/json")
                .content("{\"status\":\"" + state + "\"}"));
    }

    @Test
    void cannotSkipProcessing() throws Exception {
        long id = ticket("OPEN", "HIGH", LocalDateTime.now());
        change(id, "CLOSED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));
    }

    @Test
    void resolveReopenAndClose() throws Exception {
        long id = ticket("OPEN", "HIGH", LocalDateTime.now());
        change(id, "IN_PROGRESS").andExpect(status().isOk());
        change(id, "RESOLVED").andExpect(jsonPath("$.resolvedAt").isNotEmpty());
        change(id, "IN_PROGRESS").andExpect(jsonPath("$.resolvedAt").isEmpty());
        change(id, "RESOLVED").andExpect(status().isOk());
        change(id, "CLOSED").andExpect(status().isOk());
    }

    private ResultActions assign(long id, String email) throws Exception {
        return mvc.perform(post("/api/tickets/{id}/assign", id).contentType("application/json")
                .content("{\"assignee\":\"" + email + "\"}"));
    }

    @Test
    void assignAndReassign() throws Exception {
        long id = ticket("OPEN", "LOW", LocalDateTime.now());
        assign(id, "CS@Helpdesk.vn").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee").value("cs@helpdesk.vn"));
        assign(id, "Next@Helpdesk.vn").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        mvc.perform(get("/api/tickets/{id}", id))
                .andExpect(jsonPath("$.assignee").value("next@helpdesk.vn"));
    }

    @Test
    void assignmentErrors() throws Exception {
        long id = ticket("RESOLVED", "LOW", LocalDateTime.now());
        assign(id, "invalid").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("assignee"));
        assign(-1, "cs@example.com").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        assign(id, "cs@example.com").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
        change(id, "CLOSED").andExpect(status().isOk());
        assign(id, "cs@example.com").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
    }

    @Test
    void slaUsesWholeHoursAndOrdersTiesById() throws Exception {
        repository.deleteAll();
        LocalDateTime now = LocalDateTime.now().minusMinutes(30);
        ticket("OPEN", "URGENT", now.minusHours(4));
        ticket("RESOLVED", "URGENT", now.minusDays(2));
        ticket("CLOSED", "HIGH", now.minusDays(3));
        long a = ticket("OPEN", "LOW", now.minusHours(169));
        long b = ticket("IN_PROGRESS", "MEDIUM", now.minusHours(73));
        long c = ticket("OPEN", "HIGH", now.minusHours(26));
        mvc.perform(get("/api/tickets/sla-breaches")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(c))
                .andExpect(jsonPath("$[0].hoursOpen").value(26))
                .andExpect(jsonPath("$[0].slaHours").value(24))
                .andExpect(jsonPath("$[1].id").value(a))
                .andExpect(jsonPath("$[2].id").value(b));
    }

    @Test
    void statsIncludeEmptyGroups() throws Exception {
        repository.deleteAll();
        ticket("OPEN", "URGENT", LocalDateTime.now());
        mvc.perform(get("/api/tickets/stats")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"total":1,"byStatus":{"OPEN":1,"IN_PROGRESS":0,"RESOLVED":0,"CLOSED":0},
                         "byPriority":{"URGENT":1,"HIGH":0,"LOW":0,"MEDIUM":0}}
                        """, true));
    }
}
