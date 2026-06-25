package srtp.connection;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Estabelecimento de conexão SRTP (three-way handshake).
 *
 * O iniciador (sender) propõe sua janela no campo Length do SYN; o receiver
 * responde com a sua no SYN+ACK; a janela efetiva é o menor dos dois valores.
 * SEQ e ACK são 0 durante o handshake.
 *
 * Ambos os lados usam timeout de 100ms e retransmissão para sobreviver à perda
 * de pacotes (cenários P1–P4). Caso o ACK final se perca, o receiver conclui o
 * handshake ao receber o primeiro pacote de dados (ACK implícito), evitando o
 * deadlock que ocorreria com um receive() bloqueante sem timeout.
 */
public class Handshake {

    private static final int BUFFER_SIZE = 1024;
    private static final int TIMEOUT = 100;
    private static final int MAX_RETRIES = 50;

    /**
     * Handshake executado pelo CLIENTE (sender): envia SYN, aguarda SYN+ACK
     * e responde com o ACK final.
     */
    public static ConnectionInfo clientHandshake(
            DatagramSocket socket,
            InetAddress receiverAddress,
            int receiverPort,
            int proposedWindow) throws Exception {

        socket.setSoTimeout(TIMEOUT);

        // Monta o SYN com a janela proposta no campo Length.
        RTPPacket syn = new RTPPacket();
        syn.setSyn(true);
        syn.setLength(proposedWindow);
        CRCUtil.attachCRC(syn);

        for (int tentativa = 0; tentativa < MAX_RETRIES; tentativa++) {

            send(socket, syn, receiverAddress, receiverPort);
            System.out.println("[CLIENT] SYN enviado");

            RTPPacket synAck = receive(socket);

            // Timeout ou pacote inválido: retransmite o SYN.
            if (synAck == null
                    || !synAck.isSyn()
                    || !synAck.isAckFlag()) {
                continue;
            }

            System.out.println("[CLIENT] SYN+ACK recebido");

            // Envia o ACK final. Se ele se perder, o receiver conclui o
            // handshake ao receber o primeiro pacote de dados (ACK implícito).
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

    /**
     * Handshake executado pelo SERVIDOR (receiver): aguarda SYN, responde
     * SYN+ACK e confirma o estabelecimento ao receber o ACK final.
     */
    public static ConnectionInfo serverHandshake(
            DatagramSocket socket,
            int localWindow) throws Exception {

        socket.setSoTimeout(TIMEOUT);

        // 1. Aguarda indefinidamente por um SYN válido.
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
                continue;   // ninguém conectou ainda; segue esperando
            }

            RTPPacket pkt =
                    RTPPacket.fromBytes(
                            Arrays.copyOf(req.getData(), req.getLength()));

            if (!CRCUtil.validate(pkt) || !pkt.isSyn())
                continue;

            clientAddress = req.getAddress();
            clientPort = req.getPort();        // porta de controle do sender (P+1)
            proposedWindow = pkt.getLength();
            synRecebido = true;
        }

        System.out.println("[SERVER] SYN recebido");

        int negotiatedWindow =
                Math.min(proposedWindow, localWindow);

        // 2. Envia SYN+ACK e aguarda o ACK final, retransmitindo se necessário.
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
                continue;   // ACK não chegou: retransmite o SYN+ACK

            // Tanto o ACK final quanto um primeiro pacote de dados (ACK
            // implícito) confirmam o estabelecimento. Se for dado, ele é
            // descartado aqui e será retransmitido pelo sender no timeout.
            System.out.println("[SERVER] handshake concluído");
            break;
        }

        return new ConnectionInfo(
                clientAddress, clientPort, negotiatedWindow);
    }

    // Serializa e envia um pacote para o endereço/porta indicados.
    private static void send(
            DatagramSocket socket,
            RTPPacket packet,
            InetAddress address,
            int port) throws Exception {

        byte[] data = packet.toBytes();
        socket.send(new DatagramPacket(data, data.length, address, port));
    }

    // Recebe um pacote válido. Retorna null em timeout ou CRC inválido.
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
