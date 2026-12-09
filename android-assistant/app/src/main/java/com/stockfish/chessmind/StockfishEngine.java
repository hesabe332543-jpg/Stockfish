package com.stockfish.chessmind;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.AssetFileDescriptor;
import android.os.Build;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Runs the Stockfish executable built from this repository through UCI.
 * The engine is copied from an ABI-specific APK asset into private app storage.
 */
public final class StockfishEngine implements AutoCloseable {
    public enum Strength {
        LIGHT("خفيف", 4, 400, 48),
        MEDIUM("متوسط", 10, 900, 64),
        STRONG("قوي", 20, 1800, 96);

        public final String arabicName;
        final int skill;
        final int moveTimeMs;
        final int hashMb;

        Strength(String name, int skill, int time, int hash) {
            this.arabicName = name;
            this.skill = skill;
            this.moveTimeMs = time;
            this.hashMb = hash;
        }

        public static Strength fromArabic(String value) {
            for (Strength strength : values()) {
                if (strength.arabicName.equals(value)) return strength;
            }
            return MEDIUM;
        }
    }

    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final Object searchLock = new Object();
    private volatile Process process;
    private volatile BufferedWriter writer;
    private volatile Thread readerThread;
    private volatile boolean readerClosed;
    private volatile boolean cancelRequested;
    private volatile String selectedAbi;
    private volatile Strength strength = Strength.MEDIUM;
    private volatile boolean skillOptionAvailable;
    private volatile boolean hashOptionAvailable;
    private volatile boolean threadsOptionAvailable;
    private volatile boolean limitStrengthOptionAvailable;
    private volatile boolean eloOptionAvailable;

    public void start(Context context) throws IOException {
        synchronized (searchLock) {
        cancelRequested = false;
        if (isRunning()) return;

        selectedAbi = findPackagedAbi(context.getAssets());
        if (selectedAbi == null) {
            throw new IOException("لا توجد نسخة Stockfish مضمّنة لمعمارية هذا الهاتف.");
        }

        File binary = copyEngineAsset(context, selectedAbi);
        if (cancelRequested) throw new IOException("تم إيقاف تهيئة محرك الشطرنج.");
        if (!binary.setExecutable(true, true) && !binary.canExecute()) {
            throw new IOException("تعذر منح محرك Stockfish إذن التشغيل.");
        }

        Process started = new ProcessBuilder(binary.getAbsolutePath())
                .directory(binary.getParentFile())
                .redirectErrorStream(true)
                .start();

        synchronized (this) {
            if (cancelRequested) {
                started.destroyForcibly();
                throw new IOException("تم إيقاف تهيئة محرك الشطرنج.");
            }
            process = started;
            writer = new BufferedWriter(new OutputStreamWriter(
                    started.getOutputStream(), StandardCharsets.UTF_8));
            readerClosed = false;
            lines.clear();
        }
        startReader(started);

        try {
            send("uci");
            String handshake = readUntil("uciok", 60000);
            skillOptionAvailable = hasOption(handshake, "Skill Level");
            hashOptionAvailable = hasOption(handshake, "Hash");
            threadsOptionAvailable = hasOption(handshake, "Threads");
            limitStrengthOptionAvailable = hasOption(handshake, "UCI_LimitStrength");
            eloOptionAvailable = hasOption(handshake, "UCI_Elo");

            send("isready");
            readUntil("readyok", 30000);
            applyStrength();
            send("ucinewgame");
            send("isready");
            readUntil("readyok", 12000);
        } catch (Exception error) {
            stopProcess();
            if (error instanceof IOException) throw (IOException) error;
            throw new IOException("تعذر تهيئة محرك Stockfish: " + error.getMessage(), error);
        }
        }
    }

    private String findPackagedAbi(AssetManager assets) {
        String[] supported = Build.SUPPORTED_ABIS;
        for (String abi : supported) {
            String asset = "engine/" + abi + "/stockfish";
            try (InputStream in = assets.open(asset)) {
                if (in.read() >= 0) {
                    boolean hasNetwork = false;
                    for (String name : assets.list("engine")) {
                        if (name.endsWith(".nnue")) hasNetwork = true;
                    }
                    if (hasNetwork) return abi;
                }
            } catch (IOException ignored) {
                // Try the next ABI supported by this phone.
            }
        }
        return null;
    }

    private File copyEngineAsset(Context context, String abi) throws IOException {
        File directory = new File(context.getFilesDir(), "chess-engine/" + abi);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("تعذر إنشاء مجلد المحرك.");
        }
        File binary = new File(directory, "stockfish");
        copyAsset(context.getAssets(), "engine/" + abi + "/stockfish", binary);

        String networkAsset = null;
        for (String name : context.getAssets().list("engine")) {
            if (name.endsWith(".nnue")) {
                if (networkAsset != null) {
                    throw new IOException("توجد أكثر من شبكة NNUE؛ يجب تضمين الشبكة الافتراضية فقط.");
                }
                networkAsset = "engine/" + name;
            }
        }
        if (networkAsset == null) {
            throw new IOException("ملف شبكة NNUE غير موجود داخل التطبيق.");
        }
        String networkName = networkAsset.substring(networkAsset.lastIndexOf('/') + 1);
        copyNetworkAssetIfNeeded(context.getAssets(), networkAsset,
                new File(directory, networkName));
        return binary;
    }

    private void copyNetworkAssetIfNeeded(AssetManager assets, String assetName,
                                          File destination) throws IOException {
        try (AssetFileDescriptor descriptor = assets.openFd(assetName)) {
            long packagedSize = descriptor.getLength();
            // NNUE filenames contain a source hash. Same hash and same size means
            // the large private copy is already present and does not need rewriting.
            if (packagedSize > 0 && destination.isFile() && destination.length() == packagedSize) {
                return;
            }
        }
        copyAsset(assets, assetName, destination);
    }

    private void copyAsset(AssetManager assets, String assetName, File destination) throws IOException {
        File temporary = new File(destination.getParentFile(), destination.getName() + ".tmp");
        try (InputStream input = assets.open(assetName);
             FileOutputStream output = new FileOutputStream(temporary)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.getFD().sync();
        } catch (IOException error) {
            temporary.delete();
            throw error;
        }
        if (destination.exists() && !destination.delete()) {
            temporary.delete();
            throw new IOException("تعذر تحديث ملف " + destination.getName());
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete();
            throw new IOException("تعذر تجهيز ملف " + destination.getName());
        }
    }

    private void startReader(Process source) {
        readerThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    source.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) lines.offer(line);
            } catch (IOException ignored) {
            } finally {
                readerClosed = true;
                lines.offer("__STOCKFISH_PROCESS_CLOSED__");
            }
        }, "Stockfish-UCI-Reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    private synchronized void send(String command) throws IOException {
        if (writer == null || process == null || !process.isAlive()) {
            throw new IOException("محرك Stockfish غير مشغّل.");
        }
        writer.write(command);
        writer.newLine();
        writer.flush();
    }

    private String readUntil(String marker, long timeoutMs) throws IOException {
        StringBuilder response = new StringBuilder();
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            long remaining = Math.max(1, deadline - System.currentTimeMillis());
            String line;
            try {
                line = lines.poll(remaining, TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("تم إيقاف انتظار رد محرك الشطرنج.", interrupted);
            }
            if (line == null) break;
            if ("__STOCKFISH_PROCESS_CLOSED__".equals(line)) {
                throw new IOException("توقف محرك Stockfish قبل إكمال الأمر.");
            }
            response.append(line).append('\n');
            if (line.startsWith(marker)) return response.toString();
        }
        throw new IOException("انتهت مهلة انتظار محرك Stockfish عند الرد: " + marker);
    }

    private boolean hasOption(String uciResponse, String optionName) {
        String expected = "option name " + optionName.toLowerCase(Locale.ROOT);
        String[] responseLines = uciResponse.split("\\n");
        for (String line : responseLines) {
            if (line.toLowerCase(Locale.ROOT).startsWith(expected)) return true;
        }
        return false;
    }

    public void setStrength(Strength value) throws IOException {
        synchronized (searchLock) {
            strength = value == null ? Strength.MEDIUM : value;
            if (isRunning()) applyStrength();
        }
    }

    private void applyStrength() throws IOException {
        if (threadsOptionAvailable) send("setoption name Threads value 1");
        if (hashOptionAvailable) send("setoption name Hash value " + strength.hashMb);
        if (skillOptionAvailable) send("setoption name Skill Level value " + strength.skill);
        if (strength == Strength.STRONG) {
            if (limitStrengthOptionAvailable) send("setoption name UCI_LimitStrength value false");
        } else {
            if (limitStrengthOptionAvailable) send("setoption name UCI_LimitStrength value true");
            if (eloOptionAvailable) {
                int elo = strength == Strength.LIGHT ? 1450 : 2100;
                send("setoption name UCI_Elo value " + elo);
            }
        }
        send("isready");
        readUntil("readyok", 8000);
    }

    /** Searches one verified FEN and returns the first legal UCI bestmove token. */
    public String bestMove(String fen) throws IOException {
        synchronized (searchLock) {
        if (!isRunning()) throw new IOException("ابدأ محرك Stockfish أولاً.");
        if (!FenParser.isValid(fen)) {
            throw new IOException("صيغة وضعية الشطرنج غير صالحة أو غير مكتملة.");
        }

        // Clear output from any previous command before starting the next search.
        lines.clear();
        send("position fen " + fen.trim());
        send("go movetime " + strength.moveTimeMs);
        String response = readUntil("bestmove", strength.moveTimeMs + 15000);
        for (String line : response.split("\\n")) {
            if (line.startsWith("bestmove ")) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 2 && !"(none)".equals(parts[1]) && !"0000".equals(parts[1])) {
                    return parts[1];
                }
                throw new IOException("لا توجد نقلة قانونية في الوضعية الحالية.");
            }
        }
        throw new IOException("لم يُرجع محرك الشطرنج نقلة.");
        }
    }

    public boolean isRunning() {
        Process current = process;
        return current != null && current.isAlive() && writer != null && !readerClosed;
    }

    public String getSelectedAbi() { return selectedAbi; }
    public Strength getStrength() { return strength; }

    public void stopSearch() {
        try {
            if (isRunning()) send("stop");
        } catch (IOException ignored) {
        }
    }

    private synchronized void stopProcess() {
        Process current = process;
        process = null;
        try {
            if (writer != null && current != null && current.isAlive()) {
                writer.write("quit");
                writer.newLine();
                writer.flush();
            }
        } catch (IOException ignored) {
        }
        try {
            if (writer != null) writer.close();
        } catch (IOException ignored) {
        }
        writer = null;
        if (current != null) {
            current.destroy();
            try {
                if (!current.waitFor(700, TimeUnit.MILLISECONDS)) current.destroyForcibly();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                current.destroyForcibly();
            }
        }
        readerClosed = true;
        lines.offer("__STOCKFISH_PROCESS_CLOSED__");
    }

    @Override public void close() {
        cancelRequested = true;
        stopSearch();
        stopProcess();
    }
}
