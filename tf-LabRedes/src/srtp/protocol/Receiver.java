package srtp.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.connection.ConnectionInfo;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public abstract class Receiver {

    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    protected static final int BUFFER_SIZE = 1024;

    protected static final int SEQ_SPACE = 16384;

    protected static final int TIMEOUT = 100;

    protected static final int FIN_IDLE_ROUNDS = 10;

    public Receiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    // ---------- RECEPÇÃO ----------

    protected RTPPacket receivePacket()
            throws IOException {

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

    // ---------- CONTROLE (ACK / NACK) ----------

    protected void sendControl(int seqNumber, boolean nack)
            throws IOException {

        RTPPacket pkt = new RTPPacket();

        pkt.setAckFlag(!nack);
        pkt.setNack(nack);
        pkt.setAck(seqNumber);

        CRCUtil.attachCRC(pkt);

        byte[] data = pkt.toBytes();

        DatagramPacket dg =
                new DatagramPacket(
                        data,
                        data.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota());

        socket.send(dg);
    }

    protected void sendAck(int seq) throws IOException {
        sendControl(seq, false);
    }

    protected void sendNack(int seq) throws IOException {
        sendControl(seq, true);
    }

    // ---------- ENCERRAMENTO ----------

    protected void ackFinAndClose()
            throws IOException {

        socket.setSoTimeout(TIMEOUT);

        int idle = 0;

        while (idle < FIN_IDLE_ROUNDS) {

            RTPPacket pkt = receivePacket();

            if (pkt == null) {
                idle++;
                continue;
            }

            idle = 0;

            if (pkt.isFin()) {

                RTPPacket finAck = new RTPPacket();
                finAck.setFin(true);
                finAck.setAckFlag(true);
                CRCUtil.attachCRC(finAck);

                byte[] data = finAck.toBytes();

                socket.send(new DatagramPacket(
                        data,
                        data.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota()));

                System.out.println("[RECEIVER] FIN recebido. FIN+ACK enviado.");
                return;
            }

            sendAck(pkt.getSeq());
        }
    }

    public abstract void receiveFile(String destinationPath)
            throws Exception;
}
