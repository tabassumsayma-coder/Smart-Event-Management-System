package enums.models;

import java.io.Serializable;
import java.time.LocalDate;

public class Booking implements Serializable {
    private static final long serialVersionUID = 1L;

    private String bookingId;
    private String attendeeId;
    private String eventId;
    private int tickets;
    private LocalDate bookingDate;

    public Booking(String bookingId, String attendeeId, String eventId, int tickets, LocalDate bookingDate) {
        this.bookingId = bookingId;
        this.attendeeId = attendeeId;
        this.eventId = eventId;
        this.tickets = tickets;
        this.bookingDate = bookingDate;
    }

    public String getBookingId() { return bookingId; }
    public String getAttendeeId() { return attendeeId; }
    public String getEventId() { return eventId; }
    public int getTickets() { return tickets; }
    public LocalDate getBookingDate() { return bookingDate; }
}