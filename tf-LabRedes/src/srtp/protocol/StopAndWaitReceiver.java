package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

/**
 * Receiver Stop-and-Wait: aceita apenas o pacote na ordem esperada e o confirma
 * com ACK. Pacotes com CRC inválido são descartados silenciosamente.
 *
 * Uma duplicata de pacote já entregue (SEQ diferente do esperado) é
 * re-confirmada: sem isso, a perda de um ACK levaria o sender a retransmitir
 * indefinidamente um pacote que o receiver continuaria descartando (deadlock).
 */
public class StopAndWaitReceiver extends Receiver {

    public StopAndWaitReceiver(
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

            if (packet.getSeq() != expectedSeq) {

                // Duplicata de pacote já entregue: re-confirma o último
                // recebido em ordem para o sender poder avançar.
                sendAck((expectedSeq - 1 + SEQ_SPACE) % SEQ_SPACE);
                continue;
            }

            receivedChunks.add(packet.getPayload());

            System.out.println("[SAW-RECEIVER] Recebido SEQ=" + packet.getSeq());

            sendAck(packet.getSeq());

            expectedSeq = (expectedSeq + 1) % SEQ_SPACE;

            // Último pacote do stream: Length < 255.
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
