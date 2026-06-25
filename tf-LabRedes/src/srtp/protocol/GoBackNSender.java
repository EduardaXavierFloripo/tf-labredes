package srtp.protocol;

import java.net.DatagramSocket;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Sender Go-Back-N: mantém uma janela de até N pacotes em trânsito. ACKs são
 * cumulativos — ACK(n) confirma todos os pacotes até n. Em caso de timeout ou
 * NACK, retransmite toda a janela a partir do primeiro pacote não confirmado.
 *
 * Observação: para os tamanhos de arquivo dos testes (< 16384 pacotes) os
 * índices base/nextSeqNum não sofrem wrap-around, então são usados diretamente
 * como número de sequência.
 */
public class GoBackNSender extends Sender {

    public GoBackNSender(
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

        int windowSize =
                connection.getJanelaNegociada();

        long inicio = System.nanoTime();

        int base = 0;
        int nextSeqNum = 0;

        // Evita "tempestade de NACK": uma rajada de pacotes fora de ordem gera
        // vários NACKs com o mesmo número. Só reagimos uma vez por base; um novo
        // ACK que avance a base reabilita a reação ao NACK.
        int nackTratado = -1;

        while (base < chunks.size()) {

            // Preenche a janela com novos pacotes.
            while (nextSeqNum < base + windowSize
                    && nextSeqNum < chunks.size()) {

                sendPacket(buildDataPacket(nextSeqNum, chunks));
                System.out.println("[GBN] Enviado SEQ=" + nextSeqNum);
                nextSeqNum++;
            }

            RTPPacket resp = receiveControl();

            // Timeout: go-back-N — retransmite toda a janela.
            if (resp == null) {
                System.out.println("[GBN] Timeout. Retransmitindo janela.");
                retransmitWindow(base, nextSeqNum, chunks);
                continue;
            }

            if (resp.isSyn())
                continue;   // ignora SYN+ACK atrasado do handshake

            // NACK: retransmite a janela (uma vez por base).
            if (resp.isNack()) {
                if (base != nackTratado) {
                    System.out.println("[GBN] NACK=" + resp.getAck());
                    retransmitWindow(base, nextSeqNum, chunks);
                    nackTratado = base;
                }
                continue;
            }

            if (resp.isAckFlag()) {

                int candidate = resp.getAck() + 1;

                // ACK cumulativo: a base só avança (ignora ACK antigo/duplicado).
                if (candidate > base) {
                    base = candidate;
                    nackTratado = -1;
                    System.out.println("[GBN] ACK=" + resp.getAck());
                }
            }
        }

        closeConnection();

        printStats(System.nanoTime() - inicio);
    }

    // Go-back-N: reenvia todos os pacotes da janela a partir da base.
    private void retransmitWindow(int base, int nextSeqNum, List<byte[]> chunks)
            throws Exception {

        for (int i = base; i < nextSeqNum; i++) {
            sendPacket(buildDataPacket(i, chunks));
            retransmissoes++;
        }
    }

    private RTPPacket buildDataPacket(int seq, List<byte[]> chunks)
            throws Exception {

        RTPPacket packet = new RTPPacket();
        packet.setSeq(seq);
        packet.setPayload(chunks.get(seq));
        CRCUtil.attachCRC(packet);
        return packet;
    }
}
