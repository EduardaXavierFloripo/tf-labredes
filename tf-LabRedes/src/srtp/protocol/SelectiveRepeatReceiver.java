package srtp.protocol;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;

/**
 * Receiver Selective Repeat: aceita e bufferiza pacotes fora de ordem dentro da
 * janela, confirmando cada um individualmente (ACK por pacote). Ao detectar uma
 * lacuna (pacote além do esperado), sinaliza a flag NACK carregando o número de
 * sequência do pacote faltante. A entrega à aplicação é feita em ordem, à
 * medida que as lacunas são preenchidas.
 *
 * O fim do stream (Length < 255) só encerra a sessão quando o último pacote é
 * efetivamente entregue em ordem — caso contrário, um último pacote que chega
 * antes de lacunas anteriores encerraria a transferência com o arquivo
 * incompleto.
 */
public class SelectiveRepeatReceiver extends Receiver {

    public SelectiveRepeatReceiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        super(socket, connection);
    }

    @Override
    public void receiveFile(String destinationPath)
            throws Exception {

        socket.setSoTimeout(0);   // bloqueia indefinidamente por dados

        List<byte[]> deliveredChunks =
                new ArrayList<>();

        Map<Integer, byte[]> receiveBuffer =
                new HashMap<>();

        int expectedSeq = 0;

        int lastSeq = -1;         // SEQ do último pacote do stream (Length < 255)

        boolean finished = false;

        while (!finished) {

            RTPPacket packet = receivePacket();

            // CRC inválido: descarta silenciosamente.
            if (packet == null)
                continue;

            int seq = packet.getSeq();

            if (packet.getLength() < FileManager.CHUNK_SIZE)
                lastSeq = seq;

            receiveBuffer.put(seq, packet.getPayload());

            System.out.println("[SR-RECEIVER] Recebido SEQ=" + seq);

            // ACK individual do pacote recebido.
            sendAck(seq);

            // Lacuna: pacote além do esperado → pede o faltante via NACK.
            if (seq > expectedSeq) {
                System.out.println("[SR-RECEIVER] Lacuna. NACK=" + expectedSeq);
                sendNack(expectedSeq);
            }

            // Entrega em ordem tudo o que estiver contíguo a partir do esperado.
            while (receiveBuffer.containsKey(expectedSeq)) {
                deliveredChunks.add(receiveBuffer.remove(expectedSeq));
                expectedSeq = (expectedSeq + 1) % SEQ_SPACE;
            }

            // Encerra apenas quando o último pacote já foi entregue em ordem.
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
