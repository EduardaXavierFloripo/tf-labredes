package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class GoBackNSender extends Sender {

    private static final int TIMEOUT = 100;
    private static final int BUFFER_SIZE = 1024;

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

        int windowSize =
                connection.getJanelaNegociada();

        int base = 0;
        int nextSeqNum = 0;

        while (base < chunks.size()) {

            while (nextSeqNum < base + windowSize
                    && nextSeqNum < chunks.size()) {

                RTPPacket packet =
                        new RTPPacket();

                packet.setSeq(nextSeqNum);

                packet.setPayload(
                        chunks.get(nextSeqNum));

                CRCUtil.attachCRC(packet);

                byte[] packetBytes =
                        packet.toBytes();

                DatagramPacket udpPacket =
                        new DatagramPacket(
                                packetBytes,
                                packetBytes.length,
                                connection.getIpRemoto(),
                                connection.getPortaRemota());

                socket.send(udpPacket);

                System.out.println(
                        "[GBN] Enviado SEQ="
                                + nextSeqNum);

                nextSeqNum++;
            }

            try {

                byte[] buffer =
                        new byte[BUFFER_SIZE];

                DatagramPacket ackDatagram =
                        new DatagramPacket(
                                buffer,
                                buffer.length);

                socket.receive(ackDatagram);

                byte[] ackBytes =
                        new byte[ackDatagram.getLength()];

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

                    base =
                            ack.getAck() + 1;

                    System.out.println(
                            "[GBN] ACK="
                                    + ack.getAck());
                }

            } catch (SocketTimeoutException e) {

                System.out.println(
                        "[GBN] Timeout.");

                for (int i = base;
                     i < nextSeqNum;
                     i++) {

                    RTPPacket packet =
                            new RTPPacket();

                    packet.setSeq(i);

                    packet.setPayload(
                            chunks.get(i));

                    CRCUtil.attachCRC(packet);

                    byte[] packetBytes =
                            packet.toBytes();

                    DatagramPacket udpPacket =
                            new DatagramPacket(
                                    packetBytes,
                                    packetBytes.length,
                                    connection.getIpRemoto(),
                                    connection.getPortaRemota());

                    socket.send(udpPacket);

                    System.out.println(
                            "[GBN] Retransmitido SEQ="
                                    + i);
                }
            }
        }

        System.out.println(
                "[GBN] Arquivo enviado.");
    }
}