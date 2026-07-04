"use client";

import { createContext, useContext, useMemo, useState } from "react";
import type { Credentials } from "./types";

type AuthContextValue = {
  credentials: Credentials | null;
  connect: (credentials: Credentials) => void;
  disconnect: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [credentials, setCredentials] = useState<Credentials | null>(null);
  const value = useMemo(() => ({ credentials, connect: setCredentials, disconnect: () => setCredentials(null) }), [credentials]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}
