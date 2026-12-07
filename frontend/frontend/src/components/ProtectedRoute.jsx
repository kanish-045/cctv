import { Navigate } from "react-router-dom";
import { getToken } from "../services/api";

function ProtectedRoute({ children }) {
  return getToken() ? children : <Navigate to="/" replace />;
}

export default ProtectedRoute;
