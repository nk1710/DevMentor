import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage, loginCollege, loginMentor, loginUser, resendVerification } from '../services/api';
import { dashboardPath, saveAuth } from '../utils/auth';
import AuthLayout, { Alert, RoleTabs, inputClass } from '../components/AuthLayout';

/** Only allow redirects to paths inside this app. */
const safeNext = (value) => (value && value.startsWith('/') && !value.startsWith('//') ? value : null);

function Login() {
    const navigate = useNavigate();
    const location = useLocation();
    const params = new URLSearchParams(location.search);
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [role, setRole] = useState('USER');
    const [error, setError] = useState('');
    const [needsVerification, setNeedsVerification] = useState(false);
    const [info, setInfo] = useState(location.state?.message
        || (params.get('expired') ? 'Your session has expired. Please log in again.' : ''));
    const [loading, setLoading] = useState(false);

    const handleLogin = async (e) => {
        e.preventDefault();
        if (!email.trim() || !password) {
            setError('Please enter your email and password.');
            return;
        }
        setLoading(true);
        setError('');
        setInfo('');
        setNeedsVerification(false);
        try {
            const login = role === 'MENTOR' ? loginMentor : role === 'COLLEGE' ? loginCollege : loginUser;
            const res = await login({ email: email.trim(), password });
            saveAuth(res.data);
            const next = safeNext(params.get('next'));
            navigate(next || dashboardPath(res.data.role), { replace: true });
        } catch (err) {
            const status = err.response?.status;
            if (status === 403) setNeedsVerification(true);
            setError(errorMessage(err, 'Login failed. Please try again.'));
            setLoading(false);
        }
    };

    const resend = async () => {
        try {
            await resendVerification(email.trim(), role);
            setInfo('If your account is not verified yet, a new verification link has been sent.');
            setError('');
            setNeedsVerification(false);
        } catch (err) {
            setError(errorMessage(err));
        }
    };

    return (
        <AuthLayout title="Welcome Back 👋" subtitle="Log in to your account">
            <Alert type="info">{info}</Alert>
            <Alert>{error}</Alert>
            {needsVerification && (
                <button type="button" onClick={resend} className="text-indigo-400 hover:underline text-sm mb-4">
                    Resend verification email
                </button>
            )}

            <form onSubmit={handleLogin} noValidate>
                <RoleTabs label="Log in as" value={role} onChange={setRole} />

                <label className="block mb-4">
                    <span className="text-slate-400 text-sm mb-2 block">Email</span>
                    <input type="email" autoComplete="email" placeholder="your@email.com" value={email}
                        onChange={(e) => setEmail(e.target.value)} className={inputClass} />
                </label>

                <label className="block mb-2">
                    <span className="text-slate-400 text-sm mb-2 block">Password</span>
                    <input type="password" autoComplete="current-password" placeholder="••••••••" value={password}
                        onChange={(e) => setPassword(e.target.value)} className={inputClass} />
                </label>
                <div className="text-right mb-6">
                    <Link to={`/forgot-password?role=${role}`} className="text-indigo-400 text-sm hover:underline">
                        Forgot password?
                    </Link>
                </div>

                <button type="submit" disabled={loading}
                    className="w-full py-4 bg-indigo-600 rounded-xl font-semibold text-lg hover:bg-indigo-700 transition disabled:opacity-50">
                    {loading ? 'Logging in...' : 'Log in'}
                </button>
            </form>

            <p className="text-center text-slate-400 mt-4">
                Don&apos;t have an account?{' '}
                <Link to="/register" className="text-indigo-400 hover:underline">Register</Link>
            </p>
        </AuthLayout>
    );
}

export default Login;
