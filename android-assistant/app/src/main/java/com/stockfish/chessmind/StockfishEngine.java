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
    /** Set a practical strength preset after UCI handshake completes. */
    public void setStrength(String preset) throws Exception {
        if ("خفيف".equals(preset)) {
            send("setoption name Skill Level value 3");
            send("setoption name UCI_LimitStrength value true");
            send("setoption name UCI_Elo value 1350");
        } else if ("قوي".equals(preset)) {
            send("setoption name Skill Level value 20");
            send("setoption name UCI_LimitStrength value false");
        } else {
            send("setoption name Skill Level value 12");
            send("setoption name UCI_LimitStrength value true");
            send("setoption name UCI_Elo value 1800");
        }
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
