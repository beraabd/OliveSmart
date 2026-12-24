from io import BytesIO
from typing import Literal, Optional

from fastapi import FastAPI, File, Form, UploadFile
from fastapi.responses import JSONResponse
from PIL import Image, UnidentifiedImageError

from app.config import settings
from app.geo import ImageBounds
from app.inference import run_variety_classification, run_yolo_detection
from app.schemas import HealthResponse

ALLOWED_CONTENT_TYPES = {"image/jpeg", "image/jpg", "image/png"}

app = FastAPI(
    title="OliveSmart AI Service",
    description=(
        "Service d'inférence IA (détection YOLO des oliviers et classification des variétés). "
        "Aucune prédiction simulée : tant qu'un modèle entraîné (.pt) n'est pas présent, "
        "les endpoints renvoient HTTP 503 MODEL_NOT_READY."
    ),
    version="0.3.0",
)


def _validate_and_read_image(file: UploadFile, content: bytes) -> tuple[int, int]:
    if file.content_type not in ALLOWED_CONTENT_TYPES:
        raise ValueError(
            f"Format non supporté ({file.content_type}). Formats acceptés : JPG, PNG."
        )
    try:
        with Image.open(BytesIO(content)) as img:
            return img.width, img.height
    except UnidentifiedImageError as exc:
        raise ValueError("Le fichier envoyé n'est pas une image JPG/PNG valide.") from exc


def _parse_bounds(
    min_lat: Optional[float],
    max_lat: Optional[float],
    min_lon: Optional[float],
    max_lon: Optional[float],
) -> Optional[ImageBounds]:
    values = [min_lat, max_lat, min_lon, max_lon]
    if all(v is None for v in values):
        return None
    if any(v is None for v in values):
        raise ValueError(
            "Pour géolocaliser les détections, fournis les 4 bornes : min_lat, max_lat, min_lon, max_lon."
        )
    bounds = ImageBounds(min_lat=min_lat, max_lat=max_lat, min_lon=min_lon, max_lon=max_lon)  # type: ignore[arg-type]
    bounds.validate()
    return bounds


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    yolo_ready = settings.yolo_weights_path.is_file()
    variety_ready = settings.variety_weights_path.is_file()

    if not yolo_ready and not variety_ready:
        note = "Aucun modèle entraîné n'est encore présent dans /app/models. Aucune prédiction simulée."
    elif yolo_ready and not variety_ready:
        note = "Modèle YOLO présent. Modèle de variétés non présent."
    elif not yolo_ready and variety_ready:
        note = "Modèle de variétés présent. Modèle YOLO non présent."
    else:
        note = "Les poids YOLO et variétés sont présents."

    return HealthResponse(
        service="olivesmart-ai",
        status="UP",
        yolo_model_ready=yolo_ready,
        yolo_weights_expected=str(settings.yolo_weights_path),
        variety_model_ready=variety_ready,
        variety_weights_expected=str(settings.variety_weights_path),
        note=note,
    )


@app.post("/detect-trees")
async def detect_trees(
    image: UploadFile = File(...),
    min_lat: Optional[float] = Form(None),
    max_lat: Optional[float] = Form(None),
    min_lon: Optional[float] = Form(None),
    max_lon: Optional[float] = Form(None),
):
    content = await image.read()
    try:
        width, height = _validate_and_read_image(image, content)
        bounds = _parse_bounds(min_lat, max_lat, min_lon, max_lon)
    except ValueError as err:
        return JSONResponse(
            status_code=400,
            content={"status": "INVALID_INPUT", "message": str(err)},
        )

    if not settings.yolo_weights_path.is_file():
        return JSONResponse(
            status_code=503,
            content={
                "status": "MODEL_NOT_READY",
                "message": (
                    "Le modèle YOLO d'oliviers n'est pas encore entraîné ou absent. "
                    "Place les poids entraînés à l'emplacement attendu pour activer la détection réelle."
                ),
                "expected_weights": str(settings.yolo_weights_path),
                "image_width": width,
                "image_height": height,
                "geolocated": bounds is not None,
            },
        )

    try:
        return run_yolo_detection(content, settings.yolo_weights_path, bounds=bounds)
    except ImportError:
        return JSONResponse(
            status_code=503,
            content={
                "status": "ML_DEPENDENCIES_MISSING",
                "message": "Les poids YOLO sont présents, mais installe requirements-ml.txt (ultralytics, torch) dans ai-service.",
            },
        )


@app.post("/classify-variety")
async def classify_variety(
    image: UploadFile = File(...),
    sample_type: Literal["LEAF", "FRUIT"] = Form(...),
):
    content = await image.read()
    try:
        width, height = _validate_and_read_image(image, content)
    except ValueError as err:
        return JSONResponse(
            status_code=400,
            content={"status": "INVALID_IMAGE", "message": str(err)},
        )

    if not settings.variety_weights_path.is_file():
        return JSONResponse(
            status_code=503,
            content={
                "status": "MODEL_NOT_READY",
                "sample_type": sample_type,
                "message": (
                    "Le modèle PyTorch de reconnaissance de variétés n'est pas encore entraîné ou absent. "
                    "Place les poids entraînés à l'emplacement attendu pour activer la classification réelle."
                ),
                "expected_weights": str(settings.variety_weights_path),
                "image_width": width,
                "image_height": height,
            },
        )

    try:
        return run_variety_classification(content, settings.variety_weights_path, sample_type)
    except ImportError:
        return JSONResponse(
            status_code=503,
            content={
                "status": "ML_DEPENDENCIES_MISSING",
                "message": "Les poids variétés sont présents, mais installe requirements-ml.txt (torch, torchvision) dans ai-service.",
            },
        )
