package inspector;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Single-threaded controller. UI events and transport callbacks share one event queue. */
final class BoardSession {
    interface Transport {
        void read(String board, long request);
        void write(String board, int value);
    }

    private final Transport transport;
    private final Clock clock;
    private final List<String> events = new ArrayList<>();
    private String board;
    private long sequence;
    private long pending;
    private Integer value;
    private Instant sampled;
    private boolean verified;
    private String edit = "";

    BoardSession(Transport transport, Clock clock) {
        this.transport = Objects.requireNonNull(transport);
        this.clock = Objects.requireNonNull(clock);
    }

    void connect(String id) {
        board = Objects.requireNonNull(id);
        pending = 0;
        value = null;
        sampled = null;
        verified = false;
        edit = "";
        log("Connected " + id + ". Refresh required.");
    }

    long refresh() {
        if (board == null) throw new IllegalStateException("Connect a board first.");
        verified = false;
        edit = "";
        pending = ++sequence;
        transport.read(board, pending);
        log("Requested read " + pending + " on " + board);
        return pending;
    }

    void timeout(long request) {
        if (request == 0 || request != pending) return;
        pending = 0;
        verified = false;
        edit = "";
        log("Read " + request + " timed out. Writes disabled.");
    }

    void receive(String sender, long request, int reading) {
        if (request == 0 || request != pending || !Objects.equals(board, sender)) {
            log("Ignored late or mismatched read " + request + " from " + sender);
            return;
        }
        pending = 0;
        value = reading;
        sampled = clock.instant();
        verified = true;
        log("Read " + reading + " from " + board);
    }

    void edit(String text) { edit = verified ? text : ""; }
    boolean canEdit() { return verified; }

    private Integer registerValue() {
        if (!edit.matches("[0-9]{1,3}")) return null;
        int number = Integer.parseInt(edit);
        return number <= 255 ? number : null;
    }

    boolean canWrite() { return verified && registerValue() != null; }

    boolean write() {
        if (!canWrite()) return false;
        int number = registerValue();
        verified = false;
        edit = "";
        transport.write(board, number);
        log("Sent write " + number + " to " + board + ". Read back to verify.");
        return true;
    }

    String board() { return board; }
    String draft() { return edit; }
    long pending() { return pending; }
    String display() {
        if (value == null) return "No reading";
        return (verified ? "Current" : "STALE") + " | " + board + " | " + value + " | " + sampled;
    }
    String report() {
        return "Board Session Inspector 1.0 | family: virtual register board | firmware: simulated 1.0\n"
            + String.join("\n", events);
    }
    private void log(String message) { events.add(clock.instant() + "  " + message); }
}
