import { useCallback, useEffect, useState } from 'react';
import { api, clearToken, getToken } from './api/client';
import AuthScreen from './features/auth/AuthScreen';
import OliveMap from './features/map/OliveMap';
import type {
  Analysis,
  BackendHealth,
  MapMode,
  Parcel,
  StatsSummary,
  Tree,
  User,
  WeatherSummary,
} from './types/models';

type Tab = 'map' | 'stats' | 'health';

function StatusBadge({ status }: { status?: string }) {
  if (status === 'UP') {
    return <span className="badge badge-up">UP</span>;
  }
  if (status === 'DOWN') {
    return <span className="badge badge-down">DOWN</span>;
  }
  return <span className="badge badge-warn">{status || 'INCONNU'}</span>;
}

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [authChecking, setAuthChecking] = useState<boolean>(true);
  const [tab, setTab] = useState<Tab>('map');

  // État système (Étape 1)
  const [health, setHealth] = useState<BackendHealth | null>(null);
  const [healthError, setHealthError] = useState<string | null>(null);
  const [healthLoading, setHealthLoading] = useState<boolean>(false);

  // Statistiques globales
  const [stats, setStats] = useState<StatsSummary | null>(null);
  const [statsLoading, setStatsLoading] = useState<boolean>(false);
  const [statsError, setStatsError] = useState<string | null>(null);

  // Parcelles, oliviers et carte (Étapes 2 & 3)
  const [parcels, setParcels] = useState<Parcel[]>([]);
  const [selectedParcelId, setSelectedParcelId] = useState<number | null>(null);
  const [trees, setTrees] = useState<Tree[]>([]);
  const [analyses, setAnalyses] = useState<Analysis[]>([]);
  const [aiBusy, setAiBusy] = useState(false);
  const [sampleType, setSampleType] = useState<'LEAF' | 'FRUIT'>('LEAF');
  const [useParcelBounds, setUseParcelBounds] = useState(true);
  const [weather, setWeather] = useState<WeatherSummary | null>(null);
  const [weatherLoading, setWeatherLoading] = useState(false);
  const [weatherError, setWeatherError] = useState<string | null>(null);
  const [mode, setMode] = useState<MapMode>('view');
  const [draftPoints, setDraftPoints] = useState<[number, number][]>([]);
  const [parcelName, setParcelName] = useState('');
  const [locationLabel, setLocationLabel] = useState('');
  const [uiError, setUiError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const selectedParcel =
    parcels.find((p) => p.id === selectedParcelId) ?? null;

  const loadParcels = useCallback(async () => {
    setUiError(null);
    try {
      const data = await api.getParcels();
      setParcels(data);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : 'Erreur de chargement des parcelles',
      );
    }
  }, []);

  const loadTrees = useCallback(async (parcelId: number) => {
    try {
      const [treesData, analysesData] = await Promise.all([
        api.getTrees(parcelId),
        api.getAnalyses(parcelId),
      ]);
      setTrees(treesData);
      setAnalyses(analysesData);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : 'Erreur de chargement des données',
      );
    }
  }, []);

  const checkHealth = useCallback(async () => {
    setHealthLoading(true);
    setHealthError(null);
    try {
      const data = await api.getHealth();
      setHealth(data);
    } catch (err) {
      setHealth(null);
      setHealthError(
        err instanceof Error
          ? err.message
          : 'Impossible de joindre le backend Spring Boot.',
      );
    } finally {
      setHealthLoading(false);
    }
  }, []);

  useEffect(() => {
    const token = getToken();
    if (!token) {
      setAuthChecking(false);
      return;
    }
    api
      .me()
      .then((currentUser) => setUser(currentUser))
      .catch(() => {
        clearToken();
        setUser(null);
      })
      .finally(() => setAuthChecking(false));
  }, []);

  useEffect(() => {
    if (user) {
      void loadParcels();
    }
  }, [user, loadParcels]);

  useEffect(() => {
    setWeather(null);
    setWeatherError(null);
    if (selectedParcelId !== null) {
      void loadTrees(selectedParcelId);
    } else {
      setTrees([]);
      setAnalyses([]);
    }
  }, [selectedParcelId, loadTrees]);

  const handleLoadWeather = async () => {
    if (selectedParcelId === null) return;
    setWeatherLoading(true);
    setWeatherError(null);
    try {
      const data = await api.getParcelWeather(selectedParcelId);
      setWeather(data);
    } catch (err) {
      setWeather(null);
      setWeatherError(
        err instanceof Error ? err.message : 'Météo NASA POWER indisponible',
      );
    } finally {
      setWeatherLoading(false);
    }
  };

  const loadStats = useCallback(async () => {
    setStatsLoading(true);
    setStatsError(null);
    try {
      const data = await api.getStatsSummary();
      setStats(data);
    } catch (err) {
      setStatsError(
        err instanceof Error ? err.message : 'Erreur de chargement des statistiques',
      );
    } finally {
      setStatsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (tab === 'health') {
      void checkHealth();
    } else if (tab === 'stats') {
      void loadStats();
    }
  }, [tab, checkHealth, loadStats]);

  const handleSelectParcel = useCallback((parcelId: number) => {
    setSelectedParcelId(parcelId);
    setMode('view');
    setDraftPoints([]);
    setUiError(null);
  }, []);

  const handleMapClick = useCallback(
    async (lat: number, lon: number) => {
      setUiError(null);
      if (mode === 'draw-parcel') {
        setDraftPoints((prev) => [...prev, [lat, lon]]);
        return;
      }

      if (mode === 'add-tree' && selectedParcelId !== null) {
        try {
          await api.addTree(selectedParcelId, { latitude: lat, longitude: lon });
          await Promise.all([loadTrees(selectedParcelId), loadParcels()]);
        } catch (err) {
          setUiError(
            err instanceof Error ? err.message : "Erreur lors de l'ajout de l'olivier",
          );
        }
      }
    },
    [mode, selectedParcelId, loadTrees, loadParcels],
  );

  const handleSaveParcel = async () => {
    if (draftPoints.length < 3) {
      setUiError('Place au moins 3 sommets sur la carte.');
      return;
    }
    if (!parcelName.trim()) {
      setUiError('Saisis un nom de parcelle.');
      return;
    }

    setSaving(true);
    setUiError(null);
    try {
      const created = await api.createParcel({
        name: parcelName.trim(),
        locationLabel: locationLabel.trim() || undefined,
        // Conversion [lat, lon] Leaflet -> [lon, lat] GeoJSON / PostGIS
        coordinates: draftPoints.map(([lat, lon]) => [lon, lat]),
      });
      setParcelName('');
      setLocationLabel('');
      setDraftPoints([]);
      setMode('view');
      await loadParcels();
      setSelectedParcelId(created.id);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : 'Erreur lors de la création de la parcelle',
      );
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteParcel = async (parcelId: number) => {
    setUiError(null);
    try {
      await api.deleteParcel(parcelId);
      if (selectedParcelId === parcelId) {
        setSelectedParcelId(null);
        setTrees([]);
        setMode('view');
      }
      await loadParcels();
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : 'Erreur lors de la suppression',
      );
    }
  };

  const handleDeleteTree = async (treeId: number) => {
    if (selectedParcelId === null) return;
    setUiError(null);
    try {
      await api.deleteTree(selectedParcelId, treeId);
      await Promise.all([loadTrees(selectedParcelId), loadParcels()]);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : "Erreur lors de la suppression de l'olivier",
      );
    }
  };

  const handleDetectUpload = async (file: File | undefined) => {
    if (!file || selectedParcelId === null || !selectedParcel) return;
    setAiBusy(true);
    setUiError(null);
    try {
      let bounds:
        | { minLat: number; maxLat: number; minLon: number; maxLon: number }
        | undefined;
      if (useParcelBounds && selectedParcel.coordinates.length > 0) {
        const lons = selectedParcel.coordinates.map(([lon]) => lon);
        const lats = selectedParcel.coordinates.map(([, lat]) => lat);
        bounds = {
          minLat: Math.min(...lats),
          maxLat: Math.max(...lats),
          minLon: Math.min(...lons),
          maxLon: Math.max(...lons),
        };
      }
      await api.detectTrees(selectedParcelId, file, bounds);
      await loadTrees(selectedParcelId);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : "Erreur lors de l'envoi de l'image",
      );
    } finally {
      setAiBusy(false);
    }
  };

  const handleVarietyUpload = async (file: File | undefined) => {
    if (!file || selectedParcelId === null) return;
    setAiBusy(true);
    setUiError(null);
    try {
      await api.classifyVariety(selectedParcelId, sampleType, file);
      await loadTrees(selectedParcelId);
    } catch (err) {
      setUiError(
        err instanceof Error ? err.message : "Erreur lors de l'envoi de l'image",
      );
    } finally {
      setAiBusy(false);
    }
  };

  const handleLogout = () => {
    clearToken();
    setUser(null);
    setParcels([]);
    setSelectedParcelId(null);
    setTrees([]);
    setAnalyses([]);
    setStats(null);
    setMode('view');
  };

  if (authChecking) {
    return (
      <div style={{ padding: '2rem', textAlign: 'center', color: '#52606d' }}>
        Chargement d’OliveSmart...
      </div>
    );
  }

  if (!user) {
    return <AuthScreen onAuthenticated={(u) => setUser(u)} />;
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <h1>OliveSmart</h1>
          <span>{user.fullName}</span>
        </div>
        <nav className="nav-tabs">
          <button
            type="button"
            className={`tab-btn ${tab === 'map' ? 'active' : ''}`}
            onClick={() => setTab('map')}
          >
            Carte & Parcelles
          </button>
          <button
            type="button"
            className={`tab-btn ${tab === 'stats' ? 'active' : ''}`}
            onClick={() => setTab('stats')}
          >
            Statistiques
          </button>
          <button
            type="button"
            className={`tab-btn ${tab === 'health' ? 'active' : ''}`}
            onClick={() => setTab('health')}
          >
            État système
          </button>
          <button type="button" className="tab-btn" onClick={handleLogout}>
            Déconnexion
          </button>
        </nav>
      </header>

      {tab === 'map' ? (
        <div className="workspace">
          <aside className="sidebar">
            {uiError && <div className="alert-error">{uiError}</div>}

            <section>
              <div className="section-header">
                <h2>Parcelles ({parcels.length})</h2>
                {mode !== 'draw-parcel' && (
                  <button
                    type="button"
                    className="btn btn-sm"
                    onClick={() => {
                      setMode('draw-parcel');
                      setDraftPoints([]);
                      setUiError(null);
                    }}
                  >
                    + Nouvelle parcelle
                  </button>
                )}
              </div>

              {mode === 'draw-parcel' && (
                <div className="card card-subtle">
                  <div className="form-group">
                    <label htmlFor="parcel-name">Nom de la parcelle</label>
                    <input
                      id="parcel-name"
                      type="text"
                      placeholder="Ex. Oliveraie Nord"
                      value={parcelName}
                      onChange={(e) => setParcelName(e.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label htmlFor="parcel-location">Lieu (optionnel)</label>
                    <input
                      id="parcel-location"
                      type="text"
                      placeholder="Ex. Meknès"
                      value={locationLabel}
                      onChange={(e) => setLocationLabel(e.target.value)}
                    />
                  </div>
                  <p className="muted" style={{ marginBottom: '0.6rem' }}>
                    Clique sur la carte pour placer les sommets ({draftPoints.length} point
                    {draftPoints.length > 1 ? 's' : ''}). Minimum 3 points.
                  </p>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn-sm"
                      disabled={saving || draftPoints.length < 3}
                      onClick={() => void handleSaveParcel()}
                    >
                      {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={draftPoints.length === 0}
                      onClick={() => setDraftPoints((prev) => prev.slice(0, -1))}
                    >
                      Annuler dernier point
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => {
                        setMode('view');
                        setDraftPoints([]);
                      }}
                    >
                      Fermer
                    </button>
                  </div>
                </div>
              )}

              {parcels.length === 0 ? (
                <p className="muted">
                  Aucune parcelle enregistrée. Clique sur « + Nouvelle parcelle » pour en
                  dessiner une sur la carte.
                </p>
              ) : (
                <div className="parcel-list">
                  {parcels.map((parcel) => (
                    <div
                      key={parcel.id}
                      className={`parcel-item ${
                        parcel.id === selectedParcelId ? 'selected' : ''
                      }`}
                      onClick={() => handleSelectParcel(parcel.id)}
                    >
                      <div className="parcel-item-top">
                        <strong>{parcel.name}</strong>
                        <button
                          type="button"
                          className="btn-danger"
                          onClick={(e) => {
                            e.stopPropagation();
                            void handleDeleteParcel(parcel.id);
                          }}
                        >
                          Suppr.
                        </button>
                      </div>
                      <div className="parcel-meta">
                        {parcel.locationLabel ? `${parcel.locationLabel} • ` : ''}
                        {parcel.areaHectares.toFixed(2)} ha • {parcel.treeCount} olivier
                        {parcel.treeCount > 1 ? 's' : ''}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {selectedParcel && (
              <section className="card card-subtle">
                <div className="section-header">
                  <h2>{selectedParcel.name}</h2>
                  <button
                    type="button"
                    className={`btn btn-sm ${mode === 'add-tree' ? 'btn-secondary' : ''}`}
                    onClick={() =>
                      setMode((prev) => (prev === 'add-tree' ? 'view' : 'add-tree'))
                    }
                  >
                    {mode === 'add-tree' ? 'Terminer' : '+ Ajouter olivier'}
                  </button>
                </div>
                <p className="muted">
                  Surface calculée (PostGIS) :{' '}
                  <strong>{selectedParcel.areaHectares.toFixed(4)} ha</strong>
                </p>
                {trees.length === 0 ? (
                  <p className="muted" style={{ marginTop: '0.5rem' }}>
                    Aucun olivier dans cette parcelle.
                  </p>
                ) : (
                  <div className="tree-list">
                    {trees.map((tree) => (
                      <div key={tree.id} className="tree-row">
                        <span>
                          #{tree.id} ({tree.latitude.toFixed(5)},{' '}
                          {tree.longitude.toFixed(5)})
                        </span>
                        <button
                          type="button"
                          className="btn-danger"
                          onClick={() => void handleDeleteTree(tree.id)}
                        >
                          ×
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            )}

            {selectedParcel && (
              <section className="card card-subtle">
                <div className="section-header">
                  <h2>Météo & Irrigation</h2>
                  <button
                    type="button"
                    className="btn btn-sm"
                    disabled={weatherLoading}
                    onClick={() => void handleLoadWeather()}
                  >
                    {weatherLoading ? 'Chargement...' : 'Charger (NASA)'}
                  </button>
                </div>
                {weatherError && (
                  <div className="alert-error" style={{ marginTop: '0.4rem' }}>
                    {weatherError}
                  </div>
                )}
                {weather && (
                  <div style={{ fontSize: '0.84rem' }}>
                    <p className="muted" style={{ marginBottom: '0.4rem' }}>
                      {weather.source} ({weather.periodStart} → {weather.periodEnd})
                    </p>
                    <div>
                      Temp. moy. : <strong>{weather.avgTemperatureC} °C</strong>
                    </div>
                    <div>
                      Pluie cumulée : <strong>{weather.totalPrecipitationMm} mm</strong>
                    </div>
                    <div>
                      Humidité moy. : <strong>{weather.avgHumidityPct} %</strong>
                    </div>
                    <div style={{ marginTop: '0.4rem' }}>
                      Irrigation :{' '}
                      <span
                        className={`badge ${
                          weather.irrigationNeed === 'HIGH'
                            ? 'badge-down'
                            : weather.irrigationNeed === 'MODERATE'
                              ? 'badge-warn'
                              : 'badge-up'
                        }`}
                      >
                        {weather.irrigationNeed}
                      </span>
                    </div>
                    <p className="muted" style={{ marginTop: '0.25rem' }}>
                      {weather.irrigationNote}
                    </p>
                  </div>
                )}
              </section>
            )}

            {selectedParcel && (
              <section className="card card-subtle">
                <div className="section-header">
                  <h2>Analyse IA</h2>
                </div>
                <p className="muted" style={{ marginBottom: '0.6rem' }}>
                  Détection YOLO (arbres) active avec <code>olive_yolo_best.pt</code>.
                  Classification de variétés (feuille/fruit) en attente d’entraînement
                  (aucun résultat simulé).
                </p>

                <div className="form-group">
                  <label htmlFor="detect-upload">Image aérienne (JPG/PNG)</label>
                  <label
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: '0.4rem',
                      fontWeight: 400,
                      fontSize: '0.8rem',
                      color: '#52606d',
                    }}
                  >
                    <input
                      type="checkbox"
                      checked={useParcelBounds}
                      onChange={(e) => setUseParcelBounds(e.target.checked)}
                    />
                    Utiliser les bornes GPS de la parcelle
                  </label>
                  <input
                    id="detect-upload"
                    type="file"
                    accept="image/jpeg,image/png"
                    disabled={aiBusy}
                    onChange={(e) => {
                      void handleDetectUpload(e.target.files?.[0]);
                      e.target.value = '';
                    }}
                  />
                </div>

                <div className="form-group">
                  <label htmlFor="variety-upload">
                    Photo feuille / fruit (JPG/PNG)
                  </label>
                  <div className="btn-row" style={{ marginBottom: '0.35rem' }}>
                    <button
                      type="button"
                      className={`btn btn-sm ${
                        sampleType === 'LEAF' ? '' : 'btn-secondary'
                      }`}
                      onClick={() => setSampleType('LEAF')}
                    >
                      Feuille
                    </button>
                    <button
                      type="button"
                      className={`btn btn-sm ${
                        sampleType === 'FRUIT' ? '' : 'btn-secondary'
                      }`}
                      onClick={() => setSampleType('FRUIT')}
                    >
                      Fruit
                    </button>
                  </div>
                  <input
                    id="variety-upload"
                    type="file"
                    accept="image/jpeg,image/png"
                    disabled={aiBusy}
                    onChange={(e) => {
                      void handleVarietyUpload(e.target.files?.[0]);
                      e.target.value = '';
                    }}
                  />
                </div>

                {analyses.length > 0 && (
                  <div className="tree-list">
                    {analyses.map((a) => (
                      <div
                        key={a.id}
                        className="tree-row"
                        style={{ flexDirection: 'column', alignItems: 'flex-start', gap: '0.2rem' }}
                      >
                        <div style={{ display: 'flex', justifyContent: 'space-between', width: '100%' }}>
                          <strong>{a.type}</strong>
                          <span
                            className={`badge ${
                              a.status === 'COMPLETED'
                                ? 'badge-up'
                                : a.status === 'MODEL_NOT_READY'
                                  ? 'badge-warn'
                                  : 'badge-down'
                            }`}
                          >
                            {a.status}
                          </span>
                        </div>
                        {a.detectedCount !== null && a.detectedCount !== undefined && (
                          <span style={{ fontSize: '0.82rem', color: '#2f5233', fontWeight: 600 }}>
                            Oliviers détectés : {a.detectedCount}
                          </span>
                        )}
                        {a.errorMessage && (
                          <span className="muted" style={{ fontSize: '0.78rem' }}>
                            {a.errorMessage}
                          </span>
                        )}
                      </div>
                    ))}
                  </div>
                )}
              </section>
            )}
          </aside>

          <main className="map-pane">
            {mode === 'draw-parcel' && (
              <div className="map-banner">
                Mode dessin : clique sur la carte pour ajouter les sommets de la parcelle
              </div>
            )}
            {mode === 'add-tree' && selectedParcel && (
              <div className="map-banner">
                Mode ajout d’olivier : clique sur la carte pour placer un arbre dans «{' '}
                {selectedParcel.name} »
              </div>
            )}
            <OliveMap
              parcels={parcels}
              selectedParcelId={selectedParcelId}
              trees={trees}
              mode={mode}
              draftPoints={draftPoints}
              onSelectParcel={handleSelectParcel}
              onMapClick={(lat, lon) => void handleMapClick(lat, lon)}
            />
          </main>
        </div>
      ) : tab === 'stats' ? (
        <main className="stats-container">
          <div className="section-header">
            <h2>Tableau de bord agricole</h2>
            <button
              type="button"
              className="btn btn-sm"
              disabled={statsLoading}
              onClick={() => void loadStats()}
            >
              {statsLoading ? 'Actualisation...' : 'Actualiser'}
            </button>
          </div>

          {statsError && <div className="alert-error">{statsError}</div>}

          {stats && (
            <>
              <div className="kpi-grid">
                <div className="kpi-card">
                  <div className="kpi-label">Parcelles</div>
                  <div className="kpi-value">{stats.totalParcels}</div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Surface totale</div>
                  <div className="kpi-value">{stats.totalAreaHectares.toFixed(2)} ha</div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Oliviers enregistrés</div>
                  <div className="kpi-value">{stats.totalTrees}</div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Densité moyenne</div>
                  <div className="kpi-value">
                    {stats.averageDensityPerHectare.toFixed(1)} /ha
                  </div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Arbres incertains</div>
                  <div className="kpi-value">
                    {stats.uncertainTreesCount}{' '}
                    <span style={{ fontSize: '0.9rem', fontWeight: 500, color: '#52606d' }}>
                      ({stats.uncertaintyRatePct.toFixed(1)}%)
                    </span>
                  </div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Analyses IA</div>
                  <div className="kpi-value">{stats.totalAnalyses}</div>
                </div>
              </div>

              <div className="stats-grid">
                <div className="card">
                  <div className="section-header">
                    <h2>Répartition par variété</h2>
                  </div>
                  {stats.treesByVariety.length === 0 ? (
                    <p className="muted">Aucun olivier enregistré.</p>
                  ) : (
                    stats.treesByVariety.map((v) => {
                      const pct =
                        stats.totalTrees > 0 ? (v.count / stats.totalTrees) * 100 : 0;
                      return (
                        <div key={v.name} className="bar-row">
                          <div className="bar-row-head">
                            <span>{v.name}</span>
                            <strong>
                              {v.count} ({pct.toFixed(0)}%)
                            </strong>
                          </div>
                          <div className="bar-track">
                            <div className="bar-fill" style={{ width: `${pct}%` }} />
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>

                <div className="card">
                  <div className="section-header">
                    <h2>Statuts des analyses IA</h2>
                  </div>
                  {Object.keys(stats.analysesByStatus).length === 0 ? (
                    <p className="muted">Aucune analyse effectuée.</p>
                  ) : (
                    Object.entries(stats.analysesByStatus).map(([status, count]) => (
                      <div key={status} className="tree-row" style={{ marginBottom: '0.4rem' }}>
                        <span>{status}</span>
                        <strong>{count}</strong>
                      </div>
                    ))
                  )}
                </div>
              </div>

              <div className="card">
                <div className="section-header">
                  <h2>Détail par parcelle</h2>
                </div>
                {stats.parcels.length === 0 ? (
                  <p className="muted">Aucune parcelle enregistrée.</p>
                ) : (
                  <table className="stats-table">
                    <thead>
                      <tr>
                        <th>Parcelle</th>
                        <th>Surface (ha)</th>
                        <th>Oliviers</th>
                        <th>Densité (arbres/ha)</th>
                      </tr>
                    </thead>
                    <tbody>
                      {stats.parcels.map((p) => (
                        <tr key={p.id}>
                          <td>{p.name}</td>
                          <td>{p.areaHectares.toFixed(2)}</td>
                          <td>{p.treeCount}</td>
                          <td>{p.densityPerHectare.toFixed(1)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            </>
          )}
        </main>
      ) : (
        <main className="container-health">
          <div className="card">
            <div className="card-header">
              <strong>Backend (Spring Boot)</strong>
              <StatusBadge
                status={healthLoading ? 'VERIFICATION' : health?.status ?? 'DOWN'}
              />
            </div>
            {healthError && <p className="muted">Erreur : {healthError}</p>}
            {health && <p className="muted">Horodatage : {health.timestamp}</p>}
          </div>

          <div className="card">
            <div className="card-header">
              <strong>Base de données (PostgreSQL + PostGIS)</strong>
              <StatusBadge status={health?.database?.status} />
            </div>
            {health?.database?.postgisVersion && (
              <p className="muted">PostGIS : {health.database.postgisVersion}</p>
            )}
            {health?.database?.error && (
              <p className="muted">Erreur : {health.database.error}</p>
            )}
          </div>

          <div className="card">
            <div className="card-header">
              <strong>Service IA (FastAPI)</strong>
              <StatusBadge status={health?.aiService?.status} />
            </div>
            {health?.aiService?.status === 'UP' && (
              <>
                <p className="muted">
                  Modèle YOLO (arbres) :{' '}
                  {health.aiService.yolo_model_ready ? 'Prêt' : 'Non entraîné / absent'}
                </p>
                <p className="muted">
                  Modèle Variétés (feuilles/fruits) :{' '}
                  {health.aiService.variety_model_ready
                    ? 'Prêt'
                    : 'Non entraîné / absent'}
                </p>
                {health.aiService.note && (
                  <p className="muted">{health.aiService.note}</p>
                )}
              </>
            )}
            {health?.aiService?.error && (
              <p className="muted">Erreur : {health.aiService.error}</p>
            )}
          </div>

          <div>
            <button
              type="button"
              className="btn"
              onClick={() => void checkHealth()}
              disabled={healthLoading}
            >
              {healthLoading ? 'Vérification...' : 'Rafraîchir l’état'}
            </button>
          </div>
        </main>
      )}
    </div>
  );
}
