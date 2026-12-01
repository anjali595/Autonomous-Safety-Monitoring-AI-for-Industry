import json
import math
import sys

import joblib
import pandas as pd


def main():
    if len(sys.argv) != 2:
        raise ValueError("Expected the trained joblib model path")

    with open(sys.argv[1], "rb") as artifact:
        bundle = joblib.load(artifact)
    if not isinstance(bundle, dict) or "model" not in bundle or "feature_names" not in bundle:
        raise ValueError("The joblib artifact does not contain the expected IndustrialGuard model bundle")

    payload = json.load(sys.stdin)
    required = bundle["feature_names"]
    model = bundle["model"]

    def predict(features, row_number):
        if not isinstance(features, dict):
            raise ValueError("Model row " + str(row_number) + " must provide a features object")
        missing = [name for name in required if name not in features]
        if missing:
            raise ValueError(
                "Missing model feature(s) in row " + str(row_number) + ": " + ", ".join(missing)
            )

        row = []
        for name in required:
            value = features[name]
            if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
                raise ValueError("Feature must be a finite number in row " + str(row_number) + ": " + name)
            row.append(float(value))

        feature_row = pd.DataFrame([row], columns=required)
        prediction = model.predict(feature_row)[0]
        probabilities = {}
        if hasattr(model, "predict_proba"):
            probabilities = {
                str(label): float(probability)
                for label, probability in zip(model.classes_, model.predict_proba(feature_row)[0])
            }
        return {
            "prediction": prediction.item() if hasattr(prediction, "item") else prediction,
            "targetName": bundle.get("target_name"),
            "probabilities": probabilities,
        }

    if "features" in payload:
        print(json.dumps(predict(payload["features"], 1)))
        return

    records = payload.get("records")
    if not isinstance(records, list) or not records or len(records) > 100:
        raise ValueError("Request must provide between 1 and 100 model records")
    if not all(isinstance(record, dict) for record in records):
        raise ValueError("Each model record must be an object")

    print(json.dumps({
        "predictions": [
            predict(record.get("features"), index + 1)
            for index, record in enumerate(records)
        ]
    }))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError, TypeError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(2)
