
package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.*;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class SelectiveRepeatReceiver extends Receiver {

    private static final int BUFFER_SIZE = 1024;

    public SelectiveRepeatReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        List<byte[]> deliveredChunks =
                new ArrayList<>();

        Map<Integer, byte[]> receiveBuffer =
                new HashMap<>();

        int expectedSeq = 0;

        boolean finished = false;

        while (!finished) {

            byte[] buffer =
                    new byte[BUFFER_SIZE];

            DatagramPacket udpPacket =
                    new DatagramPacket(
                            buffer,
                            buffer.length);

            socket.receive(udpPacket);

            byte[] packetBytes =
                    Arrays.copyOf(
                            udpPacket.getData(),
                            udpPacket.getLength());

            RTPPacket packet =
                    RTPPacket.fromBytes(
                            packetBytes);

            if (!CRCUtil.validate(packet)) {

                System.out.println(
                        "[SR-RECEIVER] CRC inválido");

                continue;
            }

            int seq =
                    packet.getSeq();

            receiveBuffer.put(
                    seq,
                    packet.getPayload());

            System.out.println(
                    "[SR-RECEIVER] Recebido SEQ="
                            + seq);

            // ACK individual

            RTPPacket ack =
                    new RTPPacket();

            ack.setAckFlag(true);

            ack.setAck(seq);

            CRCUtil.attachCRC(ack);

            byte[] ackBytes =
                    ack.toBytes();

            DatagramPacket ackPacket =
                    new DatagramPacket(
                            ackBytes,
                            ackBytes.length,
                            connection.getIpRemoto(),
                            connection.getPortaRemota());

            socket.send(ackPacket);

            // entrega em ordem

            while (
                    receiveBuffer.containsKey(
                            expectedSeq)) {

                deliveredChunks.add(
                        receiveBuffer.remove(
                                expectedSeq));

                expectedSeq++;

                expectedSeq %= 16384;
            }

            if (packet.getLength()
                    < FileManager.CHUNK_SIZE) {

                finished = true;
            }
        }

        byte[] rebuilt =
                FileManager.mergeChunks(
                        deliveredChunks);

        FileManager.writeFile(
                destinationPath,
                rebuilt);

        System.out.println(
                "[SR-RECEIVER] Arquivo salvo.");
    }
}

