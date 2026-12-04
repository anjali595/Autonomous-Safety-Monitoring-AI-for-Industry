import json
import shutil
from pathlib import Path

import joblib
from ultralytics import YOLO


ROOT = Path(__file__).resolve().parents[1]
MODEL_DIRECTORY = ROOT / "Frontend" / "public" / "models"
SENSOR_MODEL = ROOT / "ML Model" / "industrialguard_sensor_model.joblib"
YOLO_MODEL = ROOT / "ML Model" / "best.pt"


def json_value(value):
    return value.item() if hasattr(value, "item") else value


def export_sensor_model():
    bundle = joblib.load(SENSOR_MODEL)
    estimator = bundle["model"]
    exported_trees = []
    for estimator_tree in estimator.estimators_:
        tree = estimator_tree.tree_
        exported_trees.append({
            "left": tree.children_left.tolist(),
            "right": tree.children_right.tolist(),
            "feature": tree.feature.tolist(),
            "threshold": tree.threshold.tolist(),
            "values": tree.value[:, 0, :].tolist(),
        })

    model = {
        "featureNames": bundle["feature_names"],
        "targetName": bundle.get("target_name"),
        "classes": [json_value(label) for label in estimator.classes_],
        "trees": exported_trees,
    }
    (MODEL_DIRECTORY / "sensor-model.json").write_text(
        json.dumps(model, separators=(",", ":"), allow_nan=False),
        encoding="utf-8",
    )


def export_vision_model():
    yolo_model = YOLO(str(YOLO_MODEL))
    exported_path = Path(yolo_model.export(
        format="onnx",
        imgsz=640,
        simplify=False,
        dynamic=False,
        nms=False,
        opset=17,
        device="cpu",
    ))
    destination = MODEL_DIRECTORY / "ppe-model.onnx"
    shutil.copyfile(exported_path, destination)
    if exported_path != destination:
        exported_path.unlink()

    class_names = yolo_model.names
    (MODEL_DIRECTORY / "ppe-model.json").write_text(
        json.dumps({
            "inputSize": 640,
            "names": [class_names[index] for index in sorted(class_names)],
        }, separators=(",", ":")),
        encoding="utf-8",
    )


def main():
    if not SENSOR_MODEL.is_file() or not YOLO_MODEL.is_file():
        raise FileNotFoundError("The trained sensor and YOLO model artifacts must exist under ML Model/")
    MODEL_DIRECTORY.mkdir(parents=True, exist_ok=True)
    export_sensor_model()
    export_vision_model()


if __name__ == "__main__":
    main()
