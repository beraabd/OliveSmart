# 🫒 OliveSmart

**OliveSmart** is an intelligent agricultural platform designed to **detect and count olive trees from aerial imagery**, **geolocate parcels and trees in PostGIS**, **monitor real weather & irrigation indicators**, and **visualize everything on an interactive satellite map**.

Developed as part of the academic project **Sujet 3.5 — [OLV-7]**.

---

## 🚀 Why OliveSmart?

* **Automated Tree Counting (YOLO):** Detect and count olive trees from aerial JPG/PNG images using a real **YOLOv8n** model trained on `Project-AgML/olive_tree_crown_detection`.
* **Geospatial Precision (PostGIS):** Store parcel polygons and tree GPS points in `EPSG:4326`, with automatic real-world area calculation in hectares (`ST_Area`).
* **Interactive Satellite Mapping:** Draw parcels, place trees, and inspect detections on **Leaflet** with **OpenStreetMap** and **Esri World Imagery** satellite layers.
* **Real Weather & Irrigation Indicators:** Fetch live 7-day temperature, rainfall, and humidity data from **NASA POWER** using each parcel's real centroid coordinates.
* **Human-in-the-Loop Uncertainty Handling:** Built-in support for `UNCERTAIN` variety states, review queue API (`GET /api/trees/uncertain`), and manual confirmation (`PUT .../verify-variety`).
* **Secured API Gateway Architecture:** All client traffic routes through **Spring Cloud Gateway** with stateless **JWT authentication** and **BCrypt** password hashing.
* **Transparent AI Status:** The platform never generates fake predictions—untrained models explicitly report `MODEL_NOT_READY` (`HTTP 503`).

---

## 🏗️ Architecture

```mermaid
flowchart LR
    U["User (Browser)"] --> FE["Frontend\nReact + TypeScript + Leaflet\n(:5173)"]
    FE -- "REST + JWT" --> GW["API Gateway\nSpring Cloud Gateway\n(:8085)"]
    GW -- "/api/**" --> BE["Backend\nJava 21 + Spring Boot\n(:8080)"]
    GW -- "/ai/**" --> AI["AI Service\nPython 3.11 + FastAPI\nPyTorch + YOLO (:8000)"]
    BE -- "Multipart / JSON" --> AI
    BE -- "JPA + Hibernate Spatial" --> DB[("PostgreSQL 16 + PostGIS 3.4\n(:5432)")]
    BE -- "HTTPS (no key)" --> NASA["NASA POWER API"]
```

---

## 🛠️ Built With

* **API Gateway:** Java 21, Spring Boot 3.4.2, Spring Cloud Gateway 2024.0.0
* **Backend:** Java 21, Spring Boot 3.4.2, Spring Security, JJWT (HS256), Hibernate Spatial, Swagger/OpenAPI
* **AI / Computer Vision:** Python 3.11, FastAPI, PyTorch (CPU in Docker), Ultralytics YOLOv8, Pillow, OpenCV
* **Frontend:** React 18, TypeScript, Vite, Leaflet
* **Database & GIS:** PostgreSQL 16, PostGIS 3.4 (`geometry(Polygon/Point, 4326)`)
* **External Data:** NASA POWER (`AG` daily endpoint)
* **DevOps & CI:** Docker, Docker Compose, GitHub Actions (`.github/workflows/ci.yml`)

---

## 🤖 AI Model Status & Verified Results

### 1. Olive Tree Detection (`olive_yolo_best.pt`) — ✅ Trained
* **Dataset:** [`Project-AgML/olive_tree_crown_detection`](https://huggingface.co/datasets/Project-AgML/olive_tree_crown_detection) (800 train / 200 val images, resized to 1024 px, 30 epochs at `imgsz=640`, Tesla T4 GPU)
* **Validation Instances:** 959 olive trees across 200 validation images
* **Metrics:**
  | Metric | Score |
  | :--- | :---: |
  | Precision (`P`) | **88.3%** |
  | Recall (`R`) | **72.5%** |
  | `mAP@50` | **0.7763** |
  | `mAP@50:95` | **0.4120** |
  | Inference speed (T4) | **2.9 ms / image** |

### 2. Variety Classification (`olive_variety_best.pt`) — ⏳ Pending Training
* **Status:** Inference pipeline, `MobileNetV3-Small` training script, and Colab notebook are ready in [`ai-service/training/`](ai-service/training/README.md).
* **API behavior:** Returns explicit `503 MODEL_NOT_READY` (no simulated predictions) until trained weights are placed in `ai-service/models/olive_variety_best.pt`.

---

## 📖 API Documentation

Interactive API documentation is available once the containers are running:

* **Backend Swagger UI:** `http://localhost:8080/swagger-ui.html`
* **AI Service FastAPI Docs:** `http://localhost:8000/docs`
* **Gateway Entrypoint:** `http://localhost:8085`
  * `GET  /api/health` — System health (Backend + PostGIS + AI service)
  * `POST /api/auth/register` / `POST /api/auth/login` — JWT authentication
  * `GET / POST / PUT / DELETE /api/parcels` — Parcel CRUD + GeoJSON + PostGIS area
  * `GET / POST /api/parcels/{id}/trees` — Geolocated trees
  * `GET  /api/parcels/{id}/weather` — 7-day NASA POWER weather & irrigation indicator
  * `POST /api/parcels/{id}/detections` — Aerial image upload (optional GPS bounds)
  * `POST /api/parcels/{id}/varieties/classify` — Leaf/fruit variety upload
  * `GET  /api/trees/uncertain` — Human verification queue
  * `PUT  /api/parcels/{parcelId}/trees/{treeId}/verify-variety` — Confirm tree variety
  * `GET  /api/stats/summary` — Global agricultural KPIs & uncertainty rate

---

## ⚙️ Getting Started

### Prerequisites
* **Docker Desktop** with Docker Compose

### Quick Start

1. **Clone the repository:**
   ```bash
   git clone <your-repo-url>
   cd OliveSmart
   ```

2. **Copy environment template (optional — sensible dev defaults are built in):**
   ```bash
   cp .env.example .env
   ```

3. **Start all services:**
   ```bash
   docker compose up --build
   ```

4. **Open the application:**
   * **Web App:** `http://localhost:5173`
   * **API Gateway:** `http://localhost:8085/api/health`
   * **Swagger UI:** `http://localhost:8080/swagger-ui.html`
   * **FastAPI Docs:** `http://localhost:8000/docs`

> **Note on MinIO:** Public unauthenticated pulls for `minio/minio` on Docker Hub and Quay.io are restricted, so the MinIO service block is documented in `docker-compose.yml` while persistent local storage (`./data/uploads`) handles uploaded images out of the box.

---

## 📁 Project Structure

```text
OliveSmart/
├── api-gateway/        # Spring Cloud Gateway (:8085)
├── backend/            # Spring Boot + Security JWT + PostGIS (:8080)
├── ai-service/         # FastAPI + PyTorch CPU + Ultralytics YOLO (:8000)
│   ├── app/            # API, pixel->GPS geo conversion, lazy inference
│   ├── models/         # Trained weights (.pt — gitignored)
│   └── training/       # Training scripts & Google Colab notebooks
├── frontend/           # React + TypeScript + Vite + Leaflet (:5173)
├── .github/workflows/  # GitHub Actions CI pipeline
├── docker-compose.yml  # Full local orchestration
└── .env.example        # Environment variables template
```

---

## 🗺️ Roadmap (OLV-7 Alignment)

- [x] PostgreSQL + PostGIS spatial model & automatic hectare area calculation
- [x] Spring Boot REST API + Swagger UI
- [x] Stateless JWT authentication (Spring Security + BCrypt)
- [x] Spring Cloud Gateway single entrypoint (`api-gateway`)
- [x] Interactive Leaflet map (OpenStreetMap + Esri Satellite)
- [x] Real NASA POWER weather & irrigation indicator
- [x] Real YOLOv8 olive tree detection model (`olive_yolo_best.pt`, `mAP@50 = 0.7763`)
- [x] Uncertainty status (`UNCERTAIN`) & human verification API
- [x] Agricultural KPI dashboard & GitHub Actions CI
- [ ] Train `olive_variety_best.pt` on `Olive leaves — cultivars` (IPB)
- [ ] Compare additional baselines/architectures (Faster R-CNN, ResNet50, EfficientNet, ViT) & export ONNX
- [ ] Optional: Sentinel-2 NDVI integration, RabbitMQ async jobs, S3/MinIO mirror

---

## 🤝 Contributing

Contributions are welcome:
1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request
