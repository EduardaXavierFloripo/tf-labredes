package srtp.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.connection.ConnectionInfo;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Classe base dos remetentes (sender) do SRTP.
 *
 * Concentra as operações comuns às três variantes (Stop-and-Wait, GBN e SR):
 * envio de pacotes, recepção de pacotes de controle (ACK/NACK), o encerramento
 * two-way (FIN / FIN+ACK) e as métricas usadas no relatório. Cada variante
 * implementa apenas a sua política de janela em {@link #sendFile(String)}.
 */
public abstract class Sender {

    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    // Timeout fixo de 100ms exigido pela especificação.
    protected static final int TIMEOUT = 100;

    protected static final int BUFFER_SIZE = 1024;

    // Espaço de sequência de 14 bits (0..16383).
    protected static final int SEQ_SPACE = 16384;

    // Tentativas de retransmissão do FIN no encerramento.
    protected static final int MAX_FIN_RETRIES = 20;

    // Métricas de desempenho (lidas pelo relatório).
    protected long bytesEnviados = 0;   // goodput: bytes úteis transferidos
    protected int retransmissoes = 0;   // número total de retransmissões

    public Sender(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    // Serializa o pacote (cabeçalho + payload) e o envia ao receiver.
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

    // Recebe um pacote de controle (ACK/NACK).
    // Retorna null em timeout ou quando o CRC32 é inválido — nesses casos o
    // pacote é descartado e a retransmissão fica a cargo do timeout do sender.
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

    // Encerramento two-way: envia FIN (Length=0) e aguarda FIN+ACK,
    // retransmitindo enquanto a confirmação não chega.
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
        // Sem confirmação após as tentativas: encerra mesmo assim.
    }

    // Imprime as métricas (bytes, tempo, throughput e retransmissões).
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
