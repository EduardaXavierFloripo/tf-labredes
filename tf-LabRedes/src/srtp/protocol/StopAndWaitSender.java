package srtp.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.List;
import srtp.connection.ConnectionInfo;
import srtp.file.FileManager;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

public class StopAndWaitSender extends Sender {

    private static final int TIMEOUT = 100;
    private static final int BUFFER_SIZE = 1024;

    public StopAndWaitSender(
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

        int seq = 0;

        for (byte[] chunk : chunks) {

            boolean ackReceived = false;

            RTPPacket packet =
                    new RTPPacket();

            packet.setSeq(seq);

            packet.setPayload(chunk);

            CRCUtil.attachCRC(packet);

            byte[] packetData =
                    packet.toBytes();

            while (!ackReceived) {

                try {

                    DatagramPacket udpPacket =
                            new DatagramPacket(
                                    packetData,
                                    packetData.length,
                                    connection.getIpRemoto(),
                                    connection.getPortaRemota());

                    socket.send(udpPacket);

                    System.out.println(
                            "[SENDER] Pacote enviado SEQ="
                                    + seq);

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

                    if (!CRCUtil.validate(ack)) {

                        System.out.println(
                                "[SENDER] ACK com CRC inválido");

                        continue;
                    }

                    if (ack.isAckFlag()
                            && ack.getAck() == seq) {

                        System.out.println(
                                "[SENDER] ACK recebido para SEQ="
                                        + seq);

                        ackReceived = true;
                    }

                } catch (java.net.SocketTimeoutException e) {

                    System.out.println(
                            "[SENDER] Timeout do pacote "
                                    + seq
                                    + ". Retransmitindo...");
                }
            }

            seq++;

            seq %= 16384;
        }

        System.out.println(
                "[SENDER] Arquivo enviado com sucesso");
    }
}

