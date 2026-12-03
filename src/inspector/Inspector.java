package inspector;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.Clock;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class Inspector {
    private final SimulatedBus bus = new SimulatedBus();
    private final BoardSession session = new BoardSession(bus, Clock.systemUTC());
    private SimulatedBus.Reply delayed;
    private final JLabel device = new JLabel();
    private final JLabel reading = new JLabel();
    private final JTextField edit = new JTextField(4);
    private final JButton write = new JButton("Write");
    private final JButton deliver = new JButton("Deliver delayed reply");
    private final JTextArea history = new JTextArea(12, 65);

    JPanel panel() {
        JPanel root = new JPanel(new BorderLayout(6, 6));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(row(device, button("Connect A", () -> session.connect("A")),
                button("Connect B", () -> session.connect("B"))));
        controls.add(row(reading));
        controls.add(row(button("Refresh", () -> {
            session.refresh();
            bus.lastReply().deliver(session);
        }), button("Simulate read timeout", () -> {
            long request = session.refresh();
            delayed = bus.lastReply();
            session.timeout(request);
        }), deliver));
        controls.add(row(new JLabel("Register value (0–255)"), edit, write));
        deliver.addActionListener(e -> {
            if (delayed != null) delayed.deliver(session);
            delayed = null;
            render();
        });
        write.addActionListener(e -> { session.write(); render(); });
        edit.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { edited(); }
            public void removeUpdate(DocumentEvent e) { edited(); }
            public void changedUpdate(DocumentEvent e) { edited(); }
            private void edited() { session.edit(edit.getText()); write.setEnabled(session.canWrite()); }
        });
        history.setEditable(false);
        history.getAccessibleContext().setAccessibleName("Local diagnostic report");
        root.add(controls, BorderLayout.NORTH);
        root.add(new JScrollPane(history), BorderLayout.CENTER);
        session.connect("A");
        render();
        return root;
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(e -> { action.run(); render(); });
        return button;
    }

    private static JPanel row(java.awt.Component... items) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (java.awt.Component item : items) panel.add(item);
        return panel;
    }

    private void render() {
        device.setText("Connected board: " + session.board());
        reading.setText("Last reading: " + session.display());
        if (!edit.getText().equals(session.draft())) edit.setText(session.draft());
        edit.setEnabled(session.canEdit());
        write.setEnabled(session.canWrite());
        deliver.setEnabled(delayed != null);
        history.setText(session.report());
        history.setCaretPosition(history.getDocument().getLength());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Board Session Inspector");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setContentPane(new Inspector().panel());
            window.pack();
            window.setLocationByPlatform(true);
            window.setVisible(true);
        });
    }
}
