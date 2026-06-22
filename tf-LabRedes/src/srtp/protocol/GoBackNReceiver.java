
package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class GoBackNReceiver extends Receiver {

    private static final int BUFFER_SIZE = 1024;

    public GoBackNReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        List<byte[]> receivedChunks =
                new ArrayList<>();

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
                    new byte[udpPacket.getLength()];

            System.arraycopy(
                    udpPacket.getData(),
                    0,
                    packetBytes,
                    0,
                    udpPacket.getLength());

            RTPPacket packet =
                    RTPPacket.fromBytes(
                            packetBytes);

            // VALIDA CRC

            if (!CRCUtil.validate(packet)) {

                System.out.println(
                        "[GBN-RECEIVER] CRC inválido.");

                continue;
            }

            // PACOTE ESPERADO

            if (packet.getSeq() == expectedSeq) {

                receivedChunks.add(
                        packet.getPayload());

                System.out.println(
                        "[GBN-RECEIVER] Recebido SEQ="
                                + packet.getSeq());

                expectedSeq++;

                expectedSeq %= 16384;
            }

            // ACK CUMULATIVO

            RTPPacket ack =
                    new RTPPacket();

            ack.setAckFlag(true);

            
             //ACK do último pacote recebido
             //corretamente em sequência.
             
            ack.setAck(
                    (expectedSeq - 1 + 16384)
                            % 16384);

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

            System.out.println(
                    "[GBN-RECEIVER] ACK="
                            + ack.getAck());

            // FIM DO ARQUIVO

            if (packet.getLength()
                    < FileManager.CHUNK_SIZE) {

                finished = true;
            }
        }

        byte[] rebuilt =
                FileManager.mergeChunks(
                        receivedChunks);

        FileManager.writeFile(
                destinationPath,
                rebuilt);

        System.out.println(
                "[GBN-RECEIVER] Arquivo salvo em "
                        + destinationPath);
    }
}
