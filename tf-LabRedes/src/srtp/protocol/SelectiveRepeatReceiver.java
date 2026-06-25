package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

public class SelectiveRepeatReceiver extends Receiver {

    public SelectiveRepeatReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        socket.setSoTimeout(0);

        List<byte[]> deliveredChunks =
                new ArrayList<>();

        Map<Integer, byte[]> receiveBuffer =
                new HashMap<>();

        int expectedSeq = 0;

        int lastSeq = -1;

        boolean finished = false;

        while (!finished) {

            RTPPacket packet = receivePacket();

            if (packet == null)
                continue;

            int seq = packet.getSeq();

            if (packet.getLength() < FileManager.CHUNK_SIZE)
                lastSeq = seq;

            receiveBuffer.put(seq, packet.getPayload());

            System.out.println("[SR-RECEIVER] Recebido SEQ=" + seq);

            // ACK INDIVIDUAL
            sendAck(seq);

            // LACUNA: NACK do faltante
            if (seq > expectedSeq) {
                System.out.println("[SR-RECEIVER] Lacuna. NACK=" + expectedSeq);
                sendNack(expectedSeq);
            }

            // ENTREGA EM ORDEM
            while (receiveBuffer.containsKey(expectedSeq)) {
                deliveredChunks.add(receiveBuffer.remove(expectedSeq));
                expectedSeq = (expectedSeq + 1) % SEQ_SPACE;
            }

            if (lastSeq >= 0 && expectedSeq > lastSeq)
                finished = true;
        }

        FileManager.writeFile(
                destinationPath,
                FileManager.mergeChunks(deliveredChunks));

        System.out.println("[SR-RECEIVER] Arquivo salvo em: " + destinationPath);

        ackFinAndClose();
    }
}
