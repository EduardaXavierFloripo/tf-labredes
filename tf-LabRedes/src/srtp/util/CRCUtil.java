package srtp.util;

import srtp.packet.RTPPacket;

import java.io.IOException;
import java.util.zip.CRC32;

public class CRCUtil {

    // Calcula o CRC32 de um pacote
    // Cabeçalho + Payload com o campo CRC zerado.
    public static long calculate(RTPPacket packet)
            throws IOException {

        CRC32 crc = new CRC32(); // cria um objeto capaz de calcular crc32

        byte[] data = packet.buildPacketWithoutCRC(); 

        crc.update(data);

        return crc.getValue();
    }

    // Atualiza o campo CRC do pacote.
    public static void attachCRC(RTPPacket packet)
            throws IOException {

        long crcValue = calculate(packet);

        packet.setCrc32(crcValue);
    }

    // Verifica se o CRC recebido é válido.
    public static boolean validate(RTPPacket packet)
            throws IOException {

        long receivedCRC = packet.getCrc32();

        long calculatedCRC = calculate(packet);

        return receivedCRC == calculatedCRC;
    }
}
