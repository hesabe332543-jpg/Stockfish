#!/usr/bin/env python3
"""Train and evaluate a small 13-class chess-square model, then export LiteRT/TFLite."""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
import tensorflow as tf

CLASS_NAMES = [
    "EMPTY",
    "WHITE_KING", "WHITE_QUEEN", "WHITE_ROOK",
    "WHITE_BISHOP", "WHITE_KNIGHT", "WHITE_PAWN",
    "BLACK_KING", "BLACK_QUEEN", "BLACK_ROOK",
    "BLACK_BISHOP", "BLACK_KNIGHT", "BLACK_PAWN",
]
IMAGE_SIZE = 96


def count_images(split_dir: Path) -> dict[str, int]:
    return {
        name: len(list((split_dir / name).glob("*.png")))
        for name in CLASS_NAMES
    }


def load_split(path: Path, batch_size: int, shuffle: bool, augment: bool = False):
    dataset = tf.keras.utils.image_dataset_from_directory(
        path,
        labels="inferred",
        label_mode="categorical",
        class_names=CLASS_NAMES,
        image_size=(IMAGE_SIZE, IMAGE_SIZE),
        batch_size=batch_size,
        shuffle=shuffle,
        seed=20261209,
    )
    dataset = dataset.map(
        lambda images, labels: (tf.cast(images, tf.float32) / 255.0, labels),
        num_parallel_calls=tf.data.AUTOTUNE,
    )
    if augment:
        augmentation = tf.keras.Sequential([
            tf.keras.layers.RandomFlip("horizontal"),
            tf.keras.layers.RandomRotation(0.025),
            tf.keras.layers.RandomZoom(0.06),
            tf.keras.layers.RandomContrast(0.12),
        ], name="training_only_augmentation")
        dataset = dataset.map(
            lambda images, labels: (augmentation(images, training=True), labels),
            num_parallel_calls=tf.data.AUTOTUNE,
        )
    return dataset.prefetch(tf.data.AUTOTUNE)


def build_model() -> tf.keras.Model:
    inputs = tf.keras.Input(shape=(IMAGE_SIZE, IMAGE_SIZE, 3), name="square_rgb_0_1")
    x = inputs
    x = tf.keras.layers.Conv2D(16, 3, strides=2, padding="same", activation="relu")(x)
    x = tf.keras.layers.DepthwiseConv2D(3, padding="same", activation="relu")(x)
    x = tf.keras.layers.Conv2D(24, 1, activation="relu")(x)
    x = tf.keras.layers.MaxPooling2D()(x)
    x = tf.keras.layers.DepthwiseConv2D(3, padding="same", activation="relu")(x)
    x = tf.keras.layers.Conv2D(48, 1, activation="relu")(x)
    x = tf.keras.layers.MaxPooling2D()(x)
    x = tf.keras.layers.Conv2D(72, 3, padding="same", activation="relu")(x)
    x = tf.keras.layers.GlobalAveragePooling2D()(x)
    x = tf.keras.layers.Dense(64, activation="relu")(x)
    x = tf.keras.layers.Dropout(0.25)(x)
    outputs = tf.keras.layers.Dense(len(CLASS_NAMES), activation="softmax", name="piece_probabilities")(x)
    model = tf.keras.Model(inputs=inputs, outputs=outputs, name="chess_piece_square_classifier")
    model.compile(
        optimizer=tf.keras.optimizers.Adam(learning_rate=0.001),
        loss="categorical_crossentropy",
        metrics=["accuracy"],
    )
    return model


def verify_sample_counts(data_dir: Path, minimum_train: int, minimum_val: int, minimum_test: int):
    requirements = {
        "train": minimum_train,
        "validation": minimum_val,
        "test": minimum_test,
    }
    counts = {}
    failures = []
    for split, minimum in requirements.items():
        current = count_images(data_dir / split)
        counts[split] = current
        for label in CLASS_NAMES:
            if current[label] < minimum:
                failures.append(f"{split}/{label}: {current[label]} samples; need at least {minimum}")
    if failures:
        raise ValueError("Dataset is too small for a trustworthy training run:\n" + "\n".join(failures))
    return counts


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--epochs", type=int, default=35)
    parser.add_argument("--batch-size", type=int, default=48)
    parser.add_argument("--minimum-train-per-class", type=int, default=40)
    parser.add_argument("--minimum-validation-per-class", type=int, default=8)
    parser.add_argument("--minimum-test-per-class", type=int, default=8)
    parser.add_argument("--minimum-test-accuracy", type=float, default=0.90)
    parser.add_argument("--minimum-test-class-recall", type=float, default=0.75)
    args = parser.parse_args()

    if args.epochs < 1 or args.batch_size < 1:
        parser.error("--epochs and --batch-size must be positive.")
    if not 0.0 <= args.minimum_test_accuracy <= 1.0:
        parser.error("--minimum-test-accuracy must be between 0 and 1.")
    if not 0.0 <= args.minimum_test_class_recall <= 1.0:
        parser.error("--minimum-test-class-recall must be between 0 and 1.")

    counts = verify_sample_counts(
        args.dataset,
        args.minimum_train_per_class,
        args.minimum_validation_per_class,
        args.minimum_test_per_class,
    )
    args.output.mkdir(parents=True, exist_ok=True)

    train = load_split(args.dataset / "train", args.batch_size, True, augment=True)
    validation = load_split(args.dataset / "validation", args.batch_size, False)
    test = load_split(args.dataset / "test", args.batch_size, False)
    model = build_model()
    callbacks = [
        tf.keras.callbacks.EarlyStopping(
            monitor="val_accuracy", patience=7, restore_best_weights=True
        ),
        tf.keras.callbacks.ReduceLROnPlateau(
            monitor="val_loss", factor=0.5, patience=3, min_lr=1e-5
        ),
    ]
    history = model.fit(
        train, validation_data=validation, epochs=args.epochs, callbacks=callbacks, verbose=2
    )
    test_loss, test_accuracy = model.evaluate(test, verbose=0)
    confusion = np.zeros((len(CLASS_NAMES), len(CLASS_NAMES)), dtype=np.int64)
    for test_images, test_labels in test:
        probabilities = model(test_images, training=False).numpy()
        actual = np.argmax(test_labels.numpy(), axis=1)
        predicted = np.argmax(probabilities, axis=1)
        np.add.at(confusion, (actual, predicted), 1)

    supports = confusion.sum(axis=1)
    true_positives = np.diag(confusion)
    class_recall = np.divide(
        true_positives,
        supports,
        out=np.zeros_like(true_positives, dtype=np.float64),
        where=supports > 0,
    )
    per_class_recall = {
        CLASS_NAMES[index]: float(class_recall[index])
        for index in range(len(CLASS_NAMES))
    }
    worst_class_recall = float(np.min(class_recall))
    accepted = bool(
        test_accuracy >= args.minimum_test_accuracy
        and worst_class_recall >= args.minimum_test_class_recall
        and np.all(supports > 0)
    )

    metrics = {
        "tensorflow_version": tf.__version__,
        "class_names": CLASS_NAMES,
        "image_size": IMAGE_SIZE,
        "counts": counts,
        "test_loss": float(test_loss),
        "test_accuracy": float(test_accuracy),
        "per_class_recall": per_class_recall,
        "worst_class_recall": worst_class_recall,
        "minimum_test_accuracy": args.minimum_test_accuracy,
        "minimum_test_class_recall": args.minimum_test_class_recall,
        "epochs_completed": len(history.history.get("loss", [])),
        "accepted": accepted,
    }
    metrics_path = args.output / "metrics.json"
    metrics_path.write_text(json.dumps(metrics, indent=2), encoding="utf-8")
    print(json.dumps(metrics, indent=2))

    if not metrics["accepted"]:
        print(
            f"Refusing to export: test accuracy {test_accuracy:.4f} is below "
            f"{args.minimum_test_accuracy:.4f}, or the worst class recall "
            f"{worst_class_recall:.4f} is below {args.minimum_test_class_recall:.4f}.",
            file=sys.stderr,
        )
        return 2

    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    tflite_model = converter.convert()
    model_path = args.output / "piece-classifier.tflite"
    model_path.write_bytes(tflite_model)

    interpreter = tf.lite.Interpreter(model_content=tflite_model, num_threads=1)
    interpreter.allocate_tensors()
    input_details = interpreter.get_input_details()[0]
    output_details = interpreter.get_output_details()[0]
    if tuple(input_details["shape"]) != (1, IMAGE_SIZE, IMAGE_SIZE, 3):
        raise RuntimeError(f"Unexpected model input tensor shape: {input_details['shape']}")
    if tuple(output_details["shape"]) != (1, len(CLASS_NAMES)):
        raise RuntimeError(f"Unexpected model output tensor shape: {output_details['shape']}")
    if input_details["dtype"] != np.float32 or output_details["dtype"] != np.float32:
        raise RuntimeError("The Android Java classifier currently expects float32 input and output.")

    sample_images, _ = next(iter(test))
    test_input = sample_images[:1].numpy().astype(np.float32)
    interpreter.set_tensor(input_details["index"], test_input)
    interpreter.invoke()
    probabilities = interpreter.get_tensor(output_details["index"])[0]
    if not np.isfinite(probabilities).all() or probabilities.shape != (len(CLASS_NAMES),):
        raise RuntimeError("The exported LiteRT model produced an invalid output tensor.")
    if abs(float(np.sum(probabilities)) - 1.0) > 0.05:
        raise RuntimeError("The exported model output does not look like softmax probabilities.")

    classes_path = args.output / "classes.json"
    classes_path.write_text(
        json.dumps({
            "model_version": "chess-piece-96-v1",
            "image_size": IMAGE_SIZE,
            "input": "RGB float32 values normalized to 0..1",
            "output": "softmax float32 probabilities",
            "classes": CLASS_NAMES,
            "test_accuracy": float(test_accuracy),
        }, indent=2),
        encoding="utf-8",
    )
    print(f"Export verified: {model_path} ({len(tflite_model)} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
