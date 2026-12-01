import contextlib
import json
import math
import sys
from pathlib import Path

MAX_IMAGE_PIXELS = 24_000_000
MAX_VIDEO_SECONDS = 60
VIDEO_SAMPLE_SECONDS = 2
MAX_VIDEO_FRAMES = 30


def detections_for(results, timestamp_seconds=0):
    detections = []
    for result in results:
        if result.boxes is None:
            continue
        for box in result.boxes:
            class_id = int(box.cls.item())
            confidence = float(box.conf.item())
            coordinates = [float(value) for value in box.xyxy[0].tolist()]
            if not math.isfinite(confidence) or not all(math.isfinite(value) for value in coordinates):
                raise ValueError("YOLO returned a non-finite detection value")
            detections.append({
                "classId": class_id,
                "className": str(result.names[class_id]),
                "confidence": confidence,
                "boundingBox": coordinates,
                "timestampSeconds": timestamp_seconds,
            })
    return detections


def predict_image(model, image_path, image_module):
    with image_module.open(image_path) as image:
        image.verify()
    with image_module.open(image_path) as image:
        if image.width * image.height > MAX_IMAGE_PIXELS:
            raise ValueError("Image dimensions exceed the 24-megapixel inference limit")

    with contextlib.redirect_stdout(sys.stderr):
        results = model.predict(source=str(image_path), conf=0.25, save=False, verbose=False)
    return {
        "mediaType": "image",
        "durationSeconds": 0,
        "sampledFrames": 1,
        "detections": detections_for(results),
    }


def predict_video(model, video_path, cv2):
    capture = cv2.VideoCapture(str(video_path))
    if not capture.isOpened():
        capture.release()
        raise ValueError("The uploaded file is not a readable video")

    try:
        fps = float(capture.get(cv2.CAP_PROP_FPS))
        frame_count = int(capture.get(cv2.CAP_PROP_FRAME_COUNT))
        if not math.isfinite(fps) or fps <= 0 or frame_count <= 0:
            raise ValueError("The video does not contain readable frames")

        duration = frame_count / fps
        if duration > MAX_VIDEO_SECONDS:
            raise ValueError("Videos must be 60 seconds or shorter")

        detections = []
        sampled_frames = 0
        sample_count = min(
            max(1, math.ceil(duration / VIDEO_SAMPLE_SECONDS)),
            MAX_VIDEO_FRAMES,
        )
        for sample_index in range(sample_count):
            timestamp = min(sample_index * VIDEO_SAMPLE_SECONDS, max(duration - 1 / fps, 0))
            capture.set(cv2.CAP_PROP_POS_MSEC, timestamp * 1000)
            read_successfully, frame = capture.read()
            if not read_successfully or frame is None:
                raise ValueError("The video could not be decoded at %.2f seconds" % timestamp)
            height, width = frame.shape[:2]
            if width * height > MAX_IMAGE_PIXELS:
                raise ValueError("Video frames exceed the 24-megapixel inference limit")

            with contextlib.redirect_stdout(sys.stderr):
                results = model.predict(source=frame, conf=0.25, save=False, verbose=False)
            detections.extend(detections_for(results, timestamp))
            sampled_frames += 1

        return {
            "mediaType": "video",
            "durationSeconds": round(duration, 3),
            "sampledFrames": sampled_frames,
            "detections": detections,
        }
    finally:
        capture.release()


def main():
    if len(sys.argv) != 4:
        raise ValueError("Expected the trained YOLO model path, media path, and media type")

    try:
        import cv2
        from PIL import Image
        from ultralytics import YOLO
    except ImportError as error:
        raise RuntimeError("YOLO inference dependencies are unavailable: " + str(error)) from error

    model_path = Path(sys.argv[1])
    media_path = Path(sys.argv[2])
    media_type = sys.argv[3]
    if media_type not in ("image", "video"):
        raise ValueError("Media type must be image or video")
    if not model_path.is_file():
        raise ValueError("The configured YOLO model artifact was not found")
    if not media_path.is_file():
        raise ValueError("The uploaded media file was not found")

    with contextlib.redirect_stdout(sys.stderr):
        model = YOLO(str(model_path))
        if media_type == "image":
            result = predict_image(model, media_path, Image)
        else:
            result = predict_video(model, media_path, cv2)

    print(json.dumps(result))


if __name__ == "__main__":
    try:
        main()
    except (ImportError, OSError, RuntimeError, ValueError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(2)
