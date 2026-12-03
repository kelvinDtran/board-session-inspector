package inspector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SimulatedBus implements BoardSession.Transport {
    static final class Reply {
        final String board;
        final long request;
        final int value;
        Reply(String board, long request, int value) {
            this.board = board;
            this.request = request;
            this.value = value;
        }
        void deliver(BoardSession session) { session.receive(board, request, value); }
    }

    private final Map<String, Integer> registers = new HashMap<>(Map.of("A", 42, "B", 17));
    private final List<String> commands = new ArrayList<>();
    private Reply lastReply;

    public void read(String board, long request) {
        lastReply = new Reply(board, request, registers.get(board));
        commands.add("READ " + board + " #" + request);
    }

    public void write(String board, int value) {
        registers.put(board, value);
        commands.add("WRITE " + board + " " + value);
    }

    Reply lastReply() { return lastReply; }
    List<String> commands() { return List.copyOf(commands); }
}
