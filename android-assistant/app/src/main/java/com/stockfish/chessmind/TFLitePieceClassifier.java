package com.stockfish.chessmind;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.graphics.Bitmap;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;

/** Loads an optional quantized/float LiteRT model from app assets. */
public final class TFLitePieceClassifier implements PieceClassifier {
    public static final String MODEL_ASSET = "vision/piece-classifier.tflite";
    public static final int IMAGE_SIZE = 96;
    public static final int CLASS_COUNT = 13;

    // Must match the exact class order produced by train_classifier.py.
    private static final String[] LABELS = {
            "EMPTY",
            "WHITE_KING", "WHITE_QUEEN", "WHITE_ROOK",
            "WHITE_BISHOP", "WHITE_KNIGHT", "WHITE_PAWN",
            "BLACK_KING", "BLACK_QUEEN", "BLACK_ROOK",
            "BLACK_BISHOP", "BLACK_KNIGHT", "BLACK_PAWN"
    };

    private final Interpreter interpreter;
    private final ByteBuffer inputBuffer;
    private final int[] pixels = new int[IMAGE_SIZE * IMAGE_SIZE];
    private final float[][] output = new float[1][CLASS_COUNT];

    private TFLitePieceClassifier(Interpreter interpreter) {
        this.interpreter = interpreter;
        this.inputBuffer = ByteBuffer.allocateDirect(IMAGE_SIZE * IMAGE_SIZE * 3 * 4)
                .order(ByteOrder.nativeOrder());
    }

    /** Returns null when no trained model asset has been packaged yet. */
    public static TFLitePieceClassifier createIfAvailable(Context context) throws IOException {
        if (context == null) return null;
        AssetManager assets = context.getAssets();
        try (AssetFileDescriptor descriptor = assets.openFd(MODEL_ASSET);
             FileInputStream stream = new FileInputStream(descriptor.getFileDescriptor())) {
            FileChannel channel = stream.getChannel();
            ByteBuffer model = channel.map(FileChannel.MapMode.READ_ONLY,
                    descriptor.getStartOffset(), descriptor.getLength());
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(1);
            Interpreter runtime = new Interpreter(model, options);
            int[] inputShape = runtime.getInputTensor(0).shape();
            int[] outputShape = runtime.getOutputTensor(0).shape();
            DataType inputType = runtime.getInputTensor(0).dataType();
            DataType outputType = runtime.getOutputTensor(0).dataType();
            if (inputShape.length != 4 || inputShape[0] != 1
                    || inputShape[1] != IMAGE_SIZE || inputShape[2] != IMAGE_SIZE
                    || inputShape[3] != 3 || outputShape.length != 2
                    || outputShape[0] != 1 || outputShape[1] != CLASS_COUNT
                    || inputType != DataType.FLOAT32 || outputType != DataType.FLOAT32) {
                runtime.close();
                throw new IOException("أبعاد نموذج تمييز القطع لا تطابق مواصفات التطبيق.");
            }
            return new TFLitePieceClassifier(runtime);
        } catch (java.io.FileNotFoundException missingModel) {
            return null;
        }
    }

    @Override public synchronized Prediction classify(Bitmap squareImage) {
        if (squareImage == null || squareImage.isRecycled()) return null;
        Bitmap scaled = Bitmap.createScaledBitmap(squareImage, IMAGE_SIZE, IMAGE_SIZE, true);
        try {
            scaled.getPixels(pixels, 0, IMAGE_SIZE, 0, 0, IMAGE_SIZE, IMAGE_SIZE);
            inputBuffer.clear();
            for (int pixel : pixels) {
                inputBuffer.putFloat(((pixel >> 16) & 255) / 255.0f);
                inputBuffer.putFloat(((pixel >> 8) & 255) / 255.0f);
                inputBuffer.putFloat((pixel & 255) / 255.0f);
            }
            inputBuffer.rewind();
            for (int i = 0; i < CLASS_COUNT; i++) output[0][i] = 0;
            interpreter.run(inputBuffer, output);

            int bestIndex = -1;
            float best = -Float.MAX_VALUE;
            float second = -Float.MAX_VALUE;
            for (int i = 0; i < CLASS_COUNT; i++) {
                float value = output[0][i];
                if (Float.isNaN(value) || Float.isInfinite(value)) return null;
                if (value > best) {
                    second = best;
                    best = value;
                    bestIndex = i;
                } else if (value > second) {
                    second = value;
                }
            }
            float probabilitySum = 0;
            for (int i = 0; i < CLASS_COUNT; i++) probabilitySum += output[0][i];
            if (bestIndex < 0 || best < 0 || best > 1.001f
                    || Math.abs(probabilitySum - 1.0f) > 0.05f) return null;
            return new Prediction(LABELS[bestIndex], best, best - Math.max(0, second));
        } finally {
            if (scaled != squareImage && !scaled.isRecycled()) scaled.recycle();
        }
    }

    @Override public String getModelVersion() {
        return "chess-piece-96-v1";
    }

    @Override public synchronized void close() {
        interpreter.close();
    }
}
