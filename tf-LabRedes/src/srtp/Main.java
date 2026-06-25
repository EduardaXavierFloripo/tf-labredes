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

/**
 * Ponto de entrada do SRTP. O mesmo binário atende aos três modos (saw, gbn,
 * sr), selecionados por --mode, e aos dois papéis (receiver com --listen,
 * sender caso contrário).
 *
 * Modelo de portas: o receiver escuta na porta P; o sender envia dados para P e
 * escuta ACKs/NACKs em P+1.
 */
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

            // Sender escuta ACKs/NACKs em P+1.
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

    // Parser simples de argumentos no formato "--chave valor" (e flag --listen).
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
