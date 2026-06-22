package srtp.connection;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class Handshake {


private static final int BUFFER_SIZE = 1024;

/**
 * Handshake executado pelo CLIENTE (Sender).
 *
 * Fluxo:
 * SYN
 * ↓
 * SYN+ACK
 * ↓
 * ACK
 */
public static ConnectionInfo clientHandshake(
        DatagramSocket socket,
        InetAddress receiverAddress,
        int receiverPort,
        int proposedWindow) throws Exception {

    
    //  CRIA E ENVIA SYN

    RTPPacket syn = new RTPPacket();

    syn.setSyn(true);

    // durante o handshake o campo Length
    // representa o tamanho da janela proposta
    syn.setLength(proposedWindow);

    CRCUtil.attachCRC(syn);

    byte[] synData = syn.toBytes();

    DatagramPacket synPacket =
            new DatagramPacket(
                    synData,
                    synData.length,
                    receiverAddress,
                    receiverPort);

    socket.send(synPacket);

    System.out.println("[CLIENT] SYN enviado");

    // ESPERA SYN+ACK
    
    byte[] buffer =
            new byte[BUFFER_SIZE];

    DatagramPacket response =
            new DatagramPacket(
                    buffer,
                    buffer.length);

    socket.receive(response);

    byte[] receivedData =
            new byte[response.getLength()];

    System.arraycopy(
            response.getData(),
            0,
            receivedData,
            0,
            response.getLength());

    RTPPacket synAck =
            RTPPacket.fromBytes(receivedData);

    if (!CRCUtil.validate(synAck)) {
        throw new Exception(
                "CRC inválido no SYN+ACK");
    }

    if (!synAck.isSyn()
            || !synAck.isAckFlag()) {

        throw new Exception(
                "Esperado SYN+ACK");
    }

    System.out.println(
            "[CLIENT] SYN+ACK recebido");

    
    // ENVIA ACK FINAL
    

    RTPPacket ack = new RTPPacket();

    ack.setAckFlag(true);

    CRCUtil.attachCRC(ack);

    byte[] ackData =
            ack.toBytes();

    DatagramPacket ackPacket =
            new DatagramPacket(
                    ackData,
                    ackData.length,
                    receiverAddress,
                    receiverPort);

    socket.send(ackPacket);

    System.out.println(
            "[CLIENT] ACK enviado");

    // NEGOCIAÇÃO DA JANELA

    int negotiatedWindow =
            Math.min(
                    proposedWindow,
                    synAck.getLength());

    return new ConnectionInfo(
            receiverAddress,
            receiverPort,
            negotiatedWindow);
}

/**
 * Handshake executado pelo SERVIDOR (Receiver).
 *
 * Fluxo:
 * recebe SYN
 * ↓
 * envia SYN+ACK
 * ↓
 * recebe ACK
 */
public static ConnectionInfo serverHandshake(
        DatagramSocket socket,
        int localWindow) throws Exception {

    byte[] buffer =
            new byte[BUFFER_SIZE];

    DatagramPacket request =
            new DatagramPacket(
                    buffer,
                    buffer.length);

    
    // ESPERA SYN

    socket.receive(request);

    byte[] receivedData =
            new byte[request.getLength()];

    System.arraycopy(
            request.getData(),
            0,
            receivedData,
            0,
            request.getLength());

    RTPPacket syn =
            RTPPacket.fromBytes(
                    receivedData);

    if (!CRCUtil.validate(syn)) {
        throw new Exception(
                "CRC inválido no SYN");
    }

    if (!syn.isSyn()) {
        throw new Exception(
                "Esperado pacote SYN");
    }

    System.out.println(
            "[SERVER] SYN recebido");

    InetAddress clientAddress =
            request.getAddress();

    int clientPort =
            request.getPort();

    // 2. ENVIA SYN+ACK

    RTPPacket synAck =
            new RTPPacket();

    synAck.setSyn(true);

    synAck.setAckFlag(true);

    synAck.setLength(localWindow);

    CRCUtil.attachCRC(synAck);

    byte[] synAckData =
            synAck.toBytes();

    DatagramPacket synAckPacket =
            new DatagramPacket(
                    synAckData,
                    synAckData.length,
                    clientAddress,
                    clientPort);

    socket.send(synAckPacket);

    System.out.println(
            "[SERVER] SYN+ACK enviado");

    // 3. ESPERA ACK FINAL

    DatagramPacket ackResponse =
            new DatagramPacket(
                    buffer,
                    buffer.length);

    socket.receive(ackResponse);

    byte[] ackBytes =
            new byte[ackResponse.getLength()];

    System.arraycopy(
            ackResponse.getData(),
            0,
            ackBytes,
            0,
            ackResponse.getLength());

    RTPPacket ack =
            RTPPacket.fromBytes(
                    ackBytes);

    if (!CRCUtil.validate(ack)) {
        throw new Exception(
                "CRC inválido no ACK");
    }

    if (!ack.isAckFlag()) {
        throw new Exception(
                "Esperado ACK");
    }

    System.out.println(
            "[SERVER] ACK recebido");

    int negotiatedWindow =
            Math.min(
                    syn.getLength(),
                    localWindow);

    return new ConnectionInfo(
            clientAddress,
            clientPort,
            negotiatedWindow);
}


}
