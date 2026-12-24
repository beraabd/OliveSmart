import type {
  Analysis,
  AuthResponse,
  BackendHealth,
  Parcel,
  ParcelPayload,
  StatsSummary,
  Tree,
  TreePayload,
  User,
  WeatherSummary,
} from '../types/models';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const TOKEN_KEY = 'olivesmart_token';

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY);
}

function authHeaders(extra?: HeadersInit): HeadersInit {
  const token = getToken();
  return {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(extra || {}),
  };
}

async function handleError(response: Response): Promise<never> {
  let message = `HTTP ${response.status}`;
  try {
    const errBody = await response.json();
    if (errBody?.message) {
      message = errBody.message;
    }
  } catch {
    // Garde le message HTTP par défaut
  }
  throw new Error(message);
}

async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: authHeaders({
      'Content-Type': 'application/json',
      ...(options?.headers || {}),
    }),
  });

  if (!response.ok) {
    return handleError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

export const api = {
  getHealth: () => request<BackendHealth>('/health'),

  register: (payload: { fullName: string; email: string; password: string }) =>
    request<AuthResponse>('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  login: (payload: { email: string; password: string }) =>
    request<AuthResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  me: () => request<User>('/auth/me'),

  getStatsSummary: () => request<StatsSummary>('/stats/summary'),
  getParcelWeather: (parcelId: number) =>
    request<WeatherSummary>(`/parcels/${parcelId}/weather`),
  getUncertainTrees: () => request<Tree[]>('/trees/uncertain'),

  getParcels: () => request<Parcel[]>('/parcels'),
  createParcel: (payload: ParcelPayload) =>
    request<Parcel>('/parcels', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deleteParcel: (id: number) =>
    request<void>(`/parcels/${id}`, { method: 'DELETE' }),

  getTrees: (parcelId: number) => request<Tree[]>(`/parcels/${parcelId}/trees`),
  addTree: (parcelId: number, payload: TreePayload) =>
    request<Tree>(`/parcels/${parcelId}/trees`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deleteTree: (parcelId: number, treeId: number) =>
    request<void>(`/parcels/${parcelId}/trees/${treeId}`, { method: 'DELETE' }),

  getAnalyses: (parcelId: number) =>
    request<Analysis[]>(`/parcels/${parcelId}/analyses`),

  detectTrees: async (
    parcelId: number,
    file: File,
    bounds?: { minLat: number; maxLat: number; minLon: number; maxLon: number },
  ): Promise<Analysis> => {
    const formData = new FormData();
    formData.append('image', file);
    const params = new URLSearchParams();
    if (bounds) {
      params.set('minLat', String(bounds.minLat));
      params.set('maxLat', String(bounds.maxLat));
      params.set('minLon', String(bounds.minLon));
      params.set('maxLon', String(bounds.maxLon));
    }
    const qs = params.toString();
    const url = `${API_BASE_URL}/parcels/${parcelId}/detections${qs ? `?${qs}` : ''}`;
    const response = await fetch(url, {
      method: 'POST',
      headers: authHeaders(),
      body: formData,
    });
    if (!response.ok) return handleError(response);
    return response.json() as Promise<Analysis>;
  },

  classifyVariety: async (
    parcelId: number,
    sampleType: 'LEAF' | 'FRUIT',
    file: File,
  ): Promise<Analysis> => {
    const formData = new FormData();
    formData.append('image', file);
    const response = await fetch(
      `${API_BASE_URL}/parcels/${parcelId}/varieties/classify?sampleType=${sampleType}`,
      {
        method: 'POST',
        headers: authHeaders(),
        body: formData,
      },
    );
    if (!response.ok) return handleError(response);
    return response.json() as Promise<Analysis>;
  },
};
