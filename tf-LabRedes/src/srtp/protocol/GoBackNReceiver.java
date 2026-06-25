package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

public class GoBackNReceiver extends Receiver {

    public GoBackNReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        socket.setSoTimeout(0);

        List<byte[]> receivedChunks =
                new ArrayList<>();

        int expectedSeq = 0;

        boolean finished = false;

        while (!finished) {

            RTPPacket packet = receivePacket();

            if (packet == null)
                continue;

            if (packet.getSeq() == expectedSeq) {

                receivedChunks.add(packet.getPayload());

                System.out.println("[GBN-RECEIVER] Recebido SEQ=" + expectedSeq);

                sendAck(expectedSeq);

                if (packet.getLength() < FileManager.CHUNK_SIZE)
                    finished = true;

                expectedSeq = (expectedSeq + 1) % SEQ_SPACE;

            } else {

                System.out.println(
                        "[GBN-RECEIVER] Fora de ordem (SEQ=" + packet.getSeq()
                                + "). NACK=" + expectedSeq);

                sendNack(expectedSeq);
            }
        }

        FileManager.writeFile(
                destinationPath,
                FileManager.mergeChunks(receivedChunks));

        System.out.println("[GBN-RECEIVER] Arquivo salvo em: " + destinationPath);

        ackFinAndClose();
    }
}
