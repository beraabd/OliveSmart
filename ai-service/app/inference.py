"""
Chargement paresseux (lazy) et inférence réelle des modèles entraînés :
- YOLO (Ultralytics) pour la détection et le comptage d'oliviers
- PyTorch MobileNetV3-Small pour la classification des variétés

Aucune prédiction n'est simulée : si le fichier .pt est absent, l'appelant doit
renvoyer HTTP 503 MODEL_NOT_READY.
"""

from io import BytesIO
from pathlib import Path
from typing import Any, Optional

from PIL import Image

from app.geo import ImageBounds, bbox_center_to_latlon

_yolo_model_cache: Optional[Any] = None
_variety_cache: Optional[tuple[Any, list[str], Any]] = None


def run_yolo_detection(
    image_bytes: bytes,
    weights_path: Path,
    confidence: float = 0.25,
    bounds: Optional[ImageBounds] = None,
) -> dict[str, Any]:
    global _yolo_model_cache

    from ultralytics import YOLO

    if _yolo_model_cache is None:
        _yolo_model_cache = YOLO(str(weights_path))

    with Image.open(BytesIO(image_bytes)) as img:
        rgb = img.convert("RGB")
        width, height = rgb.size
        results = _yolo_model_cache.predict(source=rgb, conf=confidence, verbose=False)

    detections: list[dict[str, Any]] = []
    if results and len(results) > 0 and results[0].boxes is not None:
        boxes = results[0].boxes
        for box in boxes:
            x1, y1, x2, y2 = (float(v) for v in box.xyxy[0].tolist())
            conf = float(box.conf[0].item())
            item: dict[str, Any] = {
                "x1": round(x1, 2),
                "y1": round(y1, 2),
                "x2": round(x2, 2),
                "y2": round(y2, 2),
                "confidence": round(conf, 4),
            }
            if bounds is not None:
                lat, lon = bbox_center_to_latlon(x1, y1, x2, y2, width, height, bounds)
                item["latitude"] = lat
                item["longitude"] = lon
            detections.append(item)

    return {
        "status": "COMPLETED",
        "image_width": width,
        "image_height": height,
        "detected_count": len(detections),
        "detections": detections,
    }


def run_variety_classification(
    image_bytes: bytes,
    weights_path: Path,
    sample_type: str,
    top_k: int = 3,
) -> dict[str, Any]:
    global _variety_cache

    import torch
    import torch.nn as nn
    from torchvision import models, transforms

    if _variety_cache is None:
        device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
        checkpoint = torch.load(weights_path, map_location=device)
        class_names: list[str] = list(checkpoint["class_names"])

        model = models.mobilenet_v3_small(weights=None)
        in_features = model.classifier[3].in_features
        model.classifier[3] = nn.Linear(in_features, len(class_names))
        model.load_state_dict(checkpoint["state_dict"])
        model.to(device)
        model.eval()
        _variety_cache = (model, class_names, device)

    model, class_names, device = _variety_cache
    tf = transforms.Compose([
        transforms.Resize((224, 224)),
        transforms.ToTensor(),
        transforms.Normalize(mean=[0.485, 0.456, 0.406], std=[0.229, 0.224, 0.225]),
    ])

    with Image.open(BytesIO(image_bytes)) as img:
        tensor = tf(img.convert("RGB")).unsqueeze(0).to(device)

    with torch.no_grad():
        probs = torch.softmax(model(tensor), dim=1)[0]
        k = min(top_k, len(class_names))
        values, indices = torch.topk(probs, k=k)

    candidates = [
        {
            "variety_name": class_names[idx.item()],
            "confidence": round(float(val.item()), 4),
        }
        for val, idx in zip(values, indices)
    ]

    return {
        "status": "COMPLETED",
        "sample_type": sample_type,
        "top_prediction": candidates[0] if candidates else None,
        "candidates": candidates,
    }
