package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

/**
 * Receiver Go-Back-N: aceita apenas o pacote na ordem esperada e responde com
 * ACK cumulativo. Pacotes fora de ordem são descartados e sinalizados com um
 * NACK contendo o número do pacote esperado, conforme a especificação.
 */
public class GoBackNReceiver extends Receiver {

    public GoBackNReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        socket.setSoTimeout(0);   // bloqueia indefinidamente por dados

        List<byte[]> receivedChunks =
                new ArrayList<>();

        int expectedSeq = 0;

        boolean finished = false;

        while (!finished) {

            RTPPacket packet = receivePacket();

            // CRC inválido: descarta silenciosamente.
            if (packet == null)
                continue;

            if (packet.getSeq() == expectedSeq) {

                receivedChunks.add(packet.getPayload());

                System.out.println("[GBN-RECEIVER] Recebido SEQ=" + expectedSeq);

                // ACK cumulativo do último pacote recebido em ordem.
                sendAck(expectedSeq);

                // Fim de stream detectado apenas na entrega em ordem.
                if (packet.getLength() < FileManager.CHUNK_SIZE)
                    finished = true;

                expectedSeq = (expectedSeq + 1) % SEQ_SPACE;

            } else {

                // Fora de ordem: descarta e pede o pacote esperado via NACK.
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
