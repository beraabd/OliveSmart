from typing import Literal, Optional
from pydantic import BaseModel


class HealthResponse(BaseModel):
    service: str
    status: str
    yolo_model_ready: bool
    yolo_weights_expected: str
    variety_model_ready: bool
    variety_weights_expected: str
    note: str


class BoundingBox(BaseModel):
    x1: float
    y1: float
    x2: float
    y2: float
    confidence: float


class DetectTreesResponse(BaseModel):
    status: str
    image_width: int
    image_height: int
    detected_count: int
    detections: list[BoundingBox]


class VarietyPrediction(BaseModel):
    variety_name: str
    confidence: float


class ClassifyVarietyResponse(BaseModel):
    status: str
    sample_type: Literal["LEAF", "FRUIT"]
    top_prediction: Optional[VarietyPrediction] = None
    candidates: list[VarietyPrediction] = []
