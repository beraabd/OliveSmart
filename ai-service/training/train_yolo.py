"""
Script d'entraînement YOLO (Ultralytics) pour la détection et le comptage d'oliviers
sur images aériennes.

Prérequis :
    pip install ultralytics

Exemple :
    python train_yolo.py --data ./dataset_yolo/data.yaml --epochs 50 --imgsz 640
"""

import argparse
import shutil
from pathlib import Path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Entraîner YOLO pour détecter les oliviers")
    parser.add_argument("--data", type=str, required=True, help="Chemin vers data.yaml (format YOLO)")
    parser.add_argument("--model", type=str, default="yolov8n.pt", help="Modèle de base Ultralytics")
    parser.add_argument("--epochs", type=int, default=50, help="Nombre d'époques")
    parser.add_argument("--imgsz", type=int, default=640, help="Taille d'image d'entraînement")
    parser.add_argument("--batch", type=int, default=16, help="Taille de batch")
    parser.add_argument(
        "--output",
        type=str,
        default=str(Path(__file__).resolve().parent.parent / "models" / "olive_yolo_best.pt"),
        help="Chemin de sortie du meilleur fichier .pt",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    data_path = Path(args.data)
    if not data_path.is_file():
        raise FileNotFoundError(f"Fichier data.yaml introuvable : {data_path}")

    from ultralytics import YOLO

    model = YOLO(args.model)
    results = model.train(
        data=str(data_path),
        epochs=args.epochs,
        imgsz=args.imgsz,
        batch=args.batch,
        project="runs_olivesmart",
        name="olive_yolo",
    )

    best_weights = Path(results.save_dir) / "weights" / "best.pt"
    if not best_weights.is_file():
        raise RuntimeError(f"Meilleurs poids introuvables après entraînement : {best_weights}")

    output_path = Path(args.output)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(best_weights, output_path)
    print(f"Entraînement terminé. Meilleur modèle copié vers : {output_path}")


if __name__ == "__main__":
    main()
