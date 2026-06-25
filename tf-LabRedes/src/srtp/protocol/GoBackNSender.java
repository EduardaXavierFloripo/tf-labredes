package srtp.protocol;

import java.net.DatagramSocket;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class GoBackNSender extends Sender {

    public GoBackNSender(
            DatagramSocket socket,
            ConnectionInfo connection)
            throws Exception {

        super(socket, connection);

        socket.setSoTimeout(TIMEOUT);
    }

    @Override
    public void sendFile(String filePath)
            throws Exception {

        byte[] fileData =
                FileManager.readFile(filePath);

        List<byte[]> chunks =
                FileManager.splitIntoChunks(fileData);

        bytesEnviados = fileData.length;

        int windowSize =
                connection.getJanelaNegociada();

        long inicio = System.nanoTime();

        int base = 0;
        int nextSeqNum = 0;
        int nackTratado = -1;

        while (base < chunks.size()) {

            // ENVIA DENTRO DA JANELA
            while (nextSeqNum < base + windowSize
                    && nextSeqNum < chunks.size()) {

                sendPacket(buildDataPacket(nextSeqNum, chunks));
                System.out.println("[GBN] Enviado SEQ=" + nextSeqNum);
                nextSeqNum++;
            }

            RTPPacket resp = receiveControl();

            // TIMEOUT
            if (resp == null) {
                System.out.println("[GBN] Timeout. Retransmitindo janela.");
                retransmitWindow(base, nextSeqNum, chunks);
                continue;
            }

            if (resp.isSyn())
                continue;

            // NACK
            if (resp.isNack()) {
                if (base != nackTratado) {
                    System.out.println("[GBN] NACK=" + resp.getAck());
                    retransmitWindow(base, nextSeqNum, chunks);
                    nackTratado = base;
                }
                continue;
            }

            // ACK CUMULATIVO
            if (resp.isAckFlag()) {

                int candidate = resp.getAck() + 1;

                if (candidate > base) {
                    base = candidate;
                    nackTratado = -1;
                    System.out.println("[GBN] ACK=" + resp.getAck());
                }
            }
        }

        closeConnection();

        printStats(System.nanoTime() - inicio);
    }

    private void retransmitWindow(int base, int nextSeqNum, List<byte[]> chunks)
            throws Exception {

        for (int i = base; i < nextSeqNum; i++) {
            sendPacket(buildDataPacket(i, chunks));
            retransmissoes++;
        }
    }

    private RTPPacket buildDataPacket(int seq, List<byte[]> chunks)
            throws Exception {

        RTPPacket packet = new RTPPacket();
        packet.setSeq(seq);
        packet.setPayload(chunks.get(seq));
        CRCUtil.attachCRC(packet);
        return packet;
    }
}
