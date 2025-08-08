package com.github.ivanpost24.solidfuse.util;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;

/**
 * A {@link PipedInputStream} which allows propagating an exception to its reader.
 */
public class ExceptionalPipedInputStream extends PipedInputStream {

    private volatile IOException exception;

    public ExceptionalPipedInputStream(PipedOutputStream src) throws IOException {
        super(src);
    }

    public ExceptionalPipedInputStream(PipedOutputStream src, int pipeSize) throws IOException {
        super(src, pipeSize);
    }

    public ExceptionalPipedInputStream() {
    }

    public ExceptionalPipedInputStream(int pipeSize) {
        super(pipeSize);
    }

    @Override
    public int read() throws IOException {
        checkException();
        return super.read();
    }

    @Override
    public int read(byte[] b) throws IOException {
        checkException();
        return super.read(b);
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        checkException();
        return super.read(b, off, len);
    }

    @Override
    public long skip(long n) throws IOException {
        checkException();
        return super.skip(n);
    }

    @Override
    public void reset() throws IOException {
        checkException();
        super.reset();
    }

    @Override
    public byte[] readAllBytes() throws IOException {
        checkException();
        return super.readAllBytes();
    }

    @Override
    public byte[] readNBytes(int len) throws IOException {
        checkException();
        return super.readNBytes(len);
    }

    @Override
    public int readNBytes(byte[] b, int off, int len) throws IOException {
        checkException();
        return super.readNBytes(b, off, len);
    }

    @Override
    public void skipNBytes(long n) throws IOException {
        checkException();
        super.skipNBytes(n);
    }

    @Override
    public long transferTo(OutputStream out) throws IOException {
        checkException();
        return super.transferTo(out);
    }

    public void markException(IOException e) {
        this.exception = e;
    }

    private void checkException() throws IOException {
        if (exception != null) {
            throw exception;
        }
    }

}
