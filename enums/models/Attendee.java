package enums.models;

import java.io.Serializable;
import java.time.LocalDate;

public class Attendee implements Serializable {
    private static final long serialVersionUID = 1L;

    private String attendeeId;
    private String fullName;
    private String email;
    private String phone;
    private LocalDate registrationDate;

    public Attendee(String attendeeId, String fullName, String email, String phone, LocalDate registrationDate) {
        this.attendeeId = attendeeId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.registrationDate = registrationDate;
    }

    public String getAttendeeId() { return attendeeId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public LocalDate getRegistrationDate() { return registrationDate; }
}