package com.stockfish.chessmind;
import android.content.Context;
import java.io.*;

public class StockfishEngine {
    private Process process;
    private BufferedWriter input;
    private BufferedReader output;

    public boolean start(Context context) {
        try {
            File binary = new File(context.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
            if (!binary.exists()) return false;
            process = new ProcessBuilder(binary.getAbsolutePath()).redirectErrorStream(true).start();
            input = new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));
            output = new BufferedReader(new InputStreamReader(process.getInputStream()));
            send("uci");
            return true;
        } catch (Exception e) { stop(); return false; }
    }
    public void send(String command) throws Exception {
        if (input == null) throw new IllegalStateException("Stockfish is not running");
        input.write(command); input.newLine(); input.flush();
    }
    public String readUntil(String marker) throws Exception {
        if (output == null) throw new IllegalStateException("Stockfish is not running");
        StringBuilder result = new StringBuilder();
        String line;
        while ((line = output.readLine()) != null) {
            result.append(line).append('\n');
            if (line.startsWith(marker)) break;
        }
        return result.toString();
    }
    public void stop() {
        try { if (input != null) { send("quit"); input.close(); } } catch (Exception ignored) {}
        try { if (process != null) process.destroy(); } catch (Exception ignored) {}
        process = null; input = null; output = null;
    }
}
