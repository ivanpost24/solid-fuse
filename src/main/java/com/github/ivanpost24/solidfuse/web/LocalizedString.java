package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.LocalizedStringParseException;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.Locale;
import java.util.Objects;

public final class LocalizedString {

    private final String value;
    private final Locale locale;
    private final Charset charset;

    public LocalizedString(String value, Locale locale, Charset charset) {
        this.value = value;
        this.locale = locale;
        this.charset = charset;
    }

    public static LocalizedString withDefault(String value) {
        return new LocalizedString(URLDecoder.decode(value, StandardCharsets.UTF_8),
                Locale.getDefault(), StandardCharsets.UTF_8);
    }

    public static LocalizedString parse(String extensionValue) throws LocalizedStringParseException {
        final String[] parts = extensionValue.trim().split("'", 3);
        if (parts.length != 3) {
            throw new LocalizedStringParseException("Localized string " + extensionValue + " is invalid");
        }
        final Charset charset;
        try {
            charset = Charset.forName(parts[0]);
        } catch (IllegalCharsetNameException | UnsupportedCharsetException e) {
            throw new LocalizedStringParseException("A problem occured while parsing the charset " + parts[0]);
        }
        final Locale locale;
        if (parts[1].isEmpty()) {
            locale = Locale.getDefault();
        } else {
            locale = Locale.forLanguageTag(parts[1]);
        }
        return new LocalizedString(URLDecoder.decode(parts[2], charset), locale, charset);
    }

    public boolean hasDefaultLocalization() {
        return locale.equals(Locale.getDefault()) && charset.equals(StandardCharsets.UTF_8);
    }

    public String getValue() {
        return value;
    }

    public Locale getLocale() {
        return locale;
    }

    public Charset getCharset() {
        return charset;
    }

    public LocalizedString withString(String value) {
        return new LocalizedString(value, locale, charset);
    }

    @Override
    public String toString() {
        return value;
    }

    public String toExtensionString() {
        return String.format("%s'%s'%s", charset, locale, URLEncoder.encode(value, charset));
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof LocalizedString that)) return false;
        return Objects.equals(value, that.value) && Objects.equals(locale, that.locale) && Objects.equals(charset, that.charset);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, locale, charset);
    }
}
