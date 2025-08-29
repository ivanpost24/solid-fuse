package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.util.CaseInsensitiveString;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class CaseInsensitiveMultimap<T> {

    private final Map<CaseInsensitiveString, List<T>> data = new HashMap<>();

    public static <T> CaseInsensitiveMultimap<T> grouping(List<T> items, Function<? super T, String> grouper) {
        CaseInsensitiveMultimap<T> result = new CaseInsensitiveMultimap<>();
        items.forEach(item -> result.put(grouper.apply(item), item));
        return result;
    }

    public static <T> CaseInsensitiveMultimap<T> multiGrouping(List<T> items, Function<? super T, Collection<String>> grouper) {
        CaseInsensitiveMultimap<T> result = new CaseInsensitiveMultimap<>();
        items.forEach(item -> grouper.apply(item).forEach(label -> result.put(label, item)));
        return result;
    }

    public List<T> get(String attributeName) {
        return Collections.unmodifiableList(
                Objects.requireNonNullElse(data.get(new CaseInsensitiveString(attributeName)),
                        Collections.emptyList()));
    }

    public void put(String name, T value) {
        CaseInsensitiveString key = new CaseInsensitiveString(name);
        if (!data.containsKey(key)) {
            data.put(key, new ArrayList<>());
        }
        data.get(key).add(value);
    }

    public void putAll(String name, T[] values) {
        CaseInsensitiveString key = new CaseInsensitiveString(name);
        if (data.containsKey(key)) {
            data.get(key).addAll(Arrays.asList(values));
        } else {
            data.put(key, new ArrayList<>(Arrays.asList(values)));
        }
    }

    public void putAll(String name, Collection<T> values) {
        CaseInsensitiveString key = new CaseInsensitiveString(name);
        if (data.containsKey(key)) {
            data.get(key).addAll(values);
        } else {
            data.put(key, new ArrayList<>(values));
        }
    }

    public boolean containsKey(String name) {
        return data.containsKey(new CaseInsensitiveString(name));
    }

    public boolean isEmpty() {
        return data.isEmpty();
    }

    public Stream<Map.Entry<String, List<T>>> groupedEntries() {
        return data.entrySet().stream().map(
                entry -> Map.entry(entry.getKey().toString(), entry.getValue()));
    }

    public Stream<Map.Entry<String, T>> entries() {
        return groupedEntries()
                .flatMap(entry -> entry.getValue().stream()
                        .map(value -> Map.entry(entry.getKey(), value)));
    }

    public Set<Map.Entry<String, List<T>>> groupedEntrySet() {
        return groupedEntries().collect(Collectors.toUnmodifiableSet());
    }

    public Set<Map.Entry<String, T>> entrySet() {
        return entries().collect(Collectors.toUnmodifiableSet());
    }

    public Stream<T> values() {
        return data.values().stream().flatMap(Collection::stream);
    }

}
