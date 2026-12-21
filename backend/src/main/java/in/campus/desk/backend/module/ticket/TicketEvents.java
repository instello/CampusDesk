package in.campus.desk.backend.module.ticket;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
class TicketEvents {
    record Changed(UUID campus) {}

    private final ConcurrentHashMap<UUID, Set<SseEmitter>> feeds = new ConcurrentHashMap<>();

    SseEmitter subscribe(UUID campus) throws IOException {
        // Finish before the Next.js proxy’s 30-second idle timeout and recheck access on reconnect.
        var emitter = new SseEmitter(25_000L);
        emitter.onCompletion(() -> remove(campus, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.send(SseEmitter.event().comment("connected").reconnectTime(1000));
        feeds.compute(campus, (id, current) -> {
            Set<SseEmitter> listeners = current == null ? ConcurrentHashMap.newKeySet() : current;
            listeners.add(emitter);
            return listeners;
        });
        return emitter;
    }

    @TransactionalEventListener
    void afterCommit(Changed change) {
        // Never stream ticket data. Every refresh goes through the authenticated read endpoints.
        for (var emitter : feeds.getOrDefault(change.campus(), Set.of())) {
            try {
                emitter.send(SseEmitter.event().data("refresh"));
            } catch (IOException | IllegalStateException disconnected) {
                remove(change.campus(), emitter);
            }
        }
    }

    private void remove(UUID campus, SseEmitter emitter) {
        feeds.computeIfPresent(campus, (id, listeners) -> {
            listeners.remove(emitter);
            return listeners.isEmpty() ? null : listeners;
        });
    }
}
