const USER_KEY = 'user';
const TOKEN_KEY = 'token';
const EXPIRES_KEY = 'tokenExpiresAt';

export const getToken = () => {
    const expiresAt = Number(localStorage.getItem(EXPIRES_KEY) || 0);
    if (expiresAt && Date.now() > expiresAt) {
        clearAuth();
        return null;
    }
    return localStorage.getItem(TOKEN_KEY);
};

export const isLoggedIn = () => getToken() !== null && localStorage.getItem(USER_KEY) !== null;

export const getCurrentUser = () => {
    if (!isLoggedIn()) return null;
    try {
        return JSON.parse(localStorage.getItem(USER_KEY));
    } catch {
        clearAuth();
        return null;
    }
};

export const saveAuth = (data) => {
    const { token, expiresInMs, ...user } = data;
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    if (token) localStorage.setItem(TOKEN_KEY, token);
    if (expiresInMs) localStorage.setItem(EXPIRES_KEY, String(Date.now() + Number(expiresInMs)));
};

export const clearAuth = () => {
    localStorage.removeItem(USER_KEY);
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(EXPIRES_KEY);
};

export const logout = () => {
    clearAuth();
    window.location.assign('/login');
};

export const isAdmin = () => getCurrentUser()?.role === 'ADMIN';

export const dashboardPath = (role) => {
    switch (role) {
        case 'MENTOR': return '/mentor-dashboard';
        case 'COLLEGE': return '/college-dashboard';
        case 'ADMIN': return '/admin';
        default: return '/user-dashboard';
    }
};
