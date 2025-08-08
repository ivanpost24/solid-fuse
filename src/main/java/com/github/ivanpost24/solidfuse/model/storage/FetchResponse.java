package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;

import java.io.InputStream;

public sealed interface FetchResponse permits FetchResponse.Full, FetchResponse.Partial {

    InputStream data();
    SolidHttpMetadata metadata();

    record Full(InputStream data, SolidHttpMetadata metadata) implements FetchResponse {}

    record Partial(InputStream data, SolidHttpMetadata metadata, long offset, long length) implements FetchResponse {}

}
