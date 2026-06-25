package srtp.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.connection.ConnectionInfo;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public abstract class Sender {

    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    protected static final int TIMEOUT = 100;

    protected static final int BUFFER_SIZE = 1024;

    protected static final int SEQ_SPACE = 16384;

    protected static final int MAX_FIN_RETRIES = 20;

    protected long bytesEnviados = 0;
    protected int retransmissoes = 0;

    public Sender(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    // ---------- ENVIO / RECEPÇÃO ----------

    protected void sendPacket(RTPPacket packet)
            throws IOException {

        byte[] data = packet.toBytes();

        DatagramPacket dg =
                new DatagramPacket(
                        data,
                        data.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota());

        socket.send(dg);
    }

    protected RTPPacket receiveControl()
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

    // ---------- ENCERRAMENTO ----------

    protected void closeConnection()
            throws IOException {

        socket.setSoTimeout(TIMEOUT);

        RTPPacket fin = new RTPPacket();
        fin.setFin(true);
        fin.setLength(0);
        CRCUtil.attachCRC(fin);

        for (int i = 0; i < MAX_FIN_RETRIES; i++) {

            sendPacket(fin);

            RTPPacket resp = receiveControl();

            if (resp != null
                    && resp.isFin()
                    && resp.isAckFlag()) {

                System.out.println("[SENDER] FIN+ACK recebido. Conexão encerrada.");
                return;
            }
        }
    }

    // ---------- MÉTRICAS ----------

    protected void printStats(long elapsedNanos) {

        double segundos = elapsedNanos / 1_000_000_000.0;

        double kbps = (bytesEnviados / 1024.0) / segundos;

        System.out.printf(
                "[STATS] bytes=%d tempo=%.3fs throughput=%.2f KB/s retransmissoes=%d%n",
                bytesEnviados, segundos, kbps, retransmissoes);
    }

    public abstract void sendFile(String filePath)
            throws Exception;
}
