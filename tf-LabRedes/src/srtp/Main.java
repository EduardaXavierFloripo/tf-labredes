package srtp;

import java.net.DatagramSocket;
import java.net.InetAddress;
import srtp.connection.ConnectionInfo;
import srtp.connection.Handshake;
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

        // RECEIVER

        if (args[0].equals("--listen")) {

            int port =
                    Integer.parseInt(args[1]);

            DatagramSocket socket =
                    new DatagramSocket(port);

            System.out.println(
                    "[MAIN] Receiver aguardando conexão...");

            ConnectionInfo connection =
                    Handshake.serverHandshake(
                            socket,
                            8);

            StopAndWaitReceiver receiver =
                    new StopAndWaitReceiver(
                            socket,
                            connection);

            receiver.receiveFile(
                    "arquivo_recebido.dat");

            return;
        }

        
        // SENDER
        
        String ip =
                args[0];

        int port =
                Integer.parseInt(args[1]);

        String filePath =
                args[2];

        DatagramSocket socket =
                new DatagramSocket();

        ConnectionInfo connection =
                Handshake.clientHandshake(
                        socket,
                        InetAddress.getByName(ip),
                        port,
                        8);

        StopAndWaitSender sender =
                new StopAndWaitSender(
                        socket,
                        connection);

        sender.sendFile(filePath);
    }
}

