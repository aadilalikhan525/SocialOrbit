import { createContext, useContext, useState, useEffect } from 'react';
import { authApi } from '../api/authApi';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem('socialorbit_user');
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });
  const [token, setToken] = useState(() => localStorage.getItem('socialorbit_token') || null);
  const [isLoading, setIsLoading] = useState(true);
  const [authError, setAuthError] = useState(null);

  useEffect(() => {
    async function verifySession() {
      const existingToken = localStorage.getItem('socialorbit_token');
      if (!existingToken) {
        setIsLoading(false);
        return;
      }
      try {
        const currentUser = await authApi.getMe();
        setUser(currentUser);
        localStorage.setItem('socialorbit_user', JSON.stringify(currentUser));
      } catch {
        // Token expired or invalid
        localStorage.removeItem('socialorbit_token');
        localStorage.removeItem('socialorbit_user');
        setUser(null);
        setToken(null);
      } finally {
        setIsLoading(false);
      }
    }
    verifySession();
  }, []);

  const login = async (email, password) => {
    setAuthError(null);
    try {
      const response = await authApi.login(email, password);
      localStorage.setItem('socialorbit_token', response.token);
      localStorage.setItem('socialorbit_user', JSON.stringify(response.user));
      setToken(response.token);
      setUser(response.user);
      return response;
    } catch (err) {
      setAuthError(err.message || 'Login failed. Please check your credentials.');
      throw err;
    }
  };

  const register = async (fullName, email, password) => {
    setAuthError(null);
    try {
      const response = await authApi.register(fullName, email, password);
      localStorage.setItem('socialorbit_token', response.token);
      localStorage.setItem('socialorbit_user', JSON.stringify(response.user));
      setToken(response.token);
      setUser(response.user);
      return response;
    } catch (err) {
      setAuthError(err.message || 'Registration failed.');
      throw err;
    }
  };

  const logout = () => {
    localStorage.removeItem('socialorbit_token');
    localStorage.removeItem('socialorbit_user');
    setUser(null);
    setToken(null);
    setAuthError(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated: !!token && !!user,
        isLoading,
        authError,
        setAuthError,
        login,
        register,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
