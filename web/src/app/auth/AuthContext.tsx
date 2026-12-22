import {
  createContext,
  type ReactNode,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { configureAuthHooks } from '../../api/client';
import {
  getMeApi,
  loginApi,
  logoutApi,
  refreshApi,
  type LoginPayload,
  type UserAccount,
} from '../../features/auth/api';

const ACCESS_TOKEN_KEY = 'repairbook_access_token';
const REFRESH_TOKEN_KEY = 'repairbook_refresh_token';

interface AuthContextValue {
  user: UserAccount | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (payload: LoginPayload) => Promise<UserAccount>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<UserAccount | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const accessTokenRef = useRef<string | null>(localStorage.getItem(ACCESS_TOKEN_KEY));
  const refreshTokenRef = useRef<string | null>(localStorage.getItem(REFRESH_TOKEN_KEY));

  const clearSession = useCallback(() => {
    accessTokenRef.current = null;
    refreshTokenRef.current = null;
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    setUser(null);
    queryClient.clear();
  }, [queryClient]);

  const saveSession = useCallback((accessToken: string, refreshToken: string, account: UserAccount) => {
    accessTokenRef.current = accessToken;
    refreshTokenRef.current = refreshToken;
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
    setUser(account);
  }, []);

  const refreshAccessToken = useCallback(async (): Promise<string | null> => {
    const currentRefresh = refreshTokenRef.current;
    if (!currentRefresh) {
      return null;
    }
    const tokenRes = await refreshApi(currentRefresh);
    saveSession(tokenRes.accessToken, tokenRes.refreshToken, tokenRes.user);
    return tokenRes.accessToken;
  }, [saveSession]);

  useEffect(() => {
    configureAuthHooks({
      getAccessToken: () => accessTokenRef.current,
      refreshAccessToken,
      onAuthFailure: clearSession,
    });
  }, [refreshAccessToken, clearSession]);

  useEffect(() => {
    let active = true;
    const init = async () => {
      if (!accessTokenRef.current && !refreshTokenRef.current) {
        if (active) setIsLoading(false);
        return;
      }
      try {
        const me = await getMeApi();
        if (active) setUser(me);
      } catch {
        if (active) clearSession();
      } finally {
        if (active) setIsLoading(false);
      }
    };
    void init();
    return () => {
      active = false;
    };
  }, [clearSession]);

  const login = useCallback(
    async (payload: LoginPayload): Promise<UserAccount> => {
      const tokenRes = await loginApi(payload);
      saveSession(tokenRes.accessToken, tokenRes.refreshToken, tokenRes.user);
      return tokenRes.user;
    },
    [saveSession],
  );

  const logout = useCallback(async () => {
    try {
      if (accessTokenRef.current) {
        await logoutApi(refreshTokenRef.current);
      }
    } catch {
      // Bỏ qua lỗi mạng khi đăng xuất cục bộ
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: user !== null,
      login,
      logout,
    }),
    [user, isLoading, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth phải được dùng bên trong AuthProvider');
  }
  return ctx;
}

