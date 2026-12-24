# Entraînement des modèles IA — OliveSmart (100 % gratuit)

Aucun modèle n'est livré pré-entraîné dans ce dépôt. Ce dossier contient les **scripts réels** à exécuter sur tes propres données (ou un dataset public) pour produire les poids `.pt` attendus par `ai-service`.

## 1. Détection & comptage d'oliviers (YOLO)

### Outils gratuits recommandés
- **Annotation** : Roboflow (offre gratuite) ou CVAT / LabelImg (open-source local).
- **Entraînement GPU gratuit** : Google Colab (T4 gratuit).

### Format du dataset attendu (YOLO)
```text
dataset_yolo/
├── data.yaml
├── train/
│   ├── images/
│   └── labels/
└── val/
    ├── images/
    └── labels/
```

Exemple de `data.yaml` :
```yaml
path: ./dataset_yolo
train: train/images
val: val/images
names:
  0: olive_tree
```

### Lancer l'entraînement
```bash
pip install ultralytics
python train_yolo.py --data dataset_yolo/data.yaml --epochs 50 --imgsz 640
```

Le script copie le meilleur modèle vers `../models/olive_yolo_best.pt`.

---

## 2. Classification des variétés (feuilles / fruits — PyTorch)

### Format du dataset attendu (`ImageFolder`)
Une sous-dossier par variété réelle présente dans ton dataset :
```text
dataset_varieties/
├── train/
│   ├── Picholine/
│   ├── Menara/
│   └── Haouzia/
└── val/
    ├── Picholine/
    ├── Menara/
    └── Haouzia/
```

### Lancer l'entraînement
```bash
pip install torch torchvision
python train_variety_classifier.py --data dataset_varieties --epochs 20 --batch-size 16
```

Le script utilise **MobileNetV3-Small** (léger, rapide en CPU) et sauvegarde :
- Les poids entraînés (`state_dict`)
- La liste exacte des classes (`class_names`)
- Les métriques de validation

dans `../models/olive_variety_best.pt`.

---

## 3. Activer l'inférence dans Docker

1. Place les fichiers `.pt` dans `ai-service/models/`.
2. Vérifie `http://localhost:8000/health` : `yolo_model_ready` et/ou `variety_model_ready` doivent passer à `true`.
3. Ajoute les dépendances de `ai-service/requirements-ml.txt` dans `ai-service/Dockerfile` et reconstruis `ai-service`.
