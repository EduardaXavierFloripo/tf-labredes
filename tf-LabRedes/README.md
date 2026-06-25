# SRTP — Simple Reliable Transport Protocol

Protocolo de transporte confiável sobre UDP, com três variantes de controle de
erros e fluxo selecionáveis em tempo de execução: **Stop-and-Wait (saw)**,
**Go-Back-N (gbn)** e **Selective Repeat (sr)**. O mesmo binário atende aos três
modos e aos dois papéis (sender e receiver).

## Compilação

Requer JDK 17 ou superior (usa `switch` de expressão e text blocks).

```bash
cd tf-LabRedes
javac -d out $(find src -name '*.java')
```

## Execução

```bash
# Receiver: escuta na porta P
java -cp out srtp.Main --listen --port <P> --mode <saw|gbn|sr> [--window N] [--out arquivo]

# Sender: conecta na porta P e escuta ACKs/NACKs em P+1
java -cp out srtp.Main --host <ip> --port <P> --file <arquivo> --mode <saw|gbn|sr> [--window N]
```

### Exemplo

```bash
# Máquina A (receiver), porta 6000, modo Go-Back-N, janela 16
java -cp out srtp.Main --listen --port 6000 --mode gbn --window 16 --out recebido.dat

# Máquina B (sender) enviando para a máquina A
java -cp out srtp.Main --host 192.168.1.10 --port 6000 --file arquivo.bin --mode gbn --window 16
```

O receiver e o sender devem usar o **mesmo modo**. Ao final, o sender imprime
uma linha `[STATS]` com bytes transferidos, tempo, throughput e número de
retransmissões — usada para a coleta de dados do relatório.

## Argumentos

| Argumento   | Papel    | Obrigatório | Descrição |
|-------------|----------|:-----------:|-----------|
| `--listen`  | receiver | sim         | Coloca o processo em modo receiver (escuta na porta P). |
| `--host`    | sender   | sim         | IP do receiver. |
| `--port`    | ambos    | sim         | Porta P. O sender envia dados para P e escuta controle em P+1. |
| `--file`    | sender   | sim         | Caminho do arquivo a transferir. |
| `--mode`    | ambos    | não (saw)   | Variante do protocolo: `saw`, `gbn` ou `sr`. |
| `--window`  | ambos    | não (8)     | Janela proposta no handshake (efetiva = menor dos dois lados). Máx. 255. |
| `--out`     | receiver | não         | Arquivo de saída (padrão `arquivo_recebido.dat`). |

## Modelo de portas

- O receiver escuta na porta **P**.
- O sender envia dados para **P** e escuta ACKs/NACKs em **P+1**.

Em testes na mesma máquina (loopback), o receiver ocupa P e o sender ocupa P+1;
use valores de P que não colidam (ex.: receiver em 6000, próximo teste em 6100).

## Estrutura do código

```
src/srtp/
├── Main.java                 # parsing de argumentos e seleção de modo/papel
├── connection/
│   ├── ConnectionInfo.java   # dados da sessão (host, porta remota, janela)
│   └── Handshake.java        # three-way handshake (com timeout/retransmissão)
├── file/FileManager.java     # leitura, fragmentação em chunks de 255B e remontagem
├── packet/RTPPacket.java     # cabeçalho de 9 bytes (SEQ/SYN/FIN/ACK/NACK/Length/CRC32)
├── protocol/
│   ├── Sender.java / Receiver.java                 # bases (envio, controle, FIN, métricas)
│   ├── StopAndWaitSender.java / ...Receiver.java
│   ├── GoBackNSender.java / ...Receiver.java
│   └── SelectiveRepeatSender.java / ...Receiver.java
└── util/CRCUtil.java         # cálculo/validação de CRC32
```
