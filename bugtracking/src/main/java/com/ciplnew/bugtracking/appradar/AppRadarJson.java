package com.ciplnew.bugtracking.appradar;

import java.util.Collection;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** Minimal JSON writer for AppRadar ingest payloads. */
final class AppRadarJson {
  private AppRadarJson() {}

  static String stringify(final @Nullable Object value) {
    final StringBuilder out = new StringBuilder();
    write(out, value);
    return out.toString();
  }

  @SuppressWarnings("unchecked")
  private static void write(final StringBuilder out, final @Nullable Object value) {
    if (value == null) {
      out.append("null");
      return;
    }
    if (value instanceof String) {
      writeString(out, (String) value);
      return;
    }
    if (value instanceof Number || value instanceof Boolean) {
      out.append(value);
      return;
    }
    if (value instanceof Map) {
      out.append('{');
      boolean first = true;
      for (final Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
        if (entry.getKey() == null || entry.getValue() == null) {
          continue;
        }
        if (!first) {
          out.append(',');
        }
        first = false;
        writeString(out, String.valueOf(entry.getKey()));
        out.append(':');
        write(out, entry.getValue());
      }
      out.append('}');
      return;
    }
    if (value instanceof Collection) {
      out.append('[');
      boolean first = true;
      for (final Object item : (Collection<Object>) value) {
        if (!first) {
          out.append(',');
        }
        first = false;
        write(out, item);
      }
      out.append(']');
      return;
    }
    if (value.getClass().isArray()) {
      out.append('[');
      final int length = java.lang.reflect.Array.getLength(value);
      for (int i = 0; i < length; i++) {
        if (i > 0) {
          out.append(',');
        }
        write(out, java.lang.reflect.Array.get(value, i));
      }
      out.append(']');
      return;
    }
    writeString(out, String.valueOf(value));
  }

  private static void writeString(final StringBuilder out, final String value) {
    out.append('"');
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      switch (c) {
        case '"':
          out.append("\\\"");
          break;
        case '\\':
          out.append("\\\\");
          break;
        case '\b':
          out.append("\\b");
          break;
        case '\f':
          out.append("\\f");
          break;
        case '\n':
          out.append("\\n");
          break;
        case '\r':
          out.append("\\r");
          break;
        case '\t':
          out.append("\\t");
          break;
        default:
          if (c < 0x20) {
            out.append(String.format("\\u%04x", (int) c));
          } else {
            out.append(c);
          }
      }
    }
    out.append('"');
  }
}
