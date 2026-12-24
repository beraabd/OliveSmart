import { useState, type FormEvent } from 'react';
import { api, setToken } from '../../api/client';
import type { User } from '../../types/models';

interface AuthScreenProps {
  onAuthenticated: (user: User) => void;
}

export default function AuthScreen({ onAuthenticated }: AuthScreenProps) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const response =
        mode === 'login'
          ? await api.login({ email, password })
          : await api.register({ fullName, email, password });
      setToken(response.token);
      onAuthenticated(response.user);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Erreur d’authentification',
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      style={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '1rem',
        background: '#f4f7f2',
      }}
    >
      <div className="card" style={{ width: '100%', maxWidth: '400px', padding: '1.75rem' }}>
        <h1 style={{ margin: '0 0 0.25rem', color: '#2f5233', fontSize: '1.5rem' }}>
          OliveSmart
        </h1>
        <p className="muted" style={{ marginBottom: '1.25rem' }}>
          {mode === 'login'
            ? 'Connecte-toi pour accéder à tes parcelles.'
            : 'Crée un compte pour commencer.'}
        </p>

        {error && (
          <div className="alert-error" style={{ marginBottom: '0.9rem' }}>
            {error}
          </div>
        )}

        <form onSubmit={(e) => void handleSubmit(e)}>
          {mode === 'register' && (
            <div className="form-group">
              <label htmlFor="auth-name">Nom complet</label>
              <input
                id="auth-name"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Ex. Abdellah"
              />
            </div>
          )}

          <div className="form-group">
            <label htmlFor="auth-email">Email</label>
            <input
              id="auth-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="etudiant@olivesmart.ma"
            />
          </div>

          <div className="form-group">
            <label htmlFor="auth-password">Mot de passe</label>
            <input
              id="auth-password"
              type="password"
              required
              minLength={mode === 'register' ? 6 : 1}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
            />
          </div>

          <button
            type="submit"
            className="btn"
            style={{ width: '100%', marginTop: '0.5rem', padding: '0.6rem' }}
            disabled={submitting}
          >
            {submitting
              ? 'Patiente...'
              : mode === 'login'
                ? 'Se connecter'
                : 'Créer le compte'}
          </button>
        </form>

        <div style={{ marginTop: '1rem', textAlign: 'center' }}>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => {
              setMode((m) => (m === 'login' ? 'register' : 'login'));
              setError(null);
            }}
          >
            {mode === 'login'
              ? 'Pas encore de compte ? S’inscrire'
              : 'Déjà un compte ? Se connecter'}
          </button>
        </div>
      </div>
    </div>
  );
}
