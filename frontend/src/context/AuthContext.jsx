import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/index.js';
import { getToken, setToken } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(!!getToken());

  useEffect(() => {
    if (!getToken()) return;
    authApi.me()
      .then(setUser)
      .catch(() => { setToken(null); setUser(null); })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    const onLogout = () => setUser(null);
    window.addEventListener('hireai:logout', onLogout);
    return () => window.removeEventListener('hireai:logout', onLogout);
  }, []);

  const handleAuth = useCallback(res => {
    setToken(res.token);
    setUser(res.user);
    return res.user;
  }, []);

  const login = useCallback((email, password) => authApi.login({ email, password }).then(handleAuth), [handleAuth]);
  const register = useCallback(body => authApi.register(body).then(handleAuth), [handleAuth]);
  const logout = useCallback(() => { setToken(null); setUser(null); }, []);

  return (
    <AuthContext.Provider value={{ user, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}

export const isRecruiter = user => user && user.role === 'RECRUITER';
export const isAdmin = user => user && user.role === 'ADMIN';
export const isCandidate = user => user && user.role === 'CANDIDATE';
