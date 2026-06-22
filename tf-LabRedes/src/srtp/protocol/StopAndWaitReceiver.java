
package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class StopAndWaitReceiver extends Receiver {

    private static final int BUFFER_SIZE = 1024;

    public StopAndWaitReceiver(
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
                        "[RECEIVER] CRC inválido. Pacote descartado.");

                continue;
            }

            // VERIFICA SEQ

            if (packet.getSeq() != expectedSeq) {

                System.out.println(
                        "[RECEIVER] SEQ inesperado. Esperado="
                                + expectedSeq
                                + " Recebido="
                                + packet.getSeq());

                continue;
            }

            System.out.println(
                    "[RECEIVER] Pacote recebido SEQ="
                            + packet.getSeq());

            // SALVA PAYLOAD

            receivedChunks.add(
                    packet.getPayload());

            
            // ENVIA ACK
          

            RTPPacket ack =
                    new RTPPacket();

            ack.setAckFlag(true);

            ack.setAck(
                    packet.getSeq());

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
                    "[RECEIVER] ACK enviado para SEQ="
                            + packet.getSeq());

            expectedSeq++;

            expectedSeq %= 16384;

            
            // ÚLTIMO PACOTE
          

            if (packet.getLength()
                    < FileManager.CHUNK_SIZE) {

                finished = true;
            }
        }

        byte[] rebuiltFile =
                FileManager.mergeChunks(
                        receivedChunks);

        FileManager.writeFile(
                destinationPath,
                rebuiltFile);

        System.out.println(
                "[RECEIVER] Arquivo salvo em: "
                        + destinationPath);
    }
}


