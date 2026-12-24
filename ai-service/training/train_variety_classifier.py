"""
Script d'entraînement PyTorch (transfer learning MobileNetV3-Small) pour la
reconnaissance des variétés d'oliviers à partir de photos de feuilles et/ou de fruits.

Prérequis :
    pip install torch torchvision

Structure attendue du dataset :
    dataset_varieties/
      train/
        <VarieteA>/
        <VarieteB>/
      val/
        <VarieteA>/
        <VarieteB>/

Exemple :
    python train_variety_classifier.py --data ./dataset_varieties --epochs 20
"""

import argparse
from pathlib import Path

import torch
import torch.nn as nn
from torch.utils.data import DataLoader
from torchvision import datasets, models, transforms


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Entraîner le classificateur de variétés d'oliviers")
    parser.add_argument("--data", type=str, required=True, help="Dossier racine contenant train/ et val/")
    parser.add_argument("--epochs", type=int, default=20, help="Nombre d'époques")
    parser.add_argument("--batch-size", type=int, default=16, help="Taille de batch")
    parser.add_argument("--lr", type=float, default=1e-3, help="Taux d'apprentissage")
    parser.add_argument(
        "--output",
        type=str,
        default=str(Path(__file__).resolve().parent.parent / "models" / "olive_variety_best.pt"),
        help="Chemin de sortie du checkpoint .pt",
    )
    return parser.parse_args()


def build_model(num_classes: int) -> nn.Module:
    weights = models.MobileNet_V3_Small_Weights.DEFAULT
    model = models.mobilenet_v3_small(weights=weights)
    in_features = model.classifier[3].in_features
    model.classifier[3] = nn.Linear(in_features, num_classes)
    return model


def main() -> None:
    args = parse_args()
    data_dir = Path(args.data)
    train_dir = data_dir / "train"
    val_dir = data_dir / "val"

    if not train_dir.is_dir() or not val_dir.is_dir():
        raise FileNotFoundError(
            f"Le dataset doit contenir les dossiers 'train' et 'val' dans : {data_dir}"
        )

    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"Entraînement sur : {device}")

    train_tf = transforms.Compose([
        transforms.Resize((224, 224)),
        transforms.RandomHorizontalFlip(),
        transforms.RandomRotation(15),
        transforms.ToTensor(),
        transforms.Normalize(mean=[0.485, 0.456, 0.406], std=[0.229, 0.224, 0.225]),
    ])
    val_tf = transforms.Compose([
        transforms.Resize((224, 224)),
        transforms.ToTensor(),
        transforms.Normalize(mean=[0.485, 0.456, 0.406], std=[0.229, 0.224, 0.225]),
    ])

    train_ds = datasets.ImageFolder(train_dir, transform=train_tf)
    val_ds = datasets.ImageFolder(val_dir, transform=val_tf)
    class_names = train_ds.classes

    if len(class_names) < 2:
        raise ValueError("Il faut au moins 2 classes (variétés) pour entraîner un classificateur.")

    print(f"Classes détectées ({len(class_names)}) : {class_names}")

    train_loader = DataLoader(train_ds, batch_size=args.batch_size, shuffle=True)
    val_loader = DataLoader(val_ds, batch_size=args.batch_size, shuffle=False)

    model = build_model(len(class_names)).to(device)
    criterion = nn.CrossEntropyLoss()
    optimizer = torch.optim.AdamW(model.parameters(), lr=args.lr)

    best_val_acc = -1.0
    output_path = Path(args.output)
    output_path.parent.mkdir(parents=True, exist_ok=True)

    for epoch in range(1, args.epochs + 1):
        model.train()
        running_loss = 0.0
        for images, labels in train_loader:
            images, labels = images.to(device), labels.to(device)
            optimizer.zero_grad()
            outputs = model(images)
            loss = criterion(outputs, labels)
            loss.backward()
            optimizer.step()
            running_loss += loss.item() * images.size(0)

        train_loss = running_loss / len(train_ds)

        model.eval()
        correct = 0
        total = 0
        with torch.no_grad():
            for images, labels in val_loader:
                images, labels = images.to(device), labels.to(device)
                preds = model(images).argmax(dim=1)
                correct += (preds == labels).sum().item()
                total += labels.size(0)

        val_acc = correct / total if total > 0 else 0.0
        print(f"Époque {epoch:02d}/{args.epochs} | train_loss={train_loss:.4f} | val_acc={val_acc:.4f}")

        if val_acc > best_val_acc:
            best_val_acc = val_acc
            torch.save(
                {
                    "architecture": "mobilenet_v3_small",
                    "class_names": class_names,
                    "val_accuracy": best_val_acc,
                    "state_dict": model.state_dict(),
                },
                output_path,
            )

    print(f"Entraînement terminé. Meilleure val_acc={best_val_acc:.4f}. Modèle sauvegardé : {output_path}")


if __name__ == "__main__":
    main()
