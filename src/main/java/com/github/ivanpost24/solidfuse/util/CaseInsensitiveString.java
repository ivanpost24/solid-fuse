package com.github.ivanpost24.solidfuse.util;

import java.util.Objects;

/**
 * A record which provides case-insensitive {@link #equals(Object)} and {@link #hashCode()} operations for strings.
 * @param value underlying value
 */
public record CaseInsensitiveString(String value) {

    @SuppressWarnings("NullableProblems")
    @Override
    public String toString() {
        return value.toLowerCase();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        if (!(o instanceof CaseInsensitiveString(String otherValue))) return false;
        return this.value.equalsIgnoreCase(otherValue);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value.toLowerCase());
    }

}
