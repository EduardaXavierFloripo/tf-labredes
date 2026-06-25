package srtp.protocol;

import java.net.DatagramSocket;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Sender Selective Repeat: mantém uma janela de até N pacotes em trânsito, com
 * um temporizador individual por pacote. ACKs são individuais — ACK(n) confirma
 * apenas o pacote n. Em caso de timeout individual ou NACK, retransmite somente
 * o pacote não confirmado correspondente.
 *
 * O socket usa um timeout curto (poll) para que os temporizadores individuais
 * possam ser verificados sem bloquear até 100ms a cada iteração.
 */
public class SelectiveRepeatSender extends Sender {

    private static final int POLL = 20;

    public SelectiveRepeatSender(
            DatagramSocket socket,
            ConnectionInfo connection)
            throws Exception {

        super(socket, connection);

        socket.setSoTimeout(POLL);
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

        Set<Integer> ackedPackets = new HashSet<>();
        Map<Integer, RTPPacket> sentPackets = new HashMap<>();
        Map<Integer, Long> timers = new HashMap<>();

        while (base < chunks.size()) {

            // Envia novos pacotes dentro da janela.
            while (nextSeqNum < base + windowSize
                    && nextSeqNum < chunks.size()) {

                RTPPacket packet =
                        buildDataPacket(nextSeqNum, chunks);

                sendPacket(packet);
                sentPackets.put(nextSeqNum, packet);
                timers.put(nextSeqNum, System.currentTimeMillis());

                System.out.println("[SR] Enviado SEQ=" + nextSeqNum);
                nextSeqNum++;
            }

            // Recebe ACK ou NACK (null = nada chegou neste poll).
            RTPPacket resp = receiveControl();

            if (resp != null && !resp.isSyn()) {

                if (resp.isNack()) {

                    // Retransmite apenas o pacote faltante indicado.
                    int faltante = resp.getAck();

                    if (!ackedPackets.contains(faltante)
                            && sentPackets.containsKey(faltante)) {

                        sendPacket(sentPackets.get(faltante));
                        timers.put(faltante, System.currentTimeMillis());
                        retransmissoes++;
                        System.out.println("[SR] NACK -> retransmite SEQ=" + faltante);
                    }

                } else if (resp.isAckFlag()) {

                    ackedPackets.add(resp.getAck());
                    System.out.println("[SR] ACK=" + resp.getAck());

                    // Desliza a base sobre os pacotes já confirmados.
                    while (ackedPackets.contains(base))
                        base++;
                }
            }

            // Verifica os temporizadores individuais.
            long agora = System.currentTimeMillis();

            for (int seq = base; seq < nextSeqNum; seq++) {

                if (ackedPackets.contains(seq))
                    continue;

                Long inicioTimer = timers.get(seq);

                if (inicioTimer != null
                        && agora - inicioTimer >= TIMEOUT) {

                    sendPacket(sentPackets.get(seq));
                    timers.put(seq, System.currentTimeMillis());
                    retransmissoes++;
                    System.out.println("[SR] Timeout -> retransmite SEQ=" + seq);
                }
            }
        }

        closeConnection();

        printStats(System.nanoTime() - inicio);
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
