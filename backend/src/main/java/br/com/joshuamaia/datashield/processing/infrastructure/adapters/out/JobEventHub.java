package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.ports.out.JobEvents;
import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** In-memory fan-out. The backend runs as a single instance, so no broker is needed. */
@Component
public class JobEventHub implements JobEvents {

    private final Map<UUID, List<Consumer<ProcessingJob>>> subscribers = new ConcurrentHashMap<>();
    private final Map<UUID, ProcessingJob> latest = new ConcurrentHashMap<>();

    @Override
    public void publish(ProcessingJob job) {
        if (job.status().terminal()) latest.remove(job.id());
        else latest.put(job.id(), job);
        subscribers.getOrDefault(job.id(), List.of()).forEach(subscriber -> subscriber.accept(job));
    }

    /** Live state, more recent than the one in the database while the job is running. */
    public ProcessingJob latest(ProcessingJob stored) {
        return stored.status().terminal() ? stored : latest.getOrDefault(stored.id(), stored);
    }

    public Runnable subscribe(UUID jobId, Consumer<ProcessingJob> subscriber) {
        subscribers.computeIfAbsent(jobId, id -> new CopyOnWriteArrayList<>()).add(subscriber);
        return () -> subscribers.computeIfPresent(jobId, (id, list) -> {
            list.remove(subscriber);
            return list.isEmpty() ? null : list;
        });
    }
}
