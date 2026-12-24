export interface DatabaseHealth {
  status: string;
  postgisVersion?: string;
  error?: string;
}

export interface AiServiceHealth {
  status: string;
  service?: string;
  yolo_model_ready?: boolean;
  variety_model_ready?: boolean;
  note?: string;
  error?: string;
}

export interface BackendHealth {
  service: string;
  status: string;
  timestamp: string;
  database: DatabaseHealth;
  aiService: AiServiceHealth;
}

export interface Parcel {
  id: number;
  name: string;
  locationLabel?: string | null;
  areaHectares: number;
  treeCount: number;
  coordinates: [number, number][]; // [longitude, latitude]
  createdAt: string;
  updatedAt: string;
}

export interface ParcelPayload {
  name: string;
  locationLabel?: string;
  coordinates: [number, number][]; // [longitude, latitude]
}

export interface Tree {
  id: number;
  parcelId: number;
  latitude: number;
  longitude: number;
  varietyId?: number | null;
  varietyName?: string | null;
  varietyStatus: string;
  varietyConfidence?: number | null;
  source: string;
  confidence?: number | null;
  createdAt: string;
}

export interface WeatherDay {
  date: string;
  temperatureC?: number | null;
  precipitationMm?: number | null;
  humidityPct?: number | null;
}

export interface WeatherSummary {
  parcelId: number;
  latitude: number;
  longitude: number;
  source: string;
  periodStart: string;
  periodEnd: string;
  avgTemperatureC: number;
  totalPrecipitationMm: number;
  avgHumidityPct: number;
  irrigationNeed: 'LOW' | 'MODERATE' | 'HIGH' | string;
  irrigationNote: string;
  days: WeatherDay[];
}

export interface TreePayload {
  latitude: number;
  longitude: number;
  varietyId?: number | null;
}

export interface Analysis {
  id: number;
  parcelId: number;
  type: string;
  status: string;
  imagePath?: string | null;
  detectedCount?: number | null;
  errorMessage?: string | null;
  resultJson?: string | null;
  createdAt: string;
}

export interface StatsNamedCount {
  name: string;
  count: number;
}

export interface ParcelStat {
  id: number;
  name: string;
  areaHectares: number;
  treeCount: number;
  densityPerHectare: number;
}

export interface StatsSummary {
  totalParcels: number;
  totalAreaHectares: number;
  totalTrees: number;
  uncertainTreesCount: number;
  uncertaintyRatePct: number;
  averageDensityPerHectare: number;
  totalAnalyses: number;
  analysesByStatus: Record<string, number>;
  treesByVariety: StatsNamedCount[];
  parcels: ParcelStat[];
}

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export type MapMode = 'view' | 'draw-parcel' | 'add-tree';
