import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

class Room {
    String id;
    String category;
    double pricePerNight;

    Room(String id, String category, double pricePerNight) {
        this.id = id;
        this.category = category;
        this.pricePerNight = pricePerNight;
    }
}

class Booking {
    String bookingId;
    String roomId;
    String customerName;
    LocalDate checkIn;
    LocalDate checkOut;
    double totalPrice;
    boolean paid;

    Booking(String bookingId, String roomId, String customerName, LocalDate checkIn, LocalDate checkOut, double totalPrice, boolean paid) {
        this.bookingId = bookingId;
        this.roomId = roomId;
        this.customerName = customerName;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.totalPrice = totalPrice;
        this.paid = paid;
    }

    String toCsv() {
        return String.join(",", bookingId, roomId, escape(customerName), checkIn.toString(), checkOut.toString(), String.valueOf(totalPrice), String.valueOf(paid));
    }

    static Booking fromCsv(String line) {
        String[] p = splitCsv(line);
        return new Booking(p[0], p[1], unescape(p[2]), LocalDate.parse(p[3]), LocalDate.parse(p[4]), Double.parseDouble(p[5]), Boolean.parseBoolean(p[6]));
    }

    private static String escape(String s) {
        return s.replace("\"", "\"\"");
    }

    private static String unescape(String s) {
        return s.replace("\"\"", "\"");
    }

    private static String[] splitCsv(String line) {
        List<String> parts = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' ) {
                inQuotes = !inQuotes;
                continue;
            }
            if (c == ',' && !inQuotes) {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        parts.add(cur.toString());
        return parts.toArray(new String[0]);
    }
}

public class HotelReservationSystem {
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String BOOKINGS_FILE = "bookings.csv";
    private final List<Room> rooms = new ArrayList<>();
    private final List<Booking> bookings = new ArrayList<>();
    private final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        new HotelReservationSystem().run();
    }

    private void run() {
        seedRooms();
        loadBookings();
        while (true) {
            printMenu();
            String choice = sc.nextLine().trim();
            switch (choice) {
                case "1": searchAvailable(); break;
                case "2": makeBooking(); break;
                case "3": cancelBooking(); break;
                case "4": viewBookings(); break;
                case "5": viewRooms(); break;
                case "6": saveAndExit(); return;
                default: System.out.println("Invalid option"); break;
            }
        }
    }

    private void printMenu() {
        System.out.println("\n===== Hotel Reservation System =====");
        System.out.println("1. Search available rooms");
        System.out.println("2. Make a booking");
        System.out.println("3. Cancel a booking");
        System.out.println("4. View all bookings");
        System.out.println("5. View all rooms");
        System.out.println("6. Exit");
        System.out.print("Choose option: ");
    }

    private void seedRooms() {
        rooms.add(new Room("R101", "Standard", 50.0));
        rooms.add(new Room("R102", "Standard", 50.0));
        rooms.add(new Room("R201", "Deluxe", 90.0));
        rooms.add(new Room("R202", "Deluxe", 95.0));
        rooms.add(new Room("R301", "Suite", 150.0));
        rooms.add(new Room("R302", "Suite", 170.0));
    }

    private void loadBookings() {
        Path p = Paths.get(BOOKINGS_FILE);
        if (!Files.exists(p)) return;
        try (BufferedReader br = Files.newBufferedReader(p)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                bookings.add(Booking.fromCsv(line));
            }
        } catch (Exception e) {
            System.out.println("Failed to load bookings: " + e.getMessage());
        }
    }

    private void persistBookings() {
        try (BufferedWriter bw = Files.newBufferedWriter(Paths.get(BOOKINGS_FILE))) {
            for (Booking b : bookings) {
                bw.write(b.toCsv());
                bw.newLine();
            }
        } catch (Exception e) {
            System.out.println("Failed to save bookings: " + e.getMessage());
        }
    }

    private void searchAvailable() {
        LocalDate in = readDate("Enter check-in date (yyyy-mm-dd): ");
        LocalDate out = readDate("Enter check-out date (yyyy-mm-dd): ");
        if (!validRange(in, out)) { System.out.println("Invalid date range"); return; }
        System.out.print("Enter category (Standard/Deluxe/Suite or leave blank): ");
        String cat = sc.nextLine().trim();
        List<Room> available = availableRooms(in, out, cat);
        if (available.isEmpty()) {
            System.out.println("No rooms available for selected dates.");
            return;
        }
        System.out.println("Available rooms:");
        for (Room r : available) {
            long nights = Duration.between(in.atStartOfDay(), out.atStartOfDay()).toDays();
            System.out.println(r.id + " | " + r.category + " | $" + r.pricePerNight + " per night | Total: $" + (r.pricePerNight * nights));
        }
    }

    private void makeBooking() {
        LocalDate in = readDate("Enter check-in date (yyyy-mm-dd): ");
        LocalDate out = readDate("Enter check-out date (yyyy-mm-dd): ");
        if (!validRange(in, out)) { System.out.println("Invalid date range"); return; }
        System.out.print("Enter category (Standard/Deluxe/Suite or leave blank to see all): ");
        String cat = sc.nextLine().trim();
        List<Room> available = availableRooms(in, out, cat);
        if (available.isEmpty()) { System.out.println("No rooms available"); return; }
        System.out.println("Choose a room by ID:");
        for (Room r : available) System.out.println(r.id + " | " + r.category + " | $" + r.pricePerNight);
        System.out.print("Room ID: ");
        String rid = sc.nextLine().trim();
        Room chosen = null;
        for (Room r : available) if (r.id.equalsIgnoreCase(rid)) chosen = r;
        if (chosen == null) { System.out.println("Invalid room ID"); return; }
        System.out.print("Customer name: ");
        String name = sc.nextLine().trim();
        long nights = Duration.between(in.atStartOfDay(), out.atStartOfDay()).toDays();
        double total = nights * chosen.pricePerNight;
        System.out.println("Total price for " + nights + " nights: $" + total);
        System.out.print("Proceed to payment? (yes/no): ");
        String pay = sc.nextLine().trim();
        boolean paid = false;
        if (pay.equalsIgnoreCase("yes")) {
            paid = simulatePayment(total);
        } else {
            System.out.println("Booking will be created with unpaid status. You can pay later.");
        }
        String bid = UUID.randomUUID().toString();
        Booking booking = new Booking(bid, chosen.id, name, in, out, total, paid);
        bookings.add(booking);
        persistBookings();
        System.out.println("Booking created. Booking ID: " + bid + " | Paid: " + paid);
    }

    private boolean simulatePayment(double amount) {
        System.out.println("Simulating payment of $" + amount);
        System.out.print("Enter card number (simulated): ");
        sc.nextLine();
        System.out.print("Enter CVV (simulated): ");
        sc.nextLine();
        System.out.println("Payment successful.");
        return true;
    }

    private void cancelBooking() {
        System.out.print("Enter Booking ID to cancel: ");
        String id = sc.nextLine().trim();
        Booking target = null;
        for (Booking b : bookings) if (b.bookingId.equals(id)) target = b;
        if (target == null) { System.out.println("Booking not found."); return; }
        System.out.println("Found booking: " + target.bookingId + " | Room: " + target.roomId + " | Customer: " + target.customerName + " | " + target.checkIn + " to " + target.checkOut);
        System.out.print("Confirm cancellation? (yes/no): ");
        String c = sc.nextLine().trim();
        if (c.equalsIgnoreCase("yes")) {
            bookings.remove(target);
            persistBookings();
            System.out.println("Booking cancelled.");
        } else {
            System.out.println("Cancellation aborted.");
        }
    }

    private void viewBookings() {
        if (bookings.isEmpty()) { System.out.println("No bookings found."); return; }
        System.out.println("\nAll bookings:");
        for (Booking b : bookings) {
            System.out.println(b.bookingId + " | Room: " + b.roomId + " | " + b.customerName + " | " + b.checkIn + " to " + b.checkOut + " | $" + b.totalPrice + " | Paid: " + b.paid);
        }
    }

    private void viewRooms() {
        System.out.println("\nRooms:");
        for (Room r : rooms) System.out.println(r.id + " | " + r.category + " | $" + r.pricePerNight + " per night");
    }

    private List<Room> availableRooms(LocalDate in, LocalDate out, String category) {
        List<Room> result = new ArrayList<>();
        for (Room r : rooms) {
            if (!category.isEmpty() && !r.category.equalsIgnoreCase(category)) continue;
            boolean ok = true;
            for (Booking b : bookings) {
                if (!b.roomId.equals(r.id)) continue;
                if (datesOverlap(in, out, b.checkIn, b.checkOut)) { ok = false; break; }
            }
            if (ok) result.add(r);
        }
        return result;
    }

    private boolean datesOverlap(LocalDate aStart, LocalDate aEnd, LocalDate bStart, LocalDate bEnd) {
        return !aEnd.isBefore(bStart) && !aStart.isAfter(bEnd.minusDays(1));
    }

    private LocalDate readDate(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            try {
                LocalDate d = LocalDate.parse(s, DF);
                return d;
            } catch (Exception e) {
                System.out.println("Invalid date format. Use yyyy-mm-dd.");
            }
        }
    }

    private boolean validRange(LocalDate in, LocalDate out) {
        return in != null && out != null && out.isAfter(in);
    }

    private void saveAndExit() {
        persistBookings();
        System.out.println("Data saved. Exiting.");
    }
}
