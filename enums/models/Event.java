package enums.models;

import enums.EventCategory;
import java.io.Serializable;
import java.time.LocalDate;

public class Event implements Serializable {
    private static final long serialVersionUID = 1L;

    private String eventId;
    private String title;
    private EventCategory category;
    private LocalDate eventDate;
    private String venue;
    private int capacity;

    public Event(String eventId, String title, EventCategory category, LocalDate eventDate, String venue, int capacity) {
        this.eventId = eventId;
        this.title = title;
        this.category = category;
        this.eventDate = eventDate;
        this.venue = venue;
        this.capacity = capacity;
    }

    public String getEventId() { return eventId; }
    public String getTitle() { return title; }
    public EventCategory getCategory() { return category; }
    public LocalDate getEventDate() { return eventDate; }
    public String getVenue() { return venue; }
    public int getCapacity() { return capacity; }
}