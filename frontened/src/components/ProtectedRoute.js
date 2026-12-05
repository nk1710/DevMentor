import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { dashboardPath, getCurrentUser } from '../utils/auth';

/**
 * Client-side guard for UX only: the backend enforces every permission.
 * roles: optional list of roles allowed on this page.
 */
function ProtectedRoute({ children, roles }) {
    const location = useLocation();
    const user = getCurrentUser();

    if (!user) {
        const next = encodeURIComponent(location.pathname + location.search);
        return <Navigate to={`/login?next=${next}`} replace />;
    }
    if (roles && !roles.includes(user.role)) {
        return <Navigate to={dashboardPath(user.role)} replace />;
    }
    return children;
}

export default ProtectedRoute;
