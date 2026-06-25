package srtp.connection;

import java.net.InetAddress;

public class ConnectionInfo {

    private InetAddress ipRemoto;

    private int portaRemota;

    private int janelaNegociada;

    public ConnectionInfo(
            InetAddress remoteAddress,
            int remotePort,
            int negotiatedWindow) {

        this.ipRemoto = remoteAddress;
        this.portaRemota = remotePort;
        this.janelaNegociada = negotiatedWindow;
    }

    public InetAddress getIpRemoto() {
        return ipRemoto;
    }

    public int getPortaRemota() {
        return portaRemota;
    }

    public int getJanelaNegociada() {
        return janelaNegociada;
    }
}
