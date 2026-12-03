package vn.rikkei.helpdesk.ai;

import java.util.List;

public record TriageResponse(String category, String priority, List<Suggestion> articles,
                             String replyDraft, boolean needsReview, String model) {
    public record Suggestion(long id, String title) {
    }
}
