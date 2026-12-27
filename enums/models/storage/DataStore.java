package enums.models.storage;

import enums.models.Attendee;
import enums.models.Booking;
import enums.models.Event;
import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class DataStore {
    private static final String EVENTS_FILE = "events.dat";
    private static final String ATTENDEES_FILE = "attendees.dat";
    private static final String BOOKINGS_FILE = "bookings.dat";

    public static void saveEvents(List<Event> events) {
        saveList(EVENTS_FILE, events);
    }

    public static List<Event> loadEvents() {
        return loadList(EVENTS_FILE);
    }

    public static void saveAttendees(List<Attendee> attendees) {
        saveList(ATTENDEES_FILE, attendees);
    }

    public static List<Attendee> loadAttendees() {
        return loadList(ATTENDEES_FILE);
    }

    public static void saveBookings(List<Booking> bookings) {
        saveList(BOOKINGS_FILE, bookings);
    }

    public static List<Booking> loadBookings() {
        return loadList(BOOKINGS_FILE);
    }

    private static <T> void saveList(String filename, List<T> list) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filename))) {
            oos.writeObject(new ArrayList<>(list));
        } catch (IOException e) {
            System.err.println("Error saving " + filename + ": " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> loadList(String filename) {
        File file = new File(filename);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            return (List<T>) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Error loading " + filename + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }
}