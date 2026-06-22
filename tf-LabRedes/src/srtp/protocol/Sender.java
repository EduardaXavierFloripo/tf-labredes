package srtp.protocol;

import java.net.DatagramSocket;
import srtp.connection.ConnectionInfo;

public abstract class Sender {
    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    public Sender(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    public abstract void sendFile(String filePath)
            throws Exception;
}