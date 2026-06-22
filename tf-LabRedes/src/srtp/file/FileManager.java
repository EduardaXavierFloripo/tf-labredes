
package srtp.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class FileManager {

    
     //Tamanho máximo do payload definido pelo protocolo.
    
    public static final int CHUNK_SIZE = 255;

   
     //Lê um arquivo inteiro para memória.
     //@param filePath caminho do arquivo
     //@return conteúdo do arquivo em bytes
     
    public static byte[] readFile(String filePath)
            throws IOException {

        return Files.readAllBytes(
                Path.of(filePath));
    }

    
     //Divide um vetor de bytes em blocos de 255 bytes.
     //@param data conteúdo do arquivo
     //@return lista de chunks
     
    public static List<byte[]> splitIntoChunks(
            byte[] data) {

        List<byte[]> chunks =
                new ArrayList<>();

        int offset = 0;

        while (offset < data.length) {

            int currentChunkSize =
                    Math.min(
                            CHUNK_SIZE,
                            data.length - offset);

            byte[] chunk =
                    new byte[currentChunkSize];

            System.arraycopy(
                    data,
                    offset,
                    chunk,
                    0,
                    currentChunkSize);

            chunks.add(chunk);

            offset += currentChunkSize;
        }

        
         // Arquivo múltiplo exato de 255 bytes.
         // Precisamos enviar posteriormente um pacote com Length = 0.
         
        if (data.length % CHUNK_SIZE == 0) {

            chunks.add(new byte[0]);
        }

        return chunks;
    }

        // Salva bytes em um arquivo.
        //@param filePath caminho de destino
        // @param data conteúdo
     
    public static void writeFile(
            String filePath,
            byte[] data)
            throws IOException {

        Files.write(
                Path.of(filePath),
                data);
    }

    /**
     * Junta vários chunks em um único vetor.
     *
     * @param chunks lista de blocos recebidos
     * @return arquivo reconstruído
     */
    public static byte[] mergeChunks(
            List<byte[]> chunks)
            throws IOException {

        int totalSize = 0;

        for (byte[] chunk : chunks) {
            totalSize += chunk.length;
        }

        byte[] result =
                new byte[totalSize];

        int offset = 0;

        for (byte[] chunk : chunks) {

            System.arraycopy(
                    chunk,
                    0,
                    result,
                    offset,
                    chunk.length);

            offset += chunk.length;
        }

        return result;
    }
}

