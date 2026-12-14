package com.hiyedev.kompa.parser;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

/** Orden ya interpretada. Java puro, sin dependencias de Android, para poder testearla en la JVM. */
public final class Command {

    public enum Type { ADD_ITEMS, REMOVE_ITEMS, READ_LIST, CLEAR_LIST, CREATE_EVENT, MISSING_DATE, UNKNOWN }

    public final Type type;
    /** Productos para ADD_ITEMS / REMOVE_ITEMS. Nunca null. */
    public final List<String> items;
    /** Título del evento para CREATE_EVENT / MISSING_DATE. */
    public final String title;
    public final LocalDate date;
    /** null = evento de todo el día. */
    public final LocalTime time;
    public final String rawText;

    private Command(Type type, List<String> items, String title, LocalDate date, LocalTime time, String rawText) {
        this.type = type;
        this.items = items == null ? Collections.<String>emptyList() : Collections.unmodifiableList(items);
        this.title = title;
        this.date = date;
        this.time = time;
        this.rawText = rawText;
    }

    static Command simple(Type type, String raw) {
        return new Command(type, null, null, null, null, raw);
    }

    static Command items(Type type, List<String> items, String raw) {
        return new Command(type, items, null, null, null, raw);
    }

    static Command event(String title, LocalDate date, LocalTime time, String raw) {
        return new Command(Type.CREATE_EVENT, null, title, date, time, raw);
    }

    static Command missingDate(String title, String raw) {
        return new Command(Type.MISSING_DATE, null, title, null, null, raw);
    }

    @Override
    public String toString() {
        return type + " items=" + items + " title=" + title + " date=" + date + " time=" + time;
    }
}
