package srtp;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;
import srtp.connection.ConnectionInfo;
import srtp.connection.Handshake;
import srtp.protocol.GoBackNReceiver;
import srtp.protocol.GoBackNSender;
import srtp.protocol.Receiver;
import srtp.protocol.SelectiveRepeatReceiver;
import srtp.protocol.SelectiveRepeatSender;
import srtp.protocol.Sender;
import srtp.protocol.StopAndWaitReceiver;
import srtp.protocol.StopAndWaitSender;

public class Main {

    public static void main(String[] args) throws Exception {

        Map<String, String> opts = parseArgs(args);

        if (opts.isEmpty() || !opts.containsKey("--port")) {
            printUsage();
            return;
        }

        String mode = opts.getOrDefault("--mode", "saw");
        int window = Integer.parseInt(opts.getOrDefault("--window", "8"));
        int port = Integer.parseInt(opts.get("--port"));

        if (opts.containsKey("--listen")) {

            // ---------- RECEIVER ----------
            String out = opts.getOrDefault("--out", "arquivo_recebido.dat");

            DatagramSocket socket = new DatagramSocket(port);

            System.out.println(
                    "[MAIN] Receiver (modo=" + mode + ") escutando na porta " + port);

            ConnectionInfo connection =
                    Handshake.serverHandshake(socket, window);

            Receiver receiver = switch (mode) {
                case "gbn" -> new GoBackNReceiver(socket, connection);
                case "sr"  -> new SelectiveRepeatReceiver(socket, connection);
                default     -> new StopAndWaitReceiver(socket, connection);
            };

            receiver.receiveFile(out);

        } else {

            // ---------- SENDER ----------
            String host = opts.get("--host");
            String file = opts.get("--file");

            if (host == null || file == null) {
                printUsage();
                return;
            }

            DatagramSocket socket = new DatagramSocket(port + 1);

            System.out.println(
                    "[MAIN] Sender (modo=" + mode + ") conectando a "
                            + host + ":" + port);

            ConnectionInfo connection =
                    Handshake.clientHandshake(
                            socket,
                            InetAddress.getByName(host),
                            port,
                            window);

            Sender sender = switch (mode) {
                case "gbn" -> new GoBackNSender(socket, connection);
                case "sr"  -> new SelectiveRepeatSender(socket, connection);
                default     -> new StopAndWaitSender(socket, connection);
            };

            sender.sendFile(file);
        }
    }

    private static Map<String, String> parseArgs(String[] args) {

        Map<String, String> opts = new HashMap<>();

        for (int i = 0; i < args.length; i++) {

            String a = args[i];

            if (a.equals("--listen")) {
                opts.put("--listen", "true");
            } else if (a.startsWith("--") && i + 1 < args.length) {
                opts.put(a, args[++i]);
            }
        }

        return opts;
    }

    private static void printUsage() {
        System.out.println("""
                Uso:
                  Receiver: --listen --port <P> [--mode saw|gbn|sr] [--window N] [--out arquivo]
                  Sender:   --host <ip> --port <P> --file <arquivo> [--mode saw|gbn|sr] [--window N]
                """);
    }
}
