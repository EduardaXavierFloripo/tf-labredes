package srtp.packet;

import java.io.*;
import java.util.Arrays;

public class RTPPacket {

    private int seq;            // 14 bits
    private boolean syn;        // 1 bit
    private boolean fin;        // 1 bit

    private int ack;            // 14 bits
    private boolean ackFlag;    // 1 bit
    private boolean nack;       // 1 bit

    private int length;         // 8 bits

    private long crc32;         // 32 bits

    private byte[] payload;

    public RTPPacket() {
        this.payload = new byte[0];
    }

    // cria os 9 bytes do cabeçalho
    public byte[] buildHeader() throws IOException {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);

        int word1 = 0; // cria os primeiros 16 bits

        if (syn)
            word1 = word1 | (1 << 15); // liga o bit 15 - se for true ativa o syn

        if (fin)
            word1 = word1 | (1 << 14); // liga o bit 14 - se for true ativa o fin

        word1 =  word1 | (seq & 0x3FFF); // coloca o número de sequencias nos 14 bits restantes

        dos.writeShort(word1);

        int word2 = 0; // cria ack flag, ack, nack 

        if (ackFlag)
            word2 = word2 | (1 << 15);

        if (nack)
            word2 = word2 | (1 << 14);

        word2 = word2 | (ack & 0x3FFF); // insere o ack 

        dos.writeShort(word2);

        dos.writeByte(length); // tamanho do cabeçalho de 8 bits (1byte) 

        dos.writeInt((int) crc32); // adiciona os 4 bytes do crc (verifica se os dados chegaram íntegros na rede)

        return baos.toByteArray();
    }

    // tranforma o pacote inteiro em bytes (cabeçalho + payload = pacote UDP)
    public byte[] toBytes() throws IOException {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        baos.write(buildHeader());

        if (payload != null)
            baos.write(payload);

        return baos.toByteArray();
    }

    // transforma bytes em um objeto (pacote)
    public static RTPPacket fromBytes(byte[] data) throws IOException {

        RTPPacket packet = new RTPPacket();

        DataInputStream dis =
                new DataInputStream(
                        new ByteArrayInputStream(data));

        int word1 = dis.readUnsignedShort();

        packet.syn = ((word1 >> 15) & 1) == 1;
        packet.fin = ((word1 >> 14) & 1) == 1;
        packet.seq = word1 & 0x3FFF;

        int word2 = dis.readUnsignedShort();

        packet.ackFlag = ((word2 >> 15) & 1) == 1;
        packet.nack = ((word2 >> 14) & 1) == 1;
        packet.ack = word2 & 0x3FFF;

        packet.length = dis.readUnsignedByte();

        packet.crc32 =
                Integer.toUnsignedLong(
                        dis.readInt());

       int remainingBytes = dis.available();

        packet.payload =
                new byte[remainingBytes];

        if (remainingBytes > 0) {
            dis.readFully(packet.payload);
        }
        return packet;
    }

    // método para calculo do crc 
    public byte[] buildPacketWithoutCRC() throws IOException {

        ByteArrayOutputStream baos =
                new ByteArrayOutputStream();

        DataOutputStream dos =
                new DataOutputStream(baos);

        int word1 = 0;

        if (syn)
            word1 |= (1 << 15);

        if (fin)
            word1 |= (1 << 14);

        word1 |= (seq & 0x3FFF);

        dos.writeShort(word1);

        int word2 = 0;

        if (ackFlag)
            word2 |= (1 << 15);

        if (nack)
            word2 |= (1 << 14);

        word2 |= (ack & 0x3FFF);

        dos.writeShort(word2);

        dos.writeByte(length);

        dos.writeInt(0);

        if (payload != null)
            dos.write(payload);

        return baos.toByteArray();
    }

    @Override
    public String toString() {
        return "RTPPacket{" +
                "seq=" + seq +
                ", syn=" + syn +
                ", fin=" + fin +
                ", ack=" + ack +
                ", ackFlag=" + ackFlag +
                ", nack=" + nack +
                ", length=" + length +
                ", crc32=" + crc32 +
                ", payload=" + Arrays.toString(payload) +
                '}';
    }

    public int getSeq() {
        return seq;
    }

    public void setSeq(int seq) {
        this.seq = seq;
    }

    public boolean isSyn() {
        return syn;
    }

    public void setSyn(boolean syn) {
        this.syn = syn;
    }

    public boolean isFin() {
        return fin;
    }

    public void setFin(boolean fin) {
        this.fin = fin;
    }

    public int getAck() {
        return ack;
    }

    public void setAck(int ack) {
        this.ack = ack;
    }

    public boolean isAckFlag() {
        return ackFlag;
    }

    public void setAckFlag(boolean ackFlag) {
        this.ackFlag = ackFlag;
    }

    public boolean isNack() {
        return nack;
    }

    public void setNack(boolean nack) {
        this.nack = nack;
    }

    public int getLength() {
        return length;
    }

    public void setLength(int length) {

        if (length < 0 || length > 255)
            throw new IllegalArgumentException(
                    "Length deve estar entre 0 e 255");

        this.length = length;
    }

    public long getCrc32() {
        return crc32;
    }

    public void setCrc32(long crc32) {
        this.crc32 = crc32;
    }

    public byte[] getPayload() {
        return payload;
    }

    public void setPayload(byte[] payload) {

        this.payload = payload;

        if (payload != null)
            this.length = payload.length;
    }
}