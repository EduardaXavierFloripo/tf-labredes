package srtp.protocol;

import java.net.DatagramSocket;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Sender Stop-and-Wait: transmite um pacote por vez e aguarda o ACK
 * correspondente antes de enviar o próximo. Se o ACK não chega em 100ms, o
 * pacote é retransmitido.
 */
public class StopAndWaitSender extends Sender {

    public StopAndWaitSender(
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

        long inicio = System.nanoTime();

        int seq = 0;

        for (byte[] chunk : chunks) {

            RTPPacket packet = new RTPPacket();
            packet.setSeq(seq);
            packet.setPayload(chunk);
            CRCUtil.attachCRC(packet);

            boolean primeiraTentativa = true;
            boolean ackReceived = false;

            while (!ackReceived) {

                sendPacket(packet);

                if (!primeiraTentativa)
                    retransmissoes++;

                primeiraTentativa = false;

                System.out.println("[SAW] Enviado SEQ=" + seq);

                RTPPacket ack = receiveControl();

                // Timeout ou CRC inválido: retransmite.
                if (ack == null)
                    continue;

                // Ignora SYN+ACK atrasado do handshake.
                if (ack.isSyn())
                    continue;

                if (ack.isAckFlag() && ack.getAck() == seq) {
                    System.out.println("[SAW] ACK=" + seq);
                    ackReceived = true;
                }
            }

            seq = (seq + 1) % SEQ_SPACE;
        }

        closeConnection();

        printStats(System.nanoTime() - inicio);
    }
}
