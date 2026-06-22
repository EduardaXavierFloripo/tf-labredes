package srtp.connection;

import java.net.InetAddress;

//funciona como uma "ficha para a conexão", já que depois que o handshake termina precisa ter um lugar para guardar as informações da sessão
public class ConnectionInfo {
    private InetAddress ipRemoto;//guarda o ip do outro lado da conexão

    private int portaRemota;//guarda a porta UDP do outro lado

    private int janelaNegociada;//Guarda a janela negociada durante o handshake.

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

