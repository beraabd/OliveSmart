"""
Conversion simple pixel -> coordonnées GPS (latitude, longitude) pour une image
aérienne JPG/PNG dont on connaît l'emprise rectangulaire (bounds).

Hypothèse standard (image orientée Nord en haut) :
- y = 0       -> max_lat (bord nord)
- y = height  -> min_lat (bord sud)
- x = 0       -> min_lon (bord ouest)
- x = width   -> max_lon (bord est)
"""

from dataclasses import dataclass


@dataclass(frozen=True)
class ImageBounds:
    min_lat: float
    max_lat: float
    min_lon: float
    max_lon: float

    def validate(self) -> None:
        if not (-90 <= self.min_lat < self.max_lat <= 90):
            raise ValueError("Bounds latitude invalides : il faut -90 <= min_lat < max_lat <= 90")
        if not (-180 <= self.min_lon < self.max_lon <= 180):
            raise ValueError("Bounds longitude invalides : il faut -180 <= min_lon < max_lon <= 180")


def bbox_center_to_latlon(
    x1: float,
    y1: float,
    x2: float,
    y2: float,
    image_width: int,
    image_height: int,
    bounds: ImageBounds,
) -> tuple[float, float]:
    """Convertit le centre d'une bounding box en (latitude, longitude)."""
    cx = (x1 + x2) / 2.0
    cy = (y1 + y2) / 2.0

    lon = bounds.min_lon + (cx / image_width) * (bounds.max_lon - bounds.min_lon)
    lat = bounds.max_lat - (cy / image_height) * (bounds.max_lat - bounds.min_lat)
    return round(lat, 7), round(lon, 7)
