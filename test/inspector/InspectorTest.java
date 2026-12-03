package inspector;

import java.awt.Component;
import java.awt.Container;
import java.time.*;
import java.util.List;
import javax.swing.*;

public final class InspectorTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void protocol() {
        SimulatedBus bus = new SimulatedBus();
        Instant when = Instant.parse("2026-01-01T00:00:00Z");
        BoardSession session = new BoardSession(bus, Clock.fixed(when, ZoneOffset.UTC));
        session.connect("A");
        session.edit("11");
        check(!session.write(), "Unverified connection permitted write");
        session.refresh();
        bus.lastReply().deliver(session);
        check(session.display().equals("Current | A | 42 | " + when), "Initial sample");
        session.edit("77");
        long lost = session.refresh();
        SimulatedBus.Reply late = bus.lastReply();
        session.timeout(lost);
        check(session.display().equals("STALE | A | 42 | " + when), "Stale state or timestamp lost");
        session.edit("99");
        check(!session.write(), "Stale write permitted");
        session.connect("B");
        check(session.display().equals("No reading") && session.draft().isEmpty(), "A state leaked");
        session.refresh();
        late.deliver(session);
        check(session.display().equals("No reading") && session.pending() == 3, "Late A replaced pending B");
        bus.lastReply().deliver(session);
        check(session.display().equals("Current | B | 17 | " + when), "B sample");
        for (String invalid : List.of("-1", "256", "xyz", "")) {
            session.edit(invalid);
            check(!session.write(), "Invalid write: " + invalid);
        }
        session.edit("88");
        check(session.write() && !session.write(), "Write must require verification before reuse");
        session.refresh();
        bus.lastReply().deliver(session);
        check(session.display().equals("Current | B | 88 | " + when), "Read-back failed");
        check(bus.commands().equals(List.of("READ A #1", "READ A #2", "READ B #3", "WRITE B 88", "READ B #4")), "Unexpected wire commands");
        session.refresh();
        SimulatedBus.Reply superseded = bus.lastReply();
        session.connect("B");
        session.refresh();
        superseded.deliver(session);
        session.timeout(superseded.request);
        check(session.pending() == 6 && !session.canEdit(), "Prior same-board session changed current request");
    }

    private static JButton find(Container root, String label) {
        for (Component child : root.getComponents()) {
            if (child instanceof JButton && ((JButton) child).getText().equals(label)) return (JButton) child;
            if (child instanceof Container) {
                JButton button = find((Container) child, label);
                if (button != null) return button;
            }
        }
        return null;
    }

    private static void swing() {
        JPanel panel = new Inspector().panel();
        JButton write = find(panel, "Write");
        JButton deliver = find(panel, "Deliver delayed reply");
        check(!write.isEnabled() && !deliver.isEnabled(), "Initial GUI gates");
        find(panel, "Refresh").doClick();
        find(panel, "Simulate read timeout").doClick();
        check(deliver.isEnabled() && !write.isEnabled(), "GUI timeout gates");
        find(panel, "Connect B").doClick();
        deliver.doClick();
        check(!deliver.isEnabled() && !write.isEnabled(), "Late GUI reply opened write gate");
    }

    public static void main(String[] args) throws Exception {
        protocol();
        SwingUtilities.invokeAndWait(InspectorTest::swing);
        System.out.println("PASS: session recovery, wire commands, same-board reconnect, Swing controls");
    }
}
