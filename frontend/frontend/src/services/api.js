import axios from "axios";

// Change these in frontend/.env (see .env.example) if your services run elsewhere
export const API_URL = import.meta.env.VITE_API_URL || "http://localhost:8080"; // Spring Boot
export const AI_URL = import.meta.env.VITE_AI_URL || "http://localhost:5000"; // Python AI service

export const getToken = () => localStorage.getItem("token");

export const logout = () => {
  localStorage.removeItem("token");
  localStorage.removeItem("user");
};

const attachToken = (config) => {
  const token = getToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
};

const api = axios.create({ baseURL: API_URL });
api.interceptors.request.use(attachToken);
api.interceptors.response.use(
  (res) => res,
  (err) => {
    // expired / invalid token -> back to login (but not while logging in)
    if (err.response?.status === 401 && !err.config?.url?.startsWith("/api/auth/")) {
      logout();
      window.location.href = "/";
    }
    return Promise.reject(err);
  }
);

// Axios instance for the Python AI service (face enrolment)
export const aiApi = axios.create({ baseURL: AI_URL });
aiApi.interceptors.request.use(attachToken);

export default api;
