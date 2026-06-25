package srtp.util;

import srtp.packet.RTPPacket;

import java.io.IOException;
import java.util.zip.CRC32;

public class CRCUtil {

    public static long calculate(RTPPacket packet)
            throws IOException {

        CRC32 crc = new CRC32();

        byte[] data = packet.buildPacketWithoutCRC();

        crc.update(data);

        return crc.getValue();
    }

    public static void attachCRC(RTPPacket packet)
            throws IOException {

        long crcValue = calculate(packet);

        packet.setCrc32(crcValue);
    }

    public static boolean validate(RTPPacket packet)
            throws IOException {

        long receivedCRC = packet.getCrc32();

        long calculatedCRC = calculate(packet);

        return receivedCRC == calculatedCRC;
    }
}
