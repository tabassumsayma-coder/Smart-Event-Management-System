package enums.models;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Objects;

public class EventDate implements Serializable, Comparable<EventDate> {
    private static final long serialVersionUID = 1L;

    public static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE; // yyyy-MM-dd
    private final LocalDate date;

    public EventDate(LocalDate date) {
        this.date = Objects.requireNonNull(date, "date must not be null");
    }

    public static EventDate of(int year, int month, int dayOfMonth) {
        return new EventDate(LocalDate.of(year, month, dayOfMonth));
    }

    public static EventDate parse(String text) {
        return new EventDate(LocalDate.parse(text.trim(), FORMATTER));
    }

    public static EventDate fromDate(Date date) {
        return fromDate(date, ZoneId.systemDefault());
    }

    public static EventDate fromDate(Date date, ZoneId zoneId) {
        Objects.requireNonNull(date, "date must not be null");
        LocalDate localDate = Instant.ofEpochMilli(date.getTime())
                .atZone(zoneId)
                .toLocalDate();
        return new EventDate(localDate);
    }

    public LocalDate toLocalDate() {
        return date;
    }

    public Date toDate() {
        return toDate(ZoneId.systemDefault());
    }

    public Date toDate(ZoneId zoneId) {
        return Date.from(date.atStartOfDay(zoneId).toInstant());
    }

    @Override
    public int compareTo(EventDate other) {
        return this.date.compareTo(other.date);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof EventDate other)) return false;
        return date.equals(other.date);
    }

    @Override
    public int hashCode() {
        return date.hashCode();
    }

    @Override
    public String toString() {
        return date.format(FORMATTER);
    }
}
