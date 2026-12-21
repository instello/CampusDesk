package in.campus.desk.backend.module.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class Tickets {
    private Tickets() {}

    public enum TicketStatus { OPEN, RESOLVED }
    public enum TicketView { ALL, MINE }
    public record SubmitTicket(
            @NotBlank @JsonDeserialize(using = Text.class) String subject,
            @NotBlank @JsonDeserialize(using = Text.class) String description) {}
    public record ResolveTicket(@NotBlank @JsonDeserialize(using = Text.class) String summary) {}
    public record SetUpvote(@NotNull @JsonDeserialize(using = Flag.class) Boolean upvoted) {}
    public record VoteState(long upvoteCount, boolean upvotedByCurrentUser) {}
    public record Resolver(String name, String role) {}
    public record Resolution(String summary, Resolver resolvedBy, Instant resolvedAt) {}
    public record TicketItem(UUID id, String reference, String subject, TicketStatus status, Instant updatedAt,
                             long upvoteCount, boolean upvotedByCurrentUser) {}
    @Schema(requiredProperties = {"items", "nextCursor"})
    public record TicketPage(List<TicketItem> items,
                             @Schema(types = {"string", "null"}) @Nullable String nextCursor) {}
    public record TicketDetail(UUID id, String reference, String subject, TicketStatus status, Instant updatedAt,
                               long upvoteCount, boolean upvotedByCurrentUser, String description,
                               @Nullable Resolution resolution) {}

    // Map wrong JSON types to missing fields so validation returns the usual field violations.
    static final class Text extends ValueDeserializer<String> {
        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) {
            if (parser.currentToken() == JsonToken.VALUE_STRING) return parser.getString();
            parser.skipChildren();
            return null;
        }
    }

    static final class Flag extends ValueDeserializer<Boolean> {
        @Override
        public Boolean deserialize(JsonParser parser, DeserializationContext context) {
            if (parser.currentToken() == JsonToken.VALUE_TRUE) return true;
            if (parser.currentToken() == JsonToken.VALUE_FALSE) return false;
            parser.skipChildren();
            return null;
        }
    }
}
