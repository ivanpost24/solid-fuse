package com.github.ivanpost24.solidfuse.model.notifications;

import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

public class SolidNotification {

    public String getId() {
        return null;
    }

    public Set<URI> getTypes() {
        return Set.of();
    }

    public String getSummary() {
        return null;
    }

    public URI getTopic() {
        return null;
    }

    public Instant getPublicationDate() {
        return null;
    }

    public Set<URI> getTargets() {
        return Set.of();
    }

    public Optional<String> getLastKnownState() {
        return Optional.empty();
    }

}
