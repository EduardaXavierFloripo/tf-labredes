package srtp.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class FileManager {

    public static final int CHUNK_SIZE = 255;

    public static byte[] readFile(String filePath)
            throws IOException {

        return Files.readAllBytes(
                Path.of(filePath));
    }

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

        if (data.length % CHUNK_SIZE == 0) {

            chunks.add(new byte[0]);
        }

        return chunks;
    }

    public static void writeFile(
            String filePath,
            byte[] data)
            throws IOException {

        Files.write(
                Path.of(filePath),
                data);
    }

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
