package srtp.protocol;

import java.net.DatagramSocket;
import srtp.connection.ConnectionInfo;

public abstract class Receiver {
    protected DatagramSocket socket;

    protected ConnectionInfo connection;

    public Receiver(
            DatagramSocket socket,
            ConnectionInfo connection) {

        this.socket = socket;
        this.connection = connection;
    }

    public abstract void receiveFile(
            String destinationPath)
            throws Exception;
}
