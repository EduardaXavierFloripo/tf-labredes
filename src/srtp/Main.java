package srtp;

import java.net.DatagramSocket;
import java.net.InetAddress;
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

    public static void main(String[] args)
            throws Exception {

        if (args.length == 0) {

           System.out.println("""
                Uso:
                Receiver: --listen <porta>
                Sender: <ip> <porta> <arquivo>
                """);

            return;
        }

        String protocol = args[0].toLowerCase();

        // RECEIVER

        if (args[1].equals("--listen")) {

            int port =
                    Integer.parseInt(args[2]);

            DatagramSocket socket =
                    new DatagramSocket(port);

            System.out.println(
                    "[MAIN] aguardando conexão");

            ConnectionInfo connection =
                    Handshake.serverHandshake(
                            socket,
                            8);

                Receiver receiver;

switch (protocol) {

    case "stopwait":
        receiver =
                new StopAndWaitReceiver(
                        socket,
                        connection);
        break;

    case "gobackn":
        receiver =
                new GoBackNReceiver(
                        socket,
                        connection);
        break;

    case "sr":
        receiver =
                new SelectiveRepeatReceiver(
                        socket,
                        connection);
        break;

    default:
        throw new IllegalArgumentException(
                "Protocolo inválido");
}

        receiver.receiveFile(
                "arquivo_recebido.dat");
                return;
                }

        
        // SENDER
        
        String ip =
                args[1];

        int port =
                Integer.parseInt(args[2]);

        String filePath =
                args[3];

        DatagramSocket socket =
                new DatagramSocket();

        ConnectionInfo connection =
                Handshake.clientHandshake(
                        socket,
                        InetAddress.getByName(ip),
                        port,
                        8);

       Sender sender;

switch (protocol) {

    case "stopwait":
        sender =
                new StopAndWaitSender(
                        socket,
                        connection);
        break;

    case "gobackn":
        sender =
                new GoBackNSender(
                        socket,
                        connection);
        break;

    case "sr":
        sender =
                new SelectiveRepeatSender(
                        socket,
                        connection);
        break;

    default:
        throw new IllegalArgumentException(
                "Protocolo inválido");
}

        sender.sendFile(filePath);
        }

}