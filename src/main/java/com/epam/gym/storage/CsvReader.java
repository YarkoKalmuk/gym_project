package com.epam.gym.storage;

import java.io.IOException;
import java.io.PushbackReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

final class CsvReader implements AutoCloseable {
    private final PushbackReader reader;

    CsvReader(Reader reader) {
        this.reader = new PushbackReader(reader, 1);
    }

    List<String> readRecord() throws IOException {
        var fields = new ArrayList<String>();
        var field = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;
        boolean started = false;
        int value;
        while ((value = reader.read()) != -1) {
            started = true;
            char ch = (char) value;
            if (quoted) {
                if (ch == '"') {
                    int next = reader.read();
                    if (next == '"') field.append('"');
                    else {
                        quoted = false;
                        closedQuote = true;
                        if (next != -1) reader.unread(next);
                    }
                } else field.append(ch);
            } else if (ch == ',' || ch == '\n' || ch == '\r') {
                fields.add(field.toString());
                field.setLength(0);
                closedQuote = false;
                if (ch != ',') {
                    if (ch == '\r') {
                        int next = reader.read();
                        if (next != '\n' && next != -1) reader.unread(next);
                    }
                    return fields;
                }
            } else if (ch == '"' && field.isEmpty() && !closedQuote) {
                quoted = true;
            } else {
                if (closedQuote || ch == '"') throw new IOException("Invalid CSV quoting");
                field.append(ch);
            }
        }
        if (quoted) throw new IOException("Unclosed CSV quote");
        if (!started) return null;
        fields.add(field.toString());
        return fields;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}
