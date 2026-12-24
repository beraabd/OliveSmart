from pathlib import Path
from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    models_dir: Path = Path("/app/models")
    uploads_dir: Path = Path("/data/uploads")
    yolo_weights_filename: str = "olive_yolo_best.pt"
    variety_weights_filename: str = "olive_variety_best.pt"

    @property
    def yolo_weights_path(self) -> Path:
        return self.models_dir / self.yolo_weights_filename

    @property
    def variety_weights_path(self) -> Path:
        return self.models_dir / self.variety_weights_filename

    model_config = {"env_file": ".env", "extra": "ignore"}


settings = Settings()
