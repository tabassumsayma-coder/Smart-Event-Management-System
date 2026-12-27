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
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

public class EventManagementApp extends JFrame {
    private List<Event> events = new ArrayList<>(DataStore.loadEvents());
    private List<Attendee> attendees = new ArrayList<>(DataStore.loadAttendees());
    private List<Booking> bookings = new ArrayList<>(DataStore.loadBookings());

    private JTabbedPane tabs = new JTabbedPane();
    private DefaultTableModel eventsModel, attendeesModel, bookingsModel;
    private TableRowSorter<DefaultTableModel> eventsSorter, attendeesSorter, bookingsSorter;

    public EventManagementApp() {
        setTitle("Event Management System");
        setSize(1080, 650);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setJMenuBar(buildMenuBar());

        tabs.addTab("Events", createEventsPanel());
        tabs.addTab("Attendees", createAttendeesPanel());
        tabs.addTab("Bookings", createBookingsPanel());
        add(tabs);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu nav = new JMenu("Navigate");

        JMenuItem ev = new JMenuItem("Events");
        ev.addActionListener(e -> tabs.setSelectedIndex(0));
        JMenuItem att = new JMenuItem("Attendees");
        att.addActionListener(e -> tabs.setSelectedIndex(1));
        JMenuItem bk = new JMenuItem("Bookings");
        bk.addActionListener(e -> tabs.setSelectedIndex(2));

        nav.add(ev);
        nav.add(att);
        nav.add(bk);
        bar.add(nav);
        return bar;
    }

    private JSpinner makeDatePicker(LocalDate date) {
        Date d = new EventDate(date).toDate();
        JSpinner sp = new JSpinner(new SpinnerDateModel(d, null, null, Calendar.DAY_OF_MONTH));
        sp.setEditor(new JSpinner.DateEditor(sp, "yyyy-MM-dd"));
        return sp;
    }

    private LocalDate getDate(JSpinner sp) {
        return EventDate.fromDate((Date) sp.getValue()).toLocalDate();
    }

    private void setDate(JSpinner sp, LocalDate date) {
        sp.setValue(new EventDate(date).toDate());
    }

    private DefaultTableModel makeModel(String[] cols) {
        return new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
    }

    private JPanel createEventsPanel() {
        eventsModel = makeModel(new String[]{"ID", "Title", "Category", "Date", "Venue", "Capacity", "Booked", "Remaining"});
        JTable table = new JTable(eventsModel);
        eventsSorter = new TableRowSorter<>(eventsModel);
        table.setRowSorter(eventsSorter);

        JTextField idField = new JTextField(8);
        JTextField titleField = new JTextField(12);
        JTextField venueField = new JTextField(10);
        JTextField capField = new JTextField(6);
        JSpinner datePicker = makeDatePicker(LocalDate.now());

        ButtonGroup group = new ButtonGroup();
        Map<EventCategory, JRadioButton> catButtons = new HashMap<>();
        JPanel catPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (EventCategory c : EventCategory.values()) {
            JRadioButton btn = new JRadioButton(c.name());
            group.add(btn);
            catButtons.put(c, btn);
            catPanel.add(btn);
        }
        if (EventCategory.values().length > 0) {
            catButtons.get(EventCategory.values()[0]).setSelected(true);
        }

        JButton addBtn = new JButton("Add Event");
        JButton editBtn = new JButton("Edit Event");
        JButton delBtn = new JButton("Delete Event");
        JButton clearBtn = new JButton("Clear");

        refreshEvents();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = selectedModelRow(table);
            if (r < 0 || r >= events.size()) return;
            Event ev = events.get(r);
            idField.setText(ev.getEventId());
            titleField.setText(ev.getTitle());
            venueField.setText(ev.getVenue());
            capField.setText(String.valueOf(ev.getCapacity()));
            setDate(datePicker, ev.getEventDate());
            JRadioButton b = catButtons.get(ev.getCategory());
            if (b != null) b.setSelected(true);
        });

        addBtn.addActionListener(e -> {
            try {
                String id = required(idField.getText(), "Event ID");
                if (findEvent(id) >= 0) {
                    showError("Duplicate Event ID: " + id);
                    return;
                }
                Event ev = readEvent(id, titleField, group, datePicker, venueField, capField);
                events.add(ev);
                DataStore.saveEvents(events);
                refreshAll();
                clearEventInputs(table, idField, titleField, venueField, capField, datePicker, catButtons);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= events.size()) {
                showError("Select an event row first.");
                return;
            }
            try {
                String newId = required(idField.getText(), "Event ID");
                int dup = findEvent(newId);
                if (dup >= 0 && dup != r) {
                    showError("Another event already uses ID: " + newId);
                    return;
                }
                Event old = events.get(r);
                Event upd = readEvent(newId, titleField, group, datePicker, venueField, capField);
                int booked = bookedTickets(old.getEventId());
                if (upd.getCapacity() < booked) {
                    showError("Capacity cannot be less than booked tickets (" + booked + ").");
                    return;
                }
                if (!old.getEventId().equals(newId)) {
                    updateBookingEventIds(old.getEventId(), newId);
                }
                events.set(r, upd);
                DataStore.saveEvents(events);
                refreshAll();
                selectRow(table, r);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        delBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= events.size()) {
                showError("Select an event row first.");
                return;
            }
            Event ev = events.get(r);
            if (eventHasBookings(ev.getEventId())) {
                showError("Delete bookings for this event first.");
                return;
            }
            if (confirm("Delete event \"" + ev.getTitle() + "\"?")) {
                events.remove(r);
                DataStore.saveEvents(events);
                refreshAll();
                clearEventInputs(table, idField, titleField, venueField, capField, datePicker, catButtons);
            }
        });

        clearBtn.addActionListener(e -> clearEventInputs(table, idField, titleField, venueField, capField, datePicker, catButtons));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("ID:")); row1.add(idField);
        row1.add(new JLabel("Title:")); row1.add(titleField);
        row1.add(new JLabel("Category:")); row1.add(catPanel);
        row1.add(new JLabel("Date:")); row1.add(datePicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("Venue:")); row2.add(venueField);
        row2.add(new JLabel("Capacity:")); row2.add(capField);
        row2.add(addBtn); row2.add(editBtn); row2.add(delBtn); row2.add(clearBtn);

        return buildTabPanel(table, eventsModel, eventsSorter, "Search Events:", "events.csv", row1, row2);
    }

    private Event readEvent(String id, JTextField title, ButtonGroup group, JSpinner date, JTextField venue, JTextField cap) {
        int capacity = Integer.parseInt(cap.getText().trim());
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be > 0.");
        EventCategory selected = EventCategory.values()[0];
        Enumeration<AbstractButton> btns = group.getElements();
        while (btns.hasMoreElements()) {
            AbstractButton b = btns.nextElement();
            if (b.isSelected()) {
                selected = EventCategory.valueOf(b.getText());
                break;
            }
        }
        return new Event(id, required(title.getText(), "Title"), selected, getDate(date), required(venue.getText(), "Venue"), capacity);
    }

    private void clearEventInputs(
            JTable table, JTextField id, JTextField title, JTextField venue, JTextField cap,
            JSpinner date, Map<EventCategory, JRadioButton> catButtons
    ) {
        table.clearSelection();
        id.setText(""); title.setText(""); venue.setText(""); cap.setText("");
        setDate(date, LocalDate.now());
        if (EventCategory.values().length > 0) catButtons.get(EventCategory.values()[0]).setSelected(true);
    }

    private JPanel createAttendeesPanel() {
        attendeesModel = makeModel(new String[]{"ID", "Full Name", "Email", "Phone", "Registered"});
        JTable table = new JTable(attendeesModel);
        attendeesSorter = new TableRowSorter<>(attendeesModel);
        table.setRowSorter(attendeesSorter);

        JTextField idField = new JTextField(8);
        JTextField nameField = new JTextField(14);
        JTextField emailField = new JTextField(14);
        JTextField phoneField = new JTextField(11);
        JSpinner regPicker = makeDatePicker(LocalDate.now());

        JButton addBtn = new JButton("Add Attendee");
        JButton editBtn = new JButton("Edit Attendee");
        JButton delBtn = new JButton("Delete Attendee");
        JButton clearBtn = new JButton("Clear");

        refreshAttendees();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = selectedModelRow(table);
            if (r < 0 || r >= attendees.size()) return;
            Attendee a = attendees.get(r);
            idField.setText(a.getAttendeeId());
            nameField.setText(a.getFullName());
            emailField.setText(a.getEmail());
            phoneField.setText(a.getPhone());
            setDate(regPicker, a.getRegistrationDate());
        });

        addBtn.addActionListener(e -> {
            try {
                String id = required(idField.getText(), "Attendee ID");
                if (findAttendee(id) >= 0) {
                    showError("Duplicate Attendee ID: " + id);
                    return;
                }
                Attendee a = new Attendee(id, required(nameField.getText(), "Name"), required(emailField.getText(), "Email"),
                        required(phoneField.getText(), "Phone"), getDate(regPicker));
                attendees.add(a);
                DataStore.saveAttendees(attendees);
                refreshAttendees();
                clearAttendeeInputs(table, idField, nameField, emailField, phoneField, regPicker);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= attendees.size()) {
                showError("Select an attendee row first.");
                return;
            }
            try {
                String newId = required(idField.getText(), "Attendee ID");
                int dup = findAttendee(newId);
                if (dup >= 0 && dup != r) {
                    showError("Another attendee already uses ID: " + newId);
                    return;
                }
                Attendee old = attendees.get(r);
                if (!old.getAttendeeId().equals(newId)) {
                    updateBookingAttendeeIds(old.getAttendeeId(), newId);
                }
                Attendee upd = new Attendee(newId, required(nameField.getText(), "Name"), required(emailField.getText(), "Email"),
                        required(phoneField.getText(), "Phone"), getDate(regPicker));
                attendees.set(r, upd);
                DataStore.saveAttendees(attendees);
                refreshAll();
                selectRow(table, r);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        delBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= attendees.size()) {
                showError("Select an attendee row first.");
                return;
            }
            Attendee a = attendees.get(r);
            if (attendeeHasBookings(a.getAttendeeId())) {
                showError("Delete bookings for this attendee first.");
                return;
            }
            if (confirm("Delete attendee \"" + a.getFullName() + "\"?")) {
                attendees.remove(r);
                DataStore.saveAttendees(attendees);
                refreshAttendees();
                clearAttendeeInputs(table, idField, nameField, emailField, phoneField, regPicker);
            }
        });

        clearBtn.addActionListener(e -> clearAttendeeInputs(table, idField, nameField, emailField, phoneField, regPicker));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("ID:")); row1.add(idField);
        row1.add(new JLabel("Name:")); row1.add(nameField);
        row1.add(new JLabel("Email:")); row1.add(emailField);
        row1.add(new JLabel("Phone:")); row1.add(phoneField);
        row1.add(new JLabel("Registered:")); row1.add(regPicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(addBtn); row2.add(editBtn); row2.add(delBtn); row2.add(clearBtn);

        return buildTabPanel(table, attendeesModel, attendeesSorter, "Search Attendees:", "attendees.csv", row1, row2);
    }

    private void clearAttendeeInputs(JTable table, JTextField id, JTextField name, JTextField email, JTextField phone, JSpinner reg) {
        table.clearSelection();
        id.setText(""); name.setText(""); email.setText(""); phone.setText("");
        setDate(reg, LocalDate.now());
    }

    private JPanel createBookingsPanel() {
        bookingsModel = makeModel(new String[]{"Booking ID", "Attendee ID", "Event ID", "Tickets", "Date"});
        JTable table = new JTable(bookingsModel);
        bookingsSorter = new TableRowSorter<>(bookingsModel);
        table.setRowSorter(bookingsSorter);

        JTextField bkIdField = new JTextField(8);
        JTextField attIdField = new JTextField(8);
        JTextField evIdField = new JTextField(8);
        JTextField tixField = new JTextField(5);
        JSpinner datePicker = makeDatePicker(LocalDate.now());

        JButton addBtn = new JButton("Create Booking");
        JButton editBtn = new JButton("Edit Booking");
        JButton delBtn = new JButton("Delete Booking");
        JButton clearBtn = new JButton("Clear");

        refreshBookings();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = selectedModelRow(table);
            if (r < 0 || r >= bookings.size()) return;
            Booking b = bookings.get(r);
            bkIdField.setText(b.getBookingId());
            attIdField.setText(b.getAttendeeId());
            evIdField.setText(b.getEventId());
            tixField.setText(String.valueOf(b.getTickets()));
            setDate(datePicker, b.getBookingDate());
        });

        addBtn.addActionListener(e -> {
            try {
                String id = required(bkIdField.getText(), "Booking ID");
                if (findBooking(id) >= 0) {
                    showError("Duplicate Booking ID: " + id);
                    return;
                }
                Booking bk = readBooking(id, attIdField, evIdField, tixField, datePicker);
                validateBooking(bk, -1);
                bookings.add(bk);
                DataStore.saveBookings(bookings);
                refreshAll();
                clearBookingInputs(table, bkIdField, attIdField, evIdField, tixField, datePicker);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        editBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= bookings.size()) {
                showError("Select a booking row first.");
                return;
            }
            try {
                String id = required(bkIdField.getText(), "Booking ID");
                int dup = findBooking(id);
                if (dup >= 0 && dup != r) {
                    showError("Another booking already uses ID: " + id);
                    return;
                }
                Booking bk = readBooking(id, attIdField, evIdField, tixField, datePicker);
                validateBooking(bk, r);
                bookings.set(r, bk);
                DataStore.saveBookings(bookings);
                refreshAll();
                selectRow(table, r);
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        delBtn.addActionListener(e -> {
            int r = selectedModelRow(table);
            if (r < 0 || r >= bookings.size()) {
                showError("Select a booking row first.");
                return;
            }
            Booking b = bookings.get(r);
            if (confirm("Delete booking \"" + b.getBookingId() + "\"?")) {
                bookings.remove(r);
                DataStore.saveBookings(bookings);
                refreshAll();
                clearBookingInputs(table, bkIdField, attIdField, evIdField, tixField, datePicker);
            }
        });

        clearBtn.addActionListener(e -> clearBookingInputs(table, bkIdField, attIdField, evIdField, tixField, datePicker));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Booking ID:")); row1.add(bkIdField);
        row1.add(new JLabel("Attendee ID:")); row1.add(attIdField);
        row1.add(new JLabel("Event ID:")); row1.add(evIdField);
        row1.add(new JLabel("Tickets:")); row1.add(tixField);
        row1.add(new JLabel("Date:")); row1.add(datePicker);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(addBtn); row2.add(editBtn); row2.add(delBtn); row2.add(clearBtn);

        return buildTabPanel(table, bookingsModel, bookingsSorter, "Search Bookings:", "bookings.csv", row1, row2);
    }

    private Booking readBooking(String id, JTextField att, JTextField ev, JTextField tix, JSpinner date) {
        int qty = Integer.parseInt(tix.getText().trim());
        if (qty <= 0) throw new IllegalArgumentException("Tickets must be > 0.");
        return new Booking(id, required(att.getText(), "Attendee ID"), required(ev.getText(), "Event ID"), qty, getDate(date));
    }

    private void clearBookingInputs(JTable table, JTextField bkId, JTextField attId, JTextField evId, JTextField tix, JSpinner date) {
        table.clearSelection();
        bkId.setText(""); attId.setText(""); evId.setText(""); tix.setText("");
        setDate(date, LocalDate.now());
    }

    private void validateBooking(Booking bk, int skipIndex) {
        if (findAttendee(bk.getAttendeeId()) < 0) {
            throw new IllegalArgumentException("Attendee ID does not exist: " + bk.getAttendeeId());
        }
        int evIdx = findEvent(bk.getEventId());
        if (evIdx < 0) {
            throw new IllegalArgumentException("Event ID does not exist: " + bk.getEventId());
        }
        int used = 0;
        for (int i = 0; i < bookings.size(); i++) {
            if (i == skipIndex) continue;
            Booking existing = bookings.get(i);
            if (existing.getEventId().equalsIgnoreCase(bk.getEventId())) {
                used += existing.getTickets();
            }
        }
        int remaining = events.get(evIdx).getCapacity() - used;
        if (bk.getTickets() > remaining) {
            throw new IllegalArgumentException("Only " + remaining + " seats remaining.");
        }
    }

    private void updateBookingEventIds(String oldId, String newId) {
        for (int i = 0; i < bookings.size(); i++) {
            Booking b = bookings.get(i);
            if (b.getEventId().equals(oldId)) {
                bookings.set(i, new Booking(b.getBookingId(), b.getAttendeeId(), newId, b.getTickets(), b.getBookingDate()));
            }
        }
        DataStore.saveBookings(bookings);
    }

    private void updateBookingAttendeeIds(String oldId, String newId) {
        for (int i = 0; i < bookings.size(); i++) {
            Booking b = bookings.get(i);
            if (b.getAttendeeId().equals(oldId)) {
                bookings.set(i, new Booking(b.getBookingId(), newId, b.getEventId(), b.getTickets(), b.getBookingDate()));
            }
        }
        DataStore.saveBookings(bookings);
    }

    private JPanel buildTabPanel(
            JTable table, DefaultTableModel model, TableRowSorter<DefaultTableModel> sorter,
            String searchLabel, String csvName, JPanel row1, JPanel row2
    ) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JTextField search = new JTextField(20);
        JButton exportBtn = new JButton("Export CSV");
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        left.add(new JLabel(searchLabel));
        left.add(search);

        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.add(left, BorderLayout.WEST);
        top.add(exportBtn, BorderLayout.EAST);

        search.getDocument().addDocumentListener(new DocumentListener() {
            private void filter() {
                String text = search.getText().trim();
                sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
            }
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
        });
        exportBtn.addActionListener(e -> exportCsv(model, csvName));

        JPanel form = new JPanel(new GridLayout(2, 1, 4, 4));
        form.add(row1);
        form.add(row2);

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private void exportCsv(DefaultTableModel model, String defaultName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(defaultName));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            for (int c = 0; c < model.getColumnCount(); c++) {
                if (c > 0) out.print(",");
                out.print(escapeCsv(String.valueOf(model.getColumnName(c))));
            }
            out.println();
            for (int r = 0; r < model.getRowCount(); r++) {
                for (int c = 0; c < model.getColumnCount(); c++) {
                    if (c > 0) out.print(",");
                    Object v = model.getValueAt(r, c);
                    out.print(escapeCsv(v == null ? "" : String.valueOf(v)));
                }
                out.println();
            }
            JOptionPane.showMessageDialog(this, "Exported to " + file.getAbsolutePath());
        } catch (Exception ex) {
            showError("CSV export failed: " + ex.getMessage());
        }
    }

    private String escapeCsv(String raw) {
        String s = raw.replace("\"", "\"\"");
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s + "\"";
        }
        return s;
    }

    private void refreshAll() {
        refreshEvents();
        refreshAttendees();
        refreshBookings();
    }

    private void refreshEvents() {
        if (eventsModel == null) return;
        eventsModel.setRowCount(0);
        for (Event ev : events) {
            int booked = bookedTickets(ev.getEventId());
            int rem = Math.max(0, ev.getCapacity() - booked);
            eventsModel.addRow(new Object[]{
                    ev.getEventId(), ev.getTitle(), ev.getCategory(), ev.getEventDate(),
                    ev.getVenue(), ev.getCapacity(), booked, rem
            });
        }
    }

    private void refreshAttendees() {
        if (attendeesModel == null) return;
        attendeesModel.setRowCount(0);
        for (Attendee a : attendees) {
            attendeesModel.addRow(new Object[]{a.getAttendeeId(), a.getFullName(), a.getEmail(), a.getPhone(), a.getRegistrationDate()});
        }
    }

    private void refreshBookings() {
        if (bookingsModel == null) return;
        bookingsModel.setRowCount(0);
        for (Booking b : bookings) {
            bookingsModel.addRow(new Object[]{b.getBookingId(), b.getAttendeeId(), b.getEventId(), b.getTickets(), b.getBookingDate()});
        }
    }

    private int findEvent(String id) {
        for (int i = 0; i < events.size(); i++) if (events.get(i).getEventId().equalsIgnoreCase(id)) return i;
        return -1;
    }

    private int findAttendee(String id) {
        for (int i = 0; i < attendees.size(); i++) if (attendees.get(i).getAttendeeId().equalsIgnoreCase(id)) return i;
        return -1;
    }

    private int findBooking(String id) {
        for (int i = 0; i < bookings.size(); i++) if (bookings.get(i).getBookingId().equalsIgnoreCase(id)) return i;
        return -1;
    }

    private int bookedTickets(String evId) {
        int sum = 0;
        for (Booking b : bookings) if (b.getEventId().equalsIgnoreCase(evId)) sum += b.getTickets();
        return sum;
    }

    private boolean eventHasBookings(String evId) {
        for (Booking b : bookings) if (b.getEventId().equalsIgnoreCase(evId)) return true;
        return false;
    }

    private boolean attendeeHasBookings(String attId) {
        for (Booking b : bookings) if (b.getAttendeeId().equalsIgnoreCase(attId)) return true;
        return false;
    }

    private int selectedModelRow(JTable table) {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? -1 : table.convertRowIndexToModel(viewRow);
    }

    private void selectRow(JTable table, int modelRow) {
        if (modelRow < 0 || modelRow >= table.getRowCount()) return;
        int viewRow = table.convertRowIndexToView(modelRow);
        if (viewRow >= 0) table.setRowSelectionInterval(viewRow, viewRow);
    }

    private String required(String raw, String name) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) throw new IllegalArgumentException(name + " is required.");
        return s;
    }

    private boolean confirm(String msg) {
        return JOptionPane.showConfirmDialog(this, msg, "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new EventManagementApp().setVisible(true));
    }
}
