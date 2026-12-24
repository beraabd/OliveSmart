import { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import type { MapMode, Parcel, Tree } from '../../types/models';

interface OliveMapProps {
  parcels: Parcel[];
  selectedParcelId: number | null;
  trees: Tree[];
  mode: MapMode;
  draftPoints: [number, number][]; // [lat, lon]
  onSelectParcel: (parcelId: number) => void;
  onMapClick: (lat: number, lon: number) => void;
}

const DEFAULT_CENTER: L.LatLngExpression = [33.8935, -5.5473]; // Région Meknès
const DEFAULT_ZOOM = 12;

export default function OliveMap({
  parcels,
  selectedParcelId,
  trees,
  mode,
  draftPoints,
  onSelectParcel,
  onMapClick,
}: OliveMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const parcelsLayerRef = useRef<L.LayerGroup | null>(null);
  const treesLayerRef = useRef<L.LayerGroup | null>(null);
  const draftLayerRef = useRef<L.LayerGroup | null>(null);

  const onMapClickRef = useRef(onMapClick);
  const modeRef = useRef(mode);

  useEffect(() => {
    onMapClickRef.current = onMapClick;
  }, [onMapClick]);

  useEffect(() => {
    modeRef.current = mode;
    if (containerRef.current) {
      containerRef.current.style.cursor =
        mode === 'view' ? '' : 'crosshair';
    }
  }, [mode]);

  // Initialisation unique de la carte Leaflet
  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current, {
      center: DEFAULT_CENTER,
      zoom: DEFAULT_ZOOM,
    });

    const osmLayer = L.tileLayer(
      'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
      {
        attribution: '&copy; OpenStreetMap contributors',
        maxZoom: 19,
      },
    );

    const satelliteLayer = L.tileLayer(
      'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
      {
        attribution: 'Tiles &copy; Esri',
        maxZoom: 19,
      },
    );

    osmLayer.addTo(map);
    L.control
      .layers(
        {
          Plan: osmLayer,
          Satellite: satelliteLayer,
        },
        {},
        { position: 'topright' },
      )
      .addTo(map);

    parcelsLayerRef.current = L.layerGroup().addTo(map);
    treesLayerRef.current = L.layerGroup().addTo(map);
    draftLayerRef.current = L.layerGroup().addTo(map);

    map.on('click', (e: L.LeafletMouseEvent) => {
      if (modeRef.current !== 'view') {
        onMapClickRef.current(e.latlng.lat, e.latlng.lng);
      }
    });

    mapRef.current = map;

    return () => {
      map.remove();
      mapRef.current = null;
    };
  }, []);

  // Affichage des parcelles enregistrées
  useEffect(() => {
    const layer = parcelsLayerRef.current;
    const map = mapRef.current;
    if (!layer || !map) return;

    layer.clearLayers();
    let selectedBounds: L.LatLngBounds | null = null;

    parcels.forEach((parcel) => {
      const latLngs: L.LatLngExpression[] = parcel.coordinates.map(
        ([lon, lat]) => [lat, lon],
      );
      const isSelected = parcel.id === selectedParcelId;

      const polygon = L.polygon(latLngs, {
        color: isSelected ? '#1b4332' : '#40916c',
        weight: isSelected ? 3 : 2,
        fillColor: isSelected ? '#52b788' : '#74c69d',
        fillOpacity: isSelected ? 0.35 : 0.2,
      });

      polygon.bindTooltip(
        `${parcel.name} (${parcel.areaHectares.toFixed(2)} ha)`,
        { sticky: true },
      );

      polygon.on('click', (e) => {
        if (modeRef.current === 'view') {
          L.DomEvent.stopPropagation(e);
          onSelectParcel(parcel.id);
        }
      });

      polygon.addTo(layer);

      if (isSelected) {
        selectedBounds = polygon.getBounds();
      }
    });

    if (selectedBounds && mode === 'view') {
      map.fitBounds(selectedBounds, { padding: [40, 40], maxZoom: 17 });
    }
  }, [parcels, selectedParcelId, mode, onSelectParcel]);

  // Affichage des oliviers de la parcelle sélectionnée
  useEffect(() => {
    const layer = treesLayerRef.current;
    if (!layer) return;

    layer.clearLayers();

    trees.forEach((tree) => {
      const marker = L.circleMarker([tree.latitude, tree.longitude], {
        radius: 6,
        color: '#1b4332',
        weight: 2,
        fillColor: tree.source === 'YOLO_DETECTION' ? '#e76f51' : '#2d6a4f',
        fillOpacity: 0.9,
      });

      marker.bindPopup(
        `<strong>Olivier #${tree.id}</strong><br/>` +
          `Source : ${tree.source}<br/>` +
          `Variété : ${tree.varietyName || 'Non définie'}<br/>` +
          `GPS : ${tree.latitude.toFixed(6)}, ${tree.longitude.toFixed(6)}`,
      );

      marker.addTo(layer);
    });
  }, [trees]);

  // Prévisualisation du polygone en cours de dessin
  useEffect(() => {
    const layer = draftLayerRef.current;
    if (!layer) return;

    layer.clearLayers();

    draftPoints.forEach((pt, idx) => {
      L.circleMarker(pt, {
        radius: 5,
        color: '#b45309',
        fillColor: '#f59e0b',
        fillOpacity: 1,
      })
        .bindTooltip(`Sommet ${idx + 1}`)
        .addTo(layer);
    });

    if (draftPoints.length >= 2) {
      if (draftPoints.length >= 3) {
        L.polygon(draftPoints, {
          color: '#d97706',
          weight: 2,
          dashArray: '6, 6',
          fillColor: '#fbbf24',
          fillOpacity: 0.2,
        }).addTo(layer);
      } else {
        L.polyline(draftPoints, {
          color: '#d97706',
          weight: 2,
          dashArray: '6, 6',
        }).addTo(layer);
      }
    }
  }, [draftPoints]);

  return <div ref={containerRef} className="olive-map" />;
}
