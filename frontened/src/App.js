import React, { Component, Suspense, lazy } from 'react';
import { BrowserRouter as Router, Routes, Route, useLocation, useNavigate } from 'react-router-dom';
import Navbar from './components/Navbar';
import Footer from './components/Footer';
import ProtectedRoute from './components/ProtectedRoute';
import { Toaster } from './components/Toast';
import Home from './pages/Home';
import Login from './pages/Login';
import Register from './pages/Register';

// Split rarely-visited and heavy pages (the video call pulls in the Agora SDK) into separate chunks.
const MentorList = lazy(() => import('./pages/MentorList'));
const MentorProfile = lazy(() => import('./pages/MentorProfile'));
const MentorDashboard = lazy(() => import('./pages/MentorDashboard'));
const UserDashboard = lazy(() => import('./pages/UserDashboard'));
const EditProfile = lazy(() => import('./pages/EditProfile'));
const AdminDashboard = lazy(() => import('./pages/AdminDashboard'));
const Payment = lazy(() => import('./pages/Payment'));
const PaymentSuccess = lazy(() => import('./pages/PaymentSuccess'));
const VideoCall = lazy(() => import('./pages/VideoCall'));
const CollegeDashboard = lazy(() => import('./pages/CollegeDashboard'));
const PrivacyPolicy = lazy(() => import('./pages/PrivacyPolicy'));
const TermsAndConditions = lazy(() => import('./pages/TermsAndConditions'));
const AboutUs = lazy(() => import('./pages/AboutUs'));
const ContactUs = lazy(() => import('./pages/ContactUs'));
const RefundPolicy = lazy(() => import('./pages/RefundPolicy'));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const ResetPassword = lazy(() => import('./pages/ResetPassword'));
const VerifyEmail = lazy(() => import('./pages/VerifyEmail'));

/** Pages with their own full-screen layout. */
const NO_LAYOUT_PREFIXES = ['/call/', '/admin'];

class ErrorBoundary extends Component {
    constructor(props) {
        super(props);
        this.state = { hasError: false };
    }
    static getDerivedStateFromError() {
        return { hasError: true };
    }
    componentDidCatch(error, errorInfo) {
        console.error('ErrorBoundary caught:', error, errorInfo);
    }
    render() {
        if (this.state.hasError) {
            return (
                <div className="min-h-screen bg-[#080B1A] flex flex-col items-center justify-center text-white p-8">
                    <div className="text-6xl mb-4">⚠️</div>
                    <h1 className="text-2xl font-bold mb-2">Something went wrong</h1>
                    <p className="text-slate-400 mb-6 text-center max-w-md">
                        An unexpected error occurred. Please refresh the page or try again.
                    </p>
                    <button
                        onClick={() => { this.setState({ hasError: false }); window.location.assign('/'); }}
                        className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">
                        Go Home
                    </button>
                </div>
            );
        }
        return this.props.children;
    }
}

function PageLoader() {
    return (
        <div className="min-h-[60vh] flex items-center justify-center">
            <div className="w-10 h-10 border-4 border-indigo-500 border-t-transparent rounded-full animate-spin" aria-label="Loading" />
        </div>
    );
}

function NotFoundPage() {
    const navigate = useNavigate();
    return (
        <div className="min-h-[70vh] flex flex-col items-center justify-center text-white p-8">
            <div className="text-8xl mb-4 font-bold text-indigo-400">404</div>
            <h1 className="text-2xl font-bold mb-2">Page not found</h1>
            <p className="text-slate-400 mb-6">The page you are looking for does not exist.</p>
            <button onClick={() => navigate('/')}
                className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">
                Go Home
            </button>
        </div>
    );
}

function AppContent() {
    const { pathname } = useLocation();
    const hideLayout = NO_LAYOUT_PREFIXES.some(p => pathname.startsWith(p));

    return (
        <div className="min-h-screen bg-[#080B1A] flex flex-col">
            {!hideLayout && <Navbar />}
            <main className="flex-1">
                <Suspense fallback={<PageLoader />}>
                    <Routes>
                        <Route path="/" element={<Home />} />
                        <Route path="/login" element={<Login />} />
                        <Route path="/register" element={<Register />} />
                        <Route path="/forgot-password" element={<ForgotPassword />} />
                        <Route path="/reset-password" element={<ResetPassword />} />
                        <Route path="/verify-email" element={<VerifyEmail />} />
                        <Route path="/mentors" element={<MentorList />} />
                        <Route path="/mentor/:id" element={<MentorProfile />} />
                        <Route path="/about" element={<AboutUs />} />
                        <Route path="/contact" element={<ContactUs />} />
                        <Route path="/privacy-policy" element={<PrivacyPolicy />} />
                        <Route path="/terms-and-conditions" element={<TermsAndConditions />} />
                        <Route path="/refund-policy" element={<RefundPolicy />} />

                        <Route path="/user-dashboard" element={
                            <ProtectedRoute roles={['USER']}><UserDashboard /></ProtectedRoute>} />
                        <Route path="/mentor-dashboard" element={
                            <ProtectedRoute roles={['MENTOR']}><MentorDashboard /></ProtectedRoute>} />
                        <Route path="/college-dashboard" element={
                            <ProtectedRoute roles={['COLLEGE']}><CollegeDashboard /></ProtectedRoute>} />
                        <Route path="/edit-profile" element={
                            <ProtectedRoute roles={['USER', 'MENTOR', 'COLLEGE']}><EditProfile /></ProtectedRoute>} />
                        <Route path="/payment/:slotId/:mentorId" element={
                            <ProtectedRoute roles={['USER']}><Payment /></ProtectedRoute>} />
                        <Route path="/payment-success" element={
                            <ProtectedRoute roles={['USER']}><PaymentSuccess /></ProtectedRoute>} />
                        <Route path="/call/:roomId" element={
                            <ProtectedRoute roles={['USER', 'MENTOR', 'COLLEGE']}><VideoCall /></ProtectedRoute>} />
                        <Route path="/admin" element={
                            <ProtectedRoute roles={['ADMIN']}><AdminDashboard /></ProtectedRoute>} />

                        <Route path="*" element={<NotFoundPage />} />
                    </Routes>
                </Suspense>
            </main>
            {!hideLayout && <Footer />}
            <Toaster />
        </div>
    );
}

function App() {
    return (
        <Router>
            <ErrorBoundary>
                <AppContent />
            </ErrorBoundary>
        </Router>
    );
}

export default App;
