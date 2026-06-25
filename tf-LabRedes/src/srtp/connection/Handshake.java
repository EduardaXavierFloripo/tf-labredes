package srtp.connection;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class Handshake {

    private static final int BUFFER_SIZE = 1024;
    private static final int TIMEOUT = 100;
    private static final int MAX_RETRIES = 50;

    // ---------- CLIENTE (SENDER) ----------

    public static ConnectionInfo clientHandshake(
            DatagramSocket socket,
            InetAddress receiverAddress,
            int receiverPort,
            int proposedWindow) throws Exception {

        socket.setSoTimeout(TIMEOUT);

        RTPPacket syn = new RTPPacket();
        syn.setSyn(true);
        syn.setLength(proposedWindow);
        CRCUtil.attachCRC(syn);

        for (int tentativa = 0; tentativa < MAX_RETRIES; tentativa++) {

            // ENVIA SYN
            send(socket, syn, receiverAddress, receiverPort);
            System.out.println("[CLIENT] SYN enviado");

            // AGUARDA SYN+ACK
            RTPPacket synAck = receive(socket);

            if (synAck == null
                    || !synAck.isSyn()
                    || !synAck.isAckFlag()) {
                continue;
            }

            System.out.println("[CLIENT] SYN+ACK recebido");

            // ENVIA ACK FINAL
            RTPPacket ack = new RTPPacket();
            ack.setAckFlag(true);
            CRCUtil.attachCRC(ack);
            send(socket, ack, receiverAddress, receiverPort);
            System.out.println("[CLIENT] ACK enviado");

            int negotiatedWindow =
                    Math.min(proposedWindow, synAck.getLength());

            return new ConnectionInfo(
                    receiverAddress, receiverPort, negotiatedWindow);
        }

        throw new Exception(
                "Handshake falhou: SYN+ACK não recebido após "
                        + MAX_RETRIES + " tentativas");
    }

    // ---------- SERVIDOR (RECEIVER) ----------

    public static ConnectionInfo serverHandshake(
            DatagramSocket socket,
            int localWindow) throws Exception {

        socket.setSoTimeout(TIMEOUT);

        // AGUARDA SYN
        InetAddress clientAddress = null;
        int clientPort = 0;
        int proposedWindow = 0;

        boolean synRecebido = false;

        while (!synRecebido) {

            byte[] buffer = new byte[BUFFER_SIZE];
            DatagramPacket req =
                    new DatagramPacket(buffer, buffer.length);

            try {
                socket.receive(req);
            } catch (SocketTimeoutException e) {
                continue;
            }

            RTPPacket pkt =
                    RTPPacket.fromBytes(
                            Arrays.copyOf(req.getData(), req.getLength()));

            if (!CRCUtil.validate(pkt) || !pkt.isSyn())
                continue;

            clientAddress = req.getAddress();
            clientPort = req.getPort();
            proposedWindow = pkt.getLength();
            synRecebido = true;
        }

        System.out.println("[SERVER] SYN recebido");

        int negotiatedWindow =
                Math.min(proposedWindow, localWindow);

        // ENVIA SYN+ACK E AGUARDA ACK
        RTPPacket synAck = new RTPPacket();
        synAck.setSyn(true);
        synAck.setAckFlag(true);
        synAck.setLength(localWindow);
        CRCUtil.attachCRC(synAck);

        for (int tentativa = 0; tentativa < MAX_RETRIES; tentativa++) {

            send(socket, synAck, clientAddress, clientPort);
            System.out.println("[SERVER] SYN+ACK enviado");

            RTPPacket resp = receive(socket);

            if (resp == null)
                continue;

            System.out.println("[SERVER] handshake concluído");
            break;
        }

        return new ConnectionInfo(
                clientAddress, clientPort, negotiatedWindow);
    }

    // ---------- AUXILIARES ----------

    private static void send(
            DatagramSocket socket,
            RTPPacket packet,
            InetAddress address,
            int port) throws Exception {

        byte[] data = packet.toBytes();
        socket.send(new DatagramPacket(data, data.length, address, port));
    }

    private static RTPPacket receive(DatagramSocket socket)
            throws Exception {

        byte[] buffer = new byte[BUFFER_SIZE];
        DatagramPacket dg =
                new DatagramPacket(buffer, buffer.length);

        try {
            socket.receive(dg);
        } catch (SocketTimeoutException e) {
            return null;
        }

        RTPPacket pkt =
                RTPPacket.fromBytes(
                        Arrays.copyOf(dg.getData(), dg.getLength()));

        if (!CRCUtil.validate(pkt))
            return null;

        return pkt;
    }
}
