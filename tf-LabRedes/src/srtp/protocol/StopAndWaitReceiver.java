package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

public class StopAndWaitReceiver extends Receiver {

    public StopAndWaitReceiver(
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

            if (packet.getSeq() != expectedSeq) {

                // re-confirma duplicata
                sendAck((expectedSeq - 1 + SEQ_SPACE) % SEQ_SPACE);
                continue;
            }

            receivedChunks.add(packet.getPayload());

            System.out.println("[SAW-RECEIVER] Recebido SEQ=" + packet.getSeq());

            sendAck(packet.getSeq());

            expectedSeq = (expectedSeq + 1) % SEQ_SPACE;

            if (packet.getLength() < FileManager.CHUNK_SIZE)
                finished = true;
        }

        FileManager.writeFile(
                destinationPath,
                FileManager.mergeChunks(receivedChunks));

        System.out.println("[SAW-RECEIVER] Arquivo salvo em: " + destinationPath);

        ackFinAndClose();
    }
}
