import axios from 'axios';
import { clearAuth, getToken } from '../utils/auth';

export const BASE_URL = (process.env.REACT_APP_API_URL || 'http://localhost:8080/api').replace(/\/+$/, '');
/** Backend origin, e.g. https://api.example.com (BASE_URL without the trailing /api). */
export const API_ORIGIN = BASE_URL.replace(/\/api$/, '');

// Free hosting puts the backend to sleep when idle; waking it can take over a minute.
const api = axios.create({
    baseURL: BASE_URL,
    timeout: 90000
});

/** Starts waking the backend as soon as the site opens, so the first real request is fast. */
export const wakeBackend = () => {
    fetch(`${API_ORIGIN}/actuator/health`, { cache: 'no-store' }).catch(() => {});
};

api.interceptors.request.use((config) => {
    const token = getToken();
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

const AUTH_PATHS = ['/login', '/register', '/auth/'];

api.interceptors.response.use(
    response => response,
    error => {
        const status = error.response?.status;
        const url = error.config?.url || '';
        const isAuthCall = AUTH_PATHS.some(p => url.includes(p));
        // Only an expired/invalid session (401) ends the session. 403 means "not allowed",
        // which the page should show as an error, not a logout.
        if (status === 401 && !isAuthCall) {
            clearAuth();
            if (!window.location.pathname.startsWith('/login')) {
                const next = encodeURIComponent(window.location.pathname + window.location.search);
                window.location.assign(`/login?expired=1&next=${next}`);
            }
        }
        return Promise.reject(error);
    }
);

/** Turns any API error into a user-facing sentence. */
export const errorMessage = (err, fallback = 'Something went wrong. Please try again.') => {
    if (!err?.response) {
        return err?.code === 'ECONNABORTED'
            ? 'The server is starting up (it sleeps when nobody has used it for a while). Please try again in a minute.'
            : 'Cannot reach the server. Check your internet connection.';
    }
    const data = err.response.data;
    if (typeof data === 'string' && data.trim() && data.length < 300) return data;
    if (data && typeof data.error === 'string') return data.error;
    if (data && typeof data.message === 'string') return data.message;
    if (err.response.status >= 500) return 'Server error. Please try again later.';
    return fallback;
};

/** Resolves a stored file path (/api/files/...) or external URL to something an <a href> can use. */
export const fileUrl = (url) => {
    if (!url) return null;
    if (url.startsWith('/api/files/')) return API_ORIGIN + url;
    try {
        const parsed = new URL(url);
        return parsed.protocol === 'https:' || parsed.protocol === 'http:' ? url : null;
    } catch {
        return null;
    }
};

// AUTH
export const requestPasswordReset = (email, role) => api.post('/auth/forgot-password', { email, role });
export const resetPassword = (token, password) => api.post('/auth/reset-password', { token, password });
export const verifyEmail = (token) => api.post('/auth/verify-email', { token });
export const resendVerification = (email, role) => api.post('/auth/resend-verification', { email, role });

// USERS
export const registerUser = (data) => api.post('/users/register', data);
export const loginUser = (data) => api.post('/users/login', data);
export const getUserById = (id) => api.get(`/users/${id}`);
export const getAllUsers = () => api.get('/users/all');
export const updateUserProfile = (id, data) => api.put(`/users/profile/${id}`, data);
export const deleteUser = (id) => api.delete(`/users/${id}`);

// MENTORS
export const registerMentor = (data) => api.post('/mentors/register', data);
export const loginMentor = (data) => api.post('/mentors/login', data);
export const getAllMentors = () => api.get('/mentors/all');
export const getAllMentorsAdmin = () => api.get('/mentors/admin/all');
export const getMentorById = (id) => api.get(`/mentors/${id}`);
export const searchMentorBySkill = (skill) => api.get('/mentors/search', { params: { skill } });
export const updateMentorProfile = (id, data) => api.put(`/mentors/profile/${id}`, data);
export const setMentorApproval = (id, approved) => api.put(`/mentors/${id}/approval`, null, { params: { approved } });
export const deleteMentor = (id) => api.delete(`/mentors/${id}`);
export const getMentorCollegeSessions = (mentorId) => api.get(`/mentors/${mentorId}/college-sessions`);

// SLOTS
export const addSlot = (mentorId, data) => api.post(`/slots/add/${mentorId}`, data);
export const getAvailableSlots = (mentorId) => api.get(`/slots/available/${mentorId}`);
export const getMySlots = () => api.get('/slots/mine');
export const deleteSlot = (slotId) => api.delete(`/slots/${slotId}`);

// BOOKINGS (created only through payment)
export const getUserBookings = () => api.get('/bookings/user');
export const getMentorBookings = (mentorId) => api.get(`/bookings/mentor/${mentorId}`);
export const getAllBookings = () => api.get('/bookings/all');
export const cancelBooking = (bookingId, reason) => api.put(`/bookings/${bookingId}/cancel`, { text: reason || null });
export const completeBooking = (bookingId) => api.put(`/bookings/${bookingId}/complete`);
export const updateBookingStatus = (bookingId, status) =>
    api.put(`/bookings/status/${bookingId}`, null, { params: { status } });

// COLLEGES
export const registerCollege = (data) => api.post('/colleges/register', data);
export const loginCollege = (data) => api.post('/colleges/login', data);
export const getAllColleges = () => api.get('/colleges/all');
export const getCollegeById = (id) => api.get(`/colleges/${id}`);
export const updateCollegeProfile = (id, data) => api.put(`/colleges/profile/${id}`, data);
export const upgradeCollegePlan = (id, plan, expiry) =>
    api.put(`/colleges/upgrade/${id}`, null, { params: { plan, expiry } });
export const deleteCollege = (id) => api.delete(`/colleges/${id}`);
export const bookCollegeSession = (collegeId, mentorId, data) =>
    api.post(`/colleges/${collegeId}/sessions/book/${mentorId}`, data);
export const getCollegeSessions = (collegeId) => api.get(`/colleges/${collegeId}/sessions`);
export const getAllCollegeSessions = () => api.get('/colleges/sessions/all');
export const updateCollegeSessionStatus = (sessionId, status) =>
    api.put(`/colleges/sessions/${sessionId}/status`, null, { params: { status } });
export const addCollegeSessionQuestions = (sessionId, questions) =>
    api.put(`/colleges/sessions/${sessionId}/questions`, { text: questions });
export const confirmCollegeSession = (sessionId) => api.put(`/colleges/sessions/${sessionId}/confirm`);
export const cancelCollegeSession = (sessionId) => api.put(`/colleges/sessions/${sessionId}/cancel`);
export const completeCollegeSession = (sessionId) => api.put(`/colleges/sessions/${sessionId}/complete`);

// PAYMENTS
export const getQuote = (slotId) => api.get('/payments/quote', { params: { slotId } });
export const createOrder = (mentorId, slotId) =>
    api.post('/payments/create-order', null, { params: { mentorId, slotId } });
export const verifyPayment = (razorpayOrderId, razorpayPaymentId, razorpaySignature) =>
    api.post('/payments/verify', null, { params: { razorpayOrderId, razorpayPaymentId, razorpaySignature } });

export const getRefundIssues = () => api.get('/payments/admin/refund-issues');
export const markRefunded = (paymentId) => api.put(`/payments/admin/${paymentId}/mark-refunded`);

export const sendContactMessage = (data) => api.post('/contact', data);

// FILES
export const uploadFile = (formData) => api.post('/files/upload', formData);

// VIDEO
export const getCallToken = (roomId) => api.get('/agora/token', { params: { channelName: roomId } });

export default api;
