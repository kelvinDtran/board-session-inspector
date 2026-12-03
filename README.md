# Board Session Inspector

A Java 11 Swing simulator for a device configuration window. Disconnecting a board while a read is in flight can leave a plausible value on screen. This demo keeps the last sample and its time visible after a timeout, and requires a successful read from the connected board before a write.

Kelvin Tran directed this original, agent-assisted demonstration. A coding agent prepared the implementation and automated tests. Both boards and their register values are simulated. The project uses the Java standard library and runs locally.

## Run on Windows

In PowerShell, from the project directory, compile into a temporary directory and open the GUI.

```powershell
$classes = Join-Path ([IO.Path]::GetTempPath()) ("board-session-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $classes | Out-Null
$files = Get-ChildItem src/inspector/*.java, test/inspector/*.java
javac --release 11 -encoding UTF-8 -Xlint:all -Werror -d $classes $files.FullName
java -cp $classes inspector.Inspector
```

## Try the recovery sequence

1. Click **Refresh**. Board A returns 42 with its sample timestamp. Type 77 in the register field without clicking **Write**.
2. Click **Simulate read timeout**. The simulator holds the next reply for later delivery and immediately signals a timeout. A’s previous reading is marked **STALE**. The pending edit is cleared and writing is disabled.
3. Click **Connect B**, then **Deliver delayed reply**. The event log identifies A’s discarded reply. B still has no reading.
4. Click **Refresh** to read B’s register (17). Enter 88 and click **Write**. The register accepts a decimal integer from 0 through 255. A second write requires another successful read. Click **Refresh** to see the read-back of 88.

The scrollable diagnostic report includes the tool and simulated firmware versions, board family, board identities, and timestamped events. It stays in memory. Each read receives a fresh request number, including when reconnecting to the same board. A reply must match both the active request number and the board.

## Test without a display

After compiling with the commands above, run in the same PowerShell session:

```powershell
java '-Djava.awt.headless=true' -cp $classes inspector.InspectorTest
```

On macOS or Linux, compile and test from a shell:

```sh
classes=$(mktemp -d)
javac --release 11 -encoding UTF-8 -Xlint:all -Werror -d "$classes" src/inspector/*.java test/inspector/*.java
java -Djava.awt.headless=true -cp "$classes" inspector.InspectorTest
```

The tests check timestamps, stale values, exact outbound commands, blocked writes, read-back, delayed callbacks after same-board and different-board reconnects, and Swing button states. Timeout injection is deterministic. Hardware timing, device authentication, and physical register safety would need separate tests on a real transport.

Released under the [MIT License](LICENSE).
