package srtp.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import srtp.connection.ConnectionInfo;
import srtp.packet.RTPPacket;
import srtp.util.CRCUtil;

/**
 * Classe base dos destinatários (receiver) do SRTP.
 *
 * Concentra as operações comuns às três variantes: recepção/validação de
 * pacotes, envio de pacotes de controle (ACK e NACK) e o encerramento two-way
 * (resposta de FIN+ACK ao FIN do sender). Cada variante implementa apenas a
 * sua política de aceitação/entrega em {@link #receiveFile(String)}.
 */
public abstract class Receiver {

    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    protected static final int BUFFER_SIZE = 1024;

    // Espaço de sequência de 14 bits (0..16383).
    protected static final int SEQ_SPACE = 16384;

    protected static final int TIMEOUT = 100;

    // Rodadas ociosas (timeouts consecutivos) toleradas antes de encerrar.
    protected static final int FIN_IDLE_ROUNDS = 10;

    public Receiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    // Recebe e valida um pacote. Retorna null em timeout (quando há SoTimeout)
    // ou quando o CRC32 é inválido — pacote corrompido é descartado
    // silenciosamente, sem envio de NACK (especificação).
    protected RTPPacket receivePacket()
            throws IOException {

        byte[] buffer = new byte[BUFFER_SIZE];

        DatagramPacket dg =
                new DatagramPacket(buffer, buffer.length);

        try {
            socket.receive(dg);
        } catch (SocketTimeoutException e) {
            return null;
        }

        RTPPacket pkt =
                RTPPacket.fromBytes(
                        Arrays.copyOf(dg.getData(), dg.getLength()));

        if (!CRCUtil.validate(pkt))
            return null;

        return pkt;
    }

    // Envia um pacote de controle ao sender.
    // nack=false → ACK (flag ACK ligada); nack=true → NACK (flag NACK ligada).
    // Em ambos os casos o campo ACK carrega o número de sequência relevante.
    protected void sendControl(int seqNumber, boolean nack)
            throws IOException {

        RTPPacket pkt = new RTPPacket();

        pkt.setAckFlag(!nack);
        pkt.setNack(nack);
        pkt.setAck(seqNumber);

        CRCUtil.attachCRC(pkt);

        byte[] data = pkt.toBytes();

        DatagramPacket dg =
                new DatagramPacket(
                        data,
                        data.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota());

        socket.send(dg);
    }

    protected void sendAck(int seq) throws IOException {
        sendControl(seq, false);
    }

    protected void sendNack(int seq) throws IOException {
        sendControl(seq, true);
    }

    // Encerramento two-way: aguarda o FIN do sender e responde FIN+ACK.
    // Enquanto o FIN não chega, reconfirma eventuais retransmissões de dados
    // (o sender ainda não recebeu nosso último ACK) para que ele possa avançar.
    protected void ackFinAndClose()
            throws IOException {

        socket.setSoTimeout(TIMEOUT);

        int idle = 0;

        while (idle < FIN_IDLE_ROUNDS) {

            RTPPacket pkt = receivePacket();

            if (pkt == null) {
                idle++;
                continue;
            }

            idle = 0;

            if (pkt.isFin()) {

                RTPPacket finAck = new RTPPacket();
                finAck.setFin(true);
                finAck.setAckFlag(true);
                CRCUtil.attachCRC(finAck);

                byte[] data = finAck.toBytes();

                socket.send(new DatagramPacket(
                        data,
                        data.length,
                        connection.getIpRemoto(),
                        connection.getPortaRemota()));

                System.out.println("[RECEIVER] FIN recebido. FIN+ACK enviado.");
                return;
            }

            // Retransmissão de dado: reconfirma para o sender destravar.
            sendAck(pkt.getSeq());
        }
    }

    public abstract void receiveFile(String destinationPath)
            throws Exception;
}
