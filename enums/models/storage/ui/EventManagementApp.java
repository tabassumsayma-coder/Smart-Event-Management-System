package enums.models.storage.ui;

import enums.EventCategory;
import enums.models.Attendee;
import enums.models.Booking;
import enums.models.Event;
import enums.models.EventDate;
import enums.models.storage.DataStore;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EventManagementApp extends JFrame {
    private static final DateTimeFormatter FLEXIBLE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-M-d").withResolverStyle(ResolverStyle.STRICT);

    private List<Event> events;
    private List<Attendee> attendees;
    private List<Booking> bookings;

    private JTabbedPane tabs;

    private DefaultTableModel eventsModel;
    private DefaultTableModel attendeesModel;
    private DefaultTableModel bookingsModel;

    private TableRowSorter<DefaultTableModel> eventsSorter;
    private TableRowSorter<DefaultTableModel> attendeesSorter;
    private TableRowSorter<DefaultTableModel> bookingsSorter;

    public EventManagementApp() {
        setTitle("Event Management System");
        setSize(1080, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        events = new ArrayList<>(DataStore.loadEvents());
        attendees = new ArrayList<>(DataStore.loadAttendees());
        bookings = new ArrayList<>(DataStore.loadBookings());

        setJMenuBar(buildMenuBar());

        tabs = new JTabbedPane();
        tabs.addTab("Events", createEventsPanel());
        tabs.addTab("Attendees", createAttendeesPanel());
        tabs.addTab("Bookings", createBookingsPanel());

        add(tabs, BorderLayout.CENTER);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu navigateMenu = new JMenu("Navigate");

        JMenuItem eventsItem = new JMenuItem("Events");
        eventsItem.addActionListener(e -> tabs.setSelectedIndex(0));

        JMenuItem attendeesItem = new JMenuItem("Attendees");
        attendeesItem.addActionListener(e -> tabs.setSelectedIndex(1));

        JMenuItem bookingsItem = new JMenuItem("Bookings");
        bookingsItem.addActionListener(e -> tabs.setSelectedIndex(2));

        navigateMenu.add(eventsItem);
        navigateMenu.add(attendeesItem);
        navigateMenu.add(bookingsItem);

        menuBar.add(navigateMenu);
        return menuBar;
    }

    private JSpinner createDatePicker(LocalDate initialDate) {
        Date initial = new EventDate(initialDate).toDate();
        SpinnerDateModel model = new SpinnerDateModel(initial, null, null, Calendar.DAY_OF_MONTH);
        JSpinner spinner = new JSpinner(model);
        spinner.setEditor(new JSpinner.DateEditor(spinner, "yyyy-MM-dd"));
        return spinner;
    }

    private EventDate readDatePicker(JSpinner spinner) {
        return EventDate.fromDate((Date) spinner.getValue());
    }

    private void setDatePicker(JSpinner spinner, LocalDate date) {
        spinner.setValue(new EventDate(date).toDate());
    }

    private JPanel createEventsPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        eventsModel = new DefaultTableModel(
                new Object[]{"ID", "Title", "Category", "Date", "Venue", "Capacity", "Booked", "Remaining"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(eventsModel);
        eventsSorter = new TableRowSorter<>(eventsModel);
        table.setRowSorter(eventsSorter);

        JTextField searchField = new JTextField(20);
        JButton exportCsvBtn = new JButton("Export CSV");
        panel.add(buildTopBar("Search Events:", searchField, exportCsvBtn, "events.csv", eventsModel), BorderLayout.NORTH);

        JTextField idField = new JTextField(8);
        JTextField titleField = new JTextField(12);

        ButtonGroup categoryGroup = new ButtonGroup();
        Map<EventCategory, JRadioButton> categoryButtons = new HashMap<>();
        JPanel categoryPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        boolean first = true;
        for (EventCategory cat : EventCategory.values()) {
            JRadioButton btn = new JRadioButton(cat.name());
            categoryGroup.add(btn);
            categoryButtons.put(cat, btn);
            categoryPanel.add(btn);
            if (first) {
                btn.setSelected(true);
                first = false;
            }
        }

        JSpinner datePicker = createDatePicker(LocalDate.now());
        JTextField venueField = new JTextField(10);
        JTextField capacityField = new JTextField(6);

        JButton addBtn = new JButton("Add Event");
        JButton editBtn = new JButton("Edit Event");
        JButton updateDateBtn = new JButton("Update Date");
        JButton deleteBtn = new JButton("Delete Event");
        JButton clearBtn = new JButton("Clear");

        refreshEventsTable();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow >= 0 && modelRow < events.size()) {
                Event selected = events.get(modelRow);
                idField.setText(selected.getEventId());
                titleField.setText(selected.getTitle());
                setSelectedCategory(categoryButtons, selected.getCategory());
                setDatePicker(datePicker, selected.getEventDate());
                venueField.setText(selected.getVenue());
                capacityField.setText(String.valueOf(selected.getCapacity()));
            }
        });

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("ID:")); row1.add(idField);
        row1.add(new JLabel("Title:")); row1.add(titleField);
        row1.add(new JLabel("Category:")); row1.add(categoryPanel);
        row1.add(new JLabel("Date:")); row1.add(datePicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("Venue:")); row2.add(venueField);
        row2.add(new JLabel("Capacity:")); row2.add(capacityField);
        row2.add(addBtn);
        row2.add(editBtn);
        row2.add(updateDateBtn);
        row2.add(deleteBtn);
        row2.add(clearBtn);

        JPanel form = new JPanel(new GridLayout(2, 1, 4, 4));
        form.add(row1);
        form.add(row2);

        addBtn.addActionListener(e -> {
            try {
                String id = requireNonEmpty(idField.getText(), "Event ID");
                if (findEventIndexById(id) >= 0) {
                    showError("Duplicate Event ID: " + id);
                    return;
                }
                Event ev = buildEventFromInputs(id, titleField, categoryGroup, datePicker, venueField, capacityField);
                events.add(ev);
                DataStore.saveEvents(events);
                refreshAllTables();
                clearEventFields(idField, titleField, categoryButtons, datePicker, venueField, capacityField);
            } catch (Exception ex) {
                showError("Invalid event input: " + ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= events.size()) {
                showError("Select an event row to edit.");
                return;
            }
            try {
                String newId = requireNonEmpty(idField.getText(), "Event ID");
                int dupIndex = findEventIndexById(newId);
                if (dupIndex >= 0 && dupIndex != modelRow) {
                    showError("Another event already uses ID: " + newId);
                    return;
                }
                Event old = events.get(modelRow);
                Event updated = buildEventFromInputs(newId, titleField, categoryGroup, datePicker, venueField, capacityField);
                int booked = getBookedTicketsForEvent(old.getEventId());
                if (updated.getCapacity() < booked) {
                    showError("Capacity (" + updated.getCapacity() + ") cannot be less than already booked tickets (" + booked + ").");
                    return;
                }
                if (!old.getEventId().equals(newId)) {
                    for (int i = 0; i < bookings.size(); i++) {
                        Booking bk = bookings.get(i);
                        if (bk.getEventId().equals(old.getEventId())) {
                            bookings.set(i, new Booking(
                                    bk.getBookingId(), bk.getAttendeeId(), newId, bk.getTickets(), bk.getBookingDate()
                            ));
                        }
                    }
                    DataStore.saveBookings(bookings);
                }
                events.set(modelRow, updated);
                DataStore.saveEvents(events);
                refreshAllTables();
                selectModelRow(table, modelRow);
            } catch (Exception ex) {
                showError("Invalid event edit: " + ex.getMessage());
            }
        });

        updateDateBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= events.size()) {
                showError("Select an event row first.");
                return;
            }
            try {
                EventDate newDate = readDatePicker(datePicker);
                Event old = events.get(modelRow);
                Event updated = new Event(
                        old.getEventId(), old.getTitle(), old.getCategory(),
                        newDate.toLocalDate(), old.getVenue(), old.getCapacity()
                );
                events.set(modelRow, updated);
                DataStore.saveEvents(events);
                refreshAllTables();
                selectModelRow(table, modelRow);
            } catch (Exception ex) {
                showError("Invalid date: " + ex.getMessage());
            }
        });

        deleteBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= events.size()) {
                showError("Select an event row to delete.");
                return;
            }
            Event target = events.get(modelRow);
            if (hasBookingsForEvent(target.getEventId())) {
                showError("Cannot delete event \"" + target.getEventId() + "\" while bookings reference it. Delete those bookings first.");
                return;
            }
            int confirm = JOptionPane.showConfirmDialog(
                    this, "Delete event \"" + target.getTitle() + "\"?", "Confirm Delete", JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                events.remove(modelRow);
                DataStore.saveEvents(events);
                refreshAllTables();
                clearEventFields(idField, titleField, categoryButtons, datePicker, venueField, capacityField);
            }
        });

        clearBtn.addActionListener(e -> {
            table.clearSelection();
            clearEventFields(idField, titleField, categoryButtons, datePicker, venueField, capacityField);
        });

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private Event buildEventFromInputs(
            String id,
            JTextField titleField,
            ButtonGroup categoryGroup,
            JSpinner datePicker,
            JTextField venueField,
            JTextField capacityField
    ) {
        String title = requireNonEmpty(titleField.getText(), "Title");
        EventCategory category = getSelectedCategory(categoryGroup);
        EventDate eventDate = readDatePicker(datePicker);
        String venue = requireNonEmpty(venueField.getText(), "Venue");
        int capacity = Integer.parseInt(capacityField.getText().trim());
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than 0.");
        }
        return new Event(id, title, category, eventDate.toLocalDate(), venue, capacity);
    }

    private EventCategory getSelectedCategory(ButtonGroup group) {
        Enumeration<AbstractButton> elements = group.getElements();
        while (elements.hasMoreElements()) {
            AbstractButton btn = elements.nextElement();
            if (btn.isSelected()) {
                return EventCategory.valueOf(btn.getText());
            }
        }
        return EventCategory.values()[0];
    }

    private void setSelectedCategory(Map<EventCategory, JRadioButton> buttons, EventCategory category) {
        JRadioButton btn = buttons.get(category);
        if (btn != null) {
            btn.setSelected(true);
        }
    }

    private JPanel createAttendeesPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        attendeesModel = new DefaultTableModel(
                new Object[]{"ID", "Full Name", "Email", "Phone", "Registered"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(attendeesModel);
        attendeesSorter = new TableRowSorter<>(attendeesModel);
        table.setRowSorter(attendeesSorter);

        JTextField searchField = new JTextField(20);
        JButton exportCsvBtn = new JButton("Export CSV");
        panel.add(buildTopBar("Search Attendees:", searchField, exportCsvBtn, "attendees.csv", attendeesModel), BorderLayout.NORTH);

        JTextField idField = new JTextField(8);
        JTextField nameField = new JTextField(14);
        JTextField emailField = new JTextField(14);
        JTextField phoneField = new JTextField(11);
        JSpinner regDatePicker = createDatePicker(LocalDate.now());

        JButton addBtn = new JButton("Add Attendee");
        JButton editBtn = new JButton("Edit Attendee");
        JButton deleteBtn = new JButton("Delete Attendee");
        JButton clearBtn = new JButton("Clear");

        refreshAttendeesTable();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow >= 0 && modelRow < attendees.size()) {
                Attendee selected = attendees.get(modelRow);
                idField.setText(selected.getAttendeeId());
                nameField.setText(selected.getFullName());
                emailField.setText(selected.getEmail());
                phoneField.setText(selected.getPhone());
                setDatePicker(regDatePicker, selected.getRegistrationDate());
            }
        });

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("ID:")); row1.add(idField);
        row1.add(new JLabel("Name:")); row1.add(nameField);
        row1.add(new JLabel("Email:")); row1.add(emailField);
        row1.add(new JLabel("Phone:")); row1.add(phoneField);
        row1.add(new JLabel("Registered:")); row1.add(regDatePicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(addBtn);
        row2.add(editBtn);
        row2.add(deleteBtn);
        row2.add(clearBtn);

        JPanel form = new JPanel(new GridLayout(2, 1, 4, 4));
        form.add(row1);
        form.add(row2);

        addBtn.addActionListener(e -> {
            try {
                String id = requireNonEmpty(idField.getText(), "Attendee ID");
                if (findAttendeeIndexById(id) >= 0) {
                    showError("Duplicate Attendee ID: " + id);
                    return;
                }
                Attendee att = buildAttendeeFromInputs(id, nameField, emailField, phoneField, regDatePicker);
                attendees.add(att);
                DataStore.saveAttendees(attendees);
                refreshAttendeesTable();
                clearAttendeeFields(idField, nameField, emailField, phoneField, regDatePicker);
            } catch (Exception ex) {
                showError("Invalid attendee input: " + ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= attendees.size()) {
                showError("Select an attendee row to edit.");
                return;
            }
            try {
                String newId = requireNonEmpty(idField.getText(), "Attendee ID");
                int dupIndex = findAttendeeIndexById(newId);
                if (dupIndex >= 0 && dupIndex != modelRow) {
                    showError("Another attendee already uses ID: " + newId);
                    return;
                }
                Attendee old = attendees.get(modelRow);
                Attendee updated = buildAttendeeFromInputs(newId, nameField, emailField, phoneField, regDatePicker);
                if (!old.getAttendeeId().equals(newId)) {
                    for (int i = 0; i < bookings.size(); i++) {
                        Booking bk = bookings.get(i);
                        if (bk.getAttendeeId().equals(old.getAttendeeId())) {
                            bookings.set(i, new Booking(
                                    bk.getBookingId(), newId, bk.getEventId(), bk.getTickets(), bk.getBookingDate()
                            ));
                        }
                    }
                    DataStore.saveBookings(bookings);
                }
                attendees.set(modelRow, updated);
                DataStore.saveAttendees(attendees);
                refreshAllTables();
                selectModelRow(table, modelRow);
            } catch (Exception ex) {
                showError("Invalid attendee edit: " + ex.getMessage());
            }
        });

        deleteBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= attendees.size()) {
                showError("Select an attendee row to delete.");
                return;
            }
            Attendee target = attendees.get(modelRow);
            if (hasBookingsForAttendee(target.getAttendeeId())) {
                showError("Cannot delete attendee \"" + target.getAttendeeId() + "\" while bookings reference them.");
                return;
            }
            int confirm = JOptionPane.showConfirmDialog(
                    this, "Delete attendee \"" + target.getFullName() + "\"?", "Confirm Delete", JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                attendees.remove(modelRow);
                DataStore.saveAttendees(attendees);
                refreshAttendeesTable();
                clearAttendeeFields(idField, nameField, emailField, phoneField, regDatePicker);
            }
        });

        clearBtn.addActionListener(e -> {
            table.clearSelection();
            clearAttendeeFields(idField, nameField, emailField, phoneField, regDatePicker);
        });

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private Attendee buildAttendeeFromInputs(
            String id,
            JTextField nameField,
            JTextField emailField,
            JTextField phoneField,
            JSpinner regDatePicker
    ) {
        String name = requireNonEmpty(nameField.getText(), "Full Name");
        String email = requireNonEmpty(emailField.getText(), "Email");
        String phone = requireNonEmpty(phoneField.getText(), "Phone");
        EventDate regDate = readDatePicker(regDatePicker);
        return new Attendee(id, name, email, phone, regDate.toLocalDate());
    }

    private JPanel createBookingsPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        bookingsModel = new DefaultTableModel(
                new Object[]{"Booking ID", "Attendee ID", "Event ID", "Tickets", "Date"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(bookingsModel);
        bookingsSorter = new TableRowSorter<>(bookingsModel);
        table.setRowSorter(bookingsSorter);

        JTextField searchField = new JTextField(20);
        JButton exportCsvBtn = new JButton("Export CSV");
        panel.add(buildTopBar("Search Bookings:", searchField, exportCsvBtn, "bookings.csv", bookingsModel), BorderLayout.NORTH);

        JTextField bookingIdField = new JTextField(8);
        JTextField attendeeIdField = new JTextField(8);
        JTextField eventIdField = new JTextField(8);
        JTextField ticketsField = new JTextField(5);
        JSpinner datePicker = createDatePicker(LocalDate.now());

        JButton addBtn = new JButton("Create Booking");
        JButton editBtn = new JButton("Edit Booking");
        JButton deleteBtn = new JButton("Delete Booking");
        JButton clearBtn = new JButton("Clear");

        refreshBookingsTable();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow >= 0 && modelRow < bookings.size()) {
                Booking selected = bookings.get(modelRow);
                bookingIdField.setText(selected.getBookingId());
                attendeeIdField.setText(selected.getAttendeeId());
                eventIdField.setText(selected.getEventId());
                ticketsField.setText(String.valueOf(selected.getTickets()));
                setDatePicker(datePicker, selected.getBookingDate());
            }
        });

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Booking ID:")); row1.add(bookingIdField);
        row1.add(new JLabel("Attendee ID:")); row1.add(attendeeIdField);
        row1.add(new JLabel("Event ID:")); row1.add(eventIdField);
        row1.add(new JLabel("Tickets:")); row1.add(ticketsField);
        row1.add(new JLabel("Date:")); row1.add(datePicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(addBtn);
        row2.add(editBtn);
        row2.add(deleteBtn);
        row2.add(clearBtn);

        JPanel form = new JPanel(new GridLayout(2, 1, 4, 4));
        form.add(row1);
        form.add(row2);

        addBtn.addActionListener(e -> {
            try {
                String bookingId = requireNonEmpty(bookingIdField.getText(), "Booking ID");
                if (findBookingIndexById(bookingId) >= 0) {
                    showError("Duplicate Booking ID: " + bookingId);
                    return;
                }
                Booking bk = buildBookingFromInputs(bookingId, attendeeIdField, eventIdField, ticketsField, datePicker);
                validateBookingIntegrity(bk, -1);
                bookings.add(bk);
                DataStore.saveBookings(bookings);
                refreshAllTables();
                clearBookingFields(bookingIdField, attendeeIdField, eventIdField, ticketsField, datePicker);
            } catch (Exception ex) {
                showError("Invalid booking input: " + ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= bookings.size()) {
                showError("Select a booking row to edit.");
                return;
            }
            try {
                String newBookingId = requireNonEmpty(bookingIdField.getText(), "Booking ID");
                int dupIndex = findBookingIndexById(newBookingId);
                if (dupIndex >= 0 && dupIndex != modelRow) {
                    showError("Another booking already uses ID: " + newBookingId);
                    return;
                }
                Booking updated = buildBookingFromInputs(newBookingId, attendeeIdField, eventIdField, ticketsField, datePicker);
                validateBookingIntegrity(updated, modelRow);
                bookings.set(modelRow, updated);
                DataStore.saveBookings(bookings);
                refreshAllTables();
                selectModelRow(table, modelRow);
            } catch (Exception ex) {
                showError("Invalid booking edit: " + ex.getMessage());
            }
        });

        deleteBtn.addActionListener(e -> {
            int modelRow = toModelRow(table, table.getSelectedRow());
            if (modelRow < 0 || modelRow >= bookings.size()) {
                showError("Select a booking row to delete.");
                return;
            }
            Booking target = bookings.get(modelRow);
            int confirm = JOptionPane.showConfirmDialog(
                    this, "Delete booking \"" + target.getBookingId() + "\"?", "Confirm Delete", JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                bookings.remove(modelRow);
                DataStore.saveBookings(bookings);
                refreshAllTables();
                clearBookingFields(bookingIdField, attendeeIdField, eventIdField, ticketsField, datePicker);
            }
        });

        clearBtn.addActionListener(e -> {
            table.clearSelection();
            clearBookingFields(bookingIdField, attendeeIdField, eventIdField, ticketsField, datePicker);
        });

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private Booking buildBookingFromInputs(
            String bookingId,
            JTextField attendeeIdField,
            JTextField eventIdField,
            JTextField ticketsField,
            JSpinner datePicker
    ) {
        String attendeeId = requireNonEmpty(attendeeIdField.getText(), "Attendee ID");
        String eventId = requireNonEmpty(eventIdField.getText(), "Event ID");
        int tickets = Integer.parseInt(ticketsField.getText().trim());
        if (tickets <= 0) {
            throw new IllegalArgumentException("Tickets must be greater than 0.");
        }
        EventDate bookingDate = readDatePicker(datePicker);
        return new Booking(bookingId, attendeeId, eventId, tickets, bookingDate.toLocalDate());
    }

    private void validateBookingIntegrity(Booking bk, int excludeBookingIndex) {
        if (findAttendeeIndexById(bk.getAttendeeId()) < 0) {
            throw new IllegalArgumentException("Attendee ID does not exist: " + bk.getAttendeeId());
        }
        int eventIndex = findEventIndexById(bk.getEventId());
        if (eventIndex < 0) {
            throw new IllegalArgumentException("Event ID does not exist: " + bk.getEventId());
        }
        Event ev = events.get(eventIndex);
        int alreadyBooked = 0;
        for (int i = 0; i < bookings.size(); i++) {
            if (i == excludeBookingIndex) continue;
            Booking existing = bookings.get(i);
            if (existing.getEventId().equals(bk.getEventId())) {
                alreadyBooked += existing.getTickets();
            }
        }
        int remaining = ev.getCapacity() - alreadyBooked;
        if (bk.getTickets() > remaining) {
            throw new IllegalArgumentException(
                    "Overbooking! Event \"" + ev.getEventId() + "\" only has " + remaining + " seats remaining."
            );
        }
    }

    private JPanel buildTopBar(
            String labelText,
            JTextField searchField,
            JButton exportBtn,
            String defaultFileName,
            DefaultTableModel model
    ) {
        JPanel top = new JPanel(new BorderLayout(8, 8));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        left.add(new JLabel(labelText));
        left.add(searchField);
        top.add(left, BorderLayout.WEST);
        top.add(exportBtn, BorderLayout.EAST);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void applyFilter() {
                String text = searchField.getText().trim();
                TableRowSorter<?> sorter = (model == eventsModel)
                        ? eventsSorter
                        : (model == attendeesModel) ? attendeesSorter : bookingsSorter;
                if (sorter == null) return;
                if (text.isEmpty()) {
                    sorter.setRowFilter(null);
                } else {
                    sorter.setRowFilter(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text)));
                }
            }

            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        exportBtn.addActionListener(e -> exportModelToCsv(model, defaultFileName));
        return top;
    }

    private void exportModelToCsv(DefaultTableModel model, String defaultName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(defaultName));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File target = chooser.getSelectedFile();
        try (PrintWriter out = new PrintWriter(new FileWriter(target, StandardCharsets.UTF_8))) {
            int cols = model.getColumnCount();
            for (int c = 0; c < cols; c++) {
                if (c > 0) out.print(",");
                out.print(escapeCsv(String.valueOf(model.getColumnName(c))));
            }
            out.println();

            for (int r = 0; r < model.getRowCount(); r++) {
                for (int c = 0; c < cols; c++) {
                    if (c > 0) out.print(",");
                    Object val = model.getValueAt(r, c);
                    out.print(escapeCsv(val == null ? "" : String.valueOf(val)));
                }
                out.println();
            }
            JOptionPane.showMessageDialog(this, "Exported to " + target.getAbsolutePath());
        } catch (Exception ex) {
            showError("CSV export failed: " + ex.getMessage());
        }
    }

    private String escapeCsv(String raw) {
        String escaped = raw.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private void refreshAllTables() {
        refreshEventsTable();
        refreshAttendeesTable();
        refreshBookingsTable();
    }

    private void refreshEventsTable() {
        if (eventsModel == null) return;
        Map<String, Integer> bookedByEvent = new HashMap<>();
        for (Booking bk : bookings) {
            bookedByEvent.merge(bk.getEventId(), bk.getTickets(), Integer::sum);
        }
        eventsModel.setRowCount(0);
        for (Event ev : events) {
            int booked = bookedByEvent.getOrDefault(ev.getEventId(), 0);
            int remaining = Math.max(0, ev.getCapacity() - booked);
            eventsModel.addRow(new Object[]{
                    ev.getEventId(), ev.getTitle(), ev.getCategory(),
                    ev.getEventDate(), ev.getVenue(), ev.getCapacity(), booked, remaining
            });
        }
    }

    private void refreshAttendeesTable() {
        if (attendeesModel == null) return;
        attendeesModel.setRowCount(0);
        for (Attendee att : attendees) {
            attendeesModel.addRow(new Object[]{
                    att.getAttendeeId(), att.getFullName(), att.getEmail(),
                    att.getPhone(), att.getRegistrationDate()
            });
        }
    }

    private void refreshBookingsTable() {
        if (bookingsModel == null) return;
        bookingsModel.setRowCount(0);
        for (Booking bk : bookings) {
            bookingsModel.addRow(new Object[]{
                    bk.getBookingId(), bk.getAttendeeId(), bk.getEventId(),
                    bk.getTickets(), bk.getBookingDate()
            });
        }
    }

    private int findEventIndexById(String id) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).getEventId().equalsIgnoreCase(id)) return i;
        }
        return -1;
    }

    private int findAttendeeIndexById(String id) {
        for (int i = 0; i < attendees.size(); i++) {
            if (attendees.get(i).getAttendeeId().equalsIgnoreCase(id)) return i;
        }
        return -1;
    }

    private int findBookingIndexById(String id) {
        for (int i = 0; i < bookings.size(); i++) {
            if (bookings.get(i).getBookingId().equalsIgnoreCase(id)) return i;
        }
        return -1;
    }

    private int getBookedTicketsForEvent(String eventId) {
        int total = 0;
        for (Booking bk : bookings) {
            if (bk.getEventId().equalsIgnoreCase(eventId)) total += bk.getTickets();
        }
        return total;
    }

    private boolean hasBookingsForEvent(String eventId) {
        for (Booking bk : bookings) {
            if (bk.getEventId().equalsIgnoreCase(eventId)) return true;
        }
        return false;
    }

    private boolean hasBookingsForAttendee(String attendeeId) {
        for (Booking bk : bookings) {
            if (bk.getAttendeeId().equalsIgnoreCase(attendeeId)) return true;
        }
        return false;
    }

    private int toModelRow(JTable table, int viewRow) {
        if (viewRow < 0) return -1;
        return table.convertRowIndexToModel(viewRow);
    }

    private void selectModelRow(JTable table, int modelRow) {
        if (modelRow < 0 || modelRow >= table.getRowCount()) return;
        int viewRow = table.convertRowIndexToView(modelRow);
        if (viewRow >= 0) {
            table.setRowSelectionInterval(viewRow, viewRow);
        }
    }

    private String requireNonEmpty(String raw, String fieldName) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return trimmed;
    }

    private LocalDate parseFlexibleDate(String raw) {
        LocalDate parsed = LocalDate.parse(requireNonEmpty(raw, "Date").trim(), FLEXIBLE_DATE_FORMAT);
        return new EventDate(parsed).toLocalDate();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Validation / Error", JOptionPane.ERROR_MESSAGE);
    }

    private void clearEventFields(
            JTextField idField, JTextField titleField, Map<EventCategory, JRadioButton> categoryButtons,
            JSpinner datePicker, JTextField venueField, JTextField capacityField
    ) {
        idField.setText("");
        titleField.setText("");
        if (EventCategory.values().length > 0) {
            setSelectedCategory(categoryButtons, EventCategory.values()[0]);
        }
        setDatePicker(datePicker, LocalDate.now());
        venueField.setText("");
        capacityField.setText("");
    }

    private void clearAttendeeFields(
            JTextField idField, JTextField nameField, JTextField emailField,
            JTextField phoneField, JSpinner regDatePicker
    ) {
        idField.setText("");
        nameField.setText("");
        emailField.setText("");
        phoneField.setText("");
        setDatePicker(regDatePicker, LocalDate.now());
    }

    private void clearBookingFields(
            JTextField bookingIdField, JTextField attendeeIdField, JTextField eventIdField,
            JTextField ticketsField, JSpinner datePicker
    ) {
        bookingIdField.setText("");
        attendeeIdField.setText("");
        eventIdField.setText("");
        ticketsField.setText("");
        setDatePicker(datePicker, LocalDate.now());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new EventManagementApp().setVisible(true));
    }
}