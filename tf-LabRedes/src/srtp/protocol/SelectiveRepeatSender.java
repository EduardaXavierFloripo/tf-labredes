
package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class SelectiveRepeatSender extends Sender {

    private static final int TIMEOUT = 100;
    private static final int BUFFER_SIZE = 1024;

    public SelectiveRepeatSender(
            DatagramSocket socket,
            ConnectionInfo connection)
            throws Exception {

        super(socket, connection);

        socket.setSoTimeout(10);
    }

    @Override
    public void sendFile(String filePath)
            throws Exception {

        byte[] fileData =
                FileManager.readFile(filePath);

        List<byte[]> chunks =
                FileManager.splitIntoChunks(fileData);

        int windowSize =
                connection.getJanelaNegociada();

        int base = 0;
        int nextSeqNum = 0;

        Set<Integer> ackedPackets =
                new HashSet<>();

        Map<Integer, RTPPacket> sentPackets =
                new HashMap<>();

        Map<Integer, Long> timers =
                new HashMap<>();

        while (base < chunks.size()) {

            // =====================
            // ENVIA NOVOS PACOTES
            // =====================

            while (nextSeqNum < base + windowSize
                    && nextSeqNum < chunks.size()) {

                RTPPacket packet =
                        new RTPPacket();

                packet.setSeq(nextSeqNum);

                packet.setPayload(
                        chunks.get(nextSeqNum));

                CRCUtil.attachCRC(packet);

                sendPacket(packet);

                sentPackets.put(
                        nextSeqNum,
                        packet);

                timers.put(
                        nextSeqNum,
                        System.currentTimeMillis());

                System.out.println(
                        "[SR-SENDER] Enviado SEQ="
                                + nextSeqNum);

                nextSeqNum++;
            }

            // =====================
            // RECEBE ACKS
            // =====================

            try {

                byte[] buffer =
                        new byte[BUFFER_SIZE];

                DatagramPacket ackDatagram =
                        new DatagramPacket(
                                buffer,
                                buffer.length);

                socket.receive(ackDatagram);

                byte[] ackBytes =
                        new byte[
                                ackDatagram.getLength()
                                ];

                System.arraycopy(
                        ackDatagram.getData(),
                        0,
                        ackBytes,
                        0,
                        ackDatagram.getLength());

                RTPPacket ack =
                        RTPPacket.fromBytes(
                                ackBytes);

                if (!CRCUtil.validate(ack))
                    continue;

                if (ack.isAckFlag()) {

                    int ackNumber =
                            ack.getAck();

                    ackedPackets.add(
                            ackNumber);

                    System.out.println(
                            "[SR-SENDER] ACK="
                                    + ackNumber);

                    while (
                            ackedPackets.contains(
                                    base)) {

                        base++;
                    }
                }

            } catch (SocketTimeoutException ignored) {
            }

            // =====================
            // VERIFICA TIMEOUTS
            // =====================

            long now =
                    System.currentTimeMillis();

            for (int seq = base;
                 seq < nextSeqNum;
                 seq++) {

                if (ackedPackets.contains(seq))
                    continue;

                Long startTime =
                        timers.get(seq);

                if (startTime == null)
                    continue;

                if (now - startTime >= TIMEOUT) {

                    RTPPacket packet =
                            sentPackets.get(seq);

                    sendPacket(packet);

                    timers.put(
                            seq,
                            System.currentTimeMillis());

                    System.out.println(
                            "[SR-SENDER] Retransmitido SEQ="
                                    + seq);
                }
            }
        }

        System.out.println(
                "[SR-SENDER] Arquivo enviado.");
    }

    private void sendPacket(
            RTPPacket packet)
            throws Exception {

        byte[] packetData =
                packet.toBytes();

        DatagramPacket udpPacket =
                new DatagramPacket(
                        packetData,
                        packetData.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota());

        socket.send(udpPacket);
    }
}

