package com.industrialguard.service;

import java.util.ArrayList;
import java.util.List;

final class CsvFileParser {
    private CsvFileParser() {}

    static List<List<String>> parse(String input) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;

        for (int i = 0; i < input.length(); i++) {
            char current = input.charAt(i);
            if (quoted) {
                if (current == '"') {
                    if (i + 1 < input.length() && input.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                        closedQuote = true;
                    }
                } else {
                    field.append(current);
                }
            } else if (current == ',' ) {
                row.add(field.toString().trim());
                field.setLength(0);
                closedQuote = false;
            } else if (current == '\n' || current == '\r') {
                row.add(field.toString().trim());
                field.setLength(0);
                closedQuote = false;
                if (!isBlank(row)) rows.add(List.copyOf(row));
                row.clear();
                if (current == '\r' && i + 1 < input.length() && input.charAt(i + 1) == '\n') i++;
            } else if (current == '"' && field.toString().isBlank() && !closedQuote) {
                field.setLength(0);
                quoted = true;
            } else if (closedQuote && !Character.isWhitespace(current)) {
                throw new IllegalArgumentException("Unexpected character after a quoted CSV field");
            } else {
                field.append(current);
            }
        }

        if (quoted) throw new IllegalArgumentException("CSV contains an unterminated quoted field");
        if (!row.isEmpty() || !field.isEmpty()) {
            row.add(field.toString().trim());
            if (!isBlank(row)) rows.add(List.copyOf(row));
        }
        return rows;
    }

    private static boolean isBlank(List<String> row) {
        return row.stream().allMatch(String::isBlank);
    }
}
